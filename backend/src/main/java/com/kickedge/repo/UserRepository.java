package com.kickedge.repo;

import com.kickedge.domain.AppUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** Loads a user or fails with 401 (the account was deleted or disabled). */
    default AppUser require(long id) {
        return findById(id)
                .filter(AppUser::isEnabled)
                .orElseThrow(() -> new com.kickedge.web.ApiException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please sign in again."));
    }
}
