package com.khalid.auth.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.khalid.auth.service.RefreshCookies;
import com.khalid.support.AuthTestSupport;
import com.khalid.support.IntegrationTest;
import com.khalid.user.domain.Role;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

@IntegrationTest
class GoogleLoginHandlerTest extends AuthTestSupport {

    @Autowired
    GoogleLoginSuccessHandler handler;
    @Autowired
    GoogleLoginFailureHandler failureHandler;

    private OAuth2AuthenticationToken googleLogin(String sub, String email, boolean verified) {
        Instant now = Instant.now();
        OidcIdToken idToken = OidcIdToken.withTokenValue("id-token")
                .issuer("https://accounts.google.com")
                .subject(sub)
                .issuedAt(now)
                .expiresAt(now.plus(1, ChronoUnit.HOURS))
                .claim("email", email)
                .claim("email_verified", verified)
                .claim("name", "Fulano de Tal")
                .claim("picture", "https://img.example/p.png")
                .build();
        var user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
    }

    @Test
    void sucessoGravaOCookieERedirecionaSemTokenNaUrl() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.getSession(true);

        handler.onAuthenticationSuccess(request, response, googleLogin("g-1", "fulano@khalid.test", true));

        assertThat(response.getRedirectedUrl()).isEqualTo(props.frontendUrl());
        String setCookie = response.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).startsWith(RefreshCookies.NAME + "=").contains("HttpOnly", "Secure", "SameSite=Lax");
        assertThat(response.getRedirectedUrl()).doesNotContain(cookieValue(setCookie));
        assertThat(jdbc.sql("SELECT role FROM user_roles").query(String.class).list()).containsExactly("CUSTOMER");
        assertThat(request.getSession(false)).isNull(); // sessão do login descartada
    }

    @Test
    void emailNaoVerificadoRedirecionaComErroESemCookie() throws Exception {
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                googleLogin("g-2", "naover@khalid.test", false));

        assertThat(response.getRedirectedUrl()).isEqualTo(props.frontendOrigin() + "/login?error=email_not_verified");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(jdbc.sql("SELECT count(*) FROM users").query(Long.class).single()).isZero();
    }

    @Test
    void conflitoDeEmailRedirecionaComErro() throws Exception {
        createUser("dup@khalid.test", Role.CUSTOMER);
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                googleLogin("g-3", "dup@khalid.test", true));

        assertThat(response.getRedirectedUrl()).isEqualTo(props.frontendOrigin() + "/login?error=account_conflict");
    }

    @Test
    void falhaDoOAuthRedirecionaParaOFront() throws Exception {
        var response = new MockHttpServletResponse();

        failureHandler.onAuthenticationFailure(new MockHttpServletRequest(), response,
                new org.springframework.security.authentication.BadCredentialsException("boom"));

        assertThat(response.getRedirectedUrl()).isEqualTo(props.frontendOrigin() + "/login?error=oauth_failed");
    }
}
