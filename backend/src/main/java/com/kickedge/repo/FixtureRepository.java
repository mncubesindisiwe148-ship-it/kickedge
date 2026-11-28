package com.kickedge.repo;

import com.kickedge.domain.Enums;
import com.kickedge.domain.Fixture;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FixtureRepository extends JpaRepository<Fixture, Long> {

    List<Fixture> findByStatusAndKickoffBetweenOrderByKickoffAsc(
            Enums.FixtureStatus status, Instant from, Instant to);

    List<Fixture> findByLeagueCodeAndStatusAndKickoffBetweenOrderByKickoffAsc(
            String leagueCode, Enums.FixtureStatus status, Instant from, Instant to);

    List<Fixture> findByStatusAndKickoffBeforeOrderByKickoffAsc(Enums.FixtureStatus status, Instant before);

    List<Fixture> findByStatusAndProbHomeIsNotNull(Enums.FixtureStatus status);

    List<Fixture> findByLeagueCodeAndHomeTeamAndAwayTeamAndStatus(
            String leagueCode, String home, String away, Enums.FixtureStatus status);

    boolean existsByLeagueCodeAndKickoffAndHomeTeamAndAwayTeam(
            String leagueCode, Instant kickoff, String home, String away);

    java.util.Optional<Fixture> findByLeagueCodeAndKickoffAndHomeTeamAndAwayTeam(
            String leagueCode, Instant kickoff, String home, String away);

    @Query("select distinct f.homeTeam from Fixture f where f.leagueCode = :code")
    List<String> homeTeams(@Param("code") String code);

    @Query("select distinct f.awayTeam from Fixture f where f.leagueCode = :code")
    List<String> awayTeams(@Param("code") String code);
}
