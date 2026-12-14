package com.kestriel.vault

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class VaultCryptoFileStreamTest {
    @Test
    fun sealToFileOpenFromFileRoundTrip() {
        val dir = File(System.getProperty("java.io.tmpdir"), "kestriel-vault-test").also {
            it.mkdirs()
        }
        val sealFile = File(dir, "t.kestrel")
        val dataKey = VaultCrypto.newDataKey()
        val header = """{"v":2,"name":"x"}""".toByteArray()
        val media = ByteArray(400_000) { (it % 199).toByte() }
        sealFile.outputStream().use { out ->
            VaultCrypto.sealStream(dataKey, header, media.inputStream(), out)
        }
        val out = ByteArrayOutputStream()
        val hdr = VaultCrypto.openSealFromFile(dataKey, sealFile, out)
        assertThat(hdr).isEqualTo(header)
        assertThat(out.toByteArray()).isEqualTo(media)
        sealFile.delete()
    }
}
