package com.kickedge.repo;

import com.kickedge.domain.Enums;
import com.kickedge.domain.StakeLimit;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StakeLimitRepository extends JpaRepository<StakeLimit, Long> {

    List<StakeLimit> findByUserId(Long userId);

    Optional<StakeLimit> findByUserIdAndPeriod(Long userId, Enums.LimitPeriod period);
}
