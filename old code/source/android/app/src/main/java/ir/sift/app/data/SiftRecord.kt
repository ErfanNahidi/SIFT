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
        Index(value = ["updatedAt"]),
        Index(value = ["publishedYear", "publishedMonth", "publishedDay"])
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
    @ColumnInfo(defaultValue = "0") val publishedYear: Int = 0,
    @ColumnInfo(defaultValue = "0") val publishedMonth: Int = 0,
    @ColumnInfo(defaultValue = "0") val publishedDay: Int = 0,
    val updatedAt: String,
    val isSynthetic: Boolean,
    val bookmarked: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val isRead: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isHistoricalCache: Boolean = false,
    val cachedAt: String? = null,
    val titleFa: String? = null,
    val descriptionFa: String? = null,
    @ColumnInfo(defaultValue = "'[]'")
    val affectedVersionsJson: String = "[]",
    @ColumnInfo(defaultValue = "'{}'")
    val patchInfoJson: String = "{}"
)
