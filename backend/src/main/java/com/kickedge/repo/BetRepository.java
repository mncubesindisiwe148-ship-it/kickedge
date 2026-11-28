package com.kickedge.repo;

import com.kickedge.domain.Bet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BetRepository extends JpaRepository<Bet, Long> {

    List<Bet> findByUserIdOrderByPlacedAtDesc(Long userId);

    Optional<Bet> findByIdAndUserId(Long id, Long userId);

    @Query("select coalesce(sum(b.stake), 0) from Bet b where b.userId = :uid and b.placedAt >= :since")
    BigDecimal stakedSince(@Param("uid") Long userId, @Param("since") Instant since);
}
