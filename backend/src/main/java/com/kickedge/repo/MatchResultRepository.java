package com.kickedge.repo;

import com.kickedge.domain.MatchResult;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchResultRepository extends JpaRepository<MatchResult, Long> {

    List<MatchResult> findByLeagueCodeOrderByMatchDateAsc(String leagueCode);

    boolean existsByLeagueCodeAndMatchDateAndHomeTeamAndAwayTeam(
            String leagueCode, LocalDate date, String home, String away);

    long countByLeagueCode(String leagueCode);

    @Query("select distinct m.homeTeam from MatchResult m where m.leagueCode = :code")
    List<String> homeTeams(@Param("code") String code);

    @Query("select distinct m.awayTeam from MatchResult m where m.leagueCode = :code")
    List<String> awayTeams(@Param("code") String code);
}
