package com.khalid.auth.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.khalid.auth.AuthProperties;
import com.khalid.support.TestKeys;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

class JwtKeysTest {

    private final DefaultResourceLoader resources = new DefaultResourceLoader();

    @Test
    void derivaAChavePublicaDaPrivada() {
        KeyPair pair = TestKeys.newPair();
        var jwt = new AuthProperties.Jwt("iss", "aud", "k1", TestKeys.toPrivatePem(pair), "");

        JwtKeys.Loaded loaded = JwtKeys.load(jwt, resources);

        assertThat(loaded.publicKey().getModulus()).isEqualTo(((RSAPublicKey) pair.getPublic()).getModulus());
        assertThat(loaded.keyId()).isEqualTo("k1");
    }

    @Test
    void aceitaPemComQuebrasDeLinhaEscapadas() {
        String escaped = TestKeys.toPrivatePem(TestKeys.newPair()).replace("\n", "\\n");

        assertThat(JwtKeys.load(new AuthProperties.Jwt("iss", "aud", "k1", escaped, ""), resources).publicKey())
                .isNotNull();
    }

    @Test
    void leAChaveDeArquivo(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("jwt.pem");
        Files.writeString(file, TestKeys.toPrivatePem(TestKeys.newPair()));

        var jwt = new AuthProperties.Jwt("iss", "aud", "k1", "", file.toUri().toString());

        assertThat(JwtKeys.load(jwt, resources).privateKey()).isNotNull();
    }

    @Test
    void semChaveConfiguradaFalhaNaInicializacao() {
        assertThatThrownBy(() -> JwtKeys.load(new AuthProperties.Jwt("iss", "aud", "k1", "", ""), resources))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_PRIVATE_KEY");
    }
}
