package com.kickedge.service;

import com.kickedge.domain.AppUser;
import com.kickedge.domain.Enums;
import com.kickedge.repo.UserRepository;
import com.kickedge.security.JwtService;
import com.kickedge.web.ApiException;
import com.kickedge.web.Dto;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final QuotaService quota;
    private final Clock clock;
    /** Compared against when the email is unknown, so timing does not reveal which emails exist. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       QuotaService quota, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.quota = quota;
        this.clock = clock;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    @Transactional
    public Dto.AuthResponse register(Dto.RegisterRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "An account with this email already exists.");
        }
        if (r.password().equalsIgnoreCase(email)) {
            throw ApiException.badRequest("Password must not be the same as your email.");
        }
        Instant now = clock.instant();
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setDisplayName(r.displayName().trim());
        u.setRole(Enums.Role.USER);
        u.setPlan(Enums.Plan.FREE);
        u.setAdultConfirmedAt(now);
        u.setCreatedAt(now);
        users.save(u);
        return new Dto.AuthResponse(jwt.issue(u), view(u));
    }

    @Transactional(readOnly = true)
    public Dto.AuthResponse login(Dto.LoginRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        AppUser u = users.findByEmailIgnoreCase(email).orElse(null);
        boolean ok = encoder.matches(r.password(), u == null ? dummyHash : u.getPasswordHash());
        if (u == null || !ok || !u.isEnabled()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Incorrect email or password.");
        }
        return new Dto.AuthResponse(jwt.issue(u), view(u));
    }

    @Transactional(readOnly = true)
    public Dto.UserView me(long userId) {
        return view(users.require(userId));
    }

    public Dto.UserView view(AppUser u) {
        return new Dto.UserView(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole().name(),
                u.getPlan().name(), u.getCoolingOffUntil(), u.getSelfExcludedUntil(), quota.remaining(u));
    }
}
