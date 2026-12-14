package com.kestriel.vault

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.crypto.SecretKey

class VaultCryptoStreamTest {
    @Test
    fun sealOpenStreamRoundTrip() {
        val password = "test-pass".toCharArray()
        val salt = VaultCrypto.newSalt()
        val kek = VaultCrypto.deriveKek(password, salt, VaultCrypto.DEFAULT_ITERATIONS)
        val dataKey: SecretKey = VaultCrypto.newDataKey()
        // wrap unused; use dataKey as seal key
        val header = """{"v":2,"name":"t"}""".toByteArray()
        val media = ByteArray(300_000) { (it % 251).toByte() }
        val sealed = VaultCrypto.seal(dataKey, header, media)
        val out = ByteArrayOutputStream()
        val hdr = VaultCrypto.openSealToStream(dataKey, sealed, out)
        assertThat(hdr).isEqualTo(header)
        assertThat(out.toByteArray()).isEqualTo(media)
        password.fill('\u0000')
    }
}
