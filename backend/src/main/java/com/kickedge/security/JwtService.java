package com.kickedge.security;

import com.kickedge.config.KickEdgeProperties;
import com.kickedge.domain.AppUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration ttl;
    private final String issuer;
    private final Clock clock;

    public JwtService(KickEdgeProperties props, Clock clock, Environment env) {
        String secret = props.jwt().secret();
        boolean weak = secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32;
        if (weak && env.acceptsProfiles(Profiles.of("personal"))) {
            // Single-user desktop mode: a fresh random key per start. You simply sign in again after a restart.
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            secret = Base64.getEncoder().encodeToString(random);
            weak = false;
        }
        if (weak) {
            throw new IllegalStateException(
                    "kickedge.jwt.secret must be at least 32 bytes. Set KICKEDGE_JWT_SECRET.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttl = props.jwt().ttl();
        this.issuer = props.jwt().issuer();
        this.clock = clock;
    }

    public String issue(AppUser user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(issuer)
                .subject(Long.toString(user.getId()))
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /** Returns the user id if the token is genuine and unexpired. */
    public Optional<Long> verify(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(Long.parseLong(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
