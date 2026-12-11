package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.DeviceMediaPermissions
import com.example.data.local.MediaAccessLevel
import com.example.ui.GalleryViewModel
import com.example.ui.components.DesktopInspectorPane
import com.example.ui.components.FullScreenMediaViewer
import com.example.ui.components.MediaGalleryGrid
import com.example.ui.model.GalleryDestination
import com.example.ui.model.MediaFilter
import com.example.ui.model.SyncFilter
import com.example.ui.model.SyncStatus
import com.example.ui.model.WorkspaceMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainGalleryWorkspace(
    viewModel: GalleryViewModel,
    onSignOutClick: () -> Unit
) {
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val workspaceMode by viewModel.workspaceMode.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val mediaFilter by viewModel.mediaFilter.collectAsStateWithLifecycle()
    val syncFilter by viewModel.syncFilter.collectAsStateWithLifecycle()
    val selectedAlbumFilter by viewModel.selectedAlbumFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedItemId by viewModel.selectedItemId.collectAsStateWithLifecycle()
    val fullScreenViewerId by viewModel.fullScreenViewerId.collectAsStateWithLifecycle()
    val multiSelectIds by viewModel.multiSelectIds.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val isBatchSyncing by viewModel.isBatchSyncing.collectAsStateWithLifecycle()
    val mediaAccessLevel by viewModel.mediaAccessLevel.collectAsStateWithLifecycle()
    val autoScanEnabled by viewModel.autoScanEnabled.collectAsStateWithLifecycle()
    val isScanningDevice by viewModel.isScanningDevice.collectAsStateWithLifecycle()

    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    val filteredItems by viewModel.filteredItems.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val layoutModeHolder = remember { LayoutModeHolder() }

    val scanPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshMediaAccessAndScan(isDesktopWorkspace = layoutModeHolder.isDesktop, forceRescan = true)
    }

    val requestScanPermissions: () -> Unit = {
        scanPermissionLauncher.launch(DeviceMediaPermissions.requiredPermissions())
    }

    val requestOrScanDevice: () -> Unit = {
        if (mediaAccessLevel == MediaAccessLevel.NONE) {
            requestScanPermissions()
        } else {
            viewModel.refreshMediaAccessAndScan(isDesktopWorkspace = layoutModeHolder.isDesktop, forceRescan = true)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshMediaAccessAndScan(isDesktopWorkspace = layoutModeHolder.isDesktop, forceRescan = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(mediaAccessLevel, autoScanEnabled) {
        viewModel.startObservingDeviceMedia(isDesktopWorkspace = layoutModeHolder.isDesktop)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, layoutModeHolder.isDesktop)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris, layoutModeHolder.isDesktop)
        }
    }

    val launchMediaPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val launchFilePicker: () -> Unit = {
        filePickerLauncher.launch(arrayOf("image/*", "video/*"))
    }

    if (multiSelectIds.isNotEmpty()) {
        BackHandler { viewModel.clearMultiSelect() }
    } else if (selectedAlbumFilter != null) {
        BackHandler { viewModel.openAlbum(null) }
    } else if (destination != GalleryDestination.GALLERY) {
        BackHandler { viewModel.setDestination(GalleryDestination.GALLERY) }
    }

    val pendingBackupCount = remember(allItems) { allItems.count { it.syncStatus == SyncStatus.LOCAL_ONLY } }
    val localItemCount = remember(allItems) { allItems.count { it.localFilePath != null || it.sourceContentUri != null } }
    val cloudItemCount = remember(allItems) { allItems.count { it.syncStatus == SyncStatus.SYNCED || it.syncStatus == SyncStatus.CLOUD_ONLY } }
    val selectedItem = remember(allItems, selectedItemId) { allItems.firstOrNull { it.id == selectedItemId } }
    val viewerItem = remember(allItems, fullScreenViewerId) { allItems.firstOrNull { it.id == fullScreenViewerId } }

    var showSearchBar by remember { mutableStateOf(false) }
    var showImportMenu by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availableWidth = maxWidth
        val autoDesktop = availableWidth >= 840.dp
        val effectiveDesktop = when (workspaceMode) {
            WorkspaceMode.AUTO -> autoDesktop
            WorkspaceMode.DESKTOP -> true
            WorkspaceMode.MOBILE -> false
        }
        layoutModeHolder.isDesktop = effectiveDesktop
        val showWideSidebar = effectiveDesktop && availableWidth >= 780.dp

        if (effectiveDesktop) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showWideSidebar) {
                        DesktopLeftSidebar(
                            userEmail = viewModel.userEmail,
                            destination = destination,
                            mediaFilter = mediaFilter,
                            pendingBackupCount = pendingBackupCount,
                            isScanningDevice = isScanningDevice,
                            onSelectDestination = { viewModel.setDestination(it) },
                            onSelectMediaFilter = {
                                viewModel.setMediaFilter(it)
                                viewModel.setDestination(GalleryDestination.GALLERY)
                            },
                            onImportMedia = launchMediaPicker,
                            onImportFiles = launchFilePicker,
                            onScanDevice = requestOrScanDevice,
                            onToggleWorkspaceMode = {
                                viewModel.setWorkspaceMode(WorkspaceMode.MOBILE)
                            }
                        )
                    } else {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            IconButton(
                                onClick = launchMediaPicker,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Import media", tint = MaterialTheme.colorScheme.primary)
                            }
                            NavigationRailItem(
                                selected = destination == GalleryDestination.GALLERY,
                                onClick = { viewModel.setDestination(GalleryDestination.GALLERY) },
                                icon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                                label = { Text("Gallery") }
                            )
                            NavigationRailItem(
                                selected = destination == GalleryDestination.ALBUMS,
                                onClick = { viewModel.setDestination(GalleryDestination.ALBUMS) },
                                icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                label = { Text("Albums") }
                            )
                            NavigationRailItem(
                                selected = destination == GalleryDestination.CLOUD_BACKUP,
                                onClick = { viewModel.setDestination(GalleryDestination.CLOUD_BACKUP) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (pendingBackupCount > 0) Badge { Text("$pendingBackupCount") }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.CloudDone, contentDescription = null)
                                    }
                                },
                                label = { Text("Cloud") }
                            )
                            NavigationRailItem(
                                selected = destination == GalleryDestination.ACCOUNT,
                                onClick = { viewModel.setDestination(GalleryDestination.ACCOUNT) },
                                icon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                label = { Text("Account") }
                            )
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { viewModel.setWorkspaceMode(WorkspaceMode.MOBILE) },
                                modifier = Modifier
                                    .padding(bottom = 12.dp)
                                    .size(48.dp)
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Switch to mobile layout")
                            }
                        }
                    }

                    // Center Desktop Main Pane
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        DesktopTopToolbar(
                            destination = destination,
                            selectedAlbumFilter = selectedAlbumFilter,
                            searchQuery = searchQuery,
                            isImporting = isImporting,
                            isBatchSyncing = isBatchSyncing,
                            pendingBackupCount = pendingBackupCount,
                            showMobileToggle = !showWideSidebar,
                            onSearchChange = viewModel::setSearchQuery,
                            onClearAlbumFilter = { viewModel.openAlbum(null) },
                            onBackupAll = viewModel::backupAllLocal,
                            onImportMedia = launchMediaPicker,
                            onImportFiles = launchFilePicker,
                            onSwitchToMobile = { viewModel.setWorkspaceMode(WorkspaceMode.MOBILE) }
                        )

                        AnimatedVisibility(visible = multiSelectIds.isNotEmpty()) {
                            MultiSelectActionBar(
                                selectedCount = multiSelectIds.size,
                                onBackupSelected = viewModel::backupSelected,
                                onDeleteSelected = { viewModel.deleteSelected(deleteCloudToo = true) },
                                onClear = viewModel::clearMultiSelect
                            )
                        }

                        AnimatedContent(
                            targetState = destination,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180)))
                                    .togetherWith(fadeOut(tween(110)))
                            },
                            label = "desktop_destination",
                            modifier = Modifier.weight(1f)
                        ) { targetDest ->
                            when (targetDest) {
                                GalleryDestination.GALLERY -> {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        FilterChipRow(
                                            mediaFilter = mediaFilter,
                                            syncFilter = syncFilter,
                                            onMediaFilterChange = viewModel::setMediaFilter,
                                            onSyncFilterChange = viewModel::setSyncFilter,
                                            horizontalPadding = 20.dp
                                        )
                                        DeviceAutoScanBanner(
                                            mediaAccessLevel = mediaAccessLevel,
                                            autoScanEnabled = autoScanEnabled,
                                            isScanningDevice = isScanningDevice,
                                            horizontalPadding = 20.dp,
                                            onRequestPermission = requestScanPermissions,
                                            onPauseBanner = { viewModel.setAutoScanEnabled(false, layoutModeHolder.isDesktop) }
                                        )
                                        MediaGalleryGrid(
                                            items = filteredItems,
                                            isDesktop = true,
                                            selectedItemId = selectedItemId,
                                            multiSelectIds = multiSelectIds,
                                            isScanningDevice = isScanningDevice,
                                            onItemClick = { item ->
                                                if (multiSelectIds.isNotEmpty()) {
                                                    viewModel.toggleMultiSelect(item.id)
                                                } else if (selectedItemId == item.id) {
                                                    viewModel.openFullScreenViewer(item.id)
                                                } else {
                                                    viewModel.selectItem(item.id)
                                                }
                                            },
                                            onItemLongClick = { item -> viewModel.toggleMultiSelect(item.id) },
                                            onImportPickerClick = launchMediaPicker,
                                            onImportFilesClick = launchFilePicker,
                                            onScanDeviceClick = requestOrScanDevice,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                GalleryDestination.ALBUMS -> {
                                    AlbumsScreen(
                                        albums = albums,
                                        isDesktop = true,
                                        onOpenAlbum = { viewModel.openAlbum(it) },
                                        onCreateAlbum = viewModel::createAlbum,
                                        onDeleteAlbum = viewModel::deleteAlbum
                                    )
                                }
                                GalleryDestination.CLOUD_BACKUP -> {
                                    CloudBackupScreen(
                                        userEmail = viewModel.userEmail,
                                        items = allItems,
                                        userProfileState = userProfileState,
                                        isBatchSyncing = isBatchSyncing,
                                        isDesktop = true,
                                        onToggleAutoBackup = viewModel::toggleAutoBackup,
                                        onBackupAllLocal = viewModel::backupAllLocal,
                                        onBackupSingle = viewModel::backupSingleItem,
                                        onRestoreLocal = viewModel::restoreToDevice
                                    )
                                }
                                GalleryDestination.ACCOUNT -> {
                                    AccountAndWorkspaceScreen(
                                        userEmail = viewModel.userEmail,
                                        userDisplayName = viewModel.userDisplayName,
                                        workspaceMode = workspaceMode,
                                        darkTheme = darkTheme,
                                        localItemCount = localItemCount,
                                        cloudItemCount = cloudItemCount,
                                        mediaAccessLevel = mediaAccessLevel,
                                        autoScanEnabled = autoScanEnabled,
                                        isScanningDevice = isScanningDevice,
                                        onSetWorkspaceMode = viewModel::setWorkspaceMode,
                                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                                        onToggleAutoScan = { enabled -> viewModel.setAutoScanEnabled(enabled, layoutModeHolder.isDesktop) },
                                        onRequestScanPermission = requestScanPermissions,
                                        onRescanAllDeviceMedia = { viewModel.resetIgnoredScansAndRescan(layoutModeHolder.isDesktop) },
                                        onSignOutClick = onSignOutClick
                                    )
                                }
                            }
                        }
                    }

                    // Persistent Right Inspector Pane on Desktop when viewing Gallery and space permits
                    if (destination == GalleryDestination.GALLERY && (availableWidth >= 900.dp || selectedItem != null)) {
                        DesktopInspectorPane(
                            item = selectedItem,
                            onClose = { viewModel.selectItem(null) },
                            onOpenCinemaMode = { viewModel.openFullScreenViewer(it.id) },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onBackup = viewModel::backupSingleItem,
                            onRestoreLocal = viewModel::restoreToDevice,
                            onExportToGallery = viewModel::exportToPublicGallery,
                            onUpdateMetadata = viewModel::updateItemMetadata,
                            onDelete = viewModel::deleteItem,
                            modifier = Modifier.width(if (availableWidth >= 1000.dp) 340.dp else 280.dp)
                        )
                    }
                }
            }
        } else {
            // MOBILE ADAPTIVE WORKSPACE
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            Text(
                                text = selectedAlbumFilter ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        actions = {
                            if (selectedAlbumFilter != null) {
                                IconButton(
                                    onClick = { viewModel.openAlbum(null) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear album filter")
                                }
                            }
                            if (destination == GalleryDestination.GALLERY) {
                                IconButton(
                                    onClick = requestOrScanDevice,
                                    enabled = !isScanningDevice,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("scan_device_button")
                                ) {
                                    if (isScanningDevice) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan device photos and videos")
                                    }
                                }
                                IconButton(
                                    onClick = { showSearchBar = !showSearchBar },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("mobile_search_toggle")
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Search media")
                                }
                            }
                            IconButton(
                                onClick = { viewModel.setWorkspaceMode(WorkspaceMode.DESKTOP) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("switch_to_desktop_button")
                            ) {
                                Icon(Icons.Rounded.LaptopMac, contentDescription = "Switch to desktop studio layout")
                            }
                            if (pendingBackupCount > 0) {
                                IconButton(
                                    onClick = viewModel::backupAllLocal,
                                    enabled = !isBatchSyncing,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("mobile_quick_backup_button")
                                ) {
                                    BadgedBox(badge = { Badge { Text("$pendingBackupCount") } }) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudUpload,
                                            contentDescription = "Back up local items",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationBarItem(
                            selected = destination == GalleryDestination.GALLERY,
                            onClick = { viewModel.setDestination(GalleryDestination.GALLERY) },
                            icon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = stringResource(R.string.nav_gallery)) },
                            label = { Text(stringResource(R.string.nav_gallery)) },
                            alwaysShowLabel = false,
                            modifier = Modifier.testTag("nav_gallery")
                        )
                        NavigationBarItem(
                            selected = destination == GalleryDestination.ALBUMS,
                            onClick = { viewModel.setDestination(GalleryDestination.ALBUMS) },
                            icon = { Icon(Icons.Rounded.Folder, contentDescription = stringResource(R.string.nav_albums)) },
                            label = { Text(stringResource(R.string.nav_albums)) },
                            alwaysShowLabel = false,
                            modifier = Modifier.testTag("nav_albums")
                        )
                        NavigationBarItem(
                            selected = destination == GalleryDestination.CLOUD_BACKUP,
                            onClick = { viewModel.setDestination(GalleryDestination.CLOUD_BACKUP) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (pendingBackupCount > 0) Badge { Text("$pendingBackupCount") }
                                    }
                                ) {
                                    Icon(Icons.Rounded.CloudDone, contentDescription = stringResource(R.string.nav_cloud))
                                }
                            },
                            label = { Text("Cloud") },
                            alwaysShowLabel = false,
                            modifier = Modifier.testTag("nav_cloud")
                        )
                        NavigationBarItem(
                            selected = destination == GalleryDestination.ACCOUNT,
                            onClick = { viewModel.setDestination(GalleryDestination.ACCOUNT) },
                            icon = { Icon(Icons.Rounded.Person, contentDescription = stringResource(R.string.nav_account)) },
                            label = { Text(stringResource(R.string.nav_account)) },
                            alwaysShowLabel = false,
                            modifier = Modifier.testTag("nav_account")
                        )
                    }
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = destination == GalleryDestination.GALLERY,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.85f)
                    ) {
                        Box {
                            FloatingActionButton(
                                onClick = { showImportMenu = true },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("mobile_import_fab")
                            ) {
                                if (isImporting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add photos or videos")
                                }
                            }
                            DropdownMenu(
                                expanded = showImportMenu,
                                onDismissRequest = { showImportMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Photos & Videos") },
                                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        launchMediaPicker()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Files") },
                                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        launchFilePicker()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Scan Device") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                    onClick = {
                                        showImportMenu = false
                                        requestOrScanDevice()
                                    }
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AnimatedVisibility(visible = showSearchBar && destination == GalleryDestination.GALLERY) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            placeholder = { Text("Search photos, videos, albums...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    AnimatedVisibility(visible = multiSelectIds.isNotEmpty()) {
                        MultiSelectActionBar(
                            selectedCount = multiSelectIds.size,
                            onBackupSelected = viewModel::backupSelected,
                            onDeleteSelected = { viewModel.deleteSelected(deleteCloudToo = true) },
                            onClear = viewModel::clearMultiSelect
                        )
                    }

                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(110)))
                        },
                        label = "mobile_destination",
                        modifier = Modifier.weight(1f)
                    ) { targetDest ->
                        when (targetDest) {
                            GalleryDestination.GALLERY -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    FilterChipRow(
                                        mediaFilter = mediaFilter,
                                        syncFilter = syncFilter,
                                        onMediaFilterChange = viewModel::setMediaFilter,
                                        onSyncFilterChange = viewModel::setSyncFilter,
                                        horizontalPadding = 14.dp
                                    )
                                    DeviceAutoScanBanner(
                                        mediaAccessLevel = mediaAccessLevel,
                                        autoScanEnabled = autoScanEnabled,
                                        isScanningDevice = isScanningDevice,
                                        horizontalPadding = 14.dp,
                                        onRequestPermission = requestScanPermissions,
                                        onPauseBanner = { viewModel.setAutoScanEnabled(false, layoutModeHolder.isDesktop) }
                                    )
                                    MediaGalleryGrid(
                                        items = filteredItems,
                                        isDesktop = false,
                                        selectedItemId = selectedItemId,
                                        multiSelectIds = multiSelectIds,
                                        isScanningDevice = isScanningDevice,
                                        onItemClick = { item ->
                                            if (multiSelectIds.isNotEmpty()) {
                                                viewModel.toggleMultiSelect(item.id)
                                            } else {
                                                viewModel.openFullScreenViewer(item.id)
                                            }
                                        },
                                        onItemLongClick = { item -> viewModel.toggleMultiSelect(item.id) },
                                        onImportPickerClick = launchMediaPicker,
                                        onImportFilesClick = launchFilePicker,
                                        onScanDeviceClick = requestOrScanDevice,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            GalleryDestination.ALBUMS -> {
                                AlbumsScreen(
                                    albums = albums,
                                    isDesktop = false,
                                    onOpenAlbum = { viewModel.openAlbum(it) },
                                    onCreateAlbum = viewModel::createAlbum,
                                    onDeleteAlbum = viewModel::deleteAlbum
                                )
                            }
                            GalleryDestination.CLOUD_BACKUP -> {
                                CloudBackupScreen(
                                    userEmail = viewModel.userEmail,
                                    items = allItems,
                                    userProfileState = userProfileState,
                                    isBatchSyncing = isBatchSyncing,
                                    isDesktop = false,
                                    onToggleAutoBackup = viewModel::toggleAutoBackup,
                                    onBackupAllLocal = viewModel::backupAllLocal,
                                    onBackupSingle = viewModel::backupSingleItem,
                                    onRestoreLocal = viewModel::restoreToDevice
                                )
                            }
                            GalleryDestination.ACCOUNT -> {
                                AccountAndWorkspaceScreen(
                                    userEmail = viewModel.userEmail,
                                    userDisplayName = viewModel.userDisplayName,
                                    workspaceMode = workspaceMode,
                                    darkTheme = darkTheme,
                                    localItemCount = localItemCount,
                                    cloudItemCount = cloudItemCount,
                                    mediaAccessLevel = mediaAccessLevel,
                                    autoScanEnabled = autoScanEnabled,
                                    isScanningDevice = isScanningDevice,
                                    onSetWorkspaceMode = viewModel::setWorkspaceMode,
                                    onToggleDarkTheme = viewModel::toggleDarkTheme,
                                    onToggleAutoScan = { enabled -> viewModel.setAutoScanEnabled(enabled, layoutModeHolder.isDesktop) },
                                    onRequestScanPermission = requestScanPermissions,
                                    onRescanAllDeviceMedia = { viewModel.resetIgnoredScansAndRescan(layoutModeHolder.isDesktop) },
                                    onSignOutClick = onSignOutClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    var cachedViewerItem by remember { mutableStateOf(viewerItem) }
    if (viewerItem != null) {
        cachedViewerItem = viewerItem
    }

    AnimatedVisibility(
        visible = viewerItem != null,
        enter = fadeIn(tween(190)) + scaleIn(initialScale = 0.94f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.96f)
    ) {
        cachedViewerItem?.let { activeItem ->
            FullScreenMediaViewer(
                item = activeItem,
                onDismiss = { viewModel.openFullScreenViewer(null) },
                onToggleFavorite = viewModel::toggleFavorite,
                onBackup = viewModel::backupSingleItem,
                onRestoreLocal = viewModel::restoreToDevice,
                onExportToGallery = viewModel::exportToPublicGallery,
                onUpdateMetadata = viewModel::updateItemMetadata,
                onDelete = viewModel::deleteItem
            )
        }
    }
}

@Composable
private fun DesktopLeftSidebar(
    userEmail: String,
    destination: GalleryDestination,
    mediaFilter: MediaFilter,
    pendingBackupCount: Int,
    isScanningDevice: Boolean,
    onSelectDestination: (GalleryDestination) -> Unit,
    onSelectMediaFilter: (MediaFilter) -> Unit,
    onImportMedia: () -> Unit,
    onImportFiles: () -> Unit,
    onScanDevice: () -> Unit,
    onToggleWorkspaceMode: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .width(236.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Desktop Studio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onToggleWorkspaceMode,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("desktop_to_mobile_button")
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Switch to mobile view")
                }
            }

            Button(
                onClick = onImportMedia,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("desktop_import_button")
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Media")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onScanDevice,
                    enabled = !isScanningDevice,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("desktop_scan_device_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isScanningDevice) "..." else "Scan", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onImportFiles,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Files", maxLines = 1)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            SidebarNavItem(
                icon = Icons.Rounded.PhotoLibrary,
                label = "All Library",
                selected = destination == GalleryDestination.GALLERY && mediaFilter == MediaFilter.ALL,
                onClick = { onSelectMediaFilter(MediaFilter.ALL) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.Image,
                label = "Photos",
                selected = destination == GalleryDestination.GALLERY && mediaFilter == MediaFilter.PHOTOS,
                onClick = { onSelectMediaFilter(MediaFilter.PHOTOS) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.Videocam,
                label = "Videos",
                selected = destination == GalleryDestination.GALLERY && mediaFilter == MediaFilter.VIDEOS,
                onClick = { onSelectMediaFilter(MediaFilter.VIDEOS) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.Favorite,
                label = "Favorites",
                selected = destination == GalleryDestination.GALLERY && mediaFilter == MediaFilter.FAVORITES,
                onClick = { onSelectMediaFilter(MediaFilter.FAVORITES) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.Folder,
                label = "Albums",
                selected = destination == GalleryDestination.ALBUMS,
                onClick = { onSelectDestination(GalleryDestination.ALBUMS) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.CloudDone,
                label = if (pendingBackupCount > 0) "Cloud ($pendingBackupCount)" else "Cloud Backup",
                selected = destination == GalleryDestination.CLOUD_BACKUP,
                onClick = { onSelectDestination(GalleryDestination.CLOUD_BACKUP) }
            )
            SidebarNavItem(
                icon = Icons.Rounded.Person,
                label = "Account",
                selected = destination == GalleryDestination.ACCOUNT,
                onClick = { onSelectDestination(GalleryDestination.ACCOUNT) }
            )

            Spacer(Modifier.weight(1f))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectDestination(GalleryDestination.ACCOUNT) }
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userEmail.firstOrNull()?.uppercase() ?: "U",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DesktopTopToolbar(
    destination: GalleryDestination,
    selectedAlbumFilter: String?,
    searchQuery: String,
    isImporting: Boolean,
    isBatchSyncing: Boolean,
    pendingBackupCount: Int,
    showMobileToggle: Boolean,
    onSearchChange: (String) -> Unit,
    onClearAlbumFilter: () -> Unit,
    onBackupAll: () -> Unit,
    onImportMedia: () -> Unit,
    onImportFiles: () -> Unit,
    onSwitchToMobile: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selectedAlbumFilter != null) {
            FilterChip(
                selected = true,
                onClick = onClearAlbumFilter,
                label = { Text(selectedAlbumFilter) },
                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Clear album", modifier = Modifier.size(16.dp)) }
            )
        }

        if (destination == GalleryDestination.GALLERY) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search desktop & phone library...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        if (pendingBackupCount > 0) {
            Button(
                onClick = onBackupAll,
                enabled = !isBatchSyncing,
                modifier = Modifier.height(48.dp)
            ) {
                if (isBatchSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null)
                }
                Spacer(Modifier.width(6.dp))
                Text("Sync $pendingBackupCount")
            }
        }

        if (showMobileToggle) {
            OutlinedButton(
                onClick = onImportMedia,
                enabled = !isImporting,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            IconButton(
                onClick = onImportFiles,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = "Open files")
            }
            IconButton(
                onClick = onSwitchToMobile,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Mobile layout")
            }
        }
    }
}

@Composable
private fun FilterChipRow(
    mediaFilter: MediaFilter,
    syncFilter: SyncFilter,
    onMediaFilterChange: (MediaFilter) -> Unit,
    onSyncFilterChange: (SyncFilter) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MediaFilter.entries.forEach { filter ->
            val icon = when (filter) {
                MediaFilter.ALL -> Icons.Rounded.PhotoLibrary
                MediaFilter.PHOTOS -> Icons.Rounded.Image
                MediaFilter.VIDEOS -> Icons.Rounded.Videocam
                MediaFilter.FAVORITES -> Icons.Rounded.Favorite
            }
            IconFilterPill(
                icon = icon,
                contentDescription = filter.label,
                selected = mediaFilter == filter,
                onClick = { onMediaFilterChange(filter) }
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )

        val localSelected = syncFilter == SyncFilter.LOCAL
        IconFilterPill(
            icon = Icons.Rounded.PhoneAndroid,
            contentDescription = SyncFilter.LOCAL.label,
            selected = localSelected,
            onClick = { onSyncFilterChange(if (localSelected) SyncFilter.ALL else SyncFilter.LOCAL) }
        )

        val cloudSelected = syncFilter == SyncFilter.BACKED_UP
        IconFilterPill(
            icon = Icons.Rounded.CloudDone,
            contentDescription = SyncFilter.BACKED_UP.label,
            selected = cloudSelected,
            onClick = { onSyncFilterChange(if (cloudSelected) SyncFilter.ALL else SyncFilter.BACKED_UP) }
        )
    }
}

@Composable
private fun IconFilterPill(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(180),
        label = "pill_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "pill_tint"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun MultiSelectActionBar(
    selectedCount: Int,
    onBackupSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(
                    text = "$selectedCount",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onBackupSelected, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = "Back up selected", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                IconButton(onClick = onDeleteSelected, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DeviceAutoScanBanner(
    mediaAccessLevel: MediaAccessLevel,
    autoScanEnabled: Boolean,
    isScanningDevice: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onRequestPermission: () -> Unit,
    onPauseBanner: () -> Unit
) {
    AnimatedVisibility(visible = isScanningDevice) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
    if (isScanningDevice) return

    if (mediaAccessLevel == MediaAccessLevel.NONE && autoScanEnabled) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PermMedia,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Auto-Scan Photos",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("enable_auto_scan_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Allow", maxLines = 1)
                }
                IconButton(
                    onClick = onPauseBanner,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                }
            }
        }
    } else if (mediaAccessLevel == MediaAccessLevel.PARTIAL && autoScanEnabled) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PermMedia,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Selected Access",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.testTag("manage_partial_access_button")
                ) {
                    Text("Allow More")
                }
            }
        }
    }
}

private class LayoutModeHolder(var isDesktop: Boolean = false)
