package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.Fixture;
import com.kickedge.domain.League;
import com.kickedge.domain.MatchResult;
import com.kickedge.repo.FixtureRepository;
import com.kickedge.repo.LeagueRepository;
import com.kickedge.repo.MatchResultRepository;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports results and fixtures from CSV in the football-data.co.uk layout:
 * results need Date, HomeTeam, AwayTeam, FTHG, FTAG; fixtures need Date,
 * HomeTeam, AwayTeam (Time optional). A Div column (or the league parameter)
 * names the league. Check your data provider's licence before using it
 * commercially.
 */
@Service
public class ImportService {

    private static final int MAX_CHARS = 5_000_000;
    private static final int MAX_ERRORS = 40;
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yy"),
            DateTimeFormatter.ISO_LOCAL_DATE);

    static final Map<String, String[]> KNOWN_LEAGUES = Map.ofEntries(
            Map.entry("E0", new String[] {"Premier League", "England"}),
            Map.entry("E1", new String[] {"Championship", "England"}),
            Map.entry("E2", new String[] {"League One", "England"}),
            Map.entry("E3", new String[] {"League Two", "England"}),
            Map.entry("EC", new String[] {"National League", "England"}),
            Map.entry("SC0", new String[] {"Scottish Premiership", "Scotland"}),
            Map.entry("SC1", new String[] {"Scottish Championship", "Scotland"}),
            Map.entry("SC2", new String[] {"Scottish League One", "Scotland"}),
            Map.entry("SC3", new String[] {"Scottish League Two", "Scotland"}),
            Map.entry("D1", new String[] {"Bundesliga", "Germany"}),
            Map.entry("D2", new String[] {"2. Bundesliga", "Germany"}),
            Map.entry("I1", new String[] {"Serie A", "Italy"}),
            Map.entry("I2", new String[] {"Serie B", "Italy"}),
            Map.entry("SP1", new String[] {"La Liga", "Spain"}),
            Map.entry("SP2", new String[] {"La Liga 2", "Spain"}),
            Map.entry("F1", new String[] {"Ligue 1", "France"}),
            Map.entry("F2", new String[] {"Ligue 2", "France"}),
            Map.entry("N1", new String[] {"Eredivisie", "Netherlands"}),
            Map.entry("B1", new String[] {"Belgian Pro League", "Belgium"}),
            Map.entry("P1", new String[] {"Primeira Liga", "Portugal"}),
            Map.entry("T1", new String[] {"Super Lig", "Turkey"}),
            Map.entry("G1", new String[] {"Super League", "Greece"}));

    private record Table(Map<String, Integer> header, List<String[]> rows) {
    }

    private final LeagueRepository leagues;
    private final MatchResultRepository results;
    private final FixtureRepository fixtures;
    private final FixtureService fixtureService;
    private final ModelService model;
    private final ZoneId importZone;

    public ImportService(LeagueRepository leagues, MatchResultRepository results, FixtureRepository fixtures,
                         FixtureService fixtureService, ModelService model, KickEdgeProperties props) {
        this.leagues = leagues;
        this.results = results;
        this.fixtures = fixtures;
        this.fixtureService = fixtureService;
        this.model = model;
        this.importZone = ZoneId.of(props.importZone());
    }

    @Transactional
    public Dto.ImportReport importResults(String csv, String defaultLeague) {
        Table t = parse(csv);
        int inserted = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        Set<String> touched = new LinkedHashSet<>();
        int line = 1;
        for (String[] row : t.rows()) {
            line++;
            try {
                String league = leagueOf(row, t.header(), defaultLeague);
                String home = required(row, t.header(), "hometeam", "home");
                String away = required(row, t.header(), "awayteam", "away");
                String hgText = cell(row, t.header(), "fthg", "hg");
                String agText = cell(row, t.header(), "ftag", "ag");
                if (hgText == null || agText == null) {
                    skipped++;
                    continue;
                }
                LocalDate date = parseDate(required(row, t.header(), "date"));
                int hg = Integer.parseInt(hgText.trim());
                int ag = Integer.parseInt(agText.trim());
                if (hg < 0 || ag < 0 || hg > 30 || ag > 30) {
                    throw new IllegalArgumentException("Implausible score " + hg + "-" + ag);
                }
                ensureLeague(league);
                if (results.existsByLeagueCodeAndMatchDateAndHomeTeamAndAwayTeam(league, date, home, away)) {
                    skipped++;
                    continue;
                }
                results.save(new MatchResult(league, date, home, away, hg, ag));
                fixtureService.settleMatching(league, date, home, away, hg, ag);
                touched.add(league);
                inserted++;
            } catch (RuntimeException e) {
                addError(errors, line, e);
            }
        }
        touched.forEach(model::refit);
        return new Dto.ImportReport(inserted, 0, skipped, errors);
    }

    @Transactional
    public Dto.ImportReport importFixtures(String csv, String defaultLeague) {
        Table t = parse(csv);
        int inserted = 0;
        int updated = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        Instant now = Instant.now();
        int line = 1;
        for (String[] row : t.rows()) {
            line++;
            try {
                String league = leagueOf(row, t.header(), defaultLeague);
                String home = required(row, t.header(), "hometeam", "home");
                String away = required(row, t.header(), "awayteam", "away");
                LocalDate date = parseDate(required(row, t.header(), "date"));
                String time = cell(row, t.header(), "time");
                LocalTime kick = time == null ? LocalTime.of(15, 0) : LocalTime.parse(time.trim());
                Instant kickoff = LocalDateTime.of(date, kick).atZone(importZone).toInstant();
                ensureLeague(league);

                // Betway's 1X2 prices, when the file has them (columns BWH, BWD, BWA).
                Double bwh = price(row, t.header(), "bwh");
                Double bwd = price(row, t.header(), "bwd");
                Double bwa = price(row, t.header(), "bwa");
                boolean hasOdds = bwh != null && bwd != null && bwa != null;

                Fixture existing = fixtures
                        .findByLeagueCodeAndKickoffAndHomeTeamAndAwayTeam(league, kickoff, home, away)
                        .orElse(null);
                if (existing != null) {
                    // Re-importing the file refreshes the prices on matches we already have.
                    if (hasOdds) {
                        existing.setBetwayOdds(bwh, bwd, bwa, now);
                        fixtures.save(existing);
                        updated++;
                    } else {
                        skipped++;
                    }
                    continue;
                }
                Fixture f = new Fixture(league, kickoff, home, away);
                if (hasOdds) {
                    f.setBetwayOdds(bwh, bwd, bwa, now);
                }
                fixtures.save(f);
                inserted++;
            } catch (RuntimeException e) {
                addError(errors, line, e);
            }
        }
        return new Dto.ImportReport(inserted, updated, skipped, errors);
    }

    /** A decimal price from a column, or null if missing or not a believable price. */
    private static Double price(String[] row, Map<String, Integer> header, String name) {
        String v = cell(row, header, name);
        if (v == null) {
            return null;
        }
        try {
            double d = Double.parseDouble(v.trim());
            return d >= 1.01 && d <= 1000 ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ------------------------------------------------------------ helpers

    private void ensureLeague(String code) {
        String[] known = KNOWN_LEAGUES.get(code);
        League existing = leagues.findById(code).orElse(null);
        if (existing == null) {
            leagues.save(new League(code, known == null ? code : known[0], known == null ? null : known[1]));
        } else if (known != null && (existing.getName() == null || existing.getName().equals(code))) {
            existing.setName(known[0]);
            existing.setCountry(known[1]);
            leagues.save(existing);
        }
    }

    private String leagueOf(String[] row, Map<String, Integer> h, String fallback) {
        String div = cell(row, h, "div", "league");
        String league = div != null ? div.trim().toUpperCase(Locale.ROOT)
                : (fallback == null ? null : fallback.trim().toUpperCase(Locale.ROOT));
        if (league == null || league.isBlank()) {
            throw new IllegalArgumentException("No league: add a Div column or pass the league parameter");
        }
        if (league.length() > 20 || !league.matches("[A-Z0-9_\\-]+")) {
            throw new IllegalArgumentException("Bad league code: " + league);
        }
        return league;
    }

    private static void addError(List<String> errors, int line, RuntimeException e) {
        if (errors.size() < MAX_ERRORS) {
            errors.add("Line " + line + ": " + e.getMessage());
        }
    }

    private static LocalDate parseDate(String s) {
        for (DateTimeFormatter f : DATE_FORMATS) {
            try {
                return LocalDate.parse(s.trim(), f);
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        throw new IllegalArgumentException("Unreadable date: " + s);
    }

    private static Table parse(String csv) {
        if (csv == null || csv.isBlank()) {
            throw ApiException.badRequest("The file is empty.");
        }
        if (csv.length() > MAX_CHARS) {
            throw ApiException.badRequest("The file is too large (max 5 MB).");
        }
        String[] lines = csv.replace("﻿", "").split("\\r?\\n");
        String[] head = splitLine(lines[0]);
        Map<String, Integer> header = new HashMap<>();
        for (int i = 0; i < head.length; i++) {
            header.put(head[i].trim().toLowerCase(Locale.ROOT), i);
        }
        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            if (!lines[i].isBlank()) {
                rows.add(splitLine(lines[i]));
            }
        }
        return new Table(header, rows);
    }

    private static String cell(String[] row, Map<String, Integer> header, String... names) {
        for (String n : names) {
            Integer i = header.get(n);
            if (i != null && i < row.length && !row[i].isBlank()) {
                return row[i].trim();
            }
        }
        return null;
    }

    private static String required(String[] row, Map<String, Integer> header, String... names) {
        String v = cell(row, header, names);
        if (v == null) {
            throw new IllegalArgumentException("Missing column/value: " + names[0]);
        }
        if (v.length() > 80) {
            throw new IllegalArgumentException("Value too long in " + names[0]);
        }
        return v;
    }

    /** Minimal CSV splitter: commas, double-quoted fields and escaped quotes. */
    static String[] splitLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                out.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString());
        return out.toArray(new String[0]);
    }
}
