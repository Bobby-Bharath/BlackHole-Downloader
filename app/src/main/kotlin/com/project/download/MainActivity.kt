package com.project.download

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.project.download.core.model.DownloadCategory
import com.project.download.core.model.DownloadQueue
import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadStatus
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.EngineType
import com.project.download.core.model.FilePriority
import com.project.download.core.model.OrganizationRule
import com.project.download.core.service.FormatUtils
import com.project.download.ui.anime.AnimeHubScreen
import com.project.download.ui.components.DownloadDetailsSheet
import com.project.download.ui.components.DownloadPopupSheet
import com.project.download.ui.components.FloatingGlassNavBar
import com.project.download.ui.components.GlassCircleIconButton
import com.project.download.ui.components.LiveThroughputHero
import com.project.download.ui.components.SegmentedProgressBar
import com.project.download.ui.components.SwissAmbientCanvas
import com.project.download.ui.components.SwissGlassCard
import com.project.download.ui.components.SwissHeader
import com.project.download.ui.components.SwissPillFilter
import com.project.download.ui.components.openInFileManager
import com.project.download.ui.playlists.PlaylistStore
import com.project.download.ui.playlists.PlaylistsSheet
import com.project.download.ui.settings.SettingsFlowScreen
import com.project.download.ui.theme.AppearanceStore
import com.project.download.ui.theme.BlackHoleTheme
import com.project.download.ui.theme.ArchivoFontFamily
import com.project.download.ui.theme.ProjectDownloadTheme
import com.project.download.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional */ }

    private fun enableHighRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val maxMode = disp?.supportedModes?.maxByOrNull { it.refreshRate }
            if (maxMode != null && maxMode.refreshRate > 60f) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = maxMode.modeId
                    preferredRefreshRate = maxMode.refreshRate
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableHighRefreshRate()
        AppearanceStore.load(this)
        PlaylistStore.load(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val app = application as ProjectDownloadApp

        setContent {
            val appearance by AppearanceStore.state.collectAsState()
            val isLight = appearance.themeMode == ThemeMode.LIGHT
            LaunchedEffect(isLight) {
                val style = if (isLight) {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ProjectDownloadTheme(appearance = appearance) {
                BlackHoleAppScreen(app = app, compactDensity = appearance.compactDensity)
            }
        }
    }
}

private enum class StatusTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Done"),
    PAUSED("Paused"),
    FAILED("Failed"),
}

private enum class SortOption(val label: String) {
    SMART("Smart"),
    CREATED("Created"),
    NAME("Name"),
    SIZE("Size"),
    PROGRESS("Progress"),
    SPEED("Speed"),
}

