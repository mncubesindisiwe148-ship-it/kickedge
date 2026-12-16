package com.kickedge.web;

import com.kickedge.service.NewsService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Recent headlines for up to two teams, e.g. GET /api/news?team=Arsenal&team=Chelsea */
@RestController
@RequestMapping("/api")
public class NewsController {

    private final NewsService news;

    public NewsController(NewsService news) {
        this.news = news;
    }

    @GetMapping("/news")
    public Map<String, List<NewsService.Item>> news(@RequestParam("team") List<String> teams) {
        Map<String, List<NewsService.Item>> out = new LinkedHashMap<>();
        for (String t : teams.stream().limit(2).toList()) {
            out.put(t, news.forTeam(t));
        }
        return out;
    }
}