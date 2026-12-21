package ir.sift.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.sift.app.BuildConfig
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import ir.sift.app.data.SiftDatabase
import ir.sift.app.data.SiftRecord
import ir.sift.app.notifications.SiftNotifications
import ir.sift.app.sync.SiftSyncEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException
import java.net.URL

class SiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = SiftDatabase.get(application).siftDao()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _severity = MutableStateFlow("")
    val severity: StateFlow<String> = _severity.asStateFlow()

    private val _sourceId = MutableStateFlow("")
    val sourceId: StateFlow<String> = _sourceId.asStateFlow()

    private val _minimumCvss = MutableStateFlow(0f)
    val minimumCvss: StateFlow<Float> = _minimumCvss.asStateFlow()

    private val _affectedProduct = MutableStateFlow("")
    val affectedProduct: StateFlow<String> = _affectedProduct.asStateFlow()
    private val _publishedYear = MutableStateFlow("")
    val publishedYear: StateFlow<String> = _publishedYear.asStateFlow()
    private val _publishedMonth = MutableStateFlow("")
    val publishedMonth: StateFlow<String> = _publishedMonth.asStateFlow()
    private val _publishedDay = MutableStateFlow("")
    val publishedDay: StateFlow<String> = _publishedDay.asStateFlow()
    private val _publishedAfter = MutableStateFlow("")
    val publishedAfter: StateFlow<String> = _publishedAfter.asStateFlow()
    private val _historicalSearchRunning = MutableStateFlow(false)
    val historicalSearchRunning: StateFlow<Boolean> = _historicalSearchRunning.asStateFlow()
    private var historicalSearchJob: Job? = null

    private val presetPreferences = application.getSharedPreferences("sift_preferences", android.content.Context.MODE_PRIVATE)
    private val severityOptions = setOf("critical", "high", "medium", "low", "unknown")
    private val _visibleSeverities = MutableStateFlow(
        presetPreferences.getStringSet("visible_severities", severityOptions)
            ?.toSet()
            ?.intersect(severityOptions)
            ?: severityOptions
    )
    val visibleSeverities: StateFlow<Set<String>> = _visibleSeverities.asStateFlow()
    private val _notificationKeywords = MutableStateFlow(
        presetPreferences.getString("notification_keywords", "").orEmpty()
    )
    val notificationKeywords: StateFlow<String> = _notificationKeywords.asStateFlow()
    private val _filterPresets = MutableStateFlow(loadFilterPresets())
    val filterPresets: StateFlow<List<FilterPreset>> = _filterPresets.asStateFlow()

    private val _bookmarksOnly = MutableStateFlow(false)
    private val _unreadOnly = MutableStateFlow(false)
    private val _selectedRecordId = MutableStateFlow<String?>(null)

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val selectedRecordId: StateFlow<String?> = _selectedRecordId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val records: Flow<PagingData<SiftRecord>> = combine(
        combine(_query, _severity, _sourceId) { query, severity, sourceId ->
            Triple(query, severity, sourceId)
        },
        combine(
            combine(_minimumCvss, _affectedProduct, _publishedYear, _publishedMonth, _publishedDay) { minimumCvss, affectedProduct, year, month, day ->
                FilterDates(minimumCvss, affectedProduct, year.toIntOrNull()?.takeIf { it in 1900..9999 } ?: 0,
                    month.toIntOrNull()?.takeIf { it in 1..12 } ?: 0, day.toIntOrNull()?.takeIf { it in 1..31 } ?: 0, "")
            },
            _publishedAfter
        ) { dateFilters, after -> dateFilters.copy(after = after) },
        combine(_bookmarksOnly, _unreadOnly, _visibleSeverities) { bookmarksOnly, unreadOnly, visibleSeverities ->
            RecordModes(bookmarksOnly, unreadOnly, visibleSeverities)
        }
    ) { base, range, modes ->
        RecordFilter(
            base.first.trim(),
            base.second,
            base.third,
            range.minimumCvss,
            range.affectedProduct,
            range.year,
            range.month,
            range.day,
            range.after,
            modes.bookmarksOnly,
            modes.unreadOnly,
            "critical" in modes.visibleSeverities,
            "high" in modes.visibleSeverities,
            "medium" in modes.visibleSeverities,
            "low" in modes.visibleSeverities,
            "unknown" in modes.visibleSeverities
        )
    }.flatMapLatest { filter ->
        val cutoff = java.time.LocalDate.now(java.time.ZoneOffset.UTC).minusDays(30).toString()
        val needsHistorical = filter.query.isNotBlank() || filter.after.isNotBlank() || filter.publishedYear > 0 || filter.publishedMonth > 0 || filter.publishedDay > 0
        historicalSearchJob?.cancel()
        if (needsHistorical) {
            historicalSearchJob = viewModelScope.launch {
                delay(700)
                _historicalSearchRunning.value = true
                try { SiftSyncEngine.searchHistorical(getApplication(), filter.query, filter.severity, filter.sourceId, filter.minimumCvss, filter.affectedProduct, filter.publishedYear, filter.publishedMonth, filter.publishedDay, filter.after) }
                catch (_: Exception) { }
                finally { _historicalSearchRunning.value = false }
            }
        } else _historicalSearchRunning.value = false
        Pager(
            config = PagingConfig(
                pageSize = 40,
                enablePlaceholders = false,
                maxSize = 200
            )
        ) {
            dao.observeRecords(
                query = filter.query,
                severity = filter.severity,
                sourceId = filter.sourceId,
                minimumCvss = filter.minimumCvss,
                affectedProduct = filter.affectedProduct,
                publishedYear = filter.publishedYear,
                publishedMonth = filter.publishedMonth,
                publishedDay = filter.publishedDay,
                publishedAfter = filter.after,
                recentCutoff = cutoff,
                includeHistorical = needsHistorical,
                showCritical = filter.showCritical,
                showHigh = filter.showHigh,
                showMedium = filter.showMedium,
                showLow = filter.showLow,
                showUnknown = filter.showUnknown,
                bookmarksOnly = filter.bookmarksOnly,
                unreadOnly = filter.unreadOnly
            )
        }.flow
    }
        .cachedIn(viewModelScope)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedRecord: StateFlow<SiftRecord?> = _selectedRecordId
        .flatMapLatest { id ->
            if (id == null) flowOf(null) else dao.observeRecord(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(value: String) {
        _query.value = value.toAsciiDigits()
    }

    fun setSeverity(value: String) {
        _severity.value = value
    }

    fun setSourceId(value: String) {
        _sourceId.value = value
    }

    fun setMinimumCvss(value: Float) {
        _minimumCvss.value = value
    }

    fun setAffectedProduct(value: String) {
        _affectedProduct.value = value
    }

    fun setPublishedYear(value: String) { _publishedYear.value = value.toAsciiDigits().filter(Char::isDigit).take(4) }
    fun setPublishedMonth(value: String) { _publishedMonth.value = value.toAsciiDigits().filter(Char::isDigit).take(2) }
    fun setPublishedDay(value: String) { _publishedDay.value = value.toAsciiDigits().filter(Char::isDigit).take(2) }
    fun setPublishedAfter(value: String) { _publishedAfter.value = value.toAsciiDigits().filter { it.isDigit() || it == '-' }.take(10) }

    fun setSeverityVisible(severity: String, visible: Boolean) {
        if (severity !in severityOptions) return
        val updated = _visibleSeverities.value.toMutableSet().apply {
            if (visible) add(severity) else remove(severity)
        }
        _visibleSeverities.value = updated
        presetPreferences.edit().putStringSet("visible_severities", updated).apply()
    }

    fun setNotificationKeywords(value: String) {
        _notificationKeywords.value = value
        presetPreferences.edit().putString("notification_keywords", value).apply()
    }

    fun saveFilterPreset(name: String) {
        val normalizedName = name.trim()
        if (normalizedName.isBlank()) return
        val preset = FilterPreset(
            name = normalizedName,
            severity = _severity.value,
            sourceId = _sourceId.value,
            minimumCvss = _minimumCvss.value,
            affectedProduct = _affectedProduct.value,
            publishedYear = _publishedYear.value,
            publishedMonth = _publishedMonth.value,
            publishedDay = _publishedDay.value,
            publishedAfter = _publishedAfter.value
        )
        val updated = (_filterPresets.value.filterNot { it.name == normalizedName } + preset)
        _filterPresets.value = updated
        saveFilterPresetState(updated)
    }

    fun applyFilterPreset(preset: FilterPreset) {
        _severity.value = preset.severity
        _sourceId.value = preset.sourceId
        _minimumCvss.value = preset.minimumCvss
        _affectedProduct.value = preset.affectedProduct
        _publishedYear.value = preset.publishedYear
        _publishedMonth.value = preset.publishedMonth
        _publishedDay.value = preset.publishedDay
        _publishedAfter.value = preset.publishedAfter
    }

    fun deleteFilterPreset(preset: FilterPreset) {
        val updated = _filterPresets.value.filterNot { it.name == preset.name }
        _filterPresets.value = updated
        saveFilterPresetState(updated)
    }

    private fun saveFilterPresetState(presets: List<FilterPreset>) {
        val array = JSONArray()
        presets.forEach { preset ->
            array.put(org.json.JSONObject().apply {
                put("name", preset.name)
                put("severity", preset.severity)
                put("sourceId", preset.sourceId)
                put("minimumCvss", preset.minimumCvss.toDouble())
                put("affectedProduct", preset.affectedProduct)
                put("publishedYear", preset.publishedYear)
                put("publishedMonth", preset.publishedMonth)
                put("publishedDay", preset.publishedDay)
                put("publishedAfter", preset.publishedAfter)
            })
        }
        presetPreferences.edit().putString("filter_presets", array.toString()).apply()
    }

    private fun loadFilterPresets(): List<FilterPreset> {
        val raw = presetPreferences.getString("filter_presets", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                FilterPreset(
                    name = item.optString("name"),
                    severity = item.optString("severity"),
                    sourceId = item.optString("sourceId"),
                    minimumCvss = item.optDouble("minimumCvss", 0.0).toFloat(),
                    affectedProduct = item.optString("affectedProduct"),
                    publishedYear = item.optString("publishedYear"),
                    publishedMonth = item.optString("publishedMonth"),
                    publishedDay = item.optString("publishedDay"),
                    publishedAfter = item.optString("publishedAfter")
                )
            }.filter { it.name.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setBookmarksOnly(value: Boolean) {
        _bookmarksOnly.value = value
    }

    fun setUnreadOnly(value: Boolean) {
        _unreadOnly.value = value
    }

    fun openRecord(id: String) {
        _selectedRecordId.value = id
        viewModelScope.launch {
            dao.setRead(id, true)
        }
    }

    fun closeRecord() {
        _selectedRecordId.value = null
    }

    fun setBookmarked(id: String, bookmarked: Boolean) {
        viewModelScope.launch {
            dao.setBookmarked(id, bookmarked)
        }
    }

    fun setRead(id: String, isRead: Boolean) {
        viewModelScope.launch {
            dao.setRead(id, isRead)
        }
    }

    fun syncNow() {
        if (_syncState.value == SyncState.Syncing) return
        _syncState.value = SyncState.Syncing
        viewModelScope.launch {
            try {
                val result = SiftSyncEngine.sync(getApplication())
                SiftNotifications.showNewRecords(getApplication(), result.addedRecords)
                _syncState.value = SyncState.Success(result.addedCount, result.fetchedCount)
            } catch (_: Exception) {
                _syncState.value = SyncState.Error
            }
        }
    }

    fun checkForUpdates() {
        if (_updateState.value == AppUpdateState.Checking) return
        _updateState.value = AppUpdateState.Checking
        viewModelScope.launch {
            _updateState.value = try {
                withContext(Dispatchers.IO) { fetchUpdateState() }
            } catch (_: Exception) {
                AppUpdateState.Error
            }
        }
    }

    private fun fetchUpdateState(): AppUpdateState {
        val connection = URL(RELEASES_API_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "SIFT-Android")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("GitHub returned HTTP ${connection.responseCode}")
            }
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            for (index in 0 until releases.length()) {
                val release = releases.getJSONObject(index)
                val tag = release.optString("tag_name")
                if (!isNewerVersion(tag, BuildConfig.VERSION_NAME)) continue

                var downloadUrl = trustedGitHubReleaseUrl(release.optString("html_url")) ?: continue
                val assets = release.optJSONArray("assets") ?: JSONArray()
                for (assetIndex in 0 until assets.length()) {
                    val asset = assets.getJSONObject(assetIndex)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        downloadUrl = trustedGitHubReleaseUrl(
                            asset.optString("browser_download_url")
                        ) ?: downloadUrl
                        break
                    }
                }
                return AppUpdateState.Available(tag.removePrefix("v"), downloadUrl)
            }
            return AppUpdateState.Current
        } finally {
            connection.disconnect()
        }
    }

    private fun isNewerVersion(candidateTag: String, currentVersion: String): Boolean {
        val pattern = Regex("^v?(\\d+(?:\\.\\d+)*)(?:-(.+))?$", RegexOption.IGNORE_CASE)
        val candidate = pattern.matchEntire(candidateTag) ?: return false
        val current = pattern.matchEntire(currentVersion) ?: return false
        val candidateNumbers = candidate.groupValues[1].split('.').map { it.toInt() }
        val currentNumbers = current.groupValues[1].split('.').map { it.toInt() }
        for (index in 0 until maxOf(candidateNumbers.size, currentNumbers.size)) {
            val candidatePart = candidateNumbers.getOrElse(index) { 0 }
            val currentPart = currentNumbers.getOrElse(index) { 0 }
            if (candidatePart != currentPart) return candidatePart > currentPart
        }
        val candidateSuffix = candidate.groupValues[2]
        val currentSuffix = current.groupValues[2]
        if (candidateSuffix.isEmpty()) return currentSuffix.isNotEmpty()
        if (currentSuffix.isEmpty()) return false
        return candidateSuffix.compareTo(currentSuffix, ignoreCase = true) > 0
    }

    private data class RecordFilter(
        val query: String,
        val severity: String,
        val sourceId: String,
        val minimumCvss: Float,
        val affectedProduct: String,
        val publishedYear: Int,
        val publishedMonth: Int,
        val publishedDay: Int,
        val after: String,
        val bookmarksOnly: Boolean,
        val unreadOnly: Boolean,
        val showCritical: Boolean,
        val showHigh: Boolean,
        val showMedium: Boolean,
        val showLow: Boolean,
        val showUnknown: Boolean
    )

private data class FilterDates(val minimumCvss: Float, val affectedProduct: String, val year: Int, val month: Int, val day: Int, val after: String)

    private data class RecordModes(
        val bookmarksOnly: Boolean,
        val unreadOnly: Boolean,
        val visibleSeverities: Set<String>
    )

    private companion object {
        const val RELEASES_API_URL = "https://api.github.com/repos/ErfanNahidi/SIFT/releases?per_page=20"
    }
}

