package com.kestriel.vault

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Kestriel seal format (KST2):
 * MAGIC(4) "KST2" + fileNonce(16) + frames…
 *
 * Each frame: [u32be length of iv||ciphertext+tag][12-byte IV][ciphertext+tag]
 * GCM AAD = fileNonce(16) || role(1) || chunkIndex(u32be)
 * Roles: HEADER=1, MEDIA=2, TRAILER=3
 * Trailer plaintext = media frame count as u32be.
 *
 * KST1 seals are rejected closed (fail on open).
 */
object VaultCrypto {
    val MAGIC_KST2 = byteArrayOf(0x4B, 0x53, 0x54, 0x32) // KST2
    /** Legacy; open rejects this magic. */
    val MAGIC_KST1 = byteArrayOf(0x4B, 0x53, 0x54, 0x31) // KST1

    /** Default for new vaults; stored in vault.meta as "iters". */
    const val DEFAULT_ITERATIONS = 600_000
    private const val LEGACY_ITERATIONS = 200_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val IV_LEN = 12
    private const val SALT_LEN = 16
    private const val FILE_NONCE_LEN = 16
    private const val CHUNK_SIZE = 256 * 1024
    /** Max ciphertext body (iv + ct+tag) accepted when allocating a frame. */
    private const val MAX_FRAME_BODY = CHUNK_SIZE + IV_LEN + 16 + 1024

    const val ROLE_HEADER: Byte = 1
    const val ROLE_MEDIA: Byte = 2
    const val ROLE_TRAILER: Byte = 3

    data class WrappedKey(
        val salt: ByteArray,
        val iv: ByteArray,
        val ciphertext: ByteArray,
    )

    fun deriveKek(password: CharArray, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): SecretKey {
        val iters = iterations.coerceAtLeast(LEGACY_ITERATIONS)
        val spec = PBEKeySpec(password, salt, iters, KEY_BITS)
        try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val bytes = skf.generateSecret(spec).encoded
            try {
                return SecretKeySpec(bytes.copyOf(), "AES")
            } finally {
                bytes.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    fun newDataKey(): SecretKey {
        val raw = ByteArray(32)
        SecureRandom().nextBytes(raw)
        try {
            return SecretKeySpec(raw.copyOf(), "AES")
        } finally {
            raw.fill(0)
        }
    }

    fun wrapDataKey(kek: SecretKey, dataKey: SecretKey): WrappedKey {
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(dataKey.encoded)
        return WrappedKey(salt = ByteArray(0), iv = iv, ciphertext = ciphertext)
    }

    fun unwrapDataKey(kek: SecretKey, iv: ByteArray, ciphertext: ByteArray): SecretKey {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val raw = cipher.doFinal(ciphertext)
        try {
            return SecretKeySpec(raw.copyOf(), "AES")
        } finally {
            raw.fill(0)
        }
    }

    fun newSalt(): ByteArray = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }

    fun newFileNonce(): ByteArray = ByteArray(FILE_NONCE_LEN).also { SecureRandom().nextBytes(it) }

    private fun aad(fileNonce: ByteArray, role: Byte, chunkIndex: Int): ByteArray {
        return ByteBuffer.allocate(FILE_NONCE_LEN + 1 + 4)
            .order(ByteOrder.BIG_ENDIAN)
            .put(fileNonce)
            .put(role)
            .putInt(chunkIndex)
            .array()
    }

    fun encryptFrame(
        key: SecretKey,
        plain: ByteArray,
        fileNonce: ByteArray,
        role: Byte,
        chunkIndex: Int,
    ): ByteArray {
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad(fileNonce, role, chunkIndex))
        val body = cipher.doFinal(plain)
        val len = iv.size + body.size
        return ByteBuffer.allocate(4 + len)
            .order(ByteOrder.BIG_ENDIAN)
            .putInt(len)
            .put(iv)
            .put(body)
            .array()
    }

