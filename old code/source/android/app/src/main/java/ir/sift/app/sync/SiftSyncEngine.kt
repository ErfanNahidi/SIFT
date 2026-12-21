package ir.sift.app.sync

import android.content.Context
import ir.sift.app.BuildConfig
import ir.sift.app.data.SiftDatabase
import ir.sift.app.data.SiftRecord
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.GZIPInputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class SiftSyncResult(
    val addedCount: Int,
    val fetchedCount: Int,
    val datasetVersion: Int,
    val addedRecords: List<SiftRecord> = emptyList()
)

private data class SnapshotResponse(
    val body: String,
    val etag: String?,
    val notModified: Boolean
)

object SiftSyncEngine {
    private const val PREFERENCES = "sift_sync_state"
    private const val SNAPSHOT_ETAG = "snapshot_etag"
    private const val LAST_DATASET_VERSION = "github_dataset_version"
    private const val PERSIAN_TRANSLATIONS_ETAG = "persian_translations_etag"
    private const val DATABASE_BATCH_SIZE = 900
    private const val HISTORICAL_CACHE_LIMIT = 250
    private const val MAX_JSON_RESPONSE_BYTES = 32 * 1024 * 1024
    private const val DATASET_URL = "https://raw.githubusercontent.com/ErfanNahidi/SIFT-Database/develop/snapshots/latest.json"
    private const val PERSIAN_TRANSLATIONS_URL = "https://raw.githubusercontent.com/ErfanNahidi/SIFT-Database/develop/translations/fa/latest.json"
    private val syncMutex = Mutex()

    suspend fun sync(context: Context): SiftSyncResult = syncMutex.withLock {
        withContext(Dispatchers.IO) { syncBlocking(context.applicationContext) }
    }

