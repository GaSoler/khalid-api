package com.khalid.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("khalid.auth")
public record AuthProperties(
        @NotBlank String frontendUrl,
        @DefaultValue("") String bootstrapAdminEmail,
        @DefaultValue("15m") Duration accessTokenTtl,
        @DefaultValue("30d") Duration refreshTokenTtl,
        @Valid Jwt jwt) {

    public record Jwt(
            @NotBlank String issuer,
            @NotBlank String audience,
            @DefaultValue("khalid-1") String keyId,
            @DefaultValue("") String privateKeyPem,
            @DefaultValue("") String privateKeyLocation) {
    }

    /** scheme://host[:port] do front, no formato exato do header Origin. */
    public String frontendOrigin() {
        URI uri = URI.create(frontendUrl);
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + port;
    }
}