@Composable
private fun BlackHoleAppScreen(app: ProjectDownloadApp, compactDensity: Boolean) {
    val p = BlackHoleTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val downloads by app.queueManager.downloads.collectAsState(initial = emptyList())
    val segmentsMap by app.queueManager.allSegments.collectAsState(initial = emptyMap())
    val rules by app.queueManager.rules.collectAsState(initial = emptyList())
    val queues by app.queueManager.queues.collectAsState(initial = emptyList())
    val taskSpeedHistoryMap by app.queueManager.taskSpeedHistory.collectAsState()
    val torrentStatsMap by app.queueManager.torrentLiveStats.collectAsState()
    val cookieDomains by app.queueManager.cookieStore.domains.collectAsState()
    val netState by app.queueManager.networkMonitor.state.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showCreateQueueDialog by remember { mutableStateOf(false) }
    var showLoginUrlDialog by remember { mutableStateOf(false) }
    var isUpdatingYtDlp by remember { mutableStateOf(false) }
    var refreshTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var detailsTargetId by remember { mutableStateOf<Long?>(null) }
    var showThroughputDialog by remember { mutableStateOf(false) }

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showViewSheet by remember { mutableStateOf(false) }
    var showPlaylistsSheet by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SortOption.SMART) }
    var sortDescending by remember { mutableStateOf(true) }
    var selectedQueueFilter by remember { mutableStateOf<Long?>(null) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    val inSelectionMode = selectedIds.isNotEmpty()

    val speedHistory = remember { mutableStateListOf<Long>().apply { repeat(28) { add(0L) } } }
    val activeDownloading = downloads.filter { it.status == DownloadStatus.DOWNLOADING }
    val totalLiveSpeed = activeDownloading.sumOf { it.speedBytesPerSec }
    val latestTotalSpeed by rememberUpdatedState(totalLiveSpeed)

    LaunchedEffect(Unit) {
        while (true) {
            delay(800L)
            speedHistory.add(latestTotalSpeed)
            if (speedHistory.size > 28) speedHistory.removeAt(0)
        }
    }

    val freeSpaceText = remember(downloads.size) {
        runCatching {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            FormatUtils.formatBytes(stat.availableBytes)
        }.getOrDefault("--")
    }

    val importCookiesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { text ->
                val count = app.queueManager.cookieStore.importNetscapeCookies(text)
                Toast.makeText(
                    context,
                    if (count > 0) "Imported $count encrypted cookies" else "No valid Netscape cookies found",
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                Toast.makeText(context, "Import failed: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openExternal(task: DownloadTask) {
        runCatching {
            val file = File(task.filePath)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, task.mimeType ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
        }.onFailure {
            Toast.makeText(context, "Could not open file: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // Hierarchical back navigation / gesture handling
    BackHandler(enabled = inSelectionMode || showSearchBar || searchQuery.isNotBlank() || selectedTab != 0) {
        when {
            inSelectionMode -> selectedIds = emptySet()
            showSearchBar || searchQuery.isNotBlank() -> {
                showSearchBar = false
                searchQuery = ""
            }
            selectedTab != 0 -> selectedTab = 0
        }
    }

    SwissAmbientCanvas {
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState > initialState
                val enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w ->
                    if (forward) w / 6 else -w / 6
                } + fadeIn(tween(220, easing = FastOutSlowInEasing))
                val exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { w ->
                    if (forward) -w / 8 else w / 8
                } + fadeOut(tween(160, easing = FastOutSlowInEasing))
                enter togetherWith exit
            },
            label = "mainTabTransition",
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) { tab ->
            when (tab) {
                0 -> Column(modifier = Modifier.fillMaxSize()) {
                    SwissHeader(
                        title = if (inSelectionMode) "${selectedIds.size} selected" else "Downloads",
                        trailing = {
                            GlassCircleIconButton(
                                icon = Icons.Rounded.PlaylistPlay,
                                contentDescription = "Playlists",
                                onClick = { showPlaylistsSheet = true },
                            )
                            GlassCircleIconButton(
                                icon = Icons.Rounded.Search,
                                contentDescription = "Search",
                                active = showSearchBar,
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) searchQuery = ""
                                },
                            )
                            GlassCircleIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "View & Sort",
                                onClick = { showViewSheet = true },
                            )
                        },
                    )
                    if (showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search downloads...", color = p.inkMuted) },
                            singleLine = true,
                            shape = CircleShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = p.glass,
                                unfocusedContainerColor = p.glass,
                                focusedBorderColor = p.accent,
                                unfocusedBorderColor = p.hairline,
                            ),
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, "Clear")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(bottom = 10.dp),
                        )
                    }
                    DownloadsTab(
                        downloads = downloads,
                        segmentsMap = segmentsMap,
                        queues = queues,
                        selectedQueueId = selectedQueueFilter,
                        onSelectQueue = { selectedQueueFilter = it },
                        onToggleQueuePaused = { qId, paused -> app.queueManager.toggleQueuePaused(qId, paused) },
                        onCreateQueue = { showCreateQueueDialog = true },
                        networkLabel = if (netState.isUnmetered) "WI-FI" else if (netState.isConnected) "CELLULAR" else "OFFLINE",
                        totalSpeed = totalLiveSpeed,
                        speedHistory = speedHistory.toList(),
                        freeSpaceText = freeSpaceText,
                        searchQuery = searchQuery,
                        sortOption = sortOption,
                        sortDescending = sortDescending,
                        compactDensity = compactDensity,
                        selectedIds = selectedIds,
                        onToggleAll = {
                            if (activeDownloading.isNotEmpty()) {
                                app.queueManager.pauseAll()
                            } else {
                                downloads.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.WAITING_NETWORK }
                                    .forEach { app.queueManager.resume(it.id) }
                            }
                        },
                        onOpenThroughput = { showThroughputDialog = true },
                        onPause = { app.queueManager.pause(it) },
                        onResume = { app.queueManager.resume(it) },
                        onOpenExternal = ::openExternal,
                        onCardClick = { task ->
                            if (inSelectionMode) {
                                selectedIds = if (task.id in selectedIds) selectedIds - task.id else selectedIds + task.id
                            } else {
                                detailsTargetId = task.id
                            }
                        },
                        onCardLongPress = { task ->
                            selectedIds = if (task.id in selectedIds) selectedIds - task.id else selectedIds + task.id
                        },
                    )
                }

                1 -> Column(modifier = Modifier.fillMaxSize()) {
                    SwissHeader(title = "Anime Hub")
                    AnimeHubScreen(app = app, modifier = Modifier.weight(1f))
                }

                2 -> Column(modifier = Modifier.fillMaxSize()) {
                    SwissHeader(
                        title = "Rules",
                        trailing = {
                            Surface(shape = CircleShape, color = p.glass, border = BorderStroke(1.dp, p.hairline)) {
                                Text(
                                    text = "AUTO-SORT ON",
                                    fontFamily = ArchivoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.ink,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        },
                    )
                    RulesTab(
                        rules = rules,
                        modifier = Modifier.weight(1f),
                        onToggle = { id, enabled -> app.queueManager.toggleRule(id, enabled) },
                        onDelete = { id -> app.queueManager.deleteRule(id) },
                    )
                }

                3 -> SettingsFlowScreen(
                    app = app,
                    baseDir = app.queueManager.defaultBaseDir(),
                    freeSpaceText = freeSpaceText,
                    netConnected = netState.isConnected,
                    netUnmetered = netState.isUnmetered,
                    cookieDomains = cookieDomains,
                    isUpdatingYtDlp = isUpdatingYtDlp,
                    onRequestBatteryExemption = {
                        val pm = context.getSystemService(PowerManager::class.java)
                        if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            }
                        } else {
                            Toast.makeText(context, "Already unrestricted", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenLoginWebView = { showLoginUrlDialog = true },
                    onImportCookiesFile = { importCookiesLauncher.launch(arrayOf("text/*", "*/*")) },
                    onClearDomainCookies = { domain -> app.queueManager.cookieStore.clearDomain(domain) },
                    onUpdateYtDlp = {
                        if (!isUpdatingYtDlp) {
                            isUpdatingYtDlp = true
                            scope.launch {
                                val msg = app.queueManager.updateYtDlp()
                                    .getOrElse { "Update failed: ${it.message}" }
                                isUpdatingYtDlp = false
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                )
            }
        }

        // Bulk Action Bar OR Floating Glass Nav Dock
        if (selectedTab == 0 && inSelectionMode) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                shape = CircleShape,
                color = p.glassStrong,
                border = BorderStroke(1.dp, p.hairline),
                shadowElevation = if (p.isLight) 10.dp else 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(onClick = { selectedIds = downloads.map { it.id }.toSet() }) {
                        Icon(Icons.Rounded.SelectAll, "Select All", tint = p.ink)
                    }
                    IconButton(onClick = {
                        selectedIds.forEach { app.queueManager.resume(it) }
                        selectedIds = emptySet()
                    }) { Icon(Icons.Rounded.PlayArrow, "Resume", tint = p.ink) }
                    IconButton(onClick = {
                        selectedIds.forEach { app.queueManager.pause(it) }
                        selectedIds = emptySet()
                    }) { Icon(Icons.Rounded.Pause, "Pause", tint = p.ink) }
                    IconButton(onClick = {
                        selectedIds.forEach { app.queueManager.delete(it, false) }
                        selectedIds = emptySet()
                    }) { Icon(Icons.Rounded.Delete, "Delete", tint = p.err) }
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Rounded.Close, "Close", tint = p.inkMuted)
                    }
                }
            }
        } else {
            FloatingGlassNavBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onAddClick = {
                    if (selectedTab == 2) showAddRuleDialog = true else showAddSheet = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            )
        }
    }

    if (showPlaylistsSheet) {
        PlaylistsSheet(onDismiss = { showPlaylistsSheet = false })
    }

    if (showAddSheet) {
        DownloadPopupSheet(
            initialUrl = "",
            probe = { url, headers -> app.queueManager.probeUrl(url, headers) },
            fetchYtDlpInfo = { url -> app.queueManager.fetchYtDlpInfo(url) },
            hasSavedCookies = { url -> app.queueManager.hasSavedCookiesFor(url) },
            queues = queues,
            onCreateQueue = { name, maxConc, startPaused -> app.queueManager.createQueue(name, maxConc, startPaused) },
            availableBytes = app.queueManager.availableStorageBytes(),
            checkDuplicate = { url -> app.queueManager.findDuplicateByUrl(url) != null },
            onConfirm = { request ->
                showAddSheet = false
                scope.launch { app.queueManager.enqueue(request) }
            },
            onDismiss = { showAddSheet = false },
        )
    }

    detailsTargetId?.let { id ->
        val target = downloads.firstOrNull { it.id == id }
        if (target != null) {
            val events by app.queueManager.observeEvents(target.id).collectAsState(initial = emptyList())
            val torrentFiles by app.queueManager.observeTorrentFiles(target.id).collectAsState(initial = emptyList())
            DownloadDetailsSheet(
                task = target,
                segments = segmentsMap[target.id].orEmpty(),
                events = events,
                speedHistory = taskSpeedHistoryMap[target.id].orEmpty(),
                queues = queues,
                torrentFiles = torrentFiles,
                torrentStats = torrentStatsMap[target.id],
                onSetFilePriority = { fileIdx, prio -> app.queueManager.setTorrentFilePriority(target.id, fileIdx, prio) },
                onSetAllFilesPriority = { prio -> app.queueManager.setAllTorrentFilesPriority(target.id, prio) },
                onOpenTorrentFile = { file ->
                    runCatching {
                        val f = File(target.destinationDir, file.path)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "*/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Open with"))
                    }.onFailure {
                        Toast.makeText(context, "File not ready: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteTorrentFile = { file ->
                    app.queueManager.setTorrentFilePriority(target.id, file.fileIndex, FilePriority.SKIP)
                    runCatching { File(target.destinationDir, file.path).delete() }
                    Toast.makeText(context, "Skipped ${file.path.substringAfterLast('/')}", Toast.LENGTH_SHORT).show()
                },
                onForceRecheck = {
                    val ok = app.queueManager.forceRecheckTorrent(target.id)
                    Toast.makeText(context, if (ok) "Force recheck started" else "Resume torrent first", Toast.LENGTH_SHORT).show()
                },
                onStopSeeding = {
                    app.queueManager.stopSeeding(target.id)
                    Toast.makeText(context, "Stopped seeding", Toast.LENGTH_SHORT).show()
                },
                onMoveToQueue = { qId -> app.queueManager.moveToQueue(target.id, qId) },
                onPauseResume = {
                    if (target.status == DownloadStatus.DOWNLOADING || target.status == DownloadStatus.PROBING || target.status == DownloadStatus.QUEUED) {
                        app.queueManager.pause(target.id)
                    } else {
                        app.queueManager.resume(target.id)
                    }
                },
                onOpenExternal = { openExternal(target) },
                onRefreshLink = { detailsTargetId = null; refreshTarget = target },
                onDelete = { deleteFile -> app.queueManager.delete(target.id, deleteFile); detailsTargetId = null },
                onDismiss = { detailsTargetId = null },
            )
        }
    }

    if (showViewSheet) {
        ViewOptionsSheet(
            sortOption = sortOption,
            sortDescending = sortDescending,
            onSelectSort = { sortOption = it },
            onSelectDescending = { sortDescending = it },
            onStartSelectMode = {
                showViewSheet = false
                if (downloads.isNotEmpty()) selectedIds = setOf(downloads.first().id)
            },
            onPauseAll = { app.queueManager.pauseAll(); showViewSheet = false },
            onResumeAll = {
                downloads.filter { it.status == DownloadStatus.PAUSED }.forEach { app.queueManager.resume(it.id) }
                showViewSheet = false
            },
            onClearCompleted = {
                downloads.filter { it.status == DownloadStatus.COMPLETED }.forEach { app.queueManager.delete(it.id, false) }
                showViewSheet = false
            },
            onDismiss = { showViewSheet = false },
        )
    }

    if (showThroughputDialog) {
        val queuedCount = downloads.count { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.WAITING_NETWORK }
        val failedCount = downloads.count { it.status == DownloadStatus.FAILED }
        AlertDialog(
            onDismissRequest = { showThroughputDialog = false },
            title = { Text("Live Throughput") },
            text = {
                Text("${FormatUtils.formatSpeed(totalLiveSpeed)} · Free $freeSpaceText\nActive: ${activeDownloading.size} · Queued: $queuedCount · Failed: $failedCount")
            },
            confirmButton = {
                Button(onClick = { app.queueManager.pauseAll(); showThroughputDialog = false }, shape = CircleShape) { Text("Pause All") }
            },
            dismissButton = {
                TextButton(onClick = {
                    downloads.filter { it.status == DownloadStatus.PAUSED }.forEach { app.queueManager.resume(it.id) }
                    showThroughputDialog = false
                }) { Text("Resume All") }
            },
        )
    }

    if (showLoginUrlDialog) {
        var siteUrl by remember { mutableStateOf(LoginWebViewActivity.DEFAULT_URL) }
        AlertDialog(
            onDismissRequest = { showLoginUrlDialog = false },
            title = { Text("Sign in for Cookies") },
            text = {
                OutlinedTextField(
                    value = siteUrl,
                    onValueChange = { siteUrl = it },
                    label = { Text("Login URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLoginUrlDialog = false
                        context.startActivity(Intent(context, LoginWebViewActivity::class.java).putExtra(LoginWebViewActivity.EXTRA_URL, siteUrl.trim()))
                    },
                    enabled = siteUrl.trim().startsWith("http"),
                ) { Text("Open") }
            },
            dismissButton = { TextButton(onClick = { showLoginUrlDialog = false }) { Text("Cancel") } },
        )
    }

    refreshTarget?.let { task ->
        var newUrl by remember { mutableStateOf(task.url) }
        AlertDialog(
            onDismissRequest = { refreshTarget = null },
            title = { Text("Refresh Expired Link") },
            text = {
                OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("New URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = { app.queueManager.refreshLink(task.id, newUrl); refreshTarget = null }, enabled = newUrl.trim().startsWith("http")) { Text("Resume") }
            },
            dismissButton = { TextButton(onClick = { refreshTarget = null }) { Text("Cancel") } },
        )
    }

    if (showCreateQueueDialog) {
        var name by remember { mutableStateOf("") }
        var maxConcurrent by remember { mutableStateOf("2") }
        var startPaused by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreateQueueDialog = false },
            title = { Text("New Queue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Queue name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = maxConcurrent, onValueChange = { maxConcurrent = it.filter(Char::isDigit) }, label = { Text("Max concurrent") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Start paused", fontSize = 13.sp)
                        Switch(checked = startPaused, onCheckedChange = { startPaused = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = { app.queueManager.createQueue(name, maxConcurrent.toIntOrNull() ?: 2, startPaused); showCreateQueueDialog = false }, enabled = name.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateQueueDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddRuleDialog) {
        AddRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onAdd = { rule -> app.queueManager.addRule(rule); showAddRuleDialog = false },
        )
    }
}

@Composable
private fun DownloadsTab(
    downloads: List<DownloadTask>,
    segmentsMap: Map<Long, List<DownloadSegment>>,
    queues: List<DownloadQueue>,
    selectedQueueId: Long?,
    onSelectQueue: (Long?) -> Unit,
    onToggleQueuePaused: (Long, Boolean) -> Unit,
    onCreateQueue: () -> Unit,
    networkLabel: String,
    totalSpeed: Long,
    speedHistory: List<Long>,
    freeSpaceText: String,
    searchQuery: String,
    sortOption: SortOption,
    sortDescending: Boolean,
    compactDensity: Boolean,
    selectedIds: Set<Long>,
    onToggleAll: () -> Unit,
    onOpenThroughput: () -> Unit,
    onPause: (Long) -> Unit,
    onResume: (Long) -> Unit,
    onOpenExternal: (DownloadTask) -> Unit,
    onCardClick: (DownloadTask) -> Unit,
    onCardLongPress: (DownloadTask) -> Unit,
) {
    val p = BlackHoleTheme.palette
    var statusTab by remember { mutableStateOf(StatusTab.ALL) }

    val activeAll = remember(downloads) { downloads.filter { it.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.QUEUED) } }
    val completedAll = remember(downloads) { downloads.filter { it.status == DownloadStatus.COMPLETED } }
    val pausedAll = remember(downloads) { downloads.filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.WAITING_NETWORK } }
    val failedAll = remember(downloads) { downloads.filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED } }

    val filtered = remember(downloads, statusTab, selectedQueueId, searchQuery, sortOption, sortDescending) {
        val base = downloads.filter { task ->
            val queueOk = selectedQueueId == null || task.queueId == selectedQueueId
            val statusOk = when (statusTab) {
                StatusTab.ALL -> true
                StatusTab.ACTIVE -> task.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.QUEUED)
                StatusTab.COMPLETED -> task.status == DownloadStatus.COMPLETED
                StatusTab.PAUSED -> task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.WAITING_NETWORK
                StatusTab.FAILED -> task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED
            }
            val queryOk = searchQuery.isBlank() || task.fileName.contains(searchQuery.trim(), ignoreCase = true)
            queueOk && statusOk && queryOk
        }
        when (sortOption) {
            SortOption.SMART -> base.sortedBy {
                when (it.status) {
                    DownloadStatus.DOWNLOADING -> 0; DownloadStatus.PROBING -> 1; DownloadStatus.QUEUED -> 2
                    DownloadStatus.FAILED -> 3; DownloadStatus.WAITING_NETWORK -> 4; DownloadStatus.PAUSED -> 5
                    DownloadStatus.COMPLETED -> 6; DownloadStatus.CANCELLED -> 7
                }
            }
            SortOption.CREATED -> if (sortDescending) base.sortedByDescending { it.createdAt } else base.sortedBy { it.createdAt }
            SortOption.NAME -> if (sortDescending) base.sortedByDescending { it.fileName.lowercase() } else base.sortedBy { it.fileName.lowercase() }
            SortOption.SIZE -> if (sortDescending) base.sortedByDescending { it.totalBytes } else base.sortedBy { it.totalBytes }
            SortOption.PROGRESS -> if (sortDescending) base.sortedByDescending { it.progressFraction } else base.sortedBy { it.progressFraction }
            SortOption.SPEED -> if (sortDescending) base.sortedByDescending { it.speedBytesPerSec } else base.sortedBy { it.speedBytesPerSec }
        }
    }

    val activeStatuses = remember {
        setOf(
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PROBING,
            DownloadStatus.QUEUED,
            DownloadStatus.PAUSED,
            DownloadStatus.WAITING_NETWORK,
        )
    }
    val inProgress = remember(filtered) { filtered.filter { it.status in activeStatuses } }
    val recent = remember(filtered) { filtered.filterNot { it.status in activeStatuses } }
    val activeQueueName = queues.firstOrNull { it.id == selectedQueueId }?.name ?: "MAIN QUEUE"

    LazyColumn(
        contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LiveThroughputHero(
                networkLabel = networkLabel,
                activeCount = activeAll.size,
                totalSpeedBytesPerSec = totalSpeed,
                speedHistory = speedHistory,
                queueLabel = activeQueueName,
                freeSpaceText = freeSpaceText,
                hasActiveDownloads = activeAll.isNotEmpty(),
                onToggleAll = onToggleAll,
                onClickArea = onOpenThroughput,
            )
        }

        // Status Pill Tabs
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SwissPillFilter("All (${downloads.size})", statusTab == StatusTab.ALL, { statusTab = StatusTab.ALL })
                SwissPillFilter("Active (${activeAll.size})", statusTab == StatusTab.ACTIVE, { statusTab = StatusTab.ACTIVE })
                SwissPillFilter("Done (${completedAll.size})", statusTab == StatusTab.COMPLETED, { statusTab = StatusTab.COMPLETED })
                SwissPillFilter("Paused (${pausedAll.size})", statusTab == StatusTab.PAUSED, { statusTab = StatusTab.PAUSED })
                SwissPillFilter("Failed (${failedAll.size})", statusTab == StatusTab.FAILED, { statusTab = StatusTab.FAILED })
            }
        }

        // Active & Paused Cards (kept in identical rounded glass shell for silky morphing)
        items(inProgress, key = { it.id }) { task ->
            SwissActiveDownloadCard(
                task = task,
                segments = segmentsMap[task.id].orEmpty(),
                compact = compactDensity,
                isSelected = task.id in selectedIds,
                onPause = { onPause(task.id) },
                onResume = { onResume(task.id) },
                onClick = { onCardClick(task) },
                onLongPress = { onCardLongPress(task) },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .animateItem(),
            )
        }

        // Recent individual cards
        if (recent.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT",
                    fontFamily = ArchivoFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    color = p.inkMuted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
            }
            items(recent, key = { it.id }) { task ->
                SwissGlassCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .animateItem(),
                ) {
                    SwissRecentRow(
                        task = task,
                        isSelected = task.id in selectedIds,
                        onResume = { onResume(task.id) },
                        onOpenExternal = { onOpenExternal(task) },
                        onClick = { onCardClick(task) },
                        onLongPress = { onCardLongPress(task) },
                    )
                }
            }
        }

        // Compact Queue Bar
        if (queues.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SwissPillFilter("All Queues", selectedQueueId == null, { onSelectQueue(null) })
                    queues.forEach { q ->
                        SwissPillFilter(
                            text = if (q.isPaused) "${q.name} (Paused)" else q.name,
                            selected = selectedQueueId == q.id,
                            dotColor = if (q.isPaused) p.warn else null,
                            onClick = { onSelectQueue(if (selectedQueueId == q.id) null else q.id) },
                        )
                    }
                    TextButton(onClick = onCreateQueue) { Text("+ Queue", color = p.accent) }
                    selectedQueueId?.let { qId ->
                        queues.firstOrNull { it.id == qId }?.let { q ->
                            TextButton(onClick = { onToggleQueuePaused(q.id, !q.isPaused) }) {
                                Text(if (q.isPaused) "Start" else "Pause", color = p.accent)
                            }
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nothing here yet", fontWeight = FontWeight.Bold, color = p.ink)
                        Text("Tap + or share a link from your browser", fontSize = 13.sp, color = p.inkMuted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwissActiveDownloadCard(
    task: DownloadTask,
    segments: List<DownloadSegment>,
    compact: Boolean,
    isSelected: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = BlackHoleTheme.palette
    val isPaused = task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.WAITING_NETWORK
    val eyebrow = when {
        isPaused && task.status == DownloadStatus.WAITING_NETWORK -> "WAITING FOR NETWORK"
        isPaused -> "${task.engineType.name} · PAUSED"
        task.engineType == EngineType.TORRENT -> "BITTORRENT · ${task.activeThreads} SEEDS"
        task.engineType == EngineType.YTDLP -> "YT-DLP · VIDEO"
        else -> "HTTP · ${task.activeThreads}/${task.maxThreads} THREADS"
    }
    val targetEyebrowColor = when {
        isPaused -> p.warn
        task.engineType == EngineType.TORRENT -> p.accent
        else -> p.inkMuted
    }
    val eyebrowColor by animateColorAsState(
        targetValue = targetEyebrowColor,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "cardEyebrowColor",
    )
    val progressColor by animateColorAsState(
        targetValue = when {
            isPaused -> p.inkMuted.copy(alpha = 0.6f)
            task.engineType == EngineType.TORRENT -> p.accent
            else -> p.ink
        },
        animationSpec = tween(280, easing = FastOutSlowInEasing),
        label = "cardProgressColor",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isPaused) p.ink.copy(alpha = 0.80f) else p.ink,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "cardTitleColor",
    )

    SwissGlassCard(
        accentTinted = (task.engineType == EngineType.TORRENT && !isPaused) || isSelected,
        modifier = modifier
            .animateContentSize(animationSpec = tween(260, easing = FastOutSlowInEasing))
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = eyebrow,
                        fontFamily = ArchivoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = eyebrowColor,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = task.fileName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    AnimatedContent(
                        targetState = isPaused,
                        transitionSpec = {
                            fadeIn(tween(200, easing = FastOutSlowInEasing)) togetherWith
                                fadeOut(tween(150, easing = FastOutSlowInEasing))
                        },
                        label = "cardSubtitle",
                    ) { paused ->
                        Text(
                            text = if (paused) {
                                "${FormatUtils.formatBytes(task.downloadedBytes)} / ${FormatUtils.formatBytes(task.totalBytes)} · Paused"
                            } else {
                                "${FormatUtils.formatSpeed(task.speedBytesPerSec)} · ${FormatUtils.formatEta(task.etaSeconds)} left"
                            },
                            fontFamily = ArchivoFontFamily,
                            fontSize = 12.sp,
                            color = p.inkMuted,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${(task.progressFraction * 100).toInt()}%",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = titleColor,
                    )
                    if (isSelected) {
                        Surface(modifier = Modifier.size(36.dp), shape = CircleShape, color = p.accent) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, tint = p.onAccent, modifier = Modifier.size(18.dp)) }
                        }
                    } else {
                        AnimatedContent(
                            targetState = isPaused,
                            transitionSpec = {
                                (fadeIn(tween(180)) + androidx.compose.animation.scaleIn(tween(200), initialScale = 0.78f)) togetherWith
                                    (fadeOut(tween(140)) + androidx.compose.animation.scaleOut(tween(140), targetScale = 0.78f))
                            },
                            label = "pauseResumeBtn",
                        ) { paused ->
                            GlassCircleIconButton(
                                icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (paused) "Resume" else "Pause",
                                onClick = if (paused) onResume else onPause,
                                size = 36.dp,
                                active = paused,
                            )
                        }
                    }
                }
            }
            SegmentedProgressBar(
                totalBytes = task.totalBytes,
                fallbackProgress = task.progressFraction,
                segments = segments,
                fillColor = progressColor,
                isActive = !isPaused && task.status == DownloadStatus.DOWNLOADING,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwissRecentRow(
    task: DownloadTask,
    isSelected: Boolean,
    onResume: () -> Unit,
    onOpenExternal: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val p = BlackHoleTheme.palette
    val dotColor = when (task.status) {
        DownloadStatus.COMPLETED -> p.ok
        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> p.err
        else -> p.warn
    }
    val subtitle = when (task.status) {
        DownloadStatus.COMPLETED -> "Completed · ${FormatUtils.formatBytes(task.totalBytes.takeIf { it > 0 } ?: task.downloadedBytes)}"
        DownloadStatus.PAUSED, DownloadStatus.WAITING_NETWORK -> "Paused · ${(task.progressFraction * 100).toInt()}% · ${FormatUtils.formatBytes(task.downloadedBytes)}"
        DownloadStatus.FAILED -> "Failed · ${task.errorMessage?.take(34) ?: "Tap to retry"}"
        else -> task.status.name
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) p.accent.copy(alpha = 0.12f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Column(modifier = Modifier.weight(1f)) {
            Text(task.fileName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = subtitle,
                fontFamily = ArchivoFontFamily,
                fontSize = 11.sp,
                color = if (task.status == DownloadStatus.FAILED) p.err else p.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val context = LocalContext.current
        GlassCircleIconButton(
            icon = Icons.Rounded.FolderOpen,
            contentDescription = "Open in File Manager",
            tint = p.inkMuted,
            size = 34.dp,
            onClick = { openInFileManager(context, task.filePath.ifBlank { task.destinationDir }) },
        )
        Spacer(Modifier.width(6.dp))
        val actionIcon = when (task.status) {
            DownloadStatus.COMPLETED -> Icons.AutoMirrored.Rounded.OpenInNew
            DownloadStatus.FAILED -> Icons.Rounded.Refresh
            else -> Icons.Rounded.PlayArrow
        }
        GlassCircleIconButton(
            icon = actionIcon,
            contentDescription = "Action",
            tint = if (task.status == DownloadStatus.FAILED) p.err else p.ink,
            size = 36.dp,
            onClick = { if (task.status == DownloadStatus.COMPLETED) onOpenExternal() else onResume() },
        )
    }
}

@Composable
private fun RulesTab(
    rules: List<OrganizationRule>,
    modifier: Modifier = Modifier,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val p = BlackHoleTheme.palette
    var builtInEnabled by remember { mutableStateOf(true) }
    var sampleTemplate by remember { mutableStateOf("{clean} - {ep}.{ext}") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SwissGlassCard(accentTinted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("BUILT-IN · 9 CATEGORIES", fontFamily = ArchivoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.accent)
                        Text("Extension Auto-Organize", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.ink)
                        Text("Video · Audio · Archive · APK · Docs…", fontSize = 12.sp, color = p.inkMuted)
                    }
                    Switch(checked = builtInEnabled, onCheckedChange = { builtInEnabled = it })
                }
            }
        }

        if (rules.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CUSTOM RULES (${rules.size})", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                    Text("PRIORITY ORDER", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                }
            }
            items(rules, key = { it.id }) { rule ->
                SwissGlassCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            val eyebrow = buildList {
                                if (rule.extensions.isNotEmpty()) add("EXT: ${rule.extensions.joinToString(", ").uppercase()}")
                                val dom = rule.domainContains
                                if (!dom.isNullOrBlank()) add("DOMAIN: ${dom.uppercase()}")
                            }.joinToString(" · ")
                            Text(eyebrow.ifBlank { "CUSTOM" }, fontFamily = ArchivoFontFamily, fontSize = 10.sp, color = p.accent)
                            Text(rule.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                            Text(
                                text = "→ /${rule.targetCategory.folderName}" + (rule.customSubfolder?.let { "/$it" } ?: "") + (rule.renameTemplate?.let { "/$it" } ?: ""),
                                fontFamily = ArchivoFontFamily,
                                fontSize = 11.sp,
                                color = p.inkMuted,
                            )
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { onToggle(rule.id, it) })
                        IconButton(onClick = { onDelete(rule.id) }) { Icon(Icons.Rounded.Delete, null, tint = p.inkMuted) }
                    }
                }
            }
        }

        // Inline Live Name Formatter Preview Card (matching rules_swiss_glass!)
        item {
            Text("NAME FORMATTER PREVIEW", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
            Spacer(Modifier.height(6.dp))
            val preview = sampleTemplate
                .replace("{name}", "[SubsPlease] Sousou no Frieren - 28 (1080p)")
                .replace("{clean}", "Sousou no Frieren")
                .replace("{group}", "SubsPlease")
                .replace("{ep}", "28")
                .replace("{res}", "1080p")
                .replace("{codec}", "HEVC")
                .replace("{ext}", "mkv")
            SwissGlassCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("INPUT", fontFamily = ArchivoFontFamily, fontSize = 10.sp, color = p.inkMuted)
                    Text("[SubsPlease] Sousou no Frieren - 28 (1080p).mkv", fontFamily = ArchivoFontFamily, fontSize = 12.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("{clean}", "{group}", "{ep}", "{res}", "{ext}").forEach { tok ->
                            val used = sampleTemplate.contains(tok)
                            SwissPillFilter(
                                text = tok,
                                selected = used,
                                onClick = { sampleTemplate = if (used) sampleTemplate.replace(tok, "").trim() else "$sampleTemplate $tok".trim() },
                            )
                        }
                    }
                    HorizontalDivider(color = p.hairline)
                    Text("OUTPUT", fontFamily = ArchivoFontFamily, fontSize = 10.sp, color = p.accent)
                    Text(preview, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewOptionsSheet(
    sortOption: SortOption,
    sortDescending: Boolean,
    onSelectSort: (SortOption) -> Unit,
    onSelectDescending: (Boolean) -> Unit,
    onStartSelectMode: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearCompleted: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = BlackHoleTheme.palette
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.canvas) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("View & Sort", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = p.ink)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortOption.entries.forEach { option ->
                    SwissPillFilter(option.label, sortOption == option, { onSelectSort(option) })
                }
            }
            if (sortOption != SortOption.SMART) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SwissPillFilter("Ascending", !sortDescending, { onSelectDescending(false) })
                    SwissPillFilter("Descending", sortDescending, { onSelectDescending(true) })
                }
            }
            SwissGlassCard {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onStartSelectMode, modifier = Modifier.fillMaxWidth()) { Text("Select tasks") }
                    TextButton(onClick = onPauseAll, modifier = Modifier.fillMaxWidth()) { Text("Pause All") }
                    TextButton(onClick = onResumeAll, modifier = Modifier.fillMaxWidth()) { Text("Resume All") }
                    TextButton(onClick = onClearCompleted, modifier = Modifier.fillMaxWidth()) { Text("Clear completed records") }
                }
            }
        }
    }
}

