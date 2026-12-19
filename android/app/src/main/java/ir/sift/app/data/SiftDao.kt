package ir.sift.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.Flow

@Dao
interface SiftDao {
    @Query(
        """
        SELECT * FROM sift_records
        WHERE (:includeHistorical = 1 OR :bookmarksOnly = 1 OR (isHistoricalCache = 0 AND publishedAt >= :recentCutoff))
        AND (:query = '' OR
            instr(lower(id), lower(:query)) > 0 OR
            instr(lower(title), lower(:query)) > 0 OR
            instr(lower(coalesce(titleFa, '')), lower(:query)) > 0 OR
            instr(lower(description), lower(:query)) > 0 OR
            instr(lower(publishedAt), lower(:query)) > 0 OR
            CAST(publishedYear AS TEXT) = :query OR
            printf('%02d', publishedMonth) = :query OR
            printf('%02d', publishedDay) = :query OR
            instr(lower(sourceId), lower(:query)) > 0)
        AND (:severity = '' OR severity = :severity)
        AND (:sourceId = '' OR sourceId = :sourceId)
        AND (:minimumCvss = 0.0 OR cvss IS NOT NULL AND cvss >= :minimumCvss)
        AND (:affectedProduct = '' OR instr(lower(affectedProducts), lower(:affectedProduct)) > 0)
        AND (
            lower(severity) NOT IN ('critical', 'high', 'medium', 'low', 'unknown')
            OR (lower(severity) = 'critical' AND :showCritical = 1)
            OR (lower(severity) = 'high' AND :showHigh = 1)
            OR (lower(severity) = 'medium' AND :showMedium = 1)
            OR (lower(severity) = 'low' AND :showLow = 1)
            OR (lower(severity) = 'unknown' AND :showUnknown = 1)
        )
        AND (:bookmarksOnly = 0 OR bookmarked = 1)
        AND (:unreadOnly = 0 OR isRead = 0)
        AND (:publishedYear = 0 OR publishedYear = :publishedYear)
        AND (:publishedMonth = 0 OR publishedMonth = :publishedMonth)
        AND (:publishedDay = 0 OR publishedDay = :publishedDay)
        AND (:publishedAfter = '' OR publishedAt >= :publishedAfter)
        ORDER BY updatedAt DESC, id ASC
        """
    )
    fun observeRecords(
        query: String,
        severity: String,
        sourceId: String = "",
        minimumCvss: Float = 0f,
        affectedProduct: String = "",
        showCritical: Boolean = true,
        showHigh: Boolean = true,
        showMedium: Boolean = true,
        showLow: Boolean = true,
        showUnknown: Boolean = true,
        bookmarksOnly: Boolean = false,
        unreadOnly: Boolean = false,
        publishedYear: Int = 0,
        publishedMonth: Int = 0,
        publishedDay: Int = 0,
        publishedAfter: String = "",
        recentCutoff: String,
        includeHistorical: Boolean = false
    ): PagingSource<Int, SiftRecord>

    @Query("SELECT * FROM sift_records WHERE id = :id LIMIT 1")
    fun observeRecord(id: String): Flow<SiftRecord?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<SiftRecord>)

    @Query("UPDATE sift_records SET titleFa = :title, descriptionFa = :description WHERE id = :id")
    suspend fun updatePersianTranslation(id: String, title: String, description: String): Int

    @Query("SELECT * FROM sift_records WHERE id IN (:ids)")
    suspend fun getRecordsByIds(ids: List<String>): List<SiftRecord>

    @Query("DELETE FROM sift_records WHERE isSynthetic = 1")
    suspend fun deleteSyntheticRecords(): Int

    @Query("SELECT id FROM sift_records WHERE isSynthetic = 0 AND isHistoricalCache = 0 AND bookmarked = 0 AND publishedAt >= :cutoff")
    suspend fun getRecentUnbookmarkedIds(cutoff: String): List<String>

    @Query("DELETE FROM sift_records WHERE isSynthetic = 0 AND isHistoricalCache = 0 AND bookmarked = 0 AND publishedAt < :cutoff")
    suspend fun pruneOldUnbookmarkedRecords(cutoff: String): Int

    @Query("SELECT id FROM sift_records WHERE isHistoricalCache = 1 AND bookmarked = 0 ORDER BY cachedAt ASC LIMIT :count")
    suspend fun oldestHistoricalCacheIds(count: Int): List<String>

    @Query("SELECT COUNT(*) FROM sift_records WHERE isHistoricalCache = 1 AND bookmarked = 0")
    suspend fun historicalCacheCount(): Int

    @Query("DELETE FROM sift_records WHERE id IN (:ids)")
    suspend fun deleteRecordsByIds(ids: List<String>): Int

    @Query("UPDATE sift_records SET bookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean): Int

    @Query("UPDATE sift_records SET isRead = :isRead WHERE id = :id")
    suspend fun setRead(id: String, isRead: Boolean): Int

    @Query("SELECT COUNT(*) FROM sift_records")
    suspend fun count(): Int
}
