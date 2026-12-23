package com.khalid.support;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public final class TestKeys {

    private static final String PRIVATE_PEM = generatePrivatePem();

    private TestKeys() {
    }

    public static String privatePem() {
        return PRIVATE_PEM;
    }

    public static String toPrivatePem(KeyPair pair) {
        String body = Base64.getMimeEncoder(64, new byte[] { '\n' }).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
    }

    public static KeyPair newPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String generatePrivatePem() {
        return toPrivatePem(newPair());
    }
}
