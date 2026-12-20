package com.kestriel.data

import android.content.Context
import com.kestriel.data.db.KestrielDatabase
import com.kestriel.data.settings.SettingsRepository
import com.kestriel.download.DownloadCoordinator
import com.kestriel.download.DownloadRepository
import com.kestriel.extract.Extractor
import com.kestriel.extract.YtDlpExtractor
import com.kestriel.library.LibraryRepository
import com.kestriel.net.UrlSafety
import com.kestriel.vault.VaultRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

interface AppContainer {
    val database: KestrielDatabase
    val settings: SettingsRepository
    val library: LibraryRepository
    val vault: VaultRepository
    val downloads: DownloadRepository
    /** On-device media extractor (yt-dlp). Replaces remote Cobalt. */
    val extractor: Extractor
    /** Strict media client: no auto-redirect; rejects non-public connected addresses. */
    val http: OkHttpClient
    val coordinator: DownloadCoordinator
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    private val timeouts = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)

    /**
     * Media downloads only. Redirects are followed manually in DownloadEngine
     * after each hop is re-checked. Network interceptor blocks non-global peers.
     */
    override val http: OkHttpClient = timeouts
        .followRedirects(false)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            val addr = chain.connection()?.route()?.socketAddress?.address
            UrlSafety.assertConnectedAddressPublic(addr)
            response
        }
        .build()

    override val database: KestrielDatabase by lazy {
        KestrielDatabase.get(appContext)
    }

    override val settings: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    override val library: LibraryRepository by lazy {
        LibraryRepository(database.mediaDao(), database.playlistDao())
    }

    override val vault: VaultRepository by lazy {
        VaultRepository(appContext, database.vaultDao())
    }

    override val downloads: DownloadRepository by lazy {
        DownloadRepository(database.taskDao(), database.connectionDao())
    }

    private val ytDlp: YtDlpExtractor by lazy {
        YtDlpExtractor(appContext)
    }

    override val extractor: Extractor
        get() = ytDlp

    /** Warm yt-dlp / FFmpeg off the main thread. Safe to call multiple times. */
    suspend fun warmExtractor() {
        ytDlp.ensureInit()
    }

    override val coordinator: DownloadCoordinator by lazy {
        DownloadCoordinator(
            context = appContext,
            http = http,
            downloads = downloads,
            library = library,
            vault = vault,
        )
    }
}
