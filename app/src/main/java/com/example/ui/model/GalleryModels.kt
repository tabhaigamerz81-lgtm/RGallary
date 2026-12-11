package com.example.ui.model

enum class MediaKind {
    IMAGE,
    VIDEO
}

enum class SyncStatus {
    LOCAL_ONLY,
    SYNCING,
    SYNCED,
    CLOUD_ONLY
}

enum class WorkspaceMode {
    AUTO,
    MOBILE,
    DESKTOP
}

enum class GalleryDestination {
    GALLERY,
    ALBUMS,
    CLOUD_BACKUP,
    ACCOUNT
}

enum class MediaFilter(val label: String) {
    ALL("All Media"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    FAVORITES("Favorites")
}

enum class SyncFilter(val label: String) {
    ALL("All"),
    LOCAL("On Device"),
    BACKED_UP("Backed Up"),
    CLOUD_ONLY("Cloud Only")
}

data class GalleryItem(
    val id: String,
    val title: String,
    val kind: MediaKind,
    val mimeType: String,
    val albumName: String,
    val localFilePath: String?,
    val thumbnailFilePath: String?,
    val sourceContentUri: String? = null,
    val localFileName: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val favorite: Boolean,
    val deviceOrigin: String,
    val syncStatus: SyncStatus,
    val thumbnailBase64: String?,
    val previewBase64: String?,
    val createdAtMillis: Long,
    val backedUpAtMillis: Long?
)

data class AlbumSummary(
    val id: String,
    val name: String,
    val description: String,
    val count: Int,
    val coverItem: GalleryItem? = null,
    val isCustomCloudAlbum: Boolean = false
)

sealed interface CloudState<out T> {
    data object Loading : CloudState<Nothing>
    data class Success<T>(val data: T) : CloudState<T>
    data class Error(val message: String) : CloudState<Nothing>
}
