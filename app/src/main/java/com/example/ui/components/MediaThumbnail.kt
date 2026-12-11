package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Size
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.model.GalleryItem
import com.example.ui.model.MediaKind
import com.example.ui.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val videoThumbSemaphore = Semaphore(2)

@Composable
fun MediaThumbnail(
    item: GalleryItem,
    preferFullRes: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Resolve local file existence off the Main Thread
    val resolvedLocalModel by produceState<Any?>(
        initialValue = null,
        item.id,
        item.localFilePath,
        item.thumbnailFilePath,
        item.sourceContentUri,
        preferFullRes
    ) {
        value = withContext(Dispatchers.IO) {
            val highResFile = if (item.kind == MediaKind.IMAGE) {
                item.localFilePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
            } else {
                null
            }
            val thumbFile = item.thumbnailFilePath
                ?.takeIf { it.isNotBlank() }
                ?.let(::File)
                ?.takeIf { it.exists() && it.length() > 0L }

            val fileModel = if (preferFullRes) (highResFile ?: thumbFile) else (thumbFile ?: highResFile)
            if (fileModel != null) {
                fileModel
            } else {
                val uri = item.sourceContentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                when {
                    uri != null && item.kind == MediaKind.IMAGE -> uri
                    uri != null && item.kind == MediaKind.VIDEO -> loadOrCreateVideoThumbFile(context, item.id, uri) ?: uri
                    else -> null
                }
            }
        }
    }

    if (resolvedLocalModel != null) {
        val targetSize = if (preferFullRes) 1440 else 360
        val request = remember(resolvedLocalModel, targetSize, preferFullRes) {
            ImageRequest.Builder(context)
                .data(resolvedLocalModel)
                .size(targetSize, targetSize)
                .precision(Precision.INEXACT)
                .apply {
                    if (!preferFullRes) {
                        bitmapConfig(Bitmap.Config.RGB_565)
                    }
                }
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = item.title,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val base64 = if (preferFullRes) (item.previewBase64 ?: item.thumbnailBase64) else (item.thumbnailBase64 ?: item.previewBase64)
        val decodedBitmap by produceState<Bitmap?>(initialValue = null, item.id, base64, preferFullRes) {
            value = if (base64.isNullOrBlank()) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    decodeSampledBase64Bitmap(
                        base64 = base64,
                        maxDim = if (preferFullRes) 1080 else 320,
                        rgb565 = !preferFullRes
                    )
                }
            }
        }

        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap!!.asImageBitmap(),
                contentDescription = item.title,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.kind == MediaKind.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.BrokenImage,
                    contentDescription = item.title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

private suspend fun loadOrCreateVideoThumbFile(
    context: Context,
    itemId: String,
    uri: Uri
): File? {
    val cacheDir = File(context.cacheDir, "video_thumbs").apply { mkdirs() }
    val safeName = itemId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    val cachedFile = File(cacheDir, "${safeName}.jpg")
    if (cachedFile.exists() && cachedFile.length() > 0L) {
        return cachedFile
    }

    return videoThumbSemaphore.withPermit {
        if (cachedFile.exists() && cachedFile.length() > 0L) {
            return@withPermit cachedFile
        }
        val rawBmp: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(320, 320), null)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                } finally {
                    runCatching { retriever.release() }
                }
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        val bmp = rawBmp ?: return@withPermit null

        try {
            val safeBmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
                bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
            } else {
                bmp
            }
            val maxDim = 320
            val w = safeBmp.width
            val h = safeBmp.height
            val scaled: Bitmap = if (w > maxDim || h > maxDim) {
                val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                Bitmap.createScaledBitmap(
                    safeBmp,
                    (w * ratio).toInt().coerceAtLeast(1),
                    (h * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                safeBmp
            }
            FileOutputStream(cachedFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
            }
            if (scaled !== safeBmp) scaled.recycle()
            if (safeBmp !== bmp) safeBmp.recycle()
            bmp.recycle()
            if (cachedFile.exists() && cachedFile.length() > 0L) cachedFile else null
        } catch (_: OutOfMemoryError) {
            runCatching { bmp.recycle() }
            null
        } catch (_: Exception) {
            runCatching { bmp.recycle() }
            null
        }
    }
}

private fun decodeSampledBase64Bitmap(
    base64: String,
    maxDim: Int,
    rgb565: Boolean
): Bitmap? {
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            if (rgb565) inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}

@Composable
fun VideoPlayerView(
    item: GalleryItem,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true
) {
    val context = LocalContext.current
    val videoUri by produceState<Uri?>(initialValue = null, item.id, item.localFilePath, item.sourceContentUri) {
        value = withContext(Dispatchers.IO) {
            val localFile = item.localFilePath
                ?.takeIf { it.isNotBlank() }
                ?.let(::File)
                ?.takeIf { it.exists() && it.length() > 0L }
            localFile?.let(Uri::fromFile)
                ?: item.sourceContentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        }
    }

    var playbackError by remember(item.id) { mutableStateOf(false) }

    if (videoUri == null || playbackError) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            MediaThumbnail(
                item = item,
                preferFullRes = true,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (playbackError) {
                            "Unable to play video on this device. Preview thumbnail shown."
                        } else {
                            "Original video resides on ${item.deviceOrigin}. Cloud preview thumbnail shown."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
        return
    }

    val activeUri = videoUri!!
    var videoViewRef by remember(item.id, activeUri) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(item.id, activeUri) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(item.id, activeUri) { mutableStateOf(autoPlay) }
    var isMuted by remember(item.id, activeUri) { mutableStateOf(false) }
    var durationMs by remember(item.id, activeUri) { mutableIntStateOf(item.durationMs.toInt().coerceAtLeast(1)) }
    var positionMs by remember(item.id, activeUri) { mutableIntStateOf(0) }

    LaunchedEffect(videoViewRef, isPlaying, item.id) {
        while (isPlaying) {
            val view = videoViewRef
            if (view != null) {
                runCatching {
                    if (view.isPlaying) {
                        positionMs = view.currentPosition
                        if (view.duration > 0) durationMs = view.duration
                    }
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(item.id, activeUri) {
        onDispose {
            runCatching {
                videoViewRef?.setOnPreparedListener(null)
                videoViewRef?.setOnErrorListener(null)
                videoViewRef?.setOnCompletionListener(null)
                videoViewRef?.stopPlayback()
            }
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        key(item.id, activeUri) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(activeUri)
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            runCatching {
                                mp.isLooping = true
                                if (duration > 0) durationMs = duration
                                if (isMuted) mp.setVolume(0f, 0f) else mp.setVolume(1f, 1f)
                                if (autoPlay) {
                                    start()
                                    isPlaying = true
                                }
                            }
                        }
                        setOnErrorListener { _, _, _ ->
                            isPlaying = false
                            playbackError = true
                            true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                        }
                        videoViewRef = this
                    }
                },
                update = { view ->
                    videoViewRef = view
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Surface(
            color = Color.Black.copy(alpha = 0.68f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Slider(
                    value = positionMs.coerceIn(0, durationMs).toFloat(),
                    onValueChange = { target ->
                        positionMs = target.toInt()
                        runCatching { videoViewRef?.seekTo(positionMs) }
                    },
                    valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val view = videoViewRef ?: return@IconButton
                                runCatching {
                                    if (view.isPlaying) {
                                        view.pause()
                                        isPlaying = false
                                    } else {
                                        view.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video" else "Play video",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = "${formatDuration(positionMs.toLong())} / ${formatDuration(durationMs.toLong())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
