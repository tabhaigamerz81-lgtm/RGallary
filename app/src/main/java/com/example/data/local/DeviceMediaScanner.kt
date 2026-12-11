package com.example.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class MediaAccessLevel {
    NONE,
    PARTIAL,
    FULL
}

object DeviceMediaPermissions {
    fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkAccessLevel(context: Context): MediaAccessLevel {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val hasImages = hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                val hasVideo = hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                val hasPartial = hasPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                when {
                    hasImages || hasVideo -> MediaAccessLevel.FULL
                    hasPartial -> MediaAccessLevel.PARTIAL
                    else -> MediaAccessLevel.NONE
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val hasImages = hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
                val hasVideo = hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
                if (hasImages || hasVideo) MediaAccessLevel.FULL else MediaAccessLevel.NONE
            }
            else -> {
                if (hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    MediaAccessLevel.FULL
                } else {
                    MediaAccessLevel.NONE
                }
            }
        }
    }

    fun canReadImages(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ||
                    hasPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES)
            else -> hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun canReadVideos(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ||
                    hasPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO)
            else -> hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasPermission(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}

class DeviceMediaScanner(private val context: Context) {

    fun currentAccessLevel(): MediaAccessLevel = DeviceMediaPermissions.checkAccessLevel(context)

    private fun userThumbsDir(userId: String): File =
        File(context.filesDir, "vault_thumbs/$userId").apply { mkdirs() }

    private fun userMediaDir(userId: String): File =
        File(context.filesDir, "vault_media/$userId").apply { mkdirs() }

