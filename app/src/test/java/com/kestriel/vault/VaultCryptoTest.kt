package com.kestriel.vault

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultCryptoTest {
    @Test
    fun sealRoundTripAndRejectsTamper() {
        val salt = VaultCrypto.newSalt()
        val kek = VaultCrypto.deriveKek("correct horse".toCharArray(), salt)
        val data = VaultCrypto.newDataKey()
        val header = """{"v":2,"name":"t.mp4","mime":"video/mp4"}""".toByteArray()
        val media = byteArrayOf(1, 2, 3, 4, 5, 9)
        val sealed = VaultCrypto.seal(data, header, media)
        assertThat(sealed.copyOfRange(0, 4)).isEqualTo(VaultCrypto.MAGIC_KST2)

        val (h, m) = VaultCrypto.openSeal(data, sealed)
        assertThat(h.toString(Charsets.UTF_8)).contains("t.mp4")
        assertThat(m).isEqualTo(media)

        val tampered = sealed.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        assertThrows(Exception::class.java) {
            VaultCrypto.openSeal(data, tampered)
        }

        val wrongKek = VaultCrypto.deriveKek("wrong".toCharArray(), salt)
        val wrapped = VaultCrypto.wrapDataKey(kek, data)
        assertThrows(Exception::class.java) {
            VaultCrypto.unwrapDataKey(wrongKek, wrapped.iv, wrapped.ciphertext)
        }
    }

    @Test
    fun multiChunkRoundTrip() {
        val data = VaultCrypto.newDataKey()
        val header = """{"v":2,"name":"big.bin","mime":"application/octet-stream"}""".toByteArray()
        val media = ByteArray(300_000) { (it % 251).toByte() }
        val sealed = VaultCrypto.seal(data, header, media)
        val (_, m) = VaultCrypto.openSeal(data, sealed)
        assertThat(m).isEqualTo(media)
    }

    @Test
    fun emptyMediaRoundTrip() {
        val data = VaultCrypto.newDataKey()
        val header = """{"v":2,"name":"empty","mime":"application/octet-stream"}""".toByteArray()
        val sealed = VaultCrypto.seal(data, header, ByteArray(0))
        val (_, m) = VaultCrypto.openSeal(data, sealed)
        assertThat(m).isEmpty()
    }

    @Test
    fun rejectKst1Magic() {
        val data = VaultCrypto.newDataKey()
        val fake = VaultCrypto.MAGIC_KST1 + ByteArray(32)
        assertThrows(Exception::class.java) {
            VaultCrypto.openSeal(data, fake)
        }
    }

    @Test
    fun missingTrailerFails() {
        val data = VaultCrypto.newDataKey()
        val header = """{"v":2,"name":"x","mime":"application/octet-stream"}""".toByteArray()
        val media = ByteArray(300_000) { 7 }
        val sealed = VaultCrypto.seal(data, header, media)
        val truncated = sealed.copyOf(sealed.size - 40)
        assertThrows(Exception::class.java) {
            VaultCrypto.openSeal(data, truncated)
        }
    }
}
