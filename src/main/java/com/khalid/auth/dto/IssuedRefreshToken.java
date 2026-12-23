package com.khalid.auth.dto;

import java.time.Instant;

public record IssuedRefreshToken(String rawToken, Instant expiresAt) {
}