    fun observeMediaStoreChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val resolver = context.contentResolver
        runCatching {
            resolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
            resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        }
        awaitClose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }.conflate()

    /**
     * Fast metadata-only scan of device MediaStore photos and videos.
     * Thumbnails are loaded lazily on demand by Coil / VideoThumbCache so scanning hundreds
     * of items finishes in milliseconds without blocking UI or exhausting memory.
     */
    suspend fun scanDeviceMedia(
        userId: String,
        existingIds: Set<String>,
        ignoredIds: Set<String>,
        deviceOrigin: String,
        maxItemsPerKind: Int = 300
    ): List<LocalMediaEntity> = withContext(Dispatchers.IO) {
        val accessLevel = DeviceMediaPermissions.checkAccessLevel(context)
        if (accessLevel == MediaAccessLevel.NONE) return@withContext emptyList()

        val discovered = mutableListOf<LocalMediaEntity>()

        if (DeviceMediaPermissions.canReadImages(context)) {
            discovered += queryMediaCollection(
                userId = userId,
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                isVideo = false,
                existingIds = existingIds,
                ignoredIds = ignoredIds,
                deviceOrigin = deviceOrigin,
                limit = maxItemsPerKind
            )
        }

        if (DeviceMediaPermissions.canReadVideos(context)) {
            discovered += queryMediaCollection(
                userId = userId,
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                isVideo = true,
                existingIds = existingIds,
                ignoredIds = ignoredIds,
                deviceOrigin = deviceOrigin,
                limit = maxItemsPerKind
            )
        }

        discovered.sortedByDescending { it.createdAtMillis }
    }

    /**
     * Under Android 14+ Partial Photo Access, temporary URI grants expire on process death.
     * Copies newly selected items asynchronously after fast metadata insertion.
     */
    suspend fun cachePartialAccessCopy(entity: LocalMediaEntity): LocalMediaEntity? = withContext(Dispatchers.IO) {
        if (entity.localFilePath.isNotBlank()) return@withContext null
        val uriStr = entity.sourceContentUri?.takeIf { it.isNotBlank() } ?: return@withContext null
        if (entity.fileSizeBytes > MAX_PARTIAL_COPY_BYTES) return@withContext null

        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return@withContext null
        val isVideo = entity.mediaType == "VIDEO"
        val ext = entity.title.substringAfterLast('.', if (isVideo) "mp4" else "jpg")
            .lowercase()
            .take(8)
            .ifBlank { if (isVideo) "mp4" else "jpg" }
        val destFile = File(userMediaDir(entity.userId), "${entity.id}.$ext")
        val thumbFile = File(userThumbsDir(entity.userId), "${entity.id}_thumb.jpg")

        runCatching {
            if (!destFile.exists() || destFile.length() == 0L) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
            }
            if (!thumbFile.exists()) {
                generateThumbnailFile(uri, isVideo, thumbFile)
            }
        }

        val copiedPath = if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else ""
        val thumbPath = if (thumbFile.exists() && thumbFile.length() > 0L) thumbFile.absolutePath else entity.thumbnailFilePath
        if (copiedPath == entity.localFilePath && thumbPath == entity.thumbnailFilePath) {
            null
        } else {
            entity.copy(
                localFilePath = copiedPath,
                thumbnailFilePath = thumbPath
            )
        }
    }

    private fun queryMediaCollection(
        userId: String,
        collectionUri: Uri,
        isVideo: Boolean,
        existingIds: Set<String>,
        ignoredIds: Set<String>,
        deviceOrigin: String,
        limit: Int
    ): List<LocalMediaEntity> {
        val results = mutableListOf<LocalMediaEntity>()
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.DATE_ADDED)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            if (isVideo) {
                add(MediaStore.Video.VideoColumns.DURATION)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                collectionUri,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val durationCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

                while (cursor.moveToNext() && results.size < limit) {
                    val mediaId = cursor.getLong(idCol)
                    val prefix = if (isVideo) "ms_vid_" else "ms_img_"
                    val stableId = "$prefix$mediaId"
                    if (existingIds.contains(stableId) || ignoredIds.contains(stableId)) continue

                    val contentUri = ContentUris.withAppendedId(collectionUri, mediaId)
                    val title = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?.take(150)
                        ?.ifBlank { null }
                        ?: if (isVideo) "Device_Video_$mediaId.mp4" else "Device_Photo_$mediaId.jpg"
                    val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                        ?.take(80)
                        ?.ifBlank { null }
                        ?: if (isVideo) "video/mp4" else "image/jpeg"
                    val fileSize = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0
                    val dateAddedSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val createdAtMillis = if (dateAddedSec > 0L) dateAddedSec * 1000L else System.currentTimeMillis()
                    val albumName = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                        ?.trim()
                        ?.take(80)
                        ?.ifBlank { null }
                        ?: "Camera Roll"
                    val durationMs = if (isVideo && durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L

                    results.add(
                        LocalMediaEntity(
                            id = stableId,
                            userId = userId,
                            title = title,
                            mediaType = if (isVideo) "VIDEO" else "IMAGE",
                            mimeType = mimeType,
                            albumName = albumName,
                            localFilePath = "",
                            thumbnailFilePath = "",
                            localFileName = title,
                            fileSizeBytes = fileSize,
                            width = width,
                            height = height,
                            durationMs = durationMs,
                            favorite = false,
                            deviceOrigin = deviceOrigin,
                            backedUp = false,
                            lastSyncedAtMillis = null,
                            createdAtMillis = createdAtMillis,
                            sourceContentUri = contentUri.toString()
                        )
                    )
                }
            }
        }
        return results
    }

    fun generateThumbnailFile(uri: Uri, isVideo: Boolean, destFile: File): Boolean {
        val rawBmp: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(360, 360), null)
            } else if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                decodeSampledFromUri(uri, 360)
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
        val bmp = rawBmp ?: return false

        return try {
            val maxDim = 360
            val w = bmp.width
            val h = bmp.height
            val safeBmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
                bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
            } else {
                bmp
            }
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
            FileOutputStream(destFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
            if (scaled !== safeBmp) scaled.recycle()
            if (safeBmp !== bmp) safeBmp.recycle()
            bmp.recycle()
            destFile.exists() && destFile.length() > 0L
        } catch (_: OutOfMemoryError) {
            runCatching { bmp.recycle() }
            false
        } catch (_: Exception) {
            runCatching { bmp.recycle() }
            false
        }
    }

    private fun decodeSampledFromUri(uri: Uri, maxDim: Int): Bitmap? {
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
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val MAX_PARTIAL_COPY_BYTES = 120L * 1024L * 1024L
    }
}
