package ir.sift.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(
    tableName = "sift_records",
    indices = [
        Index(value = ["bookmarked"]),
        Index(value = ["isRead"]),
        Index(value = ["severity"]),
        Index(value = ["updatedAt"])
    ]
)
data class SiftRecord(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val severity: String,
    val sourceId: String,
    val cvss: Float? = null,
    val affectedProducts: String = "",
    val publishedAt: String,
    val updatedAt: String,
    val isSynthetic: Boolean,
    val bookmarked: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isRead: Boolean = false,
    val titleFa: String? = null,
    val descriptionFa: String? = null,
    @ColumnInfo(defaultValue = "'[]'")
    val affectedVersionsJson: String = "[]",
    @ColumnInfo(defaultValue = "'{}'")
    val patchInfoJson: String = "{}"
)
