package com.cherryblossomdev.greywire.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.cherryblossomdev.greywire.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Frames of chat videos for their tiles. MediaMetadataRetriever reads only the
 * parts of the file it needs, so a video isn't downloaded just to show it in
 * the list. Kept in memory for as long as the app runs.
 */
internal object VideoThumbnails {

    private const val WIDTH = 660
    private const val HEIGHT = 660

    private val cache = LruCache<String, ImageBitmap>(30)
    /** Each load holds a decoder and a connection, so a room full of videos takes turns. */
    private val turns = Semaphore(2)

    fun cached(path: String): ImageBitmap? = cache.get(path)

    /** Null if no frame could be read. */
    suspend fun load(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
        turns.withPermit {
            cached(path) ?: runCatching { readFrame(resolve(path)) }.getOrNull()
                ?.asImageBitmap()
                ?.also { cache.put(path, it) }
        }
    }

    /**
     * The file's own URL: /api/uploads redirects to S3, and not every version
     * of Android follows a redirect from http to https (the local backend).
     * Uploads are public, so this uses the plain client, which sends no token.
     */
    private fun resolve(path: String): String =
        RetrofitClient.socketHttpClient.newCall(Request.Builder().url(RetrofitClient.uploadUrl(path)).head().build())
            .execute().use { it.request.url.toString() }

    private fun readFrame(url: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(url, emptyMap())
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, WIDTH, HEIGHT)
            } else {
                retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } finally {
            retriever.release()
        }
    }
}
