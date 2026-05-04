package com.example.myapplication.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recipients",
    indices = [Index(value = ["email"], unique = true)]
)
data class RecipientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val email: String,
    // Updated every time this recipient is used — drives recency sorting
    val lastUsedAt: Long
)
