package com.kickedge.service;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import com.kickedge.web.Dto;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Keeps results and fixtures up to date by downloading the football-data.co.uk CSV files on a timer and feeding
 * them to the same importer the Admin page uses. Duplicates are skipped by the importer, so re-running is safe.
 * The first run after start-up also back-fills earlier seasons; later runs only refresh the current season.
 */
@Component
public class FeedSyncJob {

    private static final Logger log = LoggerFactory.getLogger(FeedSyncJob.class);
    private static final int MAX_BYTES = 4_000_000;

    private final ImportService imports;
    private final boolean enabled;
    private final String baseUrl;
    private final List<String> leagues;
    private final int backfillSeasons;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private volatile boolean firstRun = true;

    public FeedSyncJob(ImportService imports,
                       @Value("${kickedge.feed.enabled:false}") boolean enabled,
                       @Value("${kickedge.feed.base-url:https://www.football-data.co.uk}") String baseUrl,
                       @Value("${kickedge.feed.leagues:E0}") String leagues,
                       @Value("${kickedge.feed.backfill-seasons:3}") int backfillSeasons) {
        this.imports = imports;
        this.enabled = enabled;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        List<String> list = new ArrayList<>();
        for (String code : leagues.split(",")) {
            String c = code.trim().toUpperCase(Locale.ROOT);
            if (!c.isEmpty()) {
                list.add(c);
            }
        }
        this.leagues = list;
        this.backfillSeasons = Math.max(1, Math.min(backfillSeasons, 10));
    }

        private static final long REFRESH_COOLDOWN_MS = 15 * 60 * 1000L;
    private final AtomicLong lastRefresh = new AtomicLong(0);
    private final AtomicBoolean refreshing = new AtomicBoolean(false);

    /** Starts a background fixtures download unless one ran in the last 15 minutes. Returns true if it started. */
    public boolean refreshFixturesIfStale() {
        if (!enabled || leagues.isEmpty()) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - lastRefresh.get() < REFRESH_COOLDOWN_MS || !refreshing.compareAndSet(false, true)) {
            return false;
        }
        lastRefresh.set(now);
        Thread t = new Thread(() -> {
            try {
                String fixtures = onlyLeagues(download(baseUrl + "/fixtures.csv"));
                if (fixtures != null) {
                    report("fixtures", imports.importFixtures(fixtures, null));
                }
            } catch (RuntimeException e) {
                log.warn("Fixture refresh failed", e);
            } finally {
                refreshing.set(false);
            }
        }, "fixture-refresh");
        t.setDaemon(true);
        t.start();
        return true;
    }
    
    @Scheduled(initialDelayString = "PT30S", fixedDelayString = "PT30M")
    public void run() {
        if (!enabled || leagues.isEmpty()) {
            return;
        }
        int seasons = firstRun ? backfillSeasons : 1;
        firstRun = false;
        try {
            sync(seasons);
        } catch (RuntimeException e) {
            log.warn("Feed sync failed", e);
        }
    }

    void sync(int seasons) {
        LocalDate today = LocalDate.now();
        int startYear = today.getMonthValue() >= 7 ? today.getYear() : today.getYear() - 1;
        for (String league : leagues) {
            for (int back = seasons - 1; back >= 0; back--) {
                int y = startYear - back;
                String season = String.format(Locale.ROOT, "%02d%02d", y % 100, (y + 1) % 100);
                String csv = download(baseUrl + "/mmz4281/" + season + "/" + league + ".csv");
                if (csv != null) {
                    report("results " + league + " " + season, imports.importResults(csv, league));
                }
            }
        }
        String fixtures = onlyLeagues(download(baseUrl + "/fixtures.csv"));
        if (fixtures != null) {
            report("fixtures", imports.importFixtures(fixtures, null));
        }
    }

    private static void report(String what, Dto.ImportReport r) {
        log.info("Feed {}: added {}, updated {}, skipped {}, {} error(s)",
                what, r.inserted(), r.updated(), r.skipped(), r.errors().size());
        r.errors().stream().limit(3).forEach(e -> log.warn("Feed {}: {}", what, e));
    }

    /** Keeps only rows for the configured leagues (the fixtures file covers every league). */
    private String onlyLeagues(String csv) {
        if (csv == null) {
            return null;
        }
        String[] lines = csv.replace("\uFEFF", "").split("\\r?\\n");
        if (lines.length < 2) {
            return null;
        }
        String[] head = ImportService.splitLine(lines[0]);
        int div = -1;
        for (int i = 0; i < head.length; i++) {
            if (head[i].trim().equalsIgnoreCase("Div")) {
                div = i;
            }
        }
        if (div < 0) {
            return null;
        }
        StringBuilder out = new StringBuilder(lines[0]).append('\n');
        int kept = 0;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            String[] row = ImportService.splitLine(lines[i]);
            if (div < row.length && leagues.contains(row[div].trim().toUpperCase(Locale.ROOT))) {
                out.append(lines[i]).append('\n');
                kept++;
            }
        }
        return kept == 0 ? null : out.toString();
    }

    private String download(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "KickEdge/1.0 (personal use)")
                    .GET().build();
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200) {
                log.info("Feed {} returned HTTP {} (skipped)", url, res.statusCode());
                return null;
            }
            if (res.body().length > MAX_BYTES) {
                log.warn("Feed {} is larger than {} bytes (skipped)", url, MAX_BYTES);
                return null;
            }
            String text = decode(res.body());
            // An error page or an empty file is not a CSV we can use.
            String firstLine = text.replace("\uFEFF", "").lines().findFirst().orElse("").toLowerCase(Locale.ROOT);
            if (!firstLine.contains("hometeam")) {
                log.info("Feed {} did not look like a results/fixtures CSV (skipped)", url);
                return null;
            }
            return text;
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Feed {} could not be downloaded: {}", url, e.toString());
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private static String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
    }
}