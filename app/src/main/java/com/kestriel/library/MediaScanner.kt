package com.kestriel.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.kestriel.data.db.MediaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * SAF recursive walk + MediaStore audio/video import.
 * Bounded depth and file count to protect ANR / memory.
 */
object MediaScanner {
    private const val MAX_DEPTH = 8
    private const val MAX_FILES = 2_000

    private val MEDIA_EXT = setOf(
        "mp4", "mkv", "webm", "mov", "m4v", "avi",
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav",
    )

    suspend fun scanSafTree(context: Context, treeUri: Uri): List<MediaEntity> =
        withContext(Dispatchers.IO) {
            val cr = context.contentResolver
            val out = ArrayList<MediaEntity>(64)
            val tree = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            walk(cr, treeUri, tree, depth = 0, out)
            out
        }

    private fun walk(
        cr: android.content.ContentResolver,
        treeUri: Uri,
        docUri: Uri,
        depth: Int,
        out: MutableList<MediaEntity>,
    ) {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            DocumentsContract.getDocumentId(docUri),
        )
        cr.query(
            children,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            ),
            null,
            null,
            null,
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            while (c.moveToNext() && out.size < MAX_FILES) {
                val id = c.getString(idIdx) ?: continue
                val name = c.getString(nameIdx) ?: continue
                val mime = c.getString(mimeIdx) ?: "application/octet-stream"
                val size = c.getLong(sizeIdx)
                val child = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                if (DocumentsContract.Document.MIME_TYPE_DIR == mime) {
                    walk(cr, treeUri, child, depth + 1, out)
                } else if (isMedia(name, mime)) {
                    out += MediaEntity(
                        id = UUID.nameUUIDFromBytes(child.toString().toByteArray()).toString(),
                        name = name,
                        kind = if (mime.startsWith("audio") || isAudioExt(name)) "audio" else "video",
                        mime = mime,
                        size = size,
                        durationMs = 0,
                        uri = child.toString(),
                        addedAt = System.currentTimeMillis(),
                        lastPlayedAt = 0,
                        positionMs = 0,
                        favorite = false,
                        source = "saf",
                        thumbnailPath = null,
                        extras = null,
                    )
                }
            }
        }
    }

    suspend fun scanMediaStore(context: Context): List<MediaEntity> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<MediaEntity>(128)
            scanMediaStoreTable(
                context,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                "video",
                out,
            )
            scanMediaStoreTable(
                context,
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                "audio",
                out,
            )
            out
        }

    private fun scanMediaStoreTable(
        context: Context,
        collection: Uri,
        kind: String,
        out: MutableList<MediaEntity>,
    ) {
        if (out.size >= MAX_FILES) return
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DURATION,
        )
        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val durIdx = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
            while (c.moveToNext() && out.size < MAX_FILES) {
                val id = c.getLong(idIdx)
                val uri = ContentUris.withAppendedId(collection, id)
                val name = c.getString(nameIdx) ?: continue
                val mime = c.getString(mimeIdx) ?: "application/octet-stream"
                val size = c.getLong(sizeIdx)
                val duration = if (durIdx >= 0) c.getLong(durIdx) else 0L
                out += MediaEntity(
                    id = "ms_${kind}_$id",
                    name = name,
                    kind = kind,
                    mime = mime,
                    size = size,
                    durationMs = duration,
                    uri = uri.toString(),
                    addedAt = System.currentTimeMillis(),
                    lastPlayedAt = 0,
                    positionMs = 0,
                    favorite = false,
                    source = "mediastore",
                    thumbnailPath = null,
                    extras = null,
                )
            }
        }
    }

    private fun isMedia(name: String, mime: String): Boolean {
        if (mime.startsWith("video/") || mime.startsWith("audio/")) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in MEDIA_EXT
    }

    private fun isAudioExt(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")
    }
}
