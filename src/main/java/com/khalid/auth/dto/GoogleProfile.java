package com.khalid.auth.dto;

public record GoogleProfile(String subject, String email, boolean emailVerified,
        String fullName, String avatarUrl) {
}
