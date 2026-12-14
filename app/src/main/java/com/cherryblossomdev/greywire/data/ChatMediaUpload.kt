package com.cherryblossomdev.greywire.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source

// Photos and videos sent in chat (POST /api/chat/rooms/:id/image and /video).
// The backend checks both the file name's extension and the MIME type, and
// allows images up to 10 MB and videos up to 100 MB (nginx's limit too).

/** The longest side of a photo sent in chat; the web shows it at most 300px high, full size in a lightbox. */
const val MAX_CHAT_PHOTO_SIDE = 2048

const val MAX_CHAT_IMAGE_BYTES = 10L * 1024 * 1024
const val MAX_CHAT_VIDEO_BYTES = 100L * 1024 * 1024

/** A picked photo or video, ready to send. */
class ChatMediaUpload(val isVideo: Boolean, val fileName: String, val body: RequestBody)

/** Why a picked file can't be sent, in words for the user. */
class ChatMediaException(message: String) : Exception(message)

/** The backend's video extensions, by MIME type. */
private val VIDEO_EXTENSIONS = mapOf(
    "video/mp4" to "mp4",
    "video/webm" to "webm",
    "video/quicktime" to "mov",
    "video/x-msvideo" to "avi",
    "video/x-matroska" to "mkv"
)

/**
 * Gets [uri] ready to send. A photo is shrunk to a JPEG of at most
 * [MAX_CHAT_PHOTO_SIDE] (phone photos are often over the 10 MB limit), except
 * a GIF, which is sent as it is so it stays animated. A video is streamed
 * from the file as it is, so it isn't copied into memory. Throws
 * [ChatMediaException] when the file can't be sent. Run it off the main thread.
 */
fun prepareChatMedia(resolver: ContentResolver, uri: Uri, isVideo: Boolean): ChatMediaUpload {
    val mime = resolver.getType(uri)
    val (name, size) = nameAndSize(resolver, uri)
    if (!isVideo) {
        if (mime == "image/gif") {
            if (size != null && size > MAX_CHAT_IMAGE_BYTES) throw ChatMediaException("GIFs can be up to 10 MB.")
            return ChatMediaUpload(false, "photo.gif", streamingBody(resolver, uri, "image/gif".toMediaType(), size))
        }
        val jpeg = try {
            resizePhotoForUpload(resolver, uri, MAX_CHAT_PHOTO_SIDE)
        } catch (e: Exception) {
            throw ChatMediaException("That file isn't an image the app can read.")
        }
        return ChatMediaUpload(false, "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
    }

    val extension = VIDEO_EXTENSIONS[mime]
        ?: name?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in VIDEO_EXTENSIONS.values }
        ?: throw ChatMediaException("That video format can't be sent. Try an MP4, WebM, MOV, AVI or MKV file.")
    if (size != null && size > MAX_CHAT_VIDEO_BYTES) throw ChatMediaException("Videos can be up to 100 MB.")
    val type = (mime?.takeIf { it.startsWith("video/") } ?: "video/$extension").toMediaType()
    return ChatMediaUpload(true, "video.$extension", streamingBody(resolver, uri, type, size))
}

private fun nameAndSize(resolver: ContentResolver, uri: Uri): Pair<String?, Long?> =
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null to null
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null
        val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
        name to size
    } ?: (null to null)

/** Reads the file at [uri] as the request is written, instead of loading it into memory first. */
private fun streamingBody(resolver: ContentResolver, uri: Uri, type: MediaType, size: Long?): RequestBody =
    object : RequestBody() {
        override fun contentType(): MediaType = type
        override fun contentLength(): Long = size ?: -1L
        override fun writeTo(sink: BufferedSink) {
            val input = resolver.openInputStream(uri) ?: throw java.io.IOException("Couldn't read the file")
            input.source().use { sink.writeAll(it) }
        }
    }