    fun decryptFrame(
        key: SecretKey,
        frame: ByteArray,
        fileNonce: ByteArray,
        role: Byte,
        chunkIndex: Int,
    ): ByteArray {
        require(frame.size >= 4 + IV_LEN + 16) { "Frame too short" }
        val buf = ByteBuffer.wrap(frame).order(ByteOrder.BIG_ENDIAN)
        val len = buf.int
        require(len == frame.size - 4) { "Frame length mismatch" }
        require(len in (IV_LEN + 16)..MAX_FRAME_BODY) { "Frame length out of range" }
        val iv = ByteArray(IV_LEN)
        buf.get(iv)
        val body = ByteArray(buf.remaining())
        buf.get(body)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad(fileNonce, role, chunkIndex))
        return cipher.doFinal(body)
    }

    fun seal(key: SecretKey, headerJson: ByteArray, media: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        sealStream(key, headerJson, media.inputStream(), out)
        return out.toByteArray()
    }

    fun sealStream(
        key: SecretKey,
        headerJson: ByteArray,
        mediaIn: InputStream,
        out: OutputStream,
    ) {
        val fileNonce = newFileNonce()
        out.write(MAGIC_KST2)
        out.write(fileNonce)
        out.write(encryptFrame(key, headerJson, fileNonce, ROLE_HEADER, 0))

        val buf = ByteArray(CHUNK_SIZE)
        var mediaCount = 0
        while (true) {
            val n = mediaIn.read(buf)
            if (n < 0) break
            if (n == 0) continue
            val chunk = if (n == buf.size) buf else buf.copyOf(n)
            out.write(encryptFrame(key, chunk, fileNonce, ROLE_MEDIA, mediaCount))
            mediaCount++
        }
        val trailerPlain = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(mediaCount).array()
        out.write(encryptFrame(key, trailerPlain, fileNonce, ROLE_TRAILER, 0))
    }

    fun openSeal(key: SecretKey, bytes: ByteArray): Pair<ByteArray, ByteArray> {
        require(bytes.size >= 4 + FILE_NONCE_LEN) { "Truncated seal" }
        val magic = bytes.copyOfRange(0, 4)
        require(magic.contentEquals(MAGIC_KST2)) {
            if (magic.contentEquals(MAGIC_KST1)) "KST1 seals are no longer supported"
            else "Not a Kestriel KST2 seal"
        }
        val fileNonce = bytes.copyOfRange(4, 4 + FILE_NONCE_LEN)
        var offset = 4 + FILE_NONCE_LEN

        fun nextFrame(): ByteArray {
            require(offset + 4 <= bytes.size) { "Truncated seal" }
            val len = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            require(len in (IV_LEN + 16)..MAX_FRAME_BODY) { "Frame length out of range" }
            offset += 4
            require(offset + len <= bytes.size) { "Truncated seal frame" }
            val frame = bytes.copyOfRange(offset - 4, offset + len)
            offset += len
            return frame
        }

        val headerPlain = decryptFrame(key, nextFrame(), fileNonce, ROLE_HEADER, 0)
        val mediaOut = ByteArrayOutputStream()
        var mediaIndex = 0
        var trailerCount: Int? = null

        while (offset < bytes.size) {
            val frame = nextFrame()
            if (offset >= bytes.size) {
                val plain = decryptFrame(key, frame, fileNonce, ROLE_TRAILER, 0)
                require(plain.size == 4) { "Bad trailer" }
                trailerCount = ByteBuffer.wrap(plain).order(ByteOrder.BIG_ENDIAN).int
                break
            }
            val plain = decryptFrame(key, frame, fileNonce, ROLE_MEDIA, mediaIndex)
            mediaOut.write(plain)
            mediaIndex++
        }

        val count = trailerCount ?: error("Seal missing trailer")
        require(count == mediaIndex) {
            "Trailer count $count != media frames $mediaIndex"
        }
        return headerPlain to mediaOut.toByteArray()
    }

    /**
     * Stream-decrypt media frames to [mediaOut] without buffering the whole payload in RAM.
     * @return header JSON bytes
     */
    fun openSealToStream(key: SecretKey, bytes: ByteArray, mediaOut: OutputStream): ByteArray {
        require(bytes.size >= 4 + FILE_NONCE_LEN) { "Truncated seal" }
        val magic = bytes.copyOfRange(0, 4)
        require(magic.contentEquals(MAGIC_KST2)) {
            if (magic.contentEquals(MAGIC_KST1)) "KST1 seals are no longer supported"
            else "Not a Kestriel KST2 seal"
        }
        val fileNonce = bytes.copyOfRange(4, 4 + FILE_NONCE_LEN)
        var offset = 4 + FILE_NONCE_LEN

        fun nextFrame(): ByteArray {
            require(offset + 4 <= bytes.size) { "Truncated seal" }
            val len = ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int
            require(len in (IV_LEN + 16)..MAX_FRAME_BODY) { "Frame length out of range" }
            offset += 4
            require(offset + len <= bytes.size) { "Truncated seal frame" }
            val frame = bytes.copyOfRange(offset - 4, offset + len)
            offset += len
            return frame
        }

        val headerPlain = decryptFrame(key, nextFrame(), fileNonce, ROLE_HEADER, 0)
        var mediaIndex = 0
        var trailerCount: Int? = null

        while (offset < bytes.size) {
            val frame = nextFrame()
            val isLast = offset >= bytes.size
            if (isLast) {
                val plain = decryptFrame(key, frame, fileNonce, ROLE_TRAILER, 0)
                require(plain.size == 4) { "Bad trailer" }
                trailerCount = ByteBuffer.wrap(plain).order(ByteOrder.BIG_ENDIAN).int
                break
            }
            val plain = decryptFrame(key, frame, fileNonce, ROLE_MEDIA, mediaIndex)
            mediaOut.write(plain)
            plain.fill(0)
            mediaIndex++
        }
        require(trailerCount != null) { "Missing trailer" }
        require(trailerCount == mediaIndex) { "Trailer media count mismatch" }
        return headerPlain
    }

    /**
     * Stream-decrypt from a seal [file] into [mediaOut] without loading the whole seal into one byte[].
     * Ciphertext is read frame-by-frame; only one frame is buffered at a time (plus pending).
     * @return header JSON bytes
     */
    fun openSealFromFile(key: SecretKey, file: java.io.File, mediaOut: OutputStream): ByteArray {
        java.io.FileInputStream(file).use { fis ->
            val magic = ByteArray(4)
            require(fis.read(magic) == 4) { "Truncated seal" }
            require(magic.contentEquals(MAGIC_KST2)) {
                if (magic.contentEquals(MAGIC_KST1)) "KST1 seals are no longer supported"
                else "Not a Kestriel KST2 seal"
            }
            val fileNonce = ByteArray(FILE_NONCE_LEN)
            require(fis.read(fileNonce) == FILE_NONCE_LEN) { "Truncated seal nonce" }

            fun readFrame(): ByteArray? {
                val lenBuf = ByteArray(4)
                val r = fis.read(lenBuf)
                if (r < 0) return null
                require(r == 4) { "Truncated seal" }
                val len = ByteBuffer.wrap(lenBuf).order(ByteOrder.BIG_ENDIAN).int
                require(len in (IV_LEN + 16)..MAX_FRAME_BODY) { "Frame length out of range" }
                val body = ByteArray(len)
                var off = 0
                while (off < len) {
                    val n = fis.read(body, off, len - off)
                    require(n > 0) { "Truncated seal frame" }
                    off += n
                }
                return ByteBuffer.allocate(4 + len).order(ByteOrder.BIG_ENDIAN).putInt(len).put(body).array()
            }

            val headerFrame = readFrame() ?: error("Missing header frame")
            val headerPlain = decryptFrame(key, headerFrame, fileNonce, ROLE_HEADER, 0)
            var mediaIndex = 0
            var pending = readFrame() ?: error("Missing media/trailer")
            while (true) {
                val next = readFrame()
                if (next == null) {
                    val trailerPlain = decryptFrame(key, pending, fileNonce, ROLE_TRAILER, 0)
                    require(trailerPlain.size == 4) { "Bad trailer" }
                    val trailerCount = ByteBuffer.wrap(trailerPlain).order(ByteOrder.BIG_ENDIAN).int
                    require(trailerCount == mediaIndex) { "Trailer media count mismatch" }
                    break
                }
                val plain = decryptFrame(key, pending, fileNonce, ROLE_MEDIA, mediaIndex)
                mediaOut.write(plain)
                plain.fill(0)
                mediaIndex++
                pending = next
            }
            return headerPlain
        }
    }
}
