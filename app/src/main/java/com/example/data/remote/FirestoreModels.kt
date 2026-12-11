package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileRemote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val autoBackupEnabled: Boolean = true,
    val totalBackedUpCount: Long = 0L,
    val totalBackedUpBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MediaAlbumRemote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String? = null,
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MediaBackupItemRemote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localItemId: String = "",
    val title: String = "",
    val mediaType: String = "IMAGE",
    val mimeType: String = "image/jpeg",
    val albumName: String = "Camera Roll",
    val fileSizeBytes: Long = 0L,
    val width: Long = 0L,
    val height: Long = 0L,
    val durationMs: Long = 0L,
    val favorite: Boolean = false,
    val deviceOrigin: String = "Mobile",
    val localFileName: String = "",
    val thumbnailBase64: String? = null,
    val previewBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val backedUpAt: Timestamp? = null
)
