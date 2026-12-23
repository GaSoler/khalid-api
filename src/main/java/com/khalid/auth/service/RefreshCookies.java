package com.khalid.auth.service;

import com.khalid.auth.AuthProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshCookies {

    public static final String NAME = "khalid_refresh";
    private static final String PATH = "/api/v1/auth";

    private final AuthProperties props;

    public RefreshCookies(AuthProperties props) {
        this.props = props;
    }

    public String create(String rawToken) {
        return base(rawToken).maxAge(props.refreshTokenTtl()).build().toString();
    }

    public String clear() {
        return base("").maxAge(Duration.ZERO).build().toString();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path(PATH);
    }
}
