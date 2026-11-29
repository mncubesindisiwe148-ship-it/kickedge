package com.kickedge.service;

import com.kickedge.domain.League;
import com.kickedge.repo.LeagueRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Gives leagues that were saved with just their code (like "E2") their real name. */
@Component
public class LeagueNameFixer implements ApplicationRunner {

    private final LeagueRepository leagues;

    public LeagueNameFixer(LeagueRepository leagues) {
        this.leagues = leagues;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (League l : leagues.findAll()) {
            String[] known = ImportService.KNOWN_LEAGUES.get(l.getCode());
            if (known != null && (l.getName() == null || l.getName().equals(l.getCode()))) {
                l.setName(known[0]);
                l.setCountry(known[1]);
                leagues.save(l);
            }
        }
    }
}