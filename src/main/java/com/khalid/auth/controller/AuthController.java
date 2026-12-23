package com.khalid.auth.controller;

import com.khalid.auth.domain.RotationResult;
import com.khalid.auth.dto.AccessTokenResponse;
import com.khalid.auth.dto.IssuedAccessToken;
import com.khalid.auth.dto.MeResponse;
import com.khalid.auth.service.AccessTokenService;
import com.khalid.auth.service.OriginGuard;
import com.khalid.auth.service.RefreshCookies;
import com.khalid.auth.service.RefreshTokenService;
import com.khalid.common.error.ErrorCode;
import com.khalid.common.error.Problems;
import com.khalid.common.web.ApiResponse;
import com.khalid.user.domain.User;
import com.khalid.user.service.UserService;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final RefreshTokenService refreshTokens;
    private final AccessTokenService accessTokens;
    private final UserService users;
    private final OriginGuard originGuard;
    private final RefreshCookies cookies;

    public AuthController(RefreshTokenService refreshTokens, AccessTokenService accessTokens,
            UserService users, OriginGuard originGuard, RefreshCookies cookies) {
        this.refreshTokens = refreshTokens;
        this.accessTokens = accessTokens;
        this.users = users;
        this.originGuard = originGuard;
        this.cookies = cookies;
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
            @RequestHeader(value = HttpHeaders.ORIGIN, required = false) String origin,
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken) {
        originGuard.require(origin);
        if (!StringUtils.hasText(refreshToken)) {
            return unauthorized();
        }
        // a transação da rotação já foi commitada aqui, inclusive a revogação por reuso
        RotationResult result = refreshTokens.rotate(refreshToken);
        if (result instanceof RotationResult.Rotated rotated) {
            IssuedAccessToken access = accessTokens.issue(rotated.userId());
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookies.create(rotated.rawToken()))
                    .body(ApiResponse.of(AccessTokenResponse.bearer(access.accessToken(), access.expiresInSeconds())));
        }
        return unauthorized();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = HttpHeaders.ORIGIN, required = false) String origin,
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken) {
        originGuard.require(origin);
        if (StringUtils.hasText(refreshToken)) {
            refreshTokens.revoke(refreshToken);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    @GetMapping("/me")
    public ApiResponse<MeResponse> me(Authentication authentication) {
        User user = users.getById(UUID.fromString(authentication.getName()));
        var roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(authority -> authority.substring("ROLE_".length()))
                .sorted()
                .toList();
        return ApiResponse.of(new MeResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getAvatarUrl(), roles));
    }

    private ResponseEntity<?> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, cookies.clear())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(Problems.of(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                        "Refresh token inválido ou expirado."));
    }
}
