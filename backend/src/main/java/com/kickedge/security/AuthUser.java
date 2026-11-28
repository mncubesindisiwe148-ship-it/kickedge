package com.kickedge.security;

import com.kickedge.domain.Enums;

/** Authenticated principal placed in the security context by {@link JwtAuthFilter}. */
public record AuthUser(long id, String email, Enums.Role role) {
}
