package com.kestriel.vault

import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.util.Base64
import com.kestriel.data.db.VaultDao
import com.kestriel.data.db.VaultEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKey

class VaultRepository(
    private val context: Context,
    private val vaultDao: VaultDao,
) {
    private var sessionKey: SecretKey? = null
    private var salt: ByteArray? = null
    private var wrapIv: ByteArray? = null
    private var wrapCipher: ByteArray? = null

    /** Ephemeral plaintext opens under filesDir; wiped on [lock]. */
    private val openPlainFiles = ConcurrentHashMap.newKeySet<File>()

    val items: Flow<List<VaultEntity>> = vaultDao.observeAll()

    val isUnlocked: Boolean get() = sessionKey != null

    fun vaultDir(): File = File(context.filesDir, "vault").also { it.mkdirs() }

    private fun openDir(): File = File(context.filesDir, "vault-open").also { it.mkdirs() }

    suspend fun createVault(password: CharArray) = withContext(Dispatchers.Default) {
        try {
            require(password.isNotEmpty()) { "Password must not be empty" }
            val meta = File(vaultDir(), "vault.meta")
            require(!meta.exists()) { "Vault already exists" }
            val salt = VaultCrypto.newSalt()
            val iters = VaultCrypto.DEFAULT_ITERATIONS
            val kek = VaultCrypto.deriveKek(password, salt, iters)
            val dataKey = VaultCrypto.newDataKey()
            val wrapped = VaultCrypto.wrapDataKey(kek, dataKey)
            meta.writeText(
                JSONObject()
                    .put("v", 1)
                    .put("iters", iters)
                    .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                    .put("iv", Base64.encodeToString(wrapped.iv, Base64.NO_WRAP))
                    .put("wrapped", Base64.encodeToString(wrapped.ciphertext, Base64.NO_WRAP))
                    .toString(),
            )
            this@VaultRepository.salt = salt
            wrapIv = wrapped.iv
            wrapCipher = wrapped.ciphertext
            sessionKey = dataKey
        } finally {
            password.fill('\u0000')
        }
    }

    suspend fun unlock(password: CharArray) = withContext(Dispatchers.Default) {
        try {
            require(password.isNotEmpty()) { "Password must not be empty" }
            val meta = File(vaultDir(), "vault.meta")
            require(meta.exists()) { "Vault not created" }
            val json = JSONObject(meta.readText())
            val salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(json.getString("iv"), Base64.NO_WRAP)
            val wrapped = Base64.decode(json.getString("wrapped"), Base64.NO_WRAP)
            val iters = json.optInt("iters", 200_000)
            val kek = VaultCrypto.deriveKek(password, salt, iters)
            val dataKey = VaultCrypto.unwrapDataKey(kek, iv, wrapped)
            sessionKey = dataKey
            this@VaultRepository.salt = salt
            wrapIv = iv
            wrapCipher = wrapped
            if (iters < VaultCrypto.DEFAULT_ITERATIONS) {
                val newIters = VaultCrypto.DEFAULT_ITERATIONS
                val newKek = VaultCrypto.deriveKek(password, salt, newIters)
                val rewrapped = VaultCrypto.wrapDataKey(newKek, dataKey)
                meta.writeText(
                    JSONObject()
                        .put("v", json.optInt("v", 1))
                        .put("iters", newIters)
                        .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                        .put("iv", Base64.encodeToString(rewrapped.iv, Base64.NO_WRAP))
                        .put("wrapped", Base64.encodeToString(rewrapped.ciphertext, Base64.NO_WRAP))
                        .toString(),
                )
                wrapIv = rewrapped.iv
                wrapCipher = rewrapped.ciphertext
            }
        } finally {

            password.fill('\u0000')
        }
    }

    /** Best-effort wipe of any leftover plaintext under vault-open (process restart). */
    fun wipeOrphanOpens() {
        val dir = openDir()
        dir.listFiles()?.forEach { f ->
            if (f.isFile) wipeAndDelete(f)
        }
        openPlainFiles.clear()
    }

    fun lock() {
        sessionKey = null
        for (f in openPlainFiles) {
            wipeAndDelete(f)
        }
        openPlainFiles.clear()
    }

    /**
     * Seal plaintext bytes without writing them to cacheDir.
     * Streams through [VaultCrypto.sealStream] into the vault object file.
     */
    suspend fun sealBytes(
        name: String,
        mime: String,
        kind: String,
        plain: ByteArray,
    ): VaultEntity = withContext(Dispatchers.IO) {
        val key = sessionKey ?: error("Vault locked")
        val id = UUID.randomUUID().toString()
        val header = JSONObject()
            .put("v", 2)
            .put("name", name)
            .put("mime", mime)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val file = File(vaultDir(), "$id.kestrel")
        FileOutputStream(file).use { out ->
            VaultCrypto.sealStream(key, header, plain.inputStream(), out)
        }
        val entity = VaultEntity(
            id = id,
            name = name,
            kind = kind,
            mime = mime,
            size = plain.size.toLong(),
            durationMs = 0,
            sealPath = file.absolutePath,
            addedAt = System.currentTimeMillis(),
            lastPlayedAt = 0,
            positionMs = 0,
            favorite = false,
        )
        vaultDao.upsert(entity)
        entity
    }

    /**
     * Decrypt into a random file under app-private filesDir/vault-open (not cacheDir).
     * [lock] overwrites with zeros and deletes tracked opens.
     */
    /**
     * Decrypt for playback and return a read-only [ParcelFileDescriptor].
     * API 30+: memfd (no durable file under filesDir).
     * Older: private wiped file under vault-open (tracked for [lock]).
     */
    suspend fun openReadableFd(id: String): ParcelFileDescriptor = withContext(Dispatchers.IO) {
        val key = sessionKey ?: error("Vault locked")
        val row = vaultDao.get(id) ?: error("Missing vault item")
        val seal = File(row.sealPath)
        if (Build.VERSION.SDK_INT >= 30) {
            val memFd = Os.memfd_create("kestriel-vault", 0)
            try {
                java.io.FileOutputStream(memFd).use { os ->
                    VaultCrypto.openSealFromFile(key, seal, os)
                    os.flush()
                }
                Os.lseek(memFd, 0, OsConstants.SEEK_SET)
                // Dup into a ParcelFileDescriptor; close original memfd after adopt.
                ParcelFileDescriptor.dup(memFd)
            } finally {
                try {
                    Os.close(memFd)
                } catch (_: Exception) {
                }
            }
        } else {
            val file = openToTemp(id)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    suspend fun openToTemp(id: String): File = withContext(Dispatchers.IO) {
        val key = sessionKey ?: error("Vault locked")
        val row = vaultDao.get(id) ?: error("Missing vault item")
        val out = File(openDir(), "${UUID.randomUUID()}.bin")
        out.outputStream().use { os ->
            VaultCrypto.openSealFromFile(key, File(row.sealPath), os)
        }
        openPlainFiles.add(out)
        out
    }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        val row = vaultDao.get(id) ?: return@withContext
        File(row.sealPath).delete()
        vaultDao.delete(id)
    }

    private fun wipeAndDelete(file: File) {
        try {
            if (file.exists()) {
                val len = file.length().coerceAtMost(64L * 1024 * 1024)
                FileOutputStream(file).use { fos ->
                    val zeros = ByteArray(8192)
                    var left = len
                    while (left > 0) {
                        val n = minOf(zeros.size.toLong(), left).toInt()
                        fos.write(zeros, 0, n)
                        left -= n
                    }
                    fos.fd.sync()
                }
            }
        } catch (_: Exception) {
            // best-effort wipe
        } finally {
            file.delete()
        }
    }
}
