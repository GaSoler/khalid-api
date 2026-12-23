package com.khalid.auth.jwt;

import com.khalid.auth.AuthProperties;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.util.StringUtils;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class JwtKeys {

    private static final int MIN_KEY_BITS = 2048;

    public record Loaded(RSAPrivateKey privateKey, RSAPublicKey publicKey, String keyId) {
    }

    private JwtKeys() {
    }

    public static Loaded load(AuthProperties.Jwt jwt, ResourceLoader resources) {
        String pem = jwt.privateKeyPem();
        if (!StringUtils.hasText(pem) && StringUtils.hasText(jwt.privateKeyLocation())) {
            try {
                pem = resources.getResource(jwt.privateKeyLocation()).getContentAsString(UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("Não foi possível ler a chave JWT em " + jwt.privateKeyLocation(), e);
            }
        }
        if (!StringUtils.hasText(pem)) {
            throw new IllegalStateException(
                    "Chave privada JWT não configurada (JWT_PRIVATE_KEY_PEM ou JWT_PRIVATE_KEY_LOCATION).");
        }

        RSAPrivateKey privateKey = RsaKeyConverters.pkcs8()
                .convert(new ByteArrayInputStream(pem.replace("\\n", "\n").getBytes(UTF_8)));
        if (!(privateKey instanceof RSAPrivateCrtKey crt)) {
            throw new IllegalStateException("A chave JWT precisa ser RSA no formato PKCS#8 com parâmetros CRT.");
        }
        if (crt.getModulus().bitLength() < MIN_KEY_BITS) {
            throw new IllegalStateException("A chave JWT precisa ter pelo menos " + MIN_KEY_BITS + " bits.");
        }
        try {
            RSAPublicKey publicKey = (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent()));
            return new Loaded(privateKey, publicKey, jwt.keyId());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao derivar a chave pública JWT", e);
        }
    }
}
