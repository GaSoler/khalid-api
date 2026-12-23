package com.khalid.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.khalid.auth.dto.GoogleProfile;
import com.khalid.auth.dto.LoginResult;
import com.khalid.support.AuthTestSupport;
import com.khalid.support.IntegrationTest;
import com.khalid.user.domain.Role;
import com.khalid.user.service.EmailAlreadyRegisteredException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class LoginServiceTest extends AuthTestSupport {

    @Autowired
    LoginService loginService;

    private List<String> rolesOf(UUID userId) {
        return jdbc.sql("SELECT role FROM user_roles WHERE user_id = :id ORDER BY role")
                .param("id", userId).query(String.class).list();
    }

    @Test
    void usuarioNovoNasceComCustomer() {
        LoginResult result = loginService.loginWithGoogle(
                new GoogleProfile("sub-1", "Novo@Khalid.test", true, "Novo Cliente", "https://img/1"));

        assertThat(rolesOf(result.userId())).containsExactly("CUSTOMER");
        assertThat(jdbc.sql("SELECT email FROM users WHERE id = :id").param("id", result.userId())
                .query(String.class).single()).isEqualTo("novo@khalid.test");
        assertThat(jdbc.sql("SELECT provider || ':' || provider_user_id FROM user_identities WHERE user_id = :id")
                .param("id", result.userId()).query(String.class).single()).isEqualTo("GOOGLE:sub-1");
        assertThat(activeTokens(result.userId())).isEqualTo(1);
    }

    @Test
    void emailNaoVerificadoERecusadoESemEfeitoColateral() {
        assertThatThrownBy(() -> loginService.loginWithGoogle(
                new GoogleProfile("sub-2", "x@khalid.test", false, "X", null)))
                .isInstanceOf(EmailNotVerifiedException.class);

        assertThat(jdbc.sql("SELECT count(*) FROM users").query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM refresh_tokens").query(Long.class).single()).isZero();
    }

    @Test
    void emailDoBootstrapRecebeBarberEAdmin() {
        LoginResult result = loginService.loginWithGoogle(
                new GoogleProfile("sub-owner", "OWNER@khalid.test", true, "Khalid", null));

        assertThat(rolesOf(result.userId())).containsExactly("ADMIN", "BARBER");
    }

    @Test
    void segundoLoginReusaOUsuarioEAtualizaOPerfil() {
        LoginResult first = loginService.loginWithGoogle(
                new GoogleProfile("sub-3", "c@khalid.test", true, "Nome Antigo", null));
        LoginResult second = loginService.loginWithGoogle(
                new GoogleProfile("sub-3", "c@khalid.test", true, "Nome Novo", "https://img/3"));

        assertThat(second.userId()).isEqualTo(first.userId());
        assertThat(jdbc.sql("SELECT count(*) FROM users").query(Long.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT full_name FROM users WHERE id = :id").param("id", first.userId())
                .query(String.class).single()).isEqualTo("Nome Novo");
        assertThat(activeTokens(first.userId())).isEqualTo(2);
    }

    @Test
    void identidadeNovaComEmailJaCadastradoNaoVinculaPorEmail() {
        createUser("dup@khalid.test", Role.CUSTOMER);

        assertThatThrownBy(() -> loginService.loginWithGoogle(
                new GoogleProfile("sub-novo", "dup@khalid.test", true, "Outro", null)))
                .isInstanceOf(EmailAlreadyRegisteredException.class);

        assertThat(jdbc.sql("SELECT count(*) FROM user_identities").query(Long.class).single()).isZero();
    }

    @Test
    void semNomeUsaAParteLocalDoEmail() {
        LoginResult result = loginService.loginWithGoogle(
                new GoogleProfile("sub-4", "sem.nome@khalid.test", true, null, null));

        assertThat(jdbc.sql("SELECT full_name FROM users WHERE id = :id").param("id", result.userId())
                .query(String.class).single()).isEqualTo("sem.nome");
    }
}
