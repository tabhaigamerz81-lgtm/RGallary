package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaFileManager(private val context: Context) {

    private fun userMediaDir(userId: String): File =
        File(context.filesDir, "vault_media/$userId").apply { mkdirs() }

    private fun userThumbsDir(userId: String): File =
        File(context.filesDir, "vault_thumbs/$userId").apply { mkdirs() }

    suspend fun importFromUri(
        userId: String,
        uri: Uri,
        albumName: String,
        deviceOrigin: String
    ): Result<LocalMediaEntity> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val detectedMime = resolver.getType(uri) ?: guessMimeFromUri(uri)
            val isVideo = detectedMime.startsWith("video/")
            val mediaType = if (isVideo) "VIDEO" else "IMAGE"
            val rawName = queryDisplayName(uri) ?: if (isVideo) "Video_${System.currentTimeMillis()}.mp4" else "Photo_${System.currentTimeMillis()}.jpg"
            val cleanTitle = rawName.take(150).ifBlank { "Media_${System.currentTimeMillis()}" }
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(detectedMime)
                ?: rawName.substringAfterLast('.', if (isVideo) "mp4" else "jpg")
            val itemId = "m_${UUID.randomUUID().toString().replace("-", "")}"
            val localFileName = "${itemId}.${ext.lowercase()}"
            val destFile = File(userMediaDir(userId), localFileName)

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file"))

            val fileSize = destFile.length()
            val thumbFile = File(userThumbsDir(userId), "${itemId}_thumb.jpg")
            var width = 0
            var height = 0
            var durationMs = 0L

            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(destFile.absolutePath)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        saveScaledJpeg(frame, thumbFile, maxDim = 480, quality = 82)
                        if (width == 0) width = frame.width
                        if (height == 0) height = frame.height
                        frame.recycle()
                    }
                } catch (_: Exception) {
                    // Metadata extraction best-effort
                } finally {
                    retriever.release()
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(destFile.absolutePath, bounds)
                width = bounds.outWidth.coerceAtLeast(0)
                height = bounds.outHeight.coerceAtLeast(0)

                val decoded = decodeSampledBitmap(destFile, maxDim = 512)
                if (decoded != null) {
                    saveScaledJpeg(decoded, thumbFile, maxDim = 480, quality = 82)
                    decoded.recycle()
                }
            }

            Result.success(
                LocalMediaEntity(
                    id = itemId,
                    userId = userId,
                    title = cleanTitle,
                    mediaType = mediaType,
                    mimeType = detectedMime.take(80),
                    albumName = albumName.take(80).ifBlank { "Camera Roll" },
                    localFilePath = destFile.absolutePath,
                    thumbnailFilePath = if (thumbFile.exists()) thumbFile.absolutePath else "",
                    localFileName = localFileName,
                    fileSizeBytes = fileSize,
                    width = width,
                    height = height,
                    durationMs = durationMs,
                    favorite = false,
                    deviceOrigin = deviceOrigin,
                    backedUp = false,
                    lastSyncedAtMillis = null,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun encodeCloudPreviews(entity: LocalMediaEntity): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val thumbFile = entity.thumbnailFilePath.takeIf { it.isNotBlank() }?.let(::File)
            val mediaFile = entity.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
            val contentUri = entity.sourceContentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)

            val thumbBitmap = when {
                thumbFile != null && thumbFile.exists() -> decodeSampledBitmap(thumbFile, maxDim = 240, rgb565 = true)
                mediaFile != null && mediaFile.exists() && entity.mediaType == "IMAGE" -> decodeSampledBitmap(mediaFile, maxDim = 240, rgb565 = true)
                contentUri != null && entity.mediaType == "IMAGE" -> decodeSampledBitmapFromUri(contentUri, maxDim = 240, rgb565 = true)
                mediaFile != null && mediaFile.exists() && entity.mediaType == "VIDEO" -> extractVideoFrame(mediaFile.absolutePath, null)
                contentUri != null && entity.mediaType == "VIDEO" -> extractVideoFrame(null, contentUri)
                else -> null
            }

            val thumbnailBase64 = thumbBitmap?.let { bmp ->
                val encoded = encodeBitmapBase64WithinLimit(bmp, maxBytes = 48_000, startQuality = 72)
                bmp.recycle()
                encoded
            }

            val previewBase64 = if (entity.mediaType == "IMAGE") {
                val fullBmp = when {
                    mediaFile != null && mediaFile.exists() -> decodeSampledBitmap(mediaFile, maxDim = 720, rgb565 = false)
                    contentUri != null -> decodeSampledBitmapFromUri(contentUri, maxDim = 720, rgb565 = false)
                    else -> null
                }
                fullBmp?.let { bmp ->
                    val encoded = encodeBitmapBase64WithinLimit(bmp, maxBytes = 160_000, startQuality = 76)
                    bmp.recycle()
                    encoded
                }
            } else {
                thumbnailBase64
            }

            thumbnailBase64 to previewBase64
        } catch (_: OutOfMemoryError) {
            null to null
        } catch (_: Exception) {
            null to null
        }
    }

    private fun extractVideoFrame(filePath: String?, uri: Uri?): Bitmap? {
        if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(uri, android.util.Size(320, 320), null)
            }
        }
        val retriever = MediaMetadataRetriever()
        return try {
            if (filePath != null) retriever.setDataSource(filePath)
            else if (uri != null) retriever.setDataSource(context, uri)
            else return null
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun restoreFromCloudPreview(
        userId: String,
        itemId: String,
        title: String,
        mediaType: String,
        mimeType: String,
        albumName: String,
        fileSizeBytes: Long,
        width: Int,
        height: Int,
        durationMs: Long,
        favorite: Boolean,
        deviceOrigin: String,
        localFileName: String,
        thumbnailBase64: String?,
        previewBase64: String?,
        createdAtMillis: Long
    ): Result<LocalMediaEntity> = withContext(Dispatchers.IO) {
        try {
            val safeName = localFileName.ifBlank { "${itemId}.jpg" }
            val thumbFile = File(userThumbsDir(userId), "${itemId}_thumb.jpg")
            val decodedThumb = (thumbnailBase64 ?: previewBase64)?.let {
                Base64.decode(it, Base64.DEFAULT)
            }
            if (decodedThumb != null && decodedThumb.isNotEmpty()) {
                FileOutputStream(thumbFile).use { it.write(decodedThumb) }
            }

            val mediaFile = File(userMediaDir(userId), safeName)
            var restoredPath = ""
            if (mediaType == "IMAGE") {
                val payload = (previewBase64 ?: thumbnailBase64)?.let { Base64.decode(it, Base64.DEFAULT) }
                if (payload != null && payload.isNotEmpty()) {
                    FileOutputStream(mediaFile).use { it.write(payload) }
                    restoredPath = mediaFile.absolutePath
                }
            }

            Result.success(
                LocalMediaEntity(
                    id = itemId,
                    userId = userId,
                    title = title,
                    mediaType = mediaType,
                    mimeType = mimeType,
                    albumName = albumName,
                    localFilePath = restoredPath,
                    thumbnailFilePath = if (thumbFile.exists()) thumbFile.absolutePath else "",
                    localFileName = safeName,
                    fileSizeBytes = fileSizeBytes,
                    width = width,
                    height = height,
                    durationMs = durationMs,
                    favorite = favorite,
                    deviceOrigin = deviceOrigin,
                    backedUp = true,
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    createdAtMillis = createdAtMillis
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToDeviceGallery(entity: LocalMediaEntity): Result<String> = withContext(Dispatchers.IO) {
        try {
            val sourceFile = entity.localFilePath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
            val sourceUri = entity.sourceContentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
            if (sourceFile == null && sourceUri == null) {
                return@withContext Result.failure(IllegalStateException("Local original file is not on this device"))
            }
            val resolver = context.contentResolver
            val isVideo = entity.mediaType == "VIDEO"
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, entity.title)
                put(MediaStore.MediaColumns.MIME_TYPE, entity.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val relDir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$relDir/LuminaVault")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val targetUri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry"))

            resolver.openOutputStream(targetUri)?.use { out ->
                if (sourceFile != null) {
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } else if (sourceUri != null) {
                    resolver.openInputStream(sourceUri)?.use { input -> input.copyTo(out) }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(targetUri, doneValues, null, null)
            }
            Result.success(entity.title)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLocalFiles(entity: LocalMediaEntity) = withContext(Dispatchers.IO) {
        runCatching {
            if (entity.localFilePath.isNotBlank()) File(entity.localFilePath).delete()
            if (entity.thumbnailFilePath.isNotBlank()) File(entity.thumbnailFilePath).delete()
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val ext = MimeTypeMap.getFileExtensionFromUrl(uri.toString())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext?.lowercase()) ?: "image/jpeg"
    }

    private fun decodeSampledBitmap(file: File, maxDim: Int, rgb565: Boolean = false): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            var sample = 1
            while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                if (rgb565) inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmapFromUri(uri: Uri, maxDim: Int, rgb565: Boolean = false): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            var sample = 1
            while (opts.outWidth / sample > maxDim * 2 || opts.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                if (rgb565) inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun saveScaledJpeg(bitmap: Bitmap, dest: File, maxDim: Int, quality: Int) {
        val scaled = scaleBitmapDown(bitmap, maxDim)
        FileOutputStream(dest).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        if (scaled !== bitmap) scaled.recycle()
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val safeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        } else {
            bitmap
        }
        val w = safeBmp.width
        val h = safeBmp.height
        if (w <= maxDim && h <= maxDim) return safeBmp
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(safeBmp, nw, nh, true)
        if (safeBmp !== bitmap && safeBmp !== scaled) safeBmp.recycle()
        return scaled
    }

    private fun encodeBitmapBase64WithinLimit(bitmap: Bitmap, maxBytes: Int, startQuality: Int): String? {
        var quality = startQuality
        var current = bitmap
        while (quality >= 35) {
            val baos = ByteArrayOutputStream()
            current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            if (bytes.size <= maxBytes) {
                return Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
            quality -= 15
        }
        val smaller = scaleBitmapDown(bitmap, (maxOf(bitmap.width, bitmap.height) * 0.6f).toInt().coerceAtLeast(128))
        val baos = ByteArrayOutputStream()
        smaller.compress(Bitmap.CompressFormat.JPEG, 55, baos)
        if (smaller !== bitmap) smaller.recycle()
        val bytes = baos.toByteArray()
        return if (bytes.size <= maxBytes) Base64.encodeToString(bytes, Base64.NO_WRAP) else null
    }
}
