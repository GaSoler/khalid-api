package com.khalid.auth.domain;

import java.time.Instant;
import java.util.UUID;

public sealed interface RotationResult {

    record Rotated(UUID userId, String rawToken, Instant expiresAt) implements RotationResult {
    }

    record Rejected(Reason reason) implements RotationResult {
    }

    enum Reason {
        NOT_FOUND,
        EXPIRED,
        REUSE_DETECTED
    }
}