    suspend fun searchHistorical(context: Context, query: String, severity: String, sourceId: String,
        minimumCvss: Float, affectedProduct: String, year: Int, month: Int, day: Int,
        publishedAfter: String): List<SiftRecord> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val preferences = app.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            val cache = File(app.cacheDir, "sift_historical_snapshot.json.gz")
            val savedEtag = preferences.getString(SNAPSHOT_ETAG, null)
            val cachedBody = if (cache.exists() && cache.length() > 0) {
                try { GZIPInputStream(FileInputStream(cache)).bufferedReader(Charsets.UTF_8).use { it.readText() } }
                catch (_: Exception) { null }
            } else null
            val body = if (cachedBody == null) fetchAndCacheSnapshot(cache, preferences, savedEtag)
                else refreshSnapshotCache(cache, preferences, savedEtag) ?: cachedBody
            val cutoff = recentCutoff()
            val records = JSONObject(body).optJSONArray("records") ?: return@withContext emptyList()
            val normalizedQuery = query.trim().lowercase()
            val found = ArrayList<SiftRecord>()
            for (index in 0 until records.length()) {
                val envelope = records.optJSONObject(index) ?: continue
                val published = envelope.optString("published_at", "")
                if (envelope.optJSONArray("source_ids")?.optString(0) == "synthetic-fixture") continue
                if (published >= cutoff) continue
                val record = envelope.toSiftRecord() ?: continue
                if (normalizedQuery.isNotBlank() && listOf(record.id, record.title, record.description, record.sourceId, record.publishedAt, record.affectedProducts).none { it.contains(normalizedQuery, true) }) continue
                if (severity.isNotBlank() && record.severity != severity) continue
                if (sourceId.isNotBlank() && !record.sourceId.contains(sourceId, true)) continue
                if (minimumCvss > 0f && (record.cvss ?: -1f) < minimumCvss) continue
                if (affectedProduct.isNotBlank() && !record.affectedProducts.contains(affectedProduct, true)) continue
                if (year > 0 && record.publishedYear != year || month > 0 && record.publishedMonth != month || day > 0 && record.publishedDay != day) continue
                if (publishedAfter.isNotBlank() && published < publishedAfter) continue
                found.add(record.copy(isHistoricalCache = true, cachedAt = java.time.Instant.now().toString()))
            }
            val dao = SiftDatabase.get(app).siftDao()
            val existing = dao.getRecordsByIds(found.map { it.id }).associateBy { it.id }
            val merged = found.sortedByDescending { it.publishedAt }.take(HISTORICAL_CACHE_LIMIT).map { incoming ->
                val old = existing[incoming.id]
                incoming.copy(bookmarked = old?.bookmarked ?: false, isRead = old?.isRead ?: false,
                    titleFa = old?.titleFa, descriptionFa = old?.descriptionFa)
            }
            dao.upsertAll(merged)
            val excess = (dao.historicalCacheCount() - HISTORICAL_CACHE_LIMIT).coerceAtLeast(0)
            if (excess > 0) dao.deleteRecordsByIds(dao.oldestHistoricalCacheIds(excess))
            merged
        }
    }

    private fun fetchAndCacheSnapshot(cache: File, preferences: android.content.SharedPreferences, etag: String?): String {
        var response = getSnapshotResponse(DATASET_URL, etag)
        if (response.notModified) response = getSnapshotResponse(DATASET_URL, null)
        if (response.notModified) throw IOException("GitHub returned no historical snapshot")
        val temp = File(cache.parentFile, cache.name + ".tmp")
        GZIPOutputStream(FileOutputStream(temp)).bufferedWriter(Charsets.UTF_8).use { it.write(response.body) }
        if (!temp.renameTo(cache)) { temp.copyTo(cache, overwrite = true); temp.delete() }
        preferences.edit().apply { response.etag?.let { putString(SNAPSHOT_ETAG, it) } }.apply()
        return response.body
    }

    private fun refreshSnapshotCache(cache: File, preferences: android.content.SharedPreferences, etag: String?): String? {
        val response = getSnapshotResponse(DATASET_URL, etag)
        if (response.notModified) return null
        val temp = File(cache.parentFile, cache.name + ".tmp")
        GZIPOutputStream(FileOutputStream(temp)).bufferedWriter(Charsets.UTF_8).use { it.write(response.body) }
        if (!temp.renameTo(cache)) { temp.copyTo(cache, overwrite = true); temp.delete() }
        preferences.edit().apply { response.etag?.let { putString(SNAPSHOT_ETAG, it) } }.apply()
        return response.body
    }

    private fun recentCutoff(): String = java.time.LocalDate.now(java.time.ZoneOffset.UTC).minusDays(30).toString()

    private suspend fun syncBlocking(context: Context): SiftSyncResult {
        val database = SiftDatabase.get(context)
        val dao = database.siftDao()
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val savedDatasetVersion = preferences.getInt(LAST_DATASET_VERSION, -1)
        val snapshotResponse = getSnapshotResponse(DATASET_URL, preferences.getString(SNAPSHOT_ETAG, null))
        if (snapshotResponse.notModified) {
            dao.pruneOldUnbookmarkedRecords(recentCutoff())
            dao.deleteSyntheticRecords()
            syncPersianTranslations(context, dao)
            return SiftSyncResult(0, 0, savedDatasetVersion)
        }
        val snapshot = JSONObject(snapshotResponse.body)
        val datasetVersion = snapshot.optInt("dataset_version", 0)
        if (datasetVersion > 0 && savedDatasetVersion == datasetVersion) {
            dao.pruneOldUnbookmarkedRecords(recentCutoff())
            dao.deleteSyntheticRecords()
            snapshotResponse.etag?.let { preferences.edit().putString(SNAPSHOT_ETAG, it).apply() }
            syncPersianTranslations(context, dao)
            return SiftSyncResult(0, 0, datasetVersion)
        }

        val remoteRecords = snapshot.optJSONArray("records")
            ?: throw IOException("GitHub dataset snapshot has no records array")
        val cutoff = recentCutoff()
        val mapped = ArrayList<SiftRecord>(remoteRecords.length())
        for (index in 0 until remoteRecords.length()) {
            val envelope = remoteRecords.getJSONObject(index)
            if (envelope.optJSONArray("source_ids")?.optString(0) == "synthetic-fixture") continue
            envelope.toSiftRecord()?.takeIf { it.publishedAt >= cutoff }?.let(mapped::add)
        }

        var addedCount = 0
        val addedRecords = mutableListOf<SiftRecord>()
        database.withTransaction {
            for (batch in mapped.chunked(DATABASE_BATCH_SIZE)) {
                val existing = dao.getRecordsByIds(batch.map { it.id }).associateBy { it.id }
                val merged = batch.map { incoming ->
                    val old = existing[incoming.id]
                    if (old == null) {
                        addedCount++
                        addedRecords.add(incoming)
                    }
                    incoming.copy(
                        bookmarked = old?.bookmarked ?: false,
                        isRead = old?.isRead ?: false,
                        isHistoricalCache = false,
                        cachedAt = null
                    )
                }
                dao.upsertAll(merged)
            }
            val retainedIds = mapped.mapTo(HashSet()) { it.id }
            val staleIds = dao.getRecentUnbookmarkedIds(cutoff).filterNot(retainedIds::contains)
            for (batch in staleIds.chunked(DATABASE_BATCH_SIZE)) {
                dao.deleteRecordsByIds(batch)
            }
            dao.deleteSyntheticRecords()
            dao.pruneOldUnbookmarkedRecords(cutoff)
        }
        preferences.edit()
            .putInt(LAST_DATASET_VERSION, datasetVersion)
            .apply {
                snapshotResponse.etag?.let { putString(SNAPSHOT_ETAG, it) }
            }.apply()
        syncPersianTranslations(context, dao)
        return SiftSyncResult(
            addedCount = addedCount,
            fetchedCount = mapped.size,
            datasetVersion = datasetVersion,
            addedRecords = addedRecords
        )
    }

    private suspend fun syncPersianTranslations(context: Context, dao: ir.sift.app.data.SiftDao) {
        if (context.getSharedPreferences("sift_preferences", Context.MODE_PRIVATE)
                .getString("app_language", "") != "fa") return
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val response = getSnapshotResponse(
            PERSIAN_TRANSLATIONS_URL,
            preferences.getString(PERSIAN_TRANSLATIONS_ETAG, null)
        )
        if (response.notModified) return
        val payload = JSONObject(response.body)
        val translations = payload.optJSONArray("translations") ?: return
        for (index in 0 until translations.length()) {
            val item = translations.optJSONObject(index) ?: continue
            val id = item.optString("record_id").takeIf { it.isNotBlank() } ?: continue
            val title = item.optString("title").takeIf { it.isNotBlank() } ?: continue
            val description = item.optString("description").takeIf { it.isNotBlank() } ?: continue
            dao.updatePersianTranslation(id, title, description)
        }
        response.etag?.let { etag ->
            preferences.edit().putString(PERSIAN_TRANSLATIONS_ETAG, etag).apply()
        }
    }

    private fun JSONObject.toSiftRecord(): SiftRecord? {
        val id = optString("record_id").takeIf { it.isNotBlank() } ?: return null
        val data = optJSONObject("data") ?: return null
        val severity = data.optString("severity", "unknown").lowercase().let {
            if (it == "none") "unknown" else it
        }
        val sources = optJSONArray("source_ids")
        val sourceId = sources?.optString(0)?.takeIf { it.isNotBlank() } ?: "unknown"
        val cvss = data.opt("cvss") as? Number
        val affectedProducts = data.optJSONArray("affected_products")?.let { array ->
            (0 until array.length()).joinToString("\n") { index -> array.optString(index) }
        }.orEmpty()
        val publishedAt = optString("published_at", "")
        val publishedDate = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(publishedAt)
        return SiftRecord(
            id = id,
            title = data.optString("title", id).ifBlank { id },
            description = data.optString("description", ""),
            severity = severity,
            sourceId = sourceId,
            cvss = cvss?.toFloat(),
            affectedProducts = affectedProducts,
            affectedVersionsJson = data.optJSONArray("affected_versions")?.toString() ?: "[]",
            patchInfoJson = data.optJSONObject("patch_info")?.toString() ?: "{}",
            publishedAt = publishedAt,
            publishedYear = publishedDate?.groupValues?.get(1)?.toIntOrNull() ?: 0,
            publishedMonth = publishedDate?.groupValues?.get(2)?.toIntOrNull()?.takeIf { it in 1..12 } ?: 0,
            publishedDay = publishedDate?.groupValues?.get(3)?.toIntOrNull()?.takeIf { it in 1..31 } ?: 0,
            updatedAt = optString("updated_at", ""),
            isSynthetic = false
        )
    }

    private fun getSnapshotResponse(url: String, savedEtag: String?): SnapshotResponse {
        val endpoint = URL(url)
        if (!endpoint.protocol.equals("https", ignoreCase = true)) {
            throw IOException("SIFT dataset must use HTTPS")
        }
        val connection = endpoint.openConnection() as? HttpsURLConnection
            ?: throw IOException("SIFT dataset connection is not HTTPS")
        connection.connectTimeout = 12_000
        connection.readTimeout = 20_000
        connection.requestMethod = "GET"
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "SIFT-Android/${BuildConfig.VERSION_NAME}")
        if (!savedEtag.isNullOrBlank()) connection.setRequestProperty("If-None-Match", savedEtag)
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED) {
                return SnapshotResponse("", connection.getHeaderField("ETag") ?: savedEtag, true)
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw IOException("SIFT dataset returned HTTP $status")
            }
            if (connection.contentLengthLong > MAX_JSON_RESPONSE_BYTES) {
                throw IOException("SIFT dataset response exceeds the size limit")
            }
            val body = connection.inputStream.use(::readBoundedResponse)
            return SnapshotResponse(body, connection.getHeaderField("ETag"), false)
        } finally {
            connection.disconnect()
        }
    }

    private fun getJson(url: String): JSONObject {
        val endpoint = URL(url)
        if (!endpoint.protocol.equals("https", ignoreCase = true)) {
            throw IOException("SIFT API must use HTTPS")
        }
        val connection = endpoint.openConnection() as? HttpsURLConnection
            ?: throw IOException("SIFT API connection is not HTTPS")
        connection.connectTimeout = 12_000
        connection.readTimeout = 20_000
        connection.requestMethod = "GET"
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "SIFT-Android/${BuildConfig.VERSION_NAME}")
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                throw IOException("SIFT dataset returned HTTP $status")
            }
            if (connection.contentLengthLong > MAX_JSON_RESPONSE_BYTES) {
                throw IOException("SIFT dataset response exceeds the size limit")
            }
            val body = connection.inputStream.use(::readBoundedResponse)
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBoundedResponse(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalBytes = 0
        while (true) {
            val bytesRead = input.read(buffer)
            if (bytesRead == -1) break
            totalBytes += bytesRead
            if (totalBytes > MAX_JSON_RESPONSE_BYTES) {
                throw IOException("SIFT dataset response exceeds the size limit")
            }
            output.write(buffer, 0, bytesRead)
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }
}
