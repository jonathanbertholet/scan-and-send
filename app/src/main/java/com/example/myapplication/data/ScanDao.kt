package com.example.myapplication.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {

    @Query("SELECT * FROM scans ORDER BY createdAt DESC")
    fun getAll(): Flow<List<ScanEntity>>

    /** Observe a single scan by ID — re-emits whenever the row changes (e.g. OCR text arrives). */
    @Query("SELECT * FROM scans WHERE id = :id LIMIT 1")
    fun getById(id: Long): Flow<ScanEntity?>

    @Insert
    suspend fun insert(scan: ScanEntity): Long

    @Query("DELETE FROM scans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE scans SET displayName = :name WHERE id = :id")
    suspend fun updateDisplayName(id: Long, name: String)

    /** Back-fill latitude & longitude after the scan is already saved. */
    @Query("UPDATE scans SET latitude = :lat, longitude = :lng WHERE id = :id")
    suspend fun updateLocation(id: Long, lat: Double, lng: Double)

    /** Back-fill OCR text after background extraction completes. */
    @Query("UPDATE scans SET ocrText = :text WHERE id = :id")
    suspend fun updateOcrText(id: Long, text: String)

    /** Scans that have a captured GPS location (for the map view). */
    @Query("SELECT * FROM scans WHERE latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY createdAt DESC")
    fun getWithLocation(): Flow<List<ScanEntity>>
}
