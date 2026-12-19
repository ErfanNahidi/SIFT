package ir.sift.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import android.app.Activity
import android.app.LocaleManager
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import ir.sift.app.R
import ir.sift.app.data.SiftRecord
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import ir.sift.app.BuildConfig
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class SiftDestination {
    Feed,
    Updates,
    Watchlist,
    Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiftApp(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    viewModel: SiftViewModel = viewModel()
) {
    val context = LocalContext.current
    val showPersianNews = context.getSharedPreferences(PREFERENCES_NAME, 0)
        .getString(APP_LANGUAGE_KEY, "") == "fa"
    var onboardingComplete by rememberSaveable {
        mutableStateOf(
            context.getSharedPreferences(PREFERENCES_NAME, 0)
                .getBoolean(ONBOARDING_COMPLETE_KEY, false)
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val manageNotifications = {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        val prompted = context.getSharedPreferences(PREFERENCES_NAME, 0)
            .getBoolean(NOTIFICATION_PROMPTED_KEY, false)
        if (needsPermission && !prompted) {
            context.getSharedPreferences(PREFERENCES_NAME, 0).edit()
                .putBoolean(NOTIFICATION_PROMPTED_KEY, true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }
    LaunchedEffect(onboardingComplete) {
        if (onboardingComplete) viewModel.syncNow()
    }

    if (!onboardingComplete) {
        OnboardingScreen {
            context.getSharedPreferences(PREFERENCES_NAME, 0)
                .edit()
                .putBoolean(ONBOARDING_COMPLETE_KEY, true)
                .apply()
            onboardingComplete = true
        }
        return
    }

    var destination by rememberSaveable { mutableStateOf(SiftDestination.Feed) }
    BackHandler {
        if (viewModel.selectedRecordId.value != null) viewModel.closeRecord()
        else if (destination != SiftDestination.Feed) {
            destination = SiftDestination.Feed
            viewModel.setBookmarksOnly(false)
            viewModel.setUnreadOnly(false)
        }
    }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val severity by viewModel.severity.collectAsStateWithLifecycle()
    val sourceId by viewModel.sourceId.collectAsStateWithLifecycle()
    val minimumCvss by viewModel.minimumCvss.collectAsStateWithLifecycle()
    val affectedProduct by viewModel.affectedProduct.collectAsStateWithLifecycle()
    val publishedYear by viewModel.publishedYear.collectAsStateWithLifecycle()
    val publishedMonth by viewModel.publishedMonth.collectAsStateWithLifecycle()
    val publishedDay by viewModel.publishedDay.collectAsStateWithLifecycle()
    val publishedAfter by viewModel.publishedAfter.collectAsStateWithLifecycle()
    val historicalSearchRunning by viewModel.historicalSearchRunning.collectAsStateWithLifecycle()
    val filterPresets by viewModel.filterPresets.collectAsStateWithLifecycle()
    val visibleSeverities by viewModel.visibleSeverities.collectAsStateWithLifecycle()
    val notificationKeywords by viewModel.notificationKeywords.collectAsStateWithLifecycle()
    val records = viewModel.records.collectAsLazyPagingItems()
    val selectedRecordId by viewModel.selectedRecordId.collectAsStateWithLifecycle()
    val selectedRecord by viewModel.selectedRecord.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.sift_logo),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (selectedRecordId != null) {
                                selectedRecord?.id ?: stringResource(R.string.record_details)
                            } else {
                                stringResource(R.string.app_name)
                            },
                            style = if (selectedRecordId != null) {
                                MaterialTheme.typography.titleMedium.merge(
                                    TextStyle(textDirection = TextDirection.ContentOrLtr)
                                )
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (selectedRecordId != null) {
                        IconButton(onClick = viewModel::closeRecord) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                actions = {
                    if (selectedRecordId == null && destination != SiftDestination.Settings) {
                        IconButton(
                            onClick = viewModel::syncNow,
                            enabled = syncState != SyncState.Syncing
                        ) {
                            if (syncState == SyncState.Syncing) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Outlined.Sync,
                                    contentDescription = stringResource(R.string.sync_now)
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (selectedRecordId == null) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = destination == SiftDestination.Feed,
                        onClick = {
                            destination = SiftDestination.Feed
                            viewModel.setBookmarksOnly(false)
                            viewModel.setUnreadOnly(false)
                        },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.feed_title)) }
                    )
                    NavigationBarItem(
                        selected = destination == SiftDestination.Updates,
                        onClick = {
                            destination = SiftDestination.Updates
                            viewModel.setBookmarksOnly(false)
                            viewModel.setUnreadOnly(true)
                        },
                        icon = { Icon(Icons.Outlined.NotificationsNone, contentDescription = null) },
                        label = { Text(stringResource(R.string.updates_title)) }
                    )
                    NavigationBarItem(
                        selected = destination == SiftDestination.Watchlist,
                        onClick = {
                            destination = SiftDestination.Watchlist
                            viewModel.setBookmarksOnly(true)
                            viewModel.setUnreadOnly(false)
                        },
                        icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                        label = { Text(stringResource(R.string.watchlist_title)) }
                    )
                    NavigationBarItem(
                        selected = destination == SiftDestination.Settings,
                        onClick = {
                            destination = SiftDestination.Settings
                            viewModel.setBookmarksOnly(false)
                            viewModel.setUnreadOnly(false)
                        },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.settings_title)) }
                    )
                }
            }
        }
    ) { padding ->
        when {
            selectedRecordId != null -> {
                RecordDetails(
                    record = selectedRecord,
                    showPersianNews = showPersianNews,
                    onBookmark = viewModel::setBookmarked,
                    onReadStateChange = viewModel::setRead,
                    modifier = Modifier.padding(padding)
                )
            }

            destination == SiftDestination.Settings -> {
                SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    visibleSeverities = visibleSeverities,
                    onSeverityVisibilityChange = viewModel::setSeverityVisible,
                    notificationKeywords = notificationKeywords,
                    onNotificationKeywordsChange = viewModel::setNotificationKeywords,
                    onLanguageChange = { language ->
                        setAppLanguage(context, language)
                        if (language == "fa") viewModel.syncNow()
                    },
                    updateState = updateState,
                    onCheckForUpdates = viewModel::checkForUpdates,
                    syncState = syncState,
                    onSyncNow = viewModel::syncNow,
                    onSyncScheduleChange = { interval, wifiOnly ->
                        ir.sift.app.scheduleBackgroundSync(context, interval, wifiOnly, replaceExisting = true)
                    },
                    onManageNotifications = manageNotifications,
                    modifier = Modifier.padding(padding)
                )
            }

            else -> {
                RecordListScreen(
                    destination = destination,
                    showPersianNews = showPersianNews,
                    query = query,
                    severity = severity,
                    sourceId = sourceId,
                    minimumCvss = minimumCvss,
                    affectedProduct = affectedProduct,
                    publishedYear = publishedYear,
                    publishedMonth = publishedMonth,
                    publishedDay = publishedDay,
                    publishedAfter = publishedAfter,
                    historicalSearchRunning = historicalSearchRunning,
                    filterPresets = filterPresets,
                    records = records,
                    onQueryChange = viewModel::setQuery,
                    onSeverityChange = viewModel::setSeverity,
                    onSourceIdChange = viewModel::setSourceId,
                    onMinimumCvssChange = viewModel::setMinimumCvss,
                    onAffectedProductChange = viewModel::setAffectedProduct,
                    onPublishedYearChange = viewModel::setPublishedYear,
                    onPublishedMonthChange = viewModel::setPublishedMonth,
                    onPublishedDayChange = viewModel::setPublishedDay,
                    onPublishedAfterChange = viewModel::setPublishedAfter,
                    onSavePreset = viewModel::saveFilterPreset,
                    onApplyPreset = viewModel::applyFilterPreset,
                    onDeletePreset = viewModel::deleteFilterPreset,
                    onOpenRecord = viewModel::openRecord,
                    onBookmark = viewModel::setBookmarked,
                    syncState = syncState,
                    onSyncNow = viewModel::syncNow,
                    modifier = Modifier.padding(padding)
                )
        }
        }
    }
}

