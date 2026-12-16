package com.kickedge.web;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.League;
import com.kickedge.repo.LeagueRepository;
import com.kickedge.repo.MatchResultRepository;
import com.kickedge.service.Compliance;
import com.kickedge.service.FixtureService;
import com.kickedge.service.ModelService;
import com.kickedge.service.TrackRecordService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.kickedge.service.FeedSyncJob;
import org.springframework.web.bind.annotation.PostMapping;
/** Read-only endpoints that need no account. */
@RestController
@RequestMapping("/api")
public class PublicController {

    private final LeagueRepository leagues;
    private final MatchResultRepository results;
    private final ModelService model;
    private final FixtureService fixtures;
    private final TrackRecordService trackRecord;
    private final KickEdgeProperties props;
    private final FeedSyncJob feed;

    public PublicController(LeagueRepository leagues, MatchResultRepository results, ModelService model,
                            FixtureService fixtures, TrackRecordService trackRecord, KickEdgeProperties props,FeedSyncJob feed) {
        this.leagues = leagues;
        this.results = results;
        this.model = model;
        this.fixtures = fixtures;
        this.trackRecord = trackRecord;
        this.props = props;
        this.feed = feed;
    }

    @PostMapping("/feed/refresh")
    public Map<String, Boolean> refreshFeed() {
        return Map.of("started", feed.refreshFixturesIfStale());
    }

    @GetMapping("/meta")
    public Dto.MetaView meta() {
        Map<String, Integer> limits = new LinkedHashMap<>();
        limits.put("freeDailyAnalyses", props.plans().freeDailyAnalyses());
        limits.put("freeMaxSlipLegs", props.plans().freeMaxSlipLegs());
        limits.put("proMaxSlipLegs", props.plans().proMaxSlipLegs());
        return new Dto.MetaView("KickEdge", 18, Compliance.BOOKMAKERS, limits,
                Compliance.DISCLAIMER, Compliance.HELPLINES);
    }

    @GetMapping("/leagues")
    public List<Dto.LeagueView> leagues() {
        List<Dto.LeagueView> out = new ArrayList<>();
        for (League l : leagues.findAll()) {
            out.add(new Dto.LeagueView(l.getCode(), l.getName(), l.getCountry(),
                    model.teams(l.getCode()).size(), results.countByLeagueCode(l.getCode())));
        }
        out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return out;
    }

    @GetMapping("/leagues/{code}/teams")
    public List<String> teams(@PathVariable String code) {
        model.requireLeague(code);
        return model.teams(code);
    }

    @GetMapping("/leagues/{code}/ratings")
    public List<Dto.TeamRatingView> ratings(@PathVariable String code) {
        model.requireLeague(code);
        return model.table(code);
    }

    @GetMapping("/fixtures")
    public List<Dto.FixtureView> upcoming(@RequestParam(required = false) String league,
                                          @RequestParam(defaultValue = "7") int days) {
        return fixtures.upcoming(league, days);
    }

    @GetMapping("/fixtures/{id}")
    public Dto.FixtureDetail fixture(@PathVariable long id) {
        return fixtures.detail(id);
    }

    @GetMapping("/model/matchup")
    public Dto.ModelOutput matchup(@RequestParam String league, @RequestParam String home,
                                   @RequestParam String away) {
        model.requireLeague(league);
        if (home.equals(away)) {
            throw ApiException.badRequest("Home and away team must be different.");
        }
        return model.output(league, home, away, model.predict(league, home, away));
    }

    @GetMapping("/track-record")
    public Dto.TrackRecordView trackRecord() {
        return trackRecord.compute();
    }
}
