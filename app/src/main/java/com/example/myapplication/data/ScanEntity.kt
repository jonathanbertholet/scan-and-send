package com.example.myapplication.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scans",
    indices = [Index(value = ["createdAt"])]
)
data class ScanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val createdAt: Long,
    val displayName: String,
    val fileName: String,
    val pageCount: Int? = null,
    val lastRecipientEmail: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val ocrText: String? = null
)
