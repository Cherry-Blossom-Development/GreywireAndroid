package com.cherryblossomdev.greywire.ui.components

import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.cherryblossomdev.greywire.network.RetrofitClient
import com.cherryblossomdev.greywire.ui.theme.GreywireBg
import com.cherryblossomdev.greywire.ui.theme.GreywireCopper
import com.cherryblossomdev.greywire.ui.theme.GreywireMuted
import com.cherryblossomdev.greywire.ui.theme.GreywireSurface2
import okhttp3.OkHttpClient

// Images and videos in chat messages. Both are served at /api/uploads/<path>,
// which redirects to the file on S3 (public, so no token is needed).

private val MediaShape = RoundedCornerShape(8.dp)

/**
 * A message's image, at most 260x300dp with its shape kept. Tapping it calls
 * [onOpen] (the full-screen viewer); a long press calls [onLongClick] (the
 * message's menu), which the tap handler would otherwise keep from the message.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatImage(path: String, onOpen: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    var state by remember(path) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val loaded = state is AsyncImagePainter.State.Success
    Box(
        modifier = modifier
            .clip(MediaShape)
            .background(GreywireSurface2)
            // Room for the image while it loads, so the list doesn't jump as much
            .then(if (loaded) Modifier else Modifier.size(200.dp, 150.dp))
            .combinedClickable(onLongClick = onLongClick, onLongClickLabel = "Message options") { if (loaded) onOpen() }
            .semantics { contentDescription = "Image" },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = RetrofitClient.uploadUrl(path),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onState = { state = it },
            modifier = Modifier.widthIn(max = 260.dp).heightIn(max = 300.dp)
        )
        if (state is AsyncImagePainter.State.Error) {
            Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = GreywireMuted)
        }
    }
}

/**
 * A message's video: a tile with a frame of it (plain until that loads, or if
 * it can't) and a play button. Tapping it calls [onOpen] (the player), a long
 * press [onLongClick].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatVideoTile(
    path: String,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val frame by produceState(VideoThumbnails.cached(path), path) {
        if (value == null) value = VideoThumbnails.load(path)
    }
    Box(
        modifier = modifier
            .size(220.dp, 124.dp)
            .clip(MediaShape)
            .background(GreywireSurface2)
            .combinedClickable(onLongClick = onLongClick, onLongClickLabel = "Message options", onClick = onOpen)
            .semantics { contentDescription = "Play video" },
        contentAlignment = Alignment.Center
    ) {
        frame?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(GreywireCopper),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = GreywireBg, modifier = Modifier.size(28.dp))
        }
        if (frame == null) {
            Text(
                "Video",
                style = MaterialTheme.typography.bodySmall,
                color = GreywireMuted,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
            )
        }
    }
}

/** A full-screen black dialog with a close button, for the viewer and the player. */
@Composable
private fun FullScreenMedia(testTag: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .popupTestTags()
                .testTag(testTag)
        ) {
            content()
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .testTag("media-viewer-close")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

/** An image full screen, with pinch to zoom and drag to move around when zoomed. */
@Composable
fun ImageViewerDialog(path: String, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale == 1f) Offset.Zero else offset + panChange * scale
    }
    FullScreenMedia(testTag = "image-viewer", onDismiss = onDismiss) {
        AsyncImage(
            model = RetrofitClient.uploadUrl(path),
            contentDescription = "Image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .transformable(transform)
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

/**
 * A video full screen, playing straight away with the standard controls. It
 * goes through OkHttp ([httpClient]) because /api/uploads redirects to S3,
 * and ExoPlayer's own HTTP source won't follow a redirect from http to https
 * (the local backend).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPlayerDialog(path: String, httpClient: OkHttpClient, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val player = remember(path) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(httpClient)))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(RetrofitClient.uploadUrl(path)))
                prepare()
                playWhenReady = true
            }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    FullScreenMedia(testTag = "video-player", onDismiss = onDismiss) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
