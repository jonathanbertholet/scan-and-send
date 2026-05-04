package com.example.myapplication.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanRecipientDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(crossRef: ScanRecipientCrossRef)

    /** All cross-refs — used to build the in-memory scan→recipients map. */
    @Query("SELECT * FROM scan_recipient_cross_ref")
    fun getAll(): Flow<List<ScanRecipientCrossRef>>

    /** Recipient IDs linked to a specific scan (for pre-populating compose screen). */
    @Query("SELECT recipientId FROM scan_recipient_cross_ref WHERE scanId = :scanId")
    suspend fun recipientIdsForScan(scanId: Long): List<Long>
}
