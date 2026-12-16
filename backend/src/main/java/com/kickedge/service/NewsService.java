package com.kickedge.service;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.parsers.DocumentBuilderFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Fetches recent headlines about a team from Google News' RSS search and caches them for 30 minutes. */
@Service
public class NewsService {

    public record Item(String title, String url, String source, String published) { }

    private record Cached(long at, List<Item> items) { }

    private static final Logger log = LoggerFactory.getLogger(NewsService.class);
    private static final long TTL_MS = 30 * 60 * 1000L;
    private static final long FAIL_TTL_MS = 5 * 60 * 1000L;
    private static final int MAX_BYTES = 1_500_000;
    private static final int MAX_ITEMS = 6;

    /** football-data.co.uk uses short names; news searches work better with the full name. */
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("man united", "Manchester United"),
            Map.entry("man city", "Manchester City"),
            Map.entry("nott'm forest", "Nottingham Forest"),
            Map.entry("newcastle", "Newcastle United"),
            Map.entry("wolves", "Wolverhampton Wanderers"),
            Map.entry("west ham", "West Ham United"),
            Map.entry("leeds", "Leeds United"),
            Map.entry("sheffield weds", "Sheffield Wednesday"),
            Map.entry("m'gladbach", "Borussia Monchengladbach"),
            Map.entry("ein frankfurt", "Eintracht Frankfurt"),
            Map.entry("paris sg", "Paris Saint-Germain"),
            Map.entry("ath madrid", "Atletico Madrid"),
            Map.entry("ath bilbao", "Athletic Bilbao"),
            Map.entry("sociedad", "Real Sociedad"));

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public List<Item> forTeam(String team) {
        String name = clean(team);
        if (name.isEmpty()) {
            return List.of();
        }
        String key = name.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        Cached c = cache.get(key);
        if (c != null && now - c.at() < TTL_MS) {
            return c.items();
        }
        List<Item> items = fetch(name);
        if (cache.size() > 500) {
            cache.clear();
        }
        // A failed fetch is remembered for only 5 minutes so a hiccup does not hide news for long.
        long stamp = items == null ? now - TTL_MS + FAIL_TTL_MS : now;
        List<Item> stored = items == null ? List.of() : items;
        cache.put(key, new Cached(stamp, stored));
        return stored;
    }

    private static String clean(String team) {
        if (team == null) {
            return "";
        }
        String t = team.replaceAll("[\"\\r\\n\\t]", " ").trim();
        if (t.length() > 60) {
            t = t.substring(0, 60);
        }
        return ALIASES.getOrDefault(t.toLowerCase(Locale.ROOT), t);
    }

    /** Returns null when the lookup failed, and an empty list when there was simply no news. */
    private List<Item> fetch(String name) {
        try {
            String q = "\"" + name + "\" football when:7d";
            String url = "https://news.google.com/rss/search?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8)
                    + "&hl=en-ZA&gl=ZA&ceid=ZA:en";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "KickEdge/1.0 (personal use)")
                    .GET().build();
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200 || res.body().length > MAX_BYTES) {
                log.info("News for {} returned HTTP {} ({} bytes)", name, res.statusCode(), res.body().length);
                return null;
            }
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            Document doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(res.body()));
            NodeList nodes = doc.getElementsByTagName("item");
            List<Item> out = new ArrayList<>();
            for (int i = 0; i < nodes.getLength() && out.size() < MAX_ITEMS; i++) {
                Element e = (Element) nodes.item(i);
                String title = text(e, "title");
                String link = text(e, "link");
                String source = text(e, "source");
                if (title.isEmpty() || !link.startsWith("https://")) {
                    continue;
                }
                if (!source.isEmpty() && title.endsWith(" - " + source)) {
                    title = title.substring(0, title.length() - source.length() - 3);
                }
                out.add(new Item(title, link, source, isoDate(text(e, "pubDate"))));
            }
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("News lookup for {} failed: {}", name, e.toString());
            return null;
        }
    }

    private static String text(Element parent, String tag) {
        NodeList n = parent.getElementsByTagName(tag);
        return n.getLength() == 0 ? "" : n.item(0).getTextContent().trim();
    }

    private static String isoDate(String rfc1123) {
        try {
            return Instant.from(ZonedDateTime.parse(rfc1123, DateTimeFormatter.RFC_1123_DATE_TIME)).toString();
        } catch (RuntimeException e) {
            return "";
        }
    }
}