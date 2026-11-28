package com.kickedge.service;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.AppUser;
import com.kickedge.domain.Enums;
import com.kickedge.repo.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from KICKEDGE_ADMIN_EMAIL / KICKEDGE_ADMIN_PASSWORD if it does not exist. */
@Component
public class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final KickEdgeProperties props;
    private final Clock clock;

    public BootstrapAdmin(UserRepository users, PasswordEncoder encoder, KickEdgeProperties props, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = props.admin().email();
        String password = props.admin().password();
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.info("No bootstrap admin configured (KICKEDGE_ADMIN_EMAIL / KICKEDGE_ADMIN_PASSWORD).");
            return;
        }
        if (password.length() < 12) {
            log.warn("Bootstrap admin skipped: KICKEDGE_ADMIN_PASSWORD must be at least 12 characters.");
            return;
        }
        String normalised = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalised)) {
            return;
        }
        Instant now = clock.instant();
        AppUser admin = new AppUser();
        admin.setEmail(normalised);
        admin.setPasswordHash(encoder.encode(password));
        admin.setDisplayName("Administrator");
        admin.setRole(Enums.Role.ADMIN);
        admin.setPlan(Enums.Plan.PRO);
        admin.setAdultConfirmedAt(now);
        admin.setCreatedAt(now);
        users.save(admin);
        log.info("Bootstrap admin created for {}", normalised);
    }
}
