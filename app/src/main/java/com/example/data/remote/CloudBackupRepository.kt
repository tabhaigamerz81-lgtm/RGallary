package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfileRemote?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfileRemote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudMedia(userId: String): Flow<List<MediaBackupItemRemote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/mediaItems"
        emitAll(
            db.collection("users").document(userId).collection("mediaItems")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MediaBackupItemRemote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAlbums(userId: String): Flow<List<MediaAlbumRemote>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/albums"
        emitAll(
            db.collection("users").document(userId).collection("albums")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MediaAlbumRemote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            val email = (user.email ?: "signed-in-user@gmail.com").take(200).ifBlank { "user@gmail.com" }
            val displayName = (user.displayName ?: email.substringBefore("@")).take(100).ifBlank { "Gallery Owner" }
            val photoUrl = user.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "autoBackupEnabled" to true,
                    "totalBackedUpCount" to 0L,
                    "totalBackedUpBytes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "email" to email,
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (photoUrl != null) {
                    updates["photoUrl"] = photoUrl
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setAutoBackupEnabled(userId: String, enabled: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "autoBackupEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBackupStats(userId: String, count: Long, totalBytes: Long): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "totalBackedUpCount" to count.coerceIn(0L, 100000L),
                        "totalBackedUpBytes" to totalBytes.coerceIn(0L, 1099511627776L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun backupMediaItem(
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
        previewBase64: String?
    ): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
            val existingDoc = docRef.get().await()

            val safeThumb = thumbnailBase64?.takeIf { it.length <= 220000 }
            val safePreview = previewBase64?.takeIf { it.length <= 500000 }
            val safeTitle = title.trim().take(160).ifBlank { "Untitled Media" }
            val safeAlbum = albumName.trim().take(80).ifBlank { "Camera Roll" }
            val safeType = if (mediaType == "VIDEO") "VIDEO" else "IMAGE"

            if (!existingDoc.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "localItemId" to safeId.take(128),
                    "title" to safeTitle,
                    "mediaType" to safeType,
                    "mimeType" to mimeType.take(80).ifBlank { "image/jpeg" },
                    "albumName" to safeAlbum,
                    "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 10737418240L),
                    "width" to width.toLong().coerceIn(0L, 32768L),
                    "height" to height.toLong().coerceIn(0L, 32768L),
                    "durationMs" to durationMs.coerceIn(0L, 86400000L),
                    "favorite" to favorite,
                    "deviceOrigin" to deviceOrigin.take(60).ifBlank { "Mobile" },
                    "localFileName" to localFileName.take(160).ifBlank { "$safeId.jpg" },
                    "thumbnailBase64" to safeThumb,
                    "previewBase64" to safePreview,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "backedUpAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "title" to safeTitle,
                    "albumName" to safeAlbum,
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "backedUpAt" to FieldValue.serverTimestamp()
                )
                if (safeThumb != null) updates["thumbnailBase64"] = safeThumb
                if (safePreview != null) updates["previewBase64"] = safePreview
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCloudMediaMetadata(
        userId: String,
        itemId: String,
        title: String,
        albumName: String,
        favorite: Boolean
    ): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
            docRef.update(
                mapOf(
                    "title" to title.trim().take(160).ifBlank { "Untitled Media" },
                    "albumName" to albumName.trim().take(80).ifBlank { "Camera Roll" },
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMediaItem(userId: String, itemId: String): Result<Unit> {
        val safeId = sanitizeDocId(itemId)
        val path = "users/$userId/mediaItems/$safeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .collection("mediaItems").document(safeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createAlbum(userId: String, name: String, description: String?): Result<Unit> {
        val albumId = "alb_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "users/$userId/albums/$albumId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Album name cannot be empty" }
            val cleanDesc = description?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to cleanDesc,
                "itemCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(uid)
                .collection("albums").document(albumId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlbum(userId: String, albumId: String): Result<Unit> {
        val safeId = sanitizeDocId(albumId)
        val path = "users/$userId/albums/$safeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid)
                .collection("albums").document(safeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val filtered = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return filtered.take(128).ifBlank { "doc_${System.currentTimeMillis()}" }
    }
}
