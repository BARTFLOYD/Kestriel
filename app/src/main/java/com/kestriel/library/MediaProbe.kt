package com.kestriel.library

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.kestriel.data.db.MediaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Offline probe: duration, thumbnail, resolution, HDR hint, track counts.
 * Uses MediaMetadataRetriever only (no extra native libs).
 */
object MediaProbe {
    data class MediaInfo(
        val durationMs: Long = 0,
        val width: Int? = null,
        val height: Int? = null,
        val bitrate: Long? = null,
        val hasVideo: Boolean = false,
        val hasAudio: Boolean = false,
        val hdr: Boolean = false,
        val videoTrackCount: Int = 0,
        val audioTrackCount: Int = 0,
        val textTrackCount: Int = 0,
        val containerMime: String? = null,
        val thumbnailPath: String? = null,
        val extrasJson: String? = null,
    )

    data class Result(
        val durationMs: Long,
        val thumbnailPath: String?,
        val extras: String?,
        val info: MediaInfo = MediaInfo(),
    )

    /**
     * Probe [entity.uri]. Returns updated fields; does not write the DB.
     * Thumbnail is stored under filesDir/thumbs/{id}.jpg.
     */
    suspend fun probe(context: Context, entity: MediaEntity): Result =
        withContext(Dispatchers.IO) {
            probeUri(context, entity.uri, entity.id, entity)
        }

    /** Thin API for player / callers that only have a URI. */
    suspend fun probeUri(
        context: Context,
        uriString: String,
        id: String = "tmp",
        entity: MediaEntity? = null,
    ): Result = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(uriString)
            try {
                retriever.setDataSource(context, uri)
            } catch (_: Exception) {
                val path = uri.path
                if (!path.isNullOrBlank() && File(path).exists()) {
                    retriever.setDataSource(path)
                } else {
                    return@withContext Result(
                        durationMs = entity?.durationMs ?: 0,
                        thumbnailPath = entity?.thumbnailPath,
                        extras = entity?.extras,
                        info = parseExtras(entity?.extras),
                    )
                }
            }

            val duration = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull() ?: entity?.durationMs ?: 0L

            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val hasVideo = width != null && width > 0
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
                ?.equals("yes", true) == true ||
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    ?.startsWith("audio") == true

            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull()
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)

            // HDR heuristics (API-dependent metadata keys).
            val colorTransfer = runCatching {
                retriever.extractMetadata(25 /* METADATA_KEY_COLOR_TRANSFER */)
            }.getOrNull()
            // VARIANT_BITRATE is API 31+ (const 22); avoid unresolved symbol on older stubs.
            val variantBitrate = runCatching {
                retriever.extractMetadata(22)
            }.getOrNull()
            val hdr = colorTransfer in setOf("6", "7") || // HLG / ST2084 often encoded as ints
                (mime?.contains("dolby", true) == true) ||
                (variantBitrate != null && (width ?: 0) >= 3840)

            var thumbPath = entity?.thumbnailPath
            if (hasVideo && (thumbPath.isNullOrBlank() || !File(thumbPath!!).exists())) {
                thumbPath = grabThumbnail(context, id, retriever)
            }

            val videoTracks = if (hasVideo) 1 else 0
            val audioTracks = if (hasAudio) 1 else 0
            // Retriever does not enumerate subtitle tracks reliably offline.
            val textTracks = 0

            val info = MediaInfo(
                durationMs = duration,
                width = width,
                height = height,
                bitrate = bitrate,
                hasVideo = hasVideo,
                hasAudio = hasAudio,
                hdr = hdr,
                videoTrackCount = videoTracks,
                audioTrackCount = audioTracks,
                textTrackCount = textTracks,
                containerMime = mime,
                thumbnailPath = thumbPath,
            )
            val extras = toExtrasJson(entity?.extras, info)

            Result(
                durationMs = if (duration > 0) duration else entity?.durationMs ?: 0,
                thumbnailPath = thumbPath,
                extras = extras,
                info = info.copy(extrasJson = extras),
            )
        } catch (_: Exception) {
            Result(
                durationMs = entity?.durationMs ?: 0,
                thumbnailPath = entity?.thumbnailPath,
                extras = entity?.extras,
                info = parseExtras(entity?.extras),
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun apply(entity: MediaEntity, result: Result): MediaEntity =
        entity.copy(
            durationMs = if (result.durationMs > 0) result.durationMs else entity.durationMs,
            thumbnailPath = result.thumbnailPath ?: entity.thumbnailPath,
            extras = result.extras ?: entity.extras,
        )

    fun parseExtras(json: String?): MediaInfo {
        if (json.isNullOrBlank()) return MediaInfo()
        return try {
            val o = JSONObject(json)
            MediaInfo(
                durationMs = o.optLong("durationMs", 0),
                width = o.optInt("width").takeIf { it > 0 },
                height = o.optInt("height").takeIf { it > 0 },
                bitrate = o.optLong("bitrate").takeIf { it > 0 },
                hasVideo = o.optBoolean("hasVideo", o.has("width")),
                hasAudio = o.optBoolean("hasAudio", false),
                hdr = o.optBoolean("hdr", false),
                videoTrackCount = o.optInt("videoTracks", if (o.has("width")) 1 else 0),
                audioTrackCount = o.optInt("audioTracks", 0),
                textTrackCount = o.optInt("textTracks", 0),
                containerMime = o.optString("containerMime").takeIf { it.isNotBlank() },
                extrasJson = json,
            )
        } catch (_: Exception) {
            MediaInfo()
        }
    }

    private fun toExtrasJson(existing: String?, info: MediaInfo): String {
        val obj = try {
            if (!existing.isNullOrBlank()) JSONObject(existing) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        if (info.durationMs > 0) obj.put("durationMs", info.durationMs)
        info.width?.let { obj.put("width", it) }
        info.height?.let { obj.put("height", it) }
        info.bitrate?.let { obj.put("bitrate", it) }
        obj.put("hasVideo", info.hasVideo)
        obj.put("hasAudio", info.hasAudio)
        obj.put("hdr", info.hdr)
        obj.put("videoTracks", info.videoTrackCount)
        obj.put("audioTracks", info.audioTrackCount)
        obj.put("textTracks", info.textTrackCount)
        info.containerMime?.let { obj.put("containerMime", it) }
        return obj.toString()
    }

    private fun grabThumbnail(
        context: Context,
        id: String,
        retriever: MediaMetadataRetriever,
    ): String? {
        return try {
            val frame = retriever.getFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            ) ?: retriever.frameAtTime ?: return null
            val dir = File(context.filesDir, "thumbs").also { it.mkdirs() }
            val out = File(dir, "$id.jpg")
            FileOutputStream(out).use { fos ->
                frame.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (!frame.isRecycled) frame.recycle()
            out.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
