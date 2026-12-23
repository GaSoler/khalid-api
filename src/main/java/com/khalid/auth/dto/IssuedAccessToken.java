package com.khalid.auth.dto;

public record IssuedAccessToken(String accessToken, long expiresInSeconds) {
}
