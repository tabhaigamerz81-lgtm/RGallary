package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_media")
data class LocalMediaEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val mediaType: String, // "IMAGE" or "VIDEO"
    val mimeType: String,
    val albumName: String,
    val localFilePath: String,
    val thumbnailFilePath: String,
    val localFileName: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val favorite: Boolean = false,
    val deviceOrigin: String = "Mobile",
    val backedUp: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val sourceContentUri: String? = null
)

@Entity(tableName = "ignored_scans", primaryKeys = ["userId", "mediaId"])
data class IgnoredScanEntity(
    val userId: String,
    val mediaId: String,
    val ignoredAtMillis: Long = System.currentTimeMillis()
)
