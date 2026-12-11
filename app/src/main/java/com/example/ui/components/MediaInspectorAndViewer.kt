package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.model.GalleryItem
import com.example.ui.model.MediaKind
import com.example.ui.model.SyncStatus
import com.example.ui.util.formatDuration
import com.example.ui.util.formatFileSize
import com.example.ui.util.formatTimestamp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopInspectorPane(
    item: GalleryItem?,
    onClose: () -> Unit,
    onOpenCinemaMode: (GalleryItem) -> Unit,
    onToggleFavorite: (GalleryItem) -> Unit,
    onBackup: (GalleryItem) -> Unit,
    onRestoreLocal: (GalleryItem) -> Unit,
    onExportToGallery: (GalleryItem) -> Unit,
    onUpdateMetadata: (GalleryItem, String, String) -> Unit,
    onDelete: (GalleryItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxHeight()
    ) {
        if (item == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Select Media",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            return@Surface
        }

        var showEditDialog by remember(item.id) { mutableStateOf(false) }
        var showDeleteDialog by remember(item.id) { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onOpenCinemaMode(item) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inspector_cinema_button")
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Open full screen viewer")
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close inspector")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                if (item.kind == MediaKind.VIDEO && (!item.localFilePath.isNullOrBlank() || !item.sourceContentUri.isNullOrBlank())) {
                    VideoPlayerView(
                        item = item,
                        autoPlay = false,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    MediaThumbnail(
                        item = item,
                        preferFullRes = true,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetadataBadge(label = item.kind.name)
                if (item.width > 0 && item.height > 0) {
                    MetadataBadge(label = "${item.width}x${item.height}")
                }
                MetadataBadge(label = formatFileSize(item.fileSizeBytes))
                if (item.kind == MediaKind.VIDEO && item.durationMs > 0L) {
                    MetadataBadge(label = formatDuration(item.durationMs))
                }
                MetadataBadge(label = "Origin: ${item.deviceOrigin}")
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.albumName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatTimestamp(item.createdAtMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val syncText = when (item.syncStatus) {
                        SyncStatus.SYNCED -> "Backed up"
                        SyncStatus.LOCAL_ONLY -> "Device only"
                        SyncStatus.SYNCING -> "Syncing..."
                        SyncStatus.CLOUD_ONLY -> "Cloud (${item.deviceOrigin})"
                    }
                    Text(
                        text = syncText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onToggleFavorite(item) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inspector_favorite_button")
                ) {
                    Icon(
                        imageVector = if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (item.favorite) "Unstar" else "Star",
                        tint = if (item.favorite) Color(0xFFFF6B8B) else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inspector_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                }
                if (item.syncStatus == SyncStatus.LOCAL_ONLY || item.syncStatus == SyncStatus.SYNCED) {
                    IconButton(
                        onClick = { onExportToGallery(item) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("inspector_export_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Save to device")
                    }
                }
                IconButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inspector_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            when (item.syncStatus) {
                SyncStatus.LOCAL_ONLY -> {
                    Button(
                        onClick = { onBackup(item) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inspector_backup_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Back Up")
                    }
                }
                SyncStatus.SYNCING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Syncing...")
                    }
                }
                SyncStatus.CLOUD_ONLY -> {
                    Button(
                        onClick = { onRestoreLocal(item) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inspector_restore_button")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Local")
                    }
                }
                SyncStatus.SYNCED -> Unit
            }
        }

        if (showEditDialog) {
            EditMediaMetadataDialog(
                item = item,
                onDismiss = { showEditDialog = false },
                onSave = { title, album ->
                    showEditDialog = false
                    onUpdateMetadata(item, title, album)
                }
            )
        }

        if (showDeleteDialog) {
            DeleteMediaDialog(
                item = item,
                onDismiss = { showDeleteDialog = false },
                onConfirm = { deleteCloud ->
                    showDeleteDialog = false
                    onDelete(item, deleteCloud)
                }
            )
        }
    }
}

@Composable
fun FullScreenMediaViewer(
    item: GalleryItem,
    onDismiss: () -> Unit,
    onToggleFavorite: (GalleryItem) -> Unit,
    onBackup: (GalleryItem) -> Unit,
    onRestoreLocal: (GalleryItem) -> Unit,
    onExportToGallery: (GalleryItem) -> Unit,
    onUpdateMetadata: (GalleryItem, String, String) -> Unit,
    onDelete: (GalleryItem, Boolean) -> Unit
) {
    BackHandler { onDismiss() }

    var showInfoSheet by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showControls by remember(item.id) { mutableStateOf(true) }

    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (item.kind == MediaKind.VIDEO) {
            VideoPlayerView(
                item = item,
                autoPlay = true,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 64.dp, bottom = 84.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.4f
                                }
                            }
                        )
                    }
                    .pointerInput(item.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            offset = if (newScale > 1f) {
                                Offset(offset.x + pan.x, offset.y + pan.y)
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                MediaThumbnail(
                    item = item,
                    preferFullRes = true,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }
        }

        // Animated Top Bar
        AnimatedVisibility(
            visible = showControls || item.kind == MediaKind.VIDEO,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("viewer_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to gallery",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.albumName} · ${formatFileSize(item.fileSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = { showInfoSheet = !showInfoSheet },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("viewer_info_button")
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Media info", tint = Color.White)
                }
            }
        }

        // Animated Info overlay card
        AnimatedVisibility(
            visible = showInfoSheet,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 72.dp, end = 16.dp, start = 16.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Details", style = MaterialTheme.typography.titleMedium)
                    Text(item.mimeType, style = MaterialTheme.typography.bodySmall)
                    if (item.width > 0 && item.height > 0) {
                        Text("${item.width} × ${item.height}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatTimestamp(item.createdAtMillis), style = MaterialTheme.typography.bodySmall)
                    Text(item.syncStatus.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Animated Bottom Icon Dock
        AnimatedVisibility(
            visible = showControls || item.kind == MediaKind.VIDEO,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onToggleFavorite(item) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (item.favorite) Color(0xFFFF6B8B) else Color.White
                        )
                    }

                    when (item.syncStatus) {
                        SyncStatus.LOCAL_ONLY -> {
                            IconButton(
                                onClick = { onBackup(item) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("viewer_backup_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = "Back up to cloud",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        SyncStatus.CLOUD_ONLY -> {
                            IconButton(
                                onClick = { onRestoreLocal(item) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("viewer_restore_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = "Save to device",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        SyncStatus.SYNCING -> {
                            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                        SyncStatus.SYNCED -> {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = "Backed up",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }

                    if (!item.localFilePath.isNullOrBlank() || !item.sourceContentUri.isNullOrBlank()) {
                        IconButton(
                            onClick = { onExportToGallery(item) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("viewer_export_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Save to Gallery", tint = Color.White)
                        }
                    }

                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_edit_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit title or album", tint = Color.White)
                    }

                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_delete_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B))
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditMediaMetadataDialog(
            item = item,
            onDismiss = { showEditDialog = false },
            onSave = { title, album ->
                showEditDialog = false
                onUpdateMetadata(item, title, album)
            }
        )
    }

    if (showDeleteDialog) {
        DeleteMediaDialog(
            item = item,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { deleteCloud ->
                showDeleteDialog = false
                onDelete(item, deleteCloud)
            }
        )
    }
}

@Composable
private fun MetadataBadge(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EditMediaMetadataDialog(
    item: GalleryItem,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember(item.id) { mutableStateOf(item.title) }
    var album by remember(item.id) { mutableStateOf(item.albumName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Media Info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it.take(80) },
                    label = { Text("Album Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, album) },
                modifier = Modifier.testTag("save_metadata_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun DeleteMediaDialog(
    item: GalleryItem,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    val hasCloud = item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove Media") },
        text = {
            Text(
                if (hasCloud) {
                    "Choose whether to remove \"${item.title}\" only from this device or also remove its backup from your cloud account."
                } else {
                    "Remove \"${item.title}\" permanently from this device?"
                }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(hasCloud) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_all_button")
            ) {
                Text(if (hasCloud) "Delete Everywhere" else "Delete")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.syncStatus == SyncStatus.SYNCED) {
                    TextButton(onClick = { onConfirm(false) }) {
                        Text("Device Only")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
