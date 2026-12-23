package com.khalid.auth.dto;

import java.util.UUID;

public record LoginResult(UUID userId, IssuedRefreshToken refreshToken) {
}
