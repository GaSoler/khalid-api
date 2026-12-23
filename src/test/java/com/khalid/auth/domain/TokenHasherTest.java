package com.khalid.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenHasherTest {

    @Test
    void sha256ConfereComVetorConhecido() {
        assertThat(TokenHasher.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void tokenTem256BitsEECadaUmEDiferente() {
        String first = TokenHasher.newRawToken();
        String second = TokenHasher.newRawToken();

        assertThat(first).hasSize(43).isNotEqualTo(second); // 32 bytes em base64url sem padding
        assertThat(TokenHasher.sha256Hex(first)).hasSize(64);
    }
}