private fun String.toAsciiDigits(): String = map { char ->
    when (char) {
        in '\u06F0'..'\u06F9' -> ('0'.code + (char.code - '\u06F0'.code)).toChar()
        in '\u0660'..'\u0669' -> ('0'.code + (char.code - '\u0660'.code)).toChar()
        else -> char
    }
}.joinToString("")

internal fun trustedGitHubReleaseUrl(value: String): String? {
    val uri = try {
        URI(value)
    } catch (_: URISyntaxException) {
        return null
    }
    if (uri.scheme?.equals("https", ignoreCase = true) != true ||
        uri.host?.equals("github.com", ignoreCase = true) != true ||
        uri.rawUserInfo != null ||
        (uri.port != -1 && uri.port != 443)
    ) return null
    return uri.toASCIIString()
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object Current : AppUpdateState
    data object Error : AppUpdateState
    data class Available(val version: String, val downloadUrl: String) : AppUpdateState
}

data class FilterPreset(
    val name: String,
    val severity: String,
    val sourceId: String,
    val minimumCvss: Float,
    val affectedProduct: String,
    val publishedYear: String = "",
    val publishedMonth: String = "",
    val publishedDay: String = "",
    val publishedAfter: String = ""
)

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data object Error : SyncState
    data class Success(val added: Int, val fetched: Int) : SyncState
}
