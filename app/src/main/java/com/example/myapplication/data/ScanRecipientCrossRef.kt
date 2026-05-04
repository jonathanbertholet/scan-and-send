package com.example.myapplication.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Junction table linking scans to the recipients they were sent to.
 * Enables displaying recipients on scan cards in the home screen.
 */
@Entity(
    tableName = "scan_recipient_cross_ref",
    primaryKeys = ["scanId", "recipientId"],
    foreignKeys = [
        ForeignKey(
            entity = ScanEntity::class,
            parentColumns = ["id"],
            childColumns = ["scanId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RecipientEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("recipientId")]
)
data class ScanRecipientCrossRef(
    val scanId: Long,
    val recipientId: Long
)
