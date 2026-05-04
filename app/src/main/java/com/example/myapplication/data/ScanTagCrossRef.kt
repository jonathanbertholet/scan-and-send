package com.example.myapplication.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Junction table linking scans to the tags they were sent with.
 * Enables "filter scans by tag" on the home screen.
 */
@Entity(
    tableName = "scan_tag_cross_ref",
    primaryKeys = ["scanId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = ScanEntity::class,
            parentColumns = ["id"],
            childColumns = ["scanId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tagId")]
)
data class ScanTagCrossRef(
    val scanId: Long,
    val tagId: Long
)
