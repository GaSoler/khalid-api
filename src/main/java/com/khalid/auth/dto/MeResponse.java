package com.khalid.auth.dto;

import java.util.List;
import java.util.UUID;

public record MeResponse(UUID id, String email, String fullName, String avatarUrl, List<String> roles) {
}