@Composable
private fun OnboardingScreen(onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.sift_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(144.dp)
        )
        Text("SIFT", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground)
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 12.dp),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.onboarding_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 28.dp)
        )
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.continue_label))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordListScreen(
    destination: SiftDestination,
    showPersianNews: Boolean,
    query: String,
    severity: String,
    sourceId: String,
    minimumCvss: Float,
    affectedProduct: String,
    publishedYear: String,
    publishedMonth: String,
    publishedDay: String,
    publishedAfter: String,
    historicalSearchRunning: Boolean,
    filterPresets: List<ir.sift.app.ui.FilterPreset>,
    records: LazyPagingItems<SiftRecord>,
    onQueryChange: (String) -> Unit,
    onSeverityChange: (String) -> Unit,
    onSourceIdChange: (String) -> Unit,
    onMinimumCvssChange: (Float) -> Unit,
    onAffectedProductChange: (String) -> Unit,
    onPublishedYearChange: (String) -> Unit,
    onPublishedMonthChange: (String) -> Unit,
    onPublishedDayChange: (String) -> Unit,
    onPublishedAfterChange: (String) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onDeletePreset: (FilterPreset) -> Unit,
    onOpenRecord: (String) -> Unit,
    onBookmark: (String, Boolean) -> Unit,
    syncState: SyncState,
    onSyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
    val hasAdvancedFilters = sourceId.isNotBlank() || minimumCvss > 0f || affectedProduct.isNotBlank() || publishedYear.isNotBlank() || publishedMonth.isNotBlank() || publishedDay.isNotBlank() || publishedAfter.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Text(
            text = when (destination) {
                SiftDestination.Feed -> stringResource(R.string.feed_title)
                SiftDestination.Updates -> stringResource(R.string.updates_title)
                SiftDestination.Watchlist -> stringResource(R.string.watchlist_title)
                SiftDestination.Settings -> stringResource(R.string.settings_title)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
        )
        if (destination == SiftDestination.Feed) {
            Text(
                text = stringResource(R.string.feed_intro_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        } else {
            Spacer(Modifier.size(10.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            IconButton(
                onClick = { showAdvancedFilters = true },
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(
                    if (hasAdvancedFilters) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Icon(
                    Icons.Outlined.Settings,
                    contentDescription = stringResource(if (hasAdvancedFilters) R.string.advanced_filters_active else R.string.configure_filters),
                    tint = if (hasAdvancedFilters) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasAdvancedFilters) {
                IconButton(onClick = {
                    onSourceIdChange("")
                    onMinimumCvssChange(0f)
                    onAffectedProductChange("")
                    onPublishedYearChange("")
                    onPublishedMonthChange("")
                    onPublishedDayChange("")
                    onPublishedAfterChange("")
                }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.clear_filters))
                }
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(SEVERITY_FILTERS) { filter ->
                FilterChip(
                    selected = severity == filter.value,
                    onClick = { onSeverityChange(filter.value) },
                    label = { Text(stringResource(filter.labelResource)) }
                )
            }
            if (publishedYear.isNotBlank() || publishedMonth.isNotBlank() || publishedDay.isNotBlank()) {
                item(key = "active-date-filter") {
                    FilterChip(
                        selected = true,
                        onClick = { showAdvancedFilters = true },
                        label = {
                            Text(stringResource(
                                R.string.date_filter_active,
                                publishedYear.ifBlank { "—" },
                                publishedMonth.ifBlank { "—" },
                                publishedDay.ifBlank { "—" }
                            ))
                        }
                    )
                }
            }
            if (publishedAfter.isNotBlank()) {
                item(key = "active-published-after") {
                    FilterChip(
                        selected = true,
                        onClick = { showAdvancedFilters = true },
                        label = { Text(stringResource(R.string.date_after_filter_active, publishedAfter)) }
                    )
                }
            }
        }
        if (destination == SiftDestination.Updates) {
            Text(
                text = stringResource(R.string.unread_updates_description),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        when {
            records.loadState.refresh is LoadState.Loading || (historicalSearchRunning && records.itemCount == 0) -> LoadingState()
            records.loadState.refresh is LoadState.Error -> {
                ErrorState(
                    text = stringResource(R.string.load_error),
                    onRetry = records::retry
                )
            }

            records.itemCount == 0 -> {
                EmptyState(
                    text = when (destination) {
                        SiftDestination.Watchlist -> stringResource(R.string.empty_watchlist)
                        SiftDestination.Updates -> stringResource(R.string.empty_updates)
                        else -> stringResource(R.string.empty_search)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        count = records.itemCount,
                        key = records.itemKey { it.id }
                    ) { index ->
                        records[index]?.let { record ->
                            RecordCard(
                                record = record,
                                showPersianNews = showPersianNews,
                                onOpen = { onOpenRecord(record.id) },
                                onBookmark = { onBookmark(record.id, !record.bookmarked) }
                            )
                        }
                    }
                    when (records.loadState.append) {
                        is LoadState.Loading -> item { LoadingState() }
                        is LoadState.Error -> item {
                            ErrorState(
                                text = stringResource(R.string.load_more_error),
                                onRetry = records::retry
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }
    }

    if (showAdvancedFilters) {
        ModalBottomSheet(
            onDismissRequest = { showAdvancedFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            AdvancedFiltersSheet(
                sourceId = sourceId,
                minimumCvss = minimumCvss,
                affectedProduct = affectedProduct,
                publishedYear = publishedYear,
                publishedMonth = publishedMonth,
                publishedDay = publishedDay,
                publishedAfter = publishedAfter,
                onSourceIdChange = onSourceIdChange,
                onMinimumCvssChange = onMinimumCvssChange,
                filterPresets = filterPresets,
                onAffectedProductChange = onAffectedProductChange,
                onPublishedYearChange = onPublishedYearChange,
                onPublishedMonthChange = onPublishedMonthChange,
                onPublishedDayChange = onPublishedDayChange,
                onPublishedAfterChange = onPublishedAfterChange,
                onReset = {
                    onSourceIdChange("")
                    onMinimumCvssChange(0f)
                    onAffectedProductChange("")
                    onPublishedYearChange("")
                    onPublishedMonthChange("")
                    onPublishedDayChange("")
                    onPublishedAfterChange("")
                },
                onApply = { showAdvancedFilters = false },
                onSavePreset = onSavePreset,
                onApplyPreset = { preset -> onApplyPreset(preset); showAdvancedFilters = false },
                onDeletePreset = onDeletePreset
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdvancedFiltersSheet(
    sourceId: String,
    filterPresets: List<FilterPreset>,
    minimumCvss: Float,
    affectedProduct: String,
    publishedYear: String,
    publishedMonth: String,
    publishedDay: String,
    publishedAfter: String,
    onSourceIdChange: (String) -> Unit,
    onMinimumCvssChange: (Float) -> Unit,
    onAffectedProductChange: (String) -> Unit,
    onPublishedYearChange: (String) -> Unit,
    onPublishedMonthChange: (String) -> Unit,
    onPublishedDayChange: (String) -> Unit,
    onPublishedAfterChange: (String) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (FilterPreset) -> Unit,
    onDeletePreset: (FilterPreset) -> Unit
) {
    var presetName by rememberSaveable { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.advanced_filters), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = publishedYear, onValueChange = onPublishedYearChange,
                modifier = Modifier.weight(1.25f), label = { Text(stringResource(R.string.published_year_short)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            OutlinedTextField(value = publishedMonth, onValueChange = onPublishedMonthChange,
                modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.published_month_short)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            OutlinedTextField(value = publishedDay, onValueChange = onPublishedDayChange,
                modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.published_day_short)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        }
        OutlinedTextField(
            value = publishedAfter,
            onValueChange = onPublishedAfterChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.published_after)) },
            placeholder = { Text("YYYY-MM-DD") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            singleLine = true
        )
        OutlinedTextField(
            value = sourceId,
            onValueChange = onSourceIdChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.source_filter)) },
            placeholder = { Text(stringResource(R.string.source_filter_hint)) },
            singleLine = true
        )
        Text(stringResource(R.string.minimum_cvss, minimumCvss.toInt()), style = MaterialTheme.typography.labelLarge)
        Slider(
            value = minimumCvss,
            onValueChange = onMinimumCvssChange,
            valueRange = 0f..10f,
            steps = 19
        )
        OutlinedTextField(
            value = affectedProduct,
            onValueChange = onAffectedProductChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.affected_product)) },
            placeholder = { Text(stringResource(R.string.affected_product_hint)) },
            singleLine = true
        )
        if (filterPresets.isNotEmpty()) {
            Text(stringResource(R.string.saved_filter_groups), style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterPresets) { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyPreset(preset); onApply() },
                        label = { Text(preset.name) }
                    )
                }
            }
        }
        OutlinedTextField(
            value = presetName,
            onValueChange = { presetName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.filter_group_name)) },
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(
                onClick = { onSavePreset(presetName); presetName = "" },
                enabled = presetName.trim().isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.save_filter_group)) }
            TextButton(onClick = onReset, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.clear_filters)) }
            Button(onClick = onApply, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.apply_filters)) }
        }
    }
}

