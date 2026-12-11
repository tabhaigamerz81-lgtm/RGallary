package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalMediaDao {
    @Query("SELECT * FROM local_media WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeMediaForUser(userId: String): Flow<List<LocalMediaEntity>>

    @Query("SELECT id FROM local_media WHERE userId = :userId")
    suspend fun getAllIdsForUser(userId: String): List<String>

    @Query("SELECT * FROM local_media WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getById(userId: String, id: String): LocalMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalMediaEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIfAbsent(entities: List<LocalMediaEntity>)

    @Query("UPDATE local_media SET backedUp = :backedUp, lastSyncedAtMillis = :syncedAtMillis WHERE id = :id AND userId = :userId")
    suspend fun updateBackupStatus(userId: String, id: String, backedUp: Boolean, syncedAtMillis: Long?)

    @Query("UPDATE local_media SET title = :title, albumName = :albumName, favorite = :favorite WHERE id = :id AND userId = :userId")
    suspend fun updateMetadata(userId: String, id: String, title: String, albumName: String, favorite: Boolean)

    @Query("DELETE FROM local_media WHERE id = :id AND userId = :userId")
    suspend fun deleteById(userId: String, id: String)

    @Query("SELECT mediaId FROM ignored_scans WHERE userId = :userId")
    suspend fun getIgnoredScanIds(userId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addIgnoredScan(entry: IgnoredScanEntity)

    @Query("DELETE FROM ignored_scans WHERE userId = :userId")
    suspend fun clearIgnoredScans(userId: String)
}
