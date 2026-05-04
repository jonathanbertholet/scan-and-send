package com.example.myapplication.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipientDao {

    /** All recipients ordered by most recently used first. */
    @Query("SELECT * FROM recipients ORDER BY lastUsedAt DESC")
    fun getAll(): Flow<List<RecipientEntity>>

    /** Insert or update (on email conflict, refresh the timestamp). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipient: RecipientEntity)

    @Query("SELECT * FROM recipients WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): RecipientEntity?

    @Query("SELECT * FROM recipients WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RecipientEntity?

    @Query("DELETE FROM recipients WHERE id = :id")
    suspend fun deleteById(id: Long)
}
