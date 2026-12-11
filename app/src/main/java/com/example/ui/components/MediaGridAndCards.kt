package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.model.GalleryItem
import com.example.ui.model.MediaKind
import com.example.ui.model.SyncStatus
import com.example.ui.util.formatDuration

@Composable
fun MediaGalleryGrid(
    items: List<GalleryItem>,
    isDesktop: Boolean,
    selectedItemId: String?,
    multiSelectIds: Set<String>,
    isScanningDevice: Boolean = false,
    onItemClick: (GalleryItem) -> Unit,
    onItemLongClick: (GalleryItem) -> Unit,
    onImportPickerClick: () -> Unit,
    onImportFilesClick: () -> Unit,
    onScanDeviceClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        EmptyVaultView(
            isScanningDevice = isScanningDevice,
            onImportPickerClick = onImportPickerClick,
            onImportFilesClick = onImportFilesClick,
            onScanDeviceClick = onScanDeviceClick,
            modifier = modifier
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = if (isDesktop) 168.dp else 112.dp),
        contentPadding = PaddingValues(
            start = if (isDesktop) 20.dp else 10.dp,
            end = if (isDesktop) 20.dp else 10.dp,
            top = 8.dp,
            bottom = if (isDesktop) 24.dp else 96.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(if (isDesktop) 10.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (isDesktop) 10.dp else 6.dp),
        modifier = modifier.fillMaxSize()
    ) {
        items(
            items = items,
            key = { it.id },
            contentType = { it.kind }
        ) { item ->
            MediaTileCard(
                item = item,
                isDesktop = isDesktop,
                isActiveInspector = isDesktop && selectedItemId == item.id,
                isMultiSelectMode = multiSelectIds.isNotEmpty(),
                isChecked = multiSelectIds.contains(item.id),
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
                modifier = Modifier.animateItem(
                    fadeInSpec = tween(180),
                    fadeOutSpec = tween(120),
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                )
            )
        }
    }
}

private val TileBottomScrim = Brush.verticalGradient(
    colors = listOf(
        Color.Black.copy(alpha = 0.14f),
        Color.Transparent,
        Color.Black.copy(alpha = 0.36f)
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTileCard(
    item: GalleryItem,
    isDesktop: Boolean,
    isActiveInspector: Boolean,
    isMultiSelectMode: Boolean,
    isChecked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.94f
            isChecked -> 0.95f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "tile_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isChecked -> MaterialTheme.colorScheme.primary
            isActiveInspector -> MaterialTheme.colorScheme.secondary
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "tile_border"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        border = if (isChecked || isActiveInspector) BorderStroke(2.5.dp, borderColor) else null,
        tonalElevation = if (isActiveInspector) 6.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (isDesktop) 1.0f else 0.94f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("media_tile_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            MediaThumbnail(
                item = item,
                preferFullRes = false,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TileBottomScrim)
            )

            // Top left: multi-select checkbox or favorite icon
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isMultiSelectMode) {
                    Icon(
                        imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isChecked) "Selected" else "Not selected",
                        tint = if (isChecked) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                } else if (item.favorite) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFF6B8B),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Top right: compact sync status icon pill
            SyncStatusBadge(
                syncStatus = item.syncStatus,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
            )

            // Video indicator: sleek center play badge + compact duration pill (no filename clutter)
            if (item.kind == MediaKind.VIDEO) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (item.durationMs > 0L) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(7.dp)
                    ) {
                        Text(
                            text = formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyncStatusBadge(
    syncStatus: SyncStatus,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.58f),
        shape = CircleShape,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            when (syncStatus) {
                SyncStatus.SYNCED -> Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "Backed up",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(14.dp)
                )
                SyncStatus.LOCAL_ONLY -> Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = "Local only",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                SyncStatus.CLOUD_ONLY -> Icon(
                    imageVector = Icons.Rounded.Cloud,
                    contentDescription = "Cloud backup",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
                SyncStatus.SYNCING -> CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultView(
    isScanningDevice: Boolean,
    onImportPickerClick: () -> Unit,
    onImportFilesClick: () -> Unit,
    onScanDeviceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_vault_1796999926247),
                contentDescription = "Empty media vault illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(24.dp))
            )
            Text(
                text = stringResource(R.string.empty_vault_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onScanDeviceClick,
                enabled = !isScanningDevice,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("empty_scan_device_button")
            ) {
                if (isScanningDevice) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning...")
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Scan Device")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onImportPickerClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_import_picker_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick media")
                    Spacer(Modifier.width(6.dp))
                    Text("Pick")
                }
                OutlinedButton(
                    onClick = onImportFilesClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_import_files_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Open files")
                    Spacer(Modifier.width(6.dp))
                    Text("Files")
                }
            }
        }
    }
}
