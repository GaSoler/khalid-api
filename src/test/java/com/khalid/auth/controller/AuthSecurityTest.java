package com.khalid.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.khalid.support.AuthTestSupport;
import com.khalid.support.IntegrationTest;
import com.khalid.user.domain.Role;
import java.time.Instant;
import java.util.UUID;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class AuthSecurityTest extends AuthTestSupport {

    @Autowired
    MockMvc mockMvc;

    @Test
    void rotaProtegidaSemTokenRetorna401EmProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokenExpiradoRetorna401() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        Instant now = Instant.now();
        String expired = tokenWith(user, props.jwt().audience(), now.minus(20, ChronoUnit.MINUTES),
                now.minus(5, ChronoUnit.MINUTES));

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void tokenComAudienceErradaRetorna401() throws Exception {
        UUID user = createUser("a@khalid.test", Role.CUSTOMER);
        Instant now = Instant.now();
        String token = tokenWith(user, "outra-api", now, now.plus(10, ChronoUnit.MINUTES));

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenDeUsuarioInexistenteRetorna401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(UUID.randomUUID())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meRetornaARolesDoBanco() throws Exception {
        UUID owner = createUser("owner@khalid.test", Role.BARBER, Role.ADMIN);

        mockMvc.perform(get("/api/v1/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.data.email").value("owner@khalid.test"))
                .andExpect(jsonPath("$.data.roles.length()").value(2))
                .andExpect(jsonPath("$.data.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.data.roles[1]").value("BARBER"));
    }

    @Test
    void roleRevogadaNoBancoValeNaProximaRequisicao() throws Exception {
        UUID user = createUser("b@khalid.test", Role.BARBER, Role.ADMIN);
        String token = bearer(user);
        jdbc.sql("DELETE FROM user_roles WHERE user_id = :id AND role = 'ADMIN'").param("id", user).update();

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    @Test
    void rotaAdminSemRoleAdminRetorna403EmProblemDetail() throws Exception {
        UUID customer = createUser("c@khalid.test", Role.CUSTOMER);

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminPassaPelaAutorizacaoERotaAindaNaoExiste() throws Exception {
        UUID admin = createUser("d@khalid.test", Role.ADMIN);

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void jwksExpoeSoAChavePublica() throws Exception {
        mockMvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].kid").value(props.jwt().keyId()))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void corsLiberaSoOFront() throws Exception {
        mockMvc.perform(options("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, props.frontendOrigin())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, props.frontendOrigin()))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));

        mockMvc.perform(options("/api/v1/auth/refresh")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }
}
