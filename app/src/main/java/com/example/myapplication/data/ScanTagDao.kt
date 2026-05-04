package com.example.myapplication.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanTagDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(crossRef: ScanTagCrossRef)

    /** All cross-refs — used to build the in-memory scan→tags map. */
    @Query("SELECT * FROM scan_tag_cross_ref")
    fun getAll(): Flow<List<ScanTagCrossRef>>

    /** Scan IDs that have at least one of the given tag IDs. */
    @Query("SELECT DISTINCT scanId FROM scan_tag_cross_ref WHERE tagId IN (:tagIds)")
    suspend fun scanIdsForTags(tagIds: List<Long>): List<Long>

    /** Tag IDs linked to a specific scan (for pre-populating compose screen). */
    @Query("SELECT tagId FROM scan_tag_cross_ref WHERE scanId = :scanId")
    suspend fun tagIdsForScan(scanId: Long): List<Long>
}
