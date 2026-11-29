package com.kickedge.service;
import java.util.HashMap;
import java.util.Map;
import com.kickedge.domain.Bet;
import com.kickedge.domain.Enums;
import com.kickedge.domain.MatchResult;
import com.kickedge.engine.BetGrader;
import com.kickedge.repo.BetRepository;
import com.kickedge.repo.MatchResultRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Marks open journal bets Won / Lost / Void once the match result is in the database. */
@Component
public class BetAutoSettler {

    private static final Logger log = LoggerFactory.getLogger(BetAutoSettler.class);

    private final BetRepository bets;
    private final MatchResultRepository results;
    private final Clock clock;
    private final ZoneId zone;

    public BetAutoSettler(BetRepository bets, MatchResultRepository results, Clock clock, ZoneId appZone) {
        this.bets = bets;
        this.results = results;
        this.clock = clock;
        this.zone = appZone;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT10M")
    @Transactional
    public void run() {
        try {
            int n = settleOpenBets();
            if (n > 0) {
                log.info("Auto-settled {} journal bet(s)", n);
            }
        } catch (RuntimeException e) {
            log.warn("Auto-settling bets failed", e);
        }
    }

        int settleOpenBets() {
        int settled = 0;
        Map<String, List<MatchResult>> byLeague = new HashMap<>();
        for (Bet b : bets.findByStatus(Enums.BetStatus.OPEN)) {
            if (b.getLeagueCode() == null || b.getHomeTeam() == null || b.getAwayTeam() == null) {
                continue;
            }
            LocalDate placed = b.getPlacedAt().atZone(zone).toLocalDate();
            LocalDate from = placed.minusDays(1);
            LocalDate to = placed.plusDays(60);
            MatchResult m = null;
            for (MatchResult r : byLeague.computeIfAbsent(b.getLeagueCode(),
                    results::findByLeagueCodeOrderByMatchDateAsc)) {
                if (r.getHomeTeam().equals(b.getHomeTeam()) && r.getAwayTeam().equals(b.getAwayTeam())
                        && !r.getMatchDate().isBefore(from) && !r.getMatchDate().isAfter(to)) {
                    m = r;
                    break;
                }
            }
            if (m == null) {
                continue;
            }
            BetGrader.Result r = BetGrader.grade(b.getMarketKey(), m.getHomeGoals(), m.getAwayGoals());
            if (r == null) {
                continue;
            }
            b.setStatus(Enums.BetStatus.valueOf(r.name()));
            b.setSettledAt(clock.instant());
            b.setNote(withScore(b.getNote(), m));
            bets.save(b);
            settled++;
        }
        return settled;
    }

    private static String withScore(String note, MatchResult m) {
        String auto = "Auto-settled: " + m.getHomeTeam() + " " + m.getHomeGoals() + "-" + m.getAwayGoals()
                + " " + m.getAwayTeam();
        String out = note == null || note.isBlank() ? auto : note.trim() + " | " + auto;
        if (out.length() <= 255) {
            return out;
        }
        return auto.length() <= 255 ? auto : auto.substring(0, 255);
    }
}