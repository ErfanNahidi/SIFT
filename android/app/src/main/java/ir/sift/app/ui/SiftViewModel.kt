package ir.sift.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import ir.sift.app.data.SiftDatabase
import ir.sift.app.data.SiftRecord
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

class SiftViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = SiftDatabase.get(application).siftDao()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _severity = MutableStateFlow("")
    val severity: StateFlow<String> = _severity.asStateFlow()

    private val _bookmarksOnly = MutableStateFlow(false)
    private val _unreadOnly = MutableStateFlow(false)
    private val _selectedRecordId = MutableStateFlow<String?>(null)

    val selectedRecordId: StateFlow<String?> = _selectedRecordId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val records: Flow<PagingData<SiftRecord>> = combine(
        _query,
        _severity,
        _bookmarksOnly,
        _unreadOnly
    ) { query, severity, bookmarksOnly, unreadOnly ->
        RecordFilter(query.trim(), severity, bookmarksOnly, unreadOnly)
    }.flatMapLatest { filter ->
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
        _query.value = value
    }

    fun setSeverity(value: String) {
        _severity.value = value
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

    private data class RecordFilter(
        val query: String,
        val severity: String,
        val bookmarksOnly: Boolean,
        val unreadOnly: Boolean
    )
}