@Composable
private fun AddRuleDialog(onDismiss: () -> Unit, onAdd: (OrganizationRule) -> Unit) {
    var name by remember { mutableStateOf("") }
    var extensions by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var subfolder by remember { mutableStateOf("") }
    var renameTemplate by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DownloadCategory.VIDEO) }
    val tokens = listOf("{clean}", "{name}", "{group}", "{ep}", "{res}", "{codec}", "{ext}")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Auto-Organize Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = extensions, onValueChange = { extensions = it }, label = { Text("Extensions (e.g. mkv,mp4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text("Domain contains (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subfolder, onValueChange = { subfolder = it }, label = { Text("Subfolder (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = renameTemplate, onValueChange = { renameTemplate = it }, label = { Text("Name formatter (optional)") }, placeholder = { Text("{clean} [{res}].{ext}") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tokens.forEach { tok -> FilterChip(selected = false, onClick = { renameTemplate += tok }, label = { Text(tok, fontSize = 11.sp) }) }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DownloadCategory.entries.forEach { cat -> FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.displayName) }) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(
                        OrganizationRule(
                            name = name.trim().ifBlank { "Custom Rule" },
                            extensions = extensions.split(",").map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() },
                            domainContains = domain.trim().ifBlank { null },
                            targetCategory = category,
                            customSubfolder = subfolder.trim().ifBlank { null },
                            renameTemplate = renameTemplate.trim().ifBlank { null },
                        ),
                    )
                },
                enabled = extensions.isNotBlank() || domain.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
