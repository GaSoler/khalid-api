package com.khalid.support;

import com.khalid.auth.AuthProperties;
import com.khalid.auth.service.AccessTokenService;
import com.khalid.auth.service.RefreshTokenService;
import com.khalid.user.domain.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

public abstract class AuthTestSupport {

    @Autowired
    protected JdbcClient jdbc;
    @Autowired
    protected AccessTokenService accessTokens;
    @Autowired
    protected RefreshTokenService refreshTokens;
    @Autowired
    protected JwtEncoder jwtEncoder;
    @Autowired
    protected AuthProperties props;

    @BeforeEach
    protected void cleanDatabase() {
        jdbc.sql("TRUNCATE refresh_tokens, user_roles, user_identities, users CASCADE").update();
    }

    protected UUID createUser(String email, Role... roles) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO users (id, email, full_name) VALUES (:id, :email, 'Teste')")
                .param("id", id).param("email", email).update();
        for (Role role : roles) {
            jdbc.sql("INSERT INTO user_roles (user_id, role) VALUES (:id, :role)")
                    .param("id", id).param("role", role.name()).update();
        }
        return id;
    }

    protected String bearer(UUID userId) {
        return "Bearer " + accessTokens.issue(userId).accessToken();
    }

    protected String newRefreshToken(UUID userId) {
        return refreshTokens.issue(userId).rawToken();
    }

    protected String tokenWith(UUID subject, String audience, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.jwt().issuer())
                .audience(List.of(audience))
                .subject(subject.toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(props.jwt().keyId()).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    protected long activeTokens(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE user_id = :id AND revoked_at IS NULL")
                .param("id", userId).query(Long.class).single();
    }

    protected long totalTokens(UUID userId) {
        return jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE user_id = :id")
                .param("id", userId).query(Long.class).single();
    }

    protected static String cookieValue(String setCookie) {
        String pair = setCookie.substring(0, setCookie.indexOf(';'));
        return pair.substring(pair.indexOf('=') + 1);
    }
}
