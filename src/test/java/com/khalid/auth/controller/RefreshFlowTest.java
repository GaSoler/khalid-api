package com.khalid.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.khalid.auth.domain.TokenHasher;
import com.khalid.auth.service.RefreshCookies;
import com.khalid.support.AuthTestSupport;
import com.khalid.support.IntegrationTest;
import com.khalid.user.domain.Role;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@IntegrationTest
@AutoConfigureMockMvc
class RefreshFlowTest extends AuthTestSupport {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    MeterRegistry meters;

    private MvcResult refresh(String raw, String origin) throws Exception {
        var request = post("/api/v1/auth/refresh").cookie(new Cookie(RefreshCookies.NAME, raw));
        if (origin != null) {
            request.header(HttpHeaders.ORIGIN, origin);
        }
        return mockMvc.perform(request).andReturn();
    }

    @Test
    void refreshRotacionaEEmiteAccessTokenValido() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String raw = newRefreshToken(user);

        MvcResult result = refresh(raw, props.frontendOrigin());

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api/v1/auth", "Max-Age=2592000");
        String newRaw = cookieValue(setCookie);
        assertThat(newRaw).isNotEqualTo(raw);
        assertThat(totalTokens(user)).isEqualTo(2);
        assertThat(activeTokens(user)).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE replaced_by IS NOT NULL")
                .query(Long.class).single()).isEqualTo(1);

        String access = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0]").value("CUSTOMER"));
    }

    @Test
    void reusoDeTokenRevogadoRevogaTodosOsTokensDoUsuario() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String first = newRefreshToken(user);
        double before = meters.counter("auth.refresh.reuse.detected").count();

        String second = cookieValue(refresh(first, props.frontendOrigin())
                .getResponse().getHeader(HttpHeaders.SET_COOKIE));
        MvcResult reuse = refresh(first, props.frontendOrigin());

        assertThat(reuse.getResponse().getStatus()).isEqualTo(401);
        assertThat(reuse.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        assertThat(activeTokens(user)).isZero();
        assertThat(meters.counter("auth.refresh.reuse.detected").count()).isEqualTo(before + 1);
        // o token legítimo mais novo também foi derrubado
        assertThat(refresh(second, props.frontendOrigin()).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void refreshExpiradoRetorna401SemRevogarOsOutrosTokens() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String active = newRefreshToken(user);
        String expired = TokenHasher.newRawToken();
        jdbc.sql("""
                INSERT INTO refresh_tokens (id, user_id, token_hash, expires_at)
                VALUES (:id, :user, :hash, now() - interval '1 day')
                """)
                .param("id", UUID.randomUUID()).param("user", user)
                .param("hash", TokenHasher.sha256Hex(expired)).update();

        MvcResult result = refresh(expired, props.frontendOrigin());

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(jdbc.sql("SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NOT NULL")
                .query(Long.class).single()).isZero();
        assertThat(refresh(active, props.frontendOrigin()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void tokenDesconhecidoEIgnoradoSemEfeitoColateral() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        newRefreshToken(user);

        MvcResult result = refresh(TokenHasher.newRawToken(), props.frontendOrigin());

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(activeTokens(user)).isEqualTo(1);
    }

    @Test
    void semCookieRetorna401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh").header(HttpHeaders.ORIGIN, props.frontendOrigin()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void refreshComOriginDiferenteDoFrontERecusado() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String raw = newRefreshToken(user);

        MvcResult wrongOrigin = refresh(raw, "http://evil.example");
        MvcResult noOrigin = refresh(raw, null);

        assertThat(wrongOrigin.getResponse().getStatus()).isEqualTo(403);
        assertThat(wrongOrigin.getResponse().getContentAsString()).contains("\"code\":\"FORBIDDEN\"");
        assertThat(noOrigin.getResponse().getStatus()).isEqualTo(403);
        assertThat(activeTokens(user)).isEqualTo(1);
    }

    @Test
    void logoutInvalidaORefreshELimpaOCookie() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String raw = newRefreshToken(user);

        MvcResult logout = mockMvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.ORIGIN, props.frontendOrigin())
                .cookie(new Cookie(RefreshCookies.NAME, raw)))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(logout.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        assertThat(activeTokens(user)).isZero();
        assertThat(refresh(raw, props.frontendOrigin()).getResponse().getStatus()).isEqualTo(401);
    }

    @Test
    void logoutComOriginDiferenteERecusado() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        String raw = newRefreshToken(user);

        mockMvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .cookie(new Cookie(RefreshCookies.NAME, raw)))
                .andExpect(status().isForbidden());

        assertThat(activeTokens(user)).isEqualTo(1);
    }
}