@Composable
private fun RecordCard(
    record: SiftRecord,
    showPersianNews: Boolean,
    onOpen: () -> Unit,
    onBookmark: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (record.isRead) MaterialTheme.colorScheme.outlineVariant
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
        ),
        tonalElevation = 0.dp,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PublishedDateBadge(
                        date = formatPublishedDate(record.publishedAt, showPersianNews),
                        modifier = Modifier.weight(1f)
                    )
                    if (!record.isRead) {
                        Surface(
                            modifier = Modifier.size(8.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) { }
                    }
                    SeverityLabel(record.severity)
                }
                Text(
                    text = if (showPersianNews) record.titleFa ?: record.title else record.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (record.isRead) FontWeight.Medium else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (showPersianNews) record.descriptionFa ?: record.description else record.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                PatchSummaryLine(record)
                if (record.isSynthetic) {
                    Text(
                        text = stringResource(R.string.synthetic_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            IconButton(onClick = onBookmark) {
                Icon(
                    imageVector = if (record.bookmarked) {
                        Icons.Outlined.Bookmark
                    } else {
                        Icons.Outlined.BookmarkBorder
                    },
                    contentDescription = stringResource(
                        if (record.bookmarked) R.string.remove_bookmark else R.string.add_bookmark
                    )
                )
            }
        }
    }
}

@Composable
private fun PublishedDateBadge(date: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(
                text = date,
                style = MaterialTheme.typography.labelMedium.merge(TextStyle(textDirection = TextDirection.ContentOrLtr)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatPublishedDate(value: String, persian: Boolean): String {
    val date = runCatching { LocalDate.parse(value.take(10)) }.getOrNull() ?: return "—"
    val locale = if (persian) Locale.forLanguageTag("fa") else Locale.US
    val pattern = if (persian) "d MMM yyyy" else "MMM d, yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
private fun PatchSummaryLine(record: SiftRecord) {
    val patchInfo = try {
        org.json.JSONObject(record.patchInfoJson)
    } catch (_: Exception) {
        org.json.JSONObject()
    }
    val fixedVersions = patchInfo.optJSONArray("fixed_versions")
    val firstFixed = fixedVersions?.optJSONObject(0)
    val fixedVersion = firstFixed?.optString("version")?.takeIf { it.isNotBlank() }
    val isCommit = firstFixed?.optString("range_type")?.equals("GIT", ignoreCase = true) == true
    val text = when {
        fixedVersion != null && isCommit -> stringResource(R.string.patch_card_commit, fixedVersion)
        fixedVersion != null -> stringResource(R.string.patch_card_fixed, fixedVersion)
        runCatching { org.json.JSONArray(record.affectedVersionsJson).length() > 0 }.getOrDefault(false) ->
            stringResource(R.string.patch_card_range)
        else -> null
    } ?: return
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.merge(TextStyle(textDirection = TextDirection.ContentOrLtr)),
        color = if (fixedVersion != null) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun RecordDetails(
    record: SiftRecord?,
    showPersianNews: Boolean,
    onBookmark: (String, Boolean) -> Unit,
    onReadStateChange: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (record == null) {
        Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SeverityLabel(record.severity)
            Text(
                text = record.id,
                style = MaterialTheme.typography.labelLarge.merge(
                    TextStyle(textDirection = TextDirection.ContentOrLtr)
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(if (showPersianNews) record.titleFa ?: record.title else record.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (record.isSynthetic) {
            Text(stringResource(R.string.synthetic_badge), color = MaterialTheme.colorScheme.tertiary)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(if (showPersianNews) record.descriptionFa ?: record.description else record.description, style = MaterialTheme.typography.bodyLarge)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PatchInfoSection(record)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MetadataRow(stringResource(R.string.source_label), record.sourceId, ltr = true)
        record.cvss?.let { cvss ->
            MetadataRow(stringResource(R.string.cvss_label), String.format(java.util.Locale.US, "%.1f", cvss), ltr = true)
        }
        if (record.affectedProducts.isNotBlank()) {
            MetadataRow(
                stringResource(R.string.affected_products_label),
                record.affectedProducts.replace('\n', '،'),
                ltr = false
            )
        }
        if (record.sourceId == "nvd") {
            Text(
                stringResource(R.string.nvd_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        MetadataRow(stringResource(R.string.published_label), formatPublishedDate(record.publishedAt, showPersianNews), ltr = true)
        MetadataRow(stringResource(R.string.updated_label), record.updatedAt, ltr = true)
        if (record.isSynthetic) {
            Text(
                text = stringResource(R.string.synthetic_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { onBookmark(record.id, !record.bookmarked) }) {
                Icon(
                    imageVector = if (record.bookmarked) {
                        Icons.Outlined.Bookmark
                    } else {
                        Icons.Outlined.BookmarkBorder
                    },
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (record.bookmarked) R.string.remove_bookmark else R.string.add_bookmark))
            }
            TextButton(onClick = { onReadStateChange(record.id, !record.isRead) }) {
                Text(
                    stringResource(
                        if (record.isRead) R.string.mark_unread else R.string.mark_read
                    )
                )
            }
        }
    }
}

@Composable
private fun PatchInfoSection(record: SiftRecord) {
    val patchInfo = try {
        org.json.JSONObject(record.patchInfoJson)
    } catch (_: Exception) {
        org.json.JSONObject()
    }
    val fixedVersions = patchInfo.optJSONArray("fixed_versions") ?: org.json.JSONArray()
    val affectedVersions = try {
        org.json.JSONArray(record.affectedVersionsJson)
    } catch (_: Exception) {
        org.json.JSONArray()
    }
    val vulnerableEntries = (0 until affectedVersions.length())
        .mapNotNull { affectedVersions.optJSONObject(it) }
        .filter { it.optBoolean("vulnerable", true) }
    val patchStatus = patchInfo.optString("status", "unknown")
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.patch_info_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = when (patchStatus) {
                    "fixed_version_available" -> stringResource(R.string.patch_info_available)
                    "fix_commit_available" -> stringResource(R.string.patch_info_commit_available)
                    "no_fixed_version_listed" -> stringResource(R.string.patch_info_not_listed)
                    else -> stringResource(R.string.patch_info_unknown)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (patchStatus == "fixed_version_available" || patchStatus == "fix_commit_available") {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            for (index in 0 until fixedVersions.length()) {
                val fixed = fixedVersions.optJSONObject(index) ?: continue
                val packageName = listOf(fixed.optString("ecosystem"), fixed.optString("package"))
                    .filter { it.isNotBlank() }.joinToString(" · ")
                val rangeType = fixed.optString("range_type")
                val version = fixed.optString("version")
                Text(
                    text = if (rangeType.equals("GIT", ignoreCase = true)) {
                        stringResource(R.string.patch_info_commit, packageName, version)
                    } else {
                        stringResource(R.string.patch_info_fixed_version, packageName, version)
                    },
                    style = MaterialTheme.typography.bodyMedium.merge(
                        TextStyle(textDirection = TextDirection.ContentOrLtr)
                    )
                )
            }
            if (vulnerableEntries.isEmpty()) {
                Text(
                    stringResource(R.string.affected_versions_unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            for (affected in vulnerableEntries) {
                val criteria = affected.optString("product")
                val parts = criteria.split(":")
                val productLabel = if (parts.size > 4) "${parts[3]}:${parts[4]}" else criteria
                val exact = affected.optString("version").takeIf { it.isNotBlank() }
                val startIncluding = affected.optString("start_including").takeIf { it.isNotBlank() }
                val startExcluding = affected.optString("start_excluding").takeIf { it.isNotBlank() }
                val endIncluding = affected.optString("end_including").takeIf { it.isNotBlank() }
                val endExcluding = affected.optString("end_excluding").takeIf { it.isNotBlank() }
                val range = when {
                    exact != null -> stringResource(R.string.version_only, exact)
                    startIncluding != null && endExcluding != null -> stringResource(R.string.version_from_before, startIncluding, endExcluding)
                    startIncluding != null && endIncluding != null -> stringResource(R.string.version_from_through, startIncluding, endIncluding)
                    startExcluding != null && endExcluding != null -> stringResource(R.string.version_after_before, startExcluding, endExcluding)
                    startExcluding != null && endIncluding != null -> stringResource(R.string.version_after_through, startExcluding, endIncluding)
                    startIncluding != null -> stringResource(R.string.version_from, startIncluding)
                    startExcluding != null -> stringResource(R.string.version_after, startExcluding)
                    endExcluding != null -> stringResource(R.string.version_before, endExcluding)
                    endIncluding != null -> stringResource(R.string.version_through, endIncluding)
                    else -> stringResource(R.string.version_bounds_unspecified)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        productLabel,
                        style = MaterialTheme.typography.labelMedium.merge(
                            TextStyle(textDirection = TextDirection.ContentOrLtr)
                        ),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(range, style = MaterialTheme.typography.bodyMedium)
                    if (endExcluding != null) {
                        Text(
                            stringResource(R.string.version_range_excludes_from, endExcluding),
                            style = MaterialTheme.typography.bodySmall.merge(
                                TextStyle(textDirection = TextDirection.ContentOrLtr)
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            patchInfo.optString("source_url")
                .takeIf { patchStatus != "unknown" && it.startsWith("https://") }
                ?.let { sourceUrl ->
                    TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl))) }) {
                        Text(stringResource(R.string.patch_info_source))
                    }
                }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String, ltr: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text(
            text = value,
            style = if (ltr) {
                MaterialTheme.typography.bodyMedium.merge(
                    TextStyle(textDirection = TextDirection.ContentOrLtr)
                )
            } else {
                MaterialTheme.typography.bodyMedium
            }
        )
    }
}

@Composable
private fun SeverityLabel(severity: String) {
    val (resource, container, foreground) = when (severity.lowercase()) {
        "critical" -> Triple(R.string.severity_critical, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        "high" -> Triple(R.string.severity_high, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        "medium" -> Triple(R.string.severity_medium, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        "low" -> Triple(R.string.severity_low, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        else -> Triple(R.string.severity_unknown, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(color = container, contentColor = foreground, shape = RoundedCornerShape(7.dp)) {
        Text(
            text = stringResource(resource),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun LoadingState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.loading),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun ErrorState(text: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.retry))
        }
    }
}

@Composable
private fun SettingsScreen(
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    visibleSeverities: Set<String>,
    onSeverityVisibilityChange: (String, Boolean) -> Unit,
    notificationKeywords: String,
    onNotificationKeywordsChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    updateState: AppUpdateState,
    onCheckForUpdates: () -> Unit,
    syncState: SyncState,
    onSyncNow: () -> Unit,
    onSyncScheduleChange: (Long, Boolean) -> Unit,
    onManageNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedLanguage = context.getSharedPreferences(PREFERENCES_NAME, 0)
        .getString(APP_LANGUAGE_KEY, "")
        .orEmpty()
    val preferences = context.getSharedPreferences(PREFERENCES_NAME, 0)
    var syncInterval by rememberSaveable { mutableStateOf(preferences.getLong("sync_interval_minutes", 720L)) }
    var wifiOnly by rememberSaveable { mutableStateOf(preferences.getBoolean("sync_wifi_only", true)) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        SettingsSection(stringResource(R.string.theme_title)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = themeMode == THEME_SYSTEM, onClick = { onThemeModeChange(THEME_SYSTEM) },
                    label = { Text(stringResource(R.string.theme_system)) })
                FilterChip(selected = themeMode == THEME_LIGHT, onClick = { onThemeModeChange(THEME_LIGHT) },
                    label = { Text(stringResource(R.string.theme_light)) })
                FilterChip(selected = themeMode == THEME_DARK, onClick = { onThemeModeChange(THEME_DARK) },
                    label = { Text(stringResource(R.string.theme_dark)) })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.settings_language_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedLanguage == "en", onClick = { onLanguageChange("en") },
                    label = { Text(stringResource(R.string.language_english)) })
                FilterChip(selected = selectedLanguage == "fa", onClick = { onLanguageChange("fa") },
                    label = { Text(stringResource(R.string.language_persian)) })
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SettingsSection(stringResource(R.string.feed_notification_preferences)) {
            Text(
                stringResource(R.string.visible_severities_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf(
                "critical" to R.string.severity_critical,
                "high" to R.string.severity_high,
                "medium" to R.string.severity_medium,
                "low" to R.string.severity_low,
                "unknown" to R.string.severity_unknown
            ).forEach { (severity, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = severity in visibleSeverities,
                        onCheckedChange = { onSeverityVisibilityChange(severity, it) }
                    )
                    Text(stringResource(label))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.notification_keywords_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = notificationKeywords,
                onValueChange = onNotificationKeywordsChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.notification_keywords_label)) },
                placeholder = { Text(stringResource(R.string.notification_keywords_hint)) },
                minLines = 2,
                maxLines = 4
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SettingsSection(stringResource(R.string.settings_sync_title)) {
            Text(stringResource(R.string.settings_data_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.settings_sync_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.sync_schedule_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.sync_schedule_body), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(180L, 360L, 720L, 1_440L).forEach { minutes ->
                    FilterChip(selected = syncInterval == minutes, onClick = {
                        syncInterval = minutes
                        onSyncScheduleChange(minutes, wifiOnly)
                    }, label = { Text(stringResource(when (minutes) {
                        180L -> R.string.sync_3h; 360L -> R.string.sync_6h
                        720L -> R.string.sync_12h; else -> R.string.sync_24h
                    })) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = wifiOnly, onCheckedChange = {
                    wifiOnly = it
                    onSyncScheduleChange(syncInterval, it)
                })
                Text(stringResource(R.string.sync_wifi_only))
            }
            SyncControl(syncState = syncState, onSyncNow = onSyncNow)
            Text(stringResource(R.string.notifications_settings_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onManageNotifications) {
                Icon(Icons.Outlined.NotificationsNone, contentDescription = null)
                Text(stringResource(R.string.notifications_manage), modifier = Modifier.padding(start = 8.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SettingsSection(stringResource(R.string.update_title)) {
            Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onCheckForUpdates,
                enabled = updateState != AppUpdateState.Checking
            ) {
                if (updateState == AppUpdateState.Checking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.update_checking))
                } else {
                    Text(stringResource(R.string.update_check))
                }
            }
            when (val state = updateState) {
                AppUpdateState.Idle, AppUpdateState.Checking -> Unit
                AppUpdateState.Current -> Text(stringResource(R.string.update_current),
                    color = MaterialTheme.colorScheme.primary)
                AppUpdateState.Error -> Text(stringResource(R.string.update_error),
                    color = MaterialTheme.colorScheme.error)
                is AppUpdateState.Available -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.update_available, state.version),
                        color = MaterialTheme.colorScheme.primary)
                    Button(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.downloadUrl)))
                    }) {
                        Text(stringResource(R.string.update_download))
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 8.dp))
        SettingsSection(stringResource(R.string.developer_title)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.erfan_avatar),
                    contentDescription = stringResource(R.string.developer_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.made_with_heart),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold)
            }
                Text(
                    stringResource(R.string.copyright_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL)))
            }) {
                Icon(Icons.Outlined.Star, contentDescription = null)
                Text(stringResource(R.string.github_star_cta), modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                text = "github.com/ErfanNahidi/SIFT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun SyncControl(syncState: SyncState, onSyncNow: () -> Unit) {
    val stateText = when (syncState) {
        SyncState.Idle -> stringResource(R.string.sync_ready)
        SyncState.Syncing -> stringResource(R.string.sync_in_progress)
        SyncState.Error -> stringResource(R.string.sync_failed)
        is SyncState.Success -> if (syncState.added > 0) {
            stringResource(R.string.sync_success_new, syncState.added, syncState.fetched)
        } else {
            stringResource(R.string.sync_success, syncState.fetched)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stateText,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (syncState == SyncState.Error) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onSyncNow, enabled = syncState != SyncState.Syncing) {
            if (syncState == SyncState.Syncing) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Outlined.Sync, contentDescription = null)
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(if (syncState == SyncState.Syncing) R.string.sync_in_progress else R.string.sync_now))
        }
    }
}

private fun setAppLanguage(context: android.content.Context, language: String) {
    context.getSharedPreferences(PREFERENCES_NAME, 0).edit().putString(APP_LANGUAGE_KEY, language).apply()
    if (Build.VERSION.SDK_INT >= 33) {
        context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(language)
    } else {
        (context as? Activity)?.recreate()
    }
}

private data class SeverityFilter(val value: String, val labelResource: Int)

private val SEVERITY_FILTERS = listOf(
    SeverityFilter("", R.string.filter_all),
    SeverityFilter("critical", R.string.severity_critical),
    SeverityFilter("high", R.string.severity_high),
    SeverityFilter("medium", R.string.severity_medium),
    SeverityFilter("low", R.string.severity_low),
    SeverityFilter("unknown", R.string.severity_unknown)
)

private const val PREFERENCES_NAME = "sift_preferences"
private const val ONBOARDING_COMPLETE_KEY = "onboarding_complete"
private const val APP_LANGUAGE_KEY = "app_language"
private const val NOTIFICATION_PROMPTED_KEY = "notification_permission_prompted"
private const val PROJECT_URL = "https://github.com/ErfanNahidi/SIFT"
private const val THEME_SYSTEM = "system"
private const val THEME_LIGHT = "light"
private const val THEME_DARK = "dark"
