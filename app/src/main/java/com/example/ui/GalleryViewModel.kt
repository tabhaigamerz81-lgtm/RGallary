package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DeviceMediaScanner
import com.example.data.local.IgnoredScanEntity
import com.example.data.local.LocalMediaDao
import com.example.data.local.LocalMediaEntity
import com.example.data.local.MediaAccessLevel
import com.example.data.local.MediaFileManager
import com.example.data.remote.CloudBackupRepository
import com.example.data.remote.MediaAlbumRemote
import com.example.data.remote.MediaBackupItemRemote
import com.example.data.remote.UserProfileRemote
import com.example.ui.model.AlbumSummary
import com.example.ui.model.CloudState
import com.example.ui.model.GalleryDestination
import com.example.ui.model.GalleryItem
import com.example.ui.model.MediaFilter
import com.example.ui.model.MediaKind
import com.example.ui.model.SyncFilter
import com.example.ui.model.SyncStatus
import com.example.ui.model.WorkspaceMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GalleryViewModel(
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val localDao: LocalMediaDao,
    private val fileManager: MediaFileManager,
    private val cloudRepo: CloudBackupRepository,
    private val deviceScanner: DeviceMediaScanner
) : ViewModel() {

    private val scanMutex = Mutex()
    private var mediaObserverJob: Job? = null

    private val _destination = MutableStateFlow(GalleryDestination.GALLERY)
    val destination: StateFlow<GalleryDestination> = _destination.asStateFlow()

    private val _workspaceMode = MutableStateFlow(WorkspaceMode.AUTO)
    val workspaceMode: StateFlow<WorkspaceMode> = _workspaceMode.asStateFlow()

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _mediaFilter = MutableStateFlow(MediaFilter.ALL)
    val mediaFilter: StateFlow<MediaFilter> = _mediaFilter.asStateFlow()

    private val _syncFilter = MutableStateFlow(SyncFilter.ALL)
    val syncFilter: StateFlow<SyncFilter> = _syncFilter.asStateFlow()

    private val _selectedAlbumFilter = MutableStateFlow<String?>(null)
    val selectedAlbumFilter: StateFlow<String?> = _selectedAlbumFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedItemId = MutableStateFlow<String?>(null)
    val selectedItemId: StateFlow<String?> = _selectedItemId.asStateFlow()

    private val _fullScreenViewerId = MutableStateFlow<String?>(null)
    val fullScreenViewerId: StateFlow<String?> = _fullScreenViewerId.asStateFlow()

    private val _multiSelectIds = MutableStateFlow<Set<String>>(emptySet())
    val multiSelectIds: StateFlow<Set<String>> = _multiSelectIds.asStateFlow()

    private val _backingUpIds = MutableStateFlow<Set<String>>(emptySet())
    val backingUpIds: StateFlow<Set<String>> = _backingUpIds.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _isBatchSyncing = MutableStateFlow(false)
    val isBatchSyncing: StateFlow<Boolean> = _isBatchSyncing.asStateFlow()

    private val _mediaAccessLevel = MutableStateFlow(deviceScanner.currentAccessLevel())
    val mediaAccessLevel: StateFlow<MediaAccessLevel> = _mediaAccessLevel.asStateFlow()

    private val _autoScanEnabled = MutableStateFlow(true)
    val autoScanEnabled: StateFlow<Boolean> = _autoScanEnabled.asStateFlow()

    private val _isScanningDevice = MutableStateFlow(false)
    val isScanningDevice: StateFlow<Boolean> = _isScanningDevice.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val userProfileState: StateFlow<CloudState<UserProfileRemote?>> =
        cloudRepo.observeUserProfile(currentUserId)
            .map<UserProfileRemote?, CloudState<UserProfileRemote?>> { CloudState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Profile observe error", root)
                emit(CloudState.Error(root.localizedMessage ?: "Failed to load account profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CloudState.Loading)

    val cloudMediaState: StateFlow<CloudState<List<MediaBackupItemRemote>>> =
        cloudRepo.observeCloudMedia(currentUserId)
            .map<List<MediaBackupItemRemote>, CloudState<List<MediaBackupItemRemote>>> { CloudState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Cloud media observe error", root)
                emit(CloudState.Error(root.localizedMessage ?: "Failed to sync cloud media"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CloudState.Loading)

    val cloudAlbumsState: StateFlow<CloudState<List<MediaAlbumRemote>>> =
        cloudRepo.observeAlbums(currentUserId)
            .map<List<MediaAlbumRemote>, CloudState<List<MediaAlbumRemote>>> { CloudState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Albums observe error", root)
                emit(CloudState.Error(root.localizedMessage ?: "Failed to sync albums"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CloudState.Loading)

    val localMediaList: StateFlow<List<LocalMediaEntity>> =
        localDao.observeMediaForUser(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allItems: StateFlow<List<GalleryItem>> = combine(
        localMediaList,
        cloudMediaState,
        _backingUpIds
    ) { locals, cloudState, syncingIds ->
        val cloudList = (cloudState as? CloudState.Success)?.data ?: emptyList()
        val cloudById = cloudList.associateBy { it.localItemId.ifBlank { it.id } }
        val localById = locals.associateBy { it.id }

        val mergedLocals = locals.map { local ->
            val cloud = cloudById[local.id]
            val status = when {
                syncingIds.contains(local.id) -> SyncStatus.SYNCING
                cloud != null || local.backedUp -> SyncStatus.SYNCED
                else -> SyncStatus.LOCAL_ONLY
            }
            GalleryItem(
                id = local.id,
                title = local.title,
                kind = if (local.mediaType == "VIDEO") MediaKind.VIDEO else MediaKind.IMAGE,
                mimeType = local.mimeType,
                albumName = local.albumName,
                localFilePath = local.localFilePath.takeIf { it.isNotBlank() },
                thumbnailFilePath = local.thumbnailFilePath.takeIf { it.isNotBlank() },
                localFileName = local.localFileName,
                fileSizeBytes = local.fileSizeBytes,
                width = local.width,
                height = local.height,
                durationMs = local.durationMs,
                favorite = cloud?.favorite ?: local.favorite,
                deviceOrigin = local.deviceOrigin,
                syncStatus = status,
                thumbnailBase64 = cloud?.thumbnailBase64,
                previewBase64 = cloud?.previewBase64,
                createdAtMillis = local.createdAtMillis,
                backedUpAtMillis = cloud?.backedUpAt?.toDate()?.time ?: local.lastSyncedAtMillis,
                sourceContentUri = local.sourceContentUri
            )
        }

        val cloudOnly = cloudList
            .filter { cloud -> !localById.containsKey(cloud.localItemId.ifBlank { cloud.id }) }
            .map { cloud ->
                val resolvedId = cloud.localItemId.ifBlank { cloud.id }
                GalleryItem(
                    id = resolvedId,
                    title = cloud.title,
                    kind = if (cloud.mediaType == "VIDEO") MediaKind.VIDEO else MediaKind.IMAGE,
                    mimeType = cloud.mimeType,
                    albumName = cloud.albumName,
                    localFilePath = null,
                    thumbnailFilePath = null,
                    localFileName = cloud.localFileName,
                    fileSizeBytes = cloud.fileSizeBytes,
                    width = cloud.width.toInt(),
                    height = cloud.height.toInt(),
                    durationMs = cloud.durationMs,
                    favorite = cloud.favorite,
                    deviceOrigin = cloud.deviceOrigin,
                    syncStatus = SyncStatus.CLOUD_ONLY,
                    thumbnailBase64 = cloud.thumbnailBase64,
                    previewBase64 = cloud.previewBase64,
                    createdAtMillis = cloud.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    backedUpAtMillis = cloud.backedUpAt?.toDate()?.time
                )
            }

        (mergedLocals + cloudOnly).sortedByDescending { it.createdAtMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val filteredItems: StateFlow<List<GalleryItem>> = combine(
        allItems,
        _mediaFilter,
        _syncFilter,
        _selectedAlbumFilter,
        _searchQuery
    ) { items, mediaF, syncF, albumF, query ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesMedia = when (mediaF) {
                MediaFilter.ALL -> true
                MediaFilter.PHOTOS -> item.kind == MediaKind.IMAGE
                MediaFilter.VIDEOS -> item.kind == MediaKind.VIDEO
                MediaFilter.FAVORITES -> item.favorite
            }
            val matchesSync = when (syncF) {
                SyncFilter.ALL -> true
                SyncFilter.LOCAL -> item.syncStatus == SyncStatus.LOCAL_ONLY || item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.SYNCING
                SyncFilter.BACKED_UP -> item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY
                SyncFilter.CLOUD_ONLY -> item.syncStatus == SyncStatus.CLOUD_ONLY
            }
            val matchesAlbum = albumF == null || item.albumName.equals(albumF, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.albumName.lowercase().contains(q) ||
                item.deviceOrigin.lowercase().contains(q)
            matchesMedia && matchesSync && matchesAlbum && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = combine(
        allItems,
        cloudAlbumsState
    ) { items, cloudAlbums ->
        val grouped = items.groupBy { it.albumName }
        val remoteAlbums = (cloudAlbums as? CloudState.Success)?.data ?: emptyList()
        val combinedNames = (grouped.keys + remoteAlbums.map { it.name } + listOf("Camera Roll", "Desktop Imports"))
            .distinct()

        combinedNames.map { name ->
            val matchingItems = grouped[name].orEmpty()
            val remote = remoteAlbums.firstOrNull { it.name.equals(name, ignoreCase = true) }
            AlbumSummary(
                id = remote?.id ?: name,
                name = name,
                description = remote?.description ?: if (name == "Desktop Imports") "Photos & videos added in Desktop mode" else "Stored locally & synced to cloud",
                count = matchingItems.size,
                coverItem = matchingItems.firstOrNull(),
                isCustomCloudAlbum = remote != null
            )
        }.sortedByDescending { it.count }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                if (user.uid == currentUserId) {
                    cloudRepo.ensureUserProfile(user)
                }
            }
        }
    }

    fun setDestination(dest: GalleryDestination) {
        _destination.value = dest
    }

    fun setWorkspaceMode(mode: WorkspaceMode) {
        _workspaceMode.value = mode
    }

    fun toggleDarkTheme() {
        _darkTheme.value = !_darkTheme.value
    }

    fun setMediaFilter(filter: MediaFilter) {
        _mediaFilter.value = filter
    }

    fun setSyncFilter(filter: SyncFilter) {
        _syncFilter.value = filter
    }

    fun openAlbum(albumName: String?) {
        _selectedAlbumFilter.value = albumName
        if (albumName != null) {
            _destination.value = GalleryDestination.GALLERY
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectItem(itemId: String?) {
        _selectedItemId.value = itemId
    }

    fun openFullScreenViewer(itemId: String?) {
        _fullScreenViewerId.value = itemId
        if (itemId != null) {
            _selectedItemId.value = itemId
        }
    }

    fun toggleMultiSelect(itemId: String) {
        _multiSelectIds.update { current ->
            if (current.contains(itemId)) current - itemId else current + itemId
        }
    }

    fun clearMultiSelect() {
        _multiSelectIds.value = emptySet()
    }

    fun setAutoScanEnabled(enabled: Boolean, isDesktopWorkspace: Boolean) {
        _autoScanEnabled.value = enabled
        if (enabled) {
            refreshMediaAccessAndScan(isDesktopWorkspace = isDesktopWorkspace, forceRescan = true)
        } else {
            mediaObserverJob?.cancel()
            mediaObserverJob = null
        }
        _snackbarEvents.tryEmit(if (enabled) "Auto-scan enabled for device photos & videos" else "Auto-scan paused")
    }

    fun refreshMediaAccessAndScan(isDesktopWorkspace: Boolean, forceRescan: Boolean = false) {
        val level = deviceScanner.currentAccessLevel()
        _mediaAccessLevel.value = level
        if (level == MediaAccessLevel.NONE) {
            if (forceRescan) {
                _snackbarEvents.tryEmit("Grant photo & video permission to scan this device")
            }
            return
        }
        if (!_autoScanEnabled.value && !forceRescan) return

        viewModelScope.launch {
            runDeviceScanInternal(isDesktopWorkspace = isDesktopWorkspace, showEmptyMessage = forceRescan)
        }
    }

    fun resetIgnoredScansAndRescan(isDesktopWorkspace: Boolean) {
        val level = deviceScanner.currentAccessLevel()
        _mediaAccessLevel.value = level
        if (level == MediaAccessLevel.NONE) {
            _snackbarEvents.tryEmit("Grant photo & video permission first to scan this device")
            return
        }
        viewModelScope.launch {
            localDao.clearIgnoredScans(currentUserId)
            runDeviceScanInternal(isDesktopWorkspace = isDesktopWorkspace, showEmptyMessage = true)
        }
    }

    fun startObservingDeviceMedia(isDesktopWorkspace: Boolean) {
        val level = deviceScanner.currentAccessLevel()
        _mediaAccessLevel.value = level
        if (level == MediaAccessLevel.NONE || !_autoScanEnabled.value) {
            mediaObserverJob?.cancel()
            mediaObserverJob = null
            return
        }
        if (mediaObserverJob?.isActive == true) return
        mediaObserverJob = viewModelScope.launch {
            deviceScanner.observeMediaStoreChanges().collectLatest {
                delay(800L)
                if (_autoScanEnabled.value && deviceScanner.currentAccessLevel() != MediaAccessLevel.NONE) {
                    runDeviceScanInternal(isDesktopWorkspace = isDesktopWorkspace, showEmptyMessage = false)
                }
            }
        }
    }

    private suspend fun runDeviceScanInternal(isDesktopWorkspace: Boolean, showEmptyMessage: Boolean) {
        scanMutex.withLock {
            _isScanningDevice.value = true
            try {
                val existingIds = localDao.getAllIdsForUser(currentUserId).toSet()
                val ignoredIds = localDao.getIgnoredScanIds(currentUserId).toSet()
                val origin = if (isDesktopWorkspace) "Desktop" else "Mobile"
                val newItems = deviceScanner.scanDeviceMedia(
                    userId = currentUserId,
                    existingIds = existingIds,
                    ignoredIds = ignoredIds,
                    deviceOrigin = origin
                )
                if (newItems.isNotEmpty()) {
                    localDao.insertAllIfAbsent(newItems)
                    if (deviceScanner.currentAccessLevel() == MediaAccessLevel.PARTIAL) {
                        viewModelScope.launch {
                            for (entity in newItems) {
                                val updated = deviceScanner.cachePartialAccessCopy(entity)
                                if (updated != null) {
                                    localDao.upsert(updated)
                                }
                                delay(25L)
                            }
                        }
                    }
                    val autoBackup = (userProfileState.value as? CloudState.Success)?.data?.autoBackupEnabled ?: true
                    if (autoBackup) {
                        val batch = newItems.take(MAX_AUTO_BACKUP_PER_SCAN)
                        if (newItems.size > MAX_AUTO_BACKUP_PER_SCAN) {
                            _snackbarEvents.tryEmit(
                                "Added ${newItems.size} device items · Backing up newest ${batch.size}; tap Sync for the rest"
                            )
                        } else {
                            _snackbarEvents.tryEmit(
                                "Added ${newItems.size} device item${if (newItems.size > 1) "s" else ""} to vault"
                            )
                        }
                        backupEntitiesInternal(batch, quietIfSuccess = newItems.size > MAX_AUTO_BACKUP_PER_SCAN)
                    } else {
                        _snackbarEvents.tryEmit(
                            "Added ${newItems.size} device item${if (newItems.size > 1) "s" else ""} to vault"
                        )
                    }
                } else if (showEmptyMessage) {
                    _snackbarEvents.tryEmit("Device photos & videos are up to date")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Device media scan error", e)
                if (showEmptyMessage) {
                    _snackbarEvents.tryEmit("Scan failed: ${e.localizedMessage ?: "Unknown error"}")
                }
            } finally {
                _isScanningDevice.value = false
            }
        }
    }

    fun importUris(uris: List<Uri>, isDesktopWorkspace: Boolean) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val origin = if (isDesktopWorkspace) "Desktop" else "Mobile"
            val targetAlbum = _selectedAlbumFilter.value
                ?: if (isDesktopWorkspace) "Desktop Imports" else "Camera Roll"
            val autoBackup = (userProfileState.value as? CloudState.Success)?.data?.autoBackupEnabled ?: true

            var importedCount = 0
            val importedEntities = mutableListOf<LocalMediaEntity>()
            for (uri in uris) {
                val res = fileManager.importFromUri(
                    userId = currentUserId,
                    uri = uri,
                    albumName = targetAlbum,
                    deviceOrigin = origin
                )
                res.onSuccess { entity ->
                    localDao.upsert(entity)
                    importedEntities.add(entity)
                    importedCount++
                }
            }
            _isImporting.value = false

            if (importedCount > 0) {
                _selectedItemId.value = importedEntities.first().id
                _snackbarEvents.tryEmit("Added $importedCount item${if (importedCount > 1) "s" else ""} to $targetAlbum")
                if (autoBackup) {
                    backupEntitiesInternal(importedEntities)
                }
            } else {
                _snackbarEvents.tryEmit("Could not import the selected media file")
            }
        }
    }

    fun backupSingleItem(item: GalleryItem) {
        viewModelScope.launch {
            val local = localDao.getById(currentUserId, item.id)
            if (local == null) {
                _snackbarEvents.tryEmit("Item is already stored in cloud")
                return@launch
            }
            backupEntitiesInternal(listOf(local))
        }
    }

    fun backupAllLocal() {
        viewModelScope.launch {
            val pending = localMediaList.value.filter { !it.backedUp }
            if (pending.isEmpty()) {
                _snackbarEvents.tryEmit("All device items are already backed up to $userEmail")
                return@launch
            }
            backupEntitiesInternal(pending)
        }
    }

    fun backupSelected() {
        val ids = _multiSelectIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val selectedLocals = localMediaList.value.filter { ids.contains(it.id) }
            clearMultiSelect()
            if (selectedLocals.isNotEmpty()) {
                backupEntitiesInternal(selectedLocals)
            }
        }
    }

    private suspend fun backupEntitiesInternal(
        entities: List<LocalMediaEntity>,
        quietIfSuccess: Boolean = false
    ) {
        if (entities.isEmpty()) return
        _isBatchSyncing.value = true
        var successCount = 0
        var lastError: String? = null

        for (entity in entities) {
            _backingUpIds.update { it + entity.id }
            val (thumbB64, previewB64) = fileManager.encodeCloudPreviews(entity)
            val result = cloudRepo.backupMediaItem(
                userId = currentUserId,
                itemId = entity.id,
                title = entity.title,
                mediaType = entity.mediaType,
                mimeType = entity.mimeType,
                albumName = entity.albumName,
                fileSizeBytes = entity.fileSizeBytes,
                width = entity.width,
                height = entity.height,
                durationMs = entity.durationMs,
                favorite = entity.favorite,
                deviceOrigin = entity.deviceOrigin,
                localFileName = entity.localFileName,
                thumbnailBase64 = thumbB64,
                previewBase64 = previewB64
            )
            result.onSuccess {
                localDao.updateBackupStatus(currentUserId, entity.id, backedUp = true, syncedAtMillis = System.currentTimeMillis())
                successCount++
            }.onFailure { err ->
                lastError = err.localizedMessage
            }
            _backingUpIds.update { it - entity.id }
            delay(35L)
        }

        syncCloudStatsToProfile()
        _isBatchSyncing.value = false

        if (successCount > 0 && !quietIfSuccess) {
            _snackbarEvents.tryEmit("Backed up $successCount item${if (successCount > 1) "s" else ""} to $userEmail")
        } else if (lastError != null) {
            _snackbarEvents.tryEmit("Backup failed: $lastError")
        }
    }

    fun restoreToDevice(item: GalleryItem) {
        viewModelScope.launch {
            val res = fileManager.restoreFromCloudPreview(
                userId = currentUserId,
                itemId = item.id,
                title = item.title,
                mediaType = item.kind.name,
                mimeType = item.mimeType,
                albumName = item.albumName,
                fileSizeBytes = item.fileSizeBytes,
                width = item.width,
                height = item.height,
                durationMs = item.durationMs,
                favorite = item.favorite,
                deviceOrigin = item.deviceOrigin,
                localFileName = item.localFileName,
                thumbnailBase64 = item.thumbnailBase64,
                previewBase64 = item.previewBase64,
                createdAtMillis = item.createdAtMillis
            )
            res.onSuccess { restored ->
                localDao.upsert(restored)
                _snackbarEvents.tryEmit("Saved ${item.title} to this device's vault")
            }.onFailure {
                _snackbarEvents.tryEmit("Unable to restore preview locally")
            }
        }
    }

    fun exportToPublicGallery(item: GalleryItem) {
        viewModelScope.launch {
            val local = localDao.getById(currentUserId, item.id)
            if (local == null || (local.localFilePath.isBlank() && local.sourceContentUri.isNullOrBlank())) {
                _snackbarEvents.tryEmit("Original file is only on another device")
                return@launch
            }
            fileManager.exportToDeviceGallery(local)
                .onSuccess { name -> _snackbarEvents.tryEmit("Saved $name to Device Pictures/Movies") }
                .onFailure { err -> _snackbarEvents.tryEmit("Save failed: ${err.localizedMessage}") }
        }
    }

    fun toggleFavorite(item: GalleryItem) {
        viewModelScope.launch {
            val nextFav = !item.favorite
            val local = localDao.getById(currentUserId, item.id)
            if (local != null) {
                localDao.updateMetadata(currentUserId, item.id, local.title, local.albumName, nextFav)
            }
            if (item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY) {
                cloudRepo.updateCloudMediaMetadata(currentUserId, item.id, item.title, item.albumName, nextFav)
            }
        }
    }

    fun updateItemMetadata(item: GalleryItem, newTitle: String, newAlbum: String) {
        val cleanTitle = newTitle.trim().take(160).ifBlank { item.title }
        val cleanAlbum = newAlbum.trim().take(80).ifBlank { item.albumName }
        viewModelScope.launch {
            val local = localDao.getById(currentUserId, item.id)
            if (local != null) {
                localDao.updateMetadata(currentUserId, item.id, cleanTitle, cleanAlbum, item.favorite)
            }
            if (item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY) {
                cloudRepo.updateCloudMediaMetadata(currentUserId, item.id, cleanTitle, cleanAlbum, item.favorite)
                    .onSuccess { _snackbarEvents.tryEmit("Updated & synced item details") }
                    .onFailure { err -> _snackbarEvents.tryEmit("Update failed: ${err.localizedMessage}") }
            } else {
                _snackbarEvents.tryEmit("Updated local item details")
            }
        }
    }

    fun deleteItem(item: GalleryItem, deleteCloudToo: Boolean) {
        viewModelScope.launch {
            val local = localDao.getById(currentUserId, item.id)
            if (local != null) {
                fileManager.deleteLocalFiles(local)
                localDao.deleteById(currentUserId, item.id)
            }
            if (item.id.startsWith("ms_")) {
                localDao.addIgnoredScan(IgnoredScanEntity(currentUserId, item.id))
            }
            if (deleteCloudToo && (item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY)) {
                cloudRepo.deleteCloudMediaItem(currentUserId, item.id)
                syncCloudStatsToProfile()
            }
            if (_selectedItemId.value == item.id) _selectedItemId.value = null
            if (_fullScreenViewerId.value == item.id) _fullScreenViewerId.value = null
            _snackbarEvents.tryEmit(if (deleteCloudToo) "Removed from device & cloud backup" else "Removed from vault")
        }
    }

    fun deleteSelected(deleteCloudToo: Boolean) {
        val ids = _multiSelectIds.value
        if (ids.isEmpty()) return
        val targets = allItems.value.filter { ids.contains(it.id) }
        clearMultiSelect()
        viewModelScope.launch {
            for (item in targets) {
                val local = localDao.getById(currentUserId, item.id)
                if (local != null) {
                    fileManager.deleteLocalFiles(local)
                    localDao.deleteById(currentUserId, item.id)
                }
                if (item.id.startsWith("ms_")) {
                    localDao.addIgnoredScan(IgnoredScanEntity(currentUserId, item.id))
                }
                if (deleteCloudToo && (item.syncStatus == SyncStatus.SYNCED || item.syncStatus == SyncStatus.CLOUD_ONLY)) {
                    cloudRepo.deleteCloudMediaItem(currentUserId, item.id)
                }
            }
            if (deleteCloudToo) syncCloudStatsToProfile()
            _snackbarEvents.tryEmit("Deleted ${targets.size} selected item${if (targets.size > 1) "s" else ""}")
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            cloudRepo.setAutoBackupEnabled(currentUserId, enabled)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (enabled) "Auto-backup on import enabled" else "Auto-backup paused")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit("Could not update setting: ${err.localizedMessage}")
                }
        }
    }

    fun createAlbum(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            cloudRepo.createAlbum(currentUserId, name, description)
                .onSuccess { _snackbarEvents.tryEmit("Created album \"$name\"") }
                .onFailure { err -> _snackbarEvents.tryEmit("Album failed: ${err.localizedMessage}") }
        }
    }

    fun deleteAlbum(albumId: String) {
        viewModelScope.launch {
            cloudRepo.deleteAlbum(currentUserId, albumId)
                .onSuccess { _snackbarEvents.tryEmit("Deleted cloud album") }
        }
    }

    private suspend fun syncCloudStatsToProfile() {
        val allCloud = (cloudMediaState.value as? CloudState.Success)?.data
        if (allCloud != null) {
            val count = allCloud.size.toLong()
            val bytes = allCloud.sumOf { it.fileSizeBytes }
            cloudRepo.updateBackupStats(currentUserId, count, bytes)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private companion object {
        const val TAG = "GalleryViewModel"
        const val STOP_TIMEOUT_MS = 5000L
        const val MAX_AUTO_BACKUP_PER_SCAN = 5
    }
}
