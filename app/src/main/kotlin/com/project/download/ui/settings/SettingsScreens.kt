package com.project.download.ui.settings

import android.content.Context
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.download.ProjectDownloadApp
import com.project.download.core.network.BandwidthLimiter
import com.project.download.ui.components.GlassCircleIconButton
import com.project.download.ui.components.SegmentedProgressBar
import com.project.download.ui.components.SwissGlassCard
import com.project.download.ui.components.SwissHeader
import com.project.download.ui.components.SwissPillFilter
import com.project.download.ui.theme.AccentPreset
import com.project.download.ui.theme.AppearanceStore
import com.project.download.ui.theme.BlackHoleTheme
import com.project.download.ui.theme.ArchivoFontFamily
import com.project.download.ui.theme.ThemeMode
import kotlinx.coroutines.launch

enum class SettingsPage {
    HOME,
    ACCOUNTS,
    GENERAL,
    APPEARANCE,
    NOTIFICATIONS,
    DOWNLOAD_ENGINE,
    BITTORRENT,
    YTDLP,
    DOCTOR,
    ABOUT,
}

@Composable
fun SettingsFlowScreen(
    app: ProjectDownloadApp,
    baseDir: String,
    freeSpaceText: String,
    netConnected: Boolean,
    netUnmetered: Boolean,
    cookieDomains: Map<String, Int>,
    isUpdatingYtDlp: Boolean,
    onRequestBatteryExemption: () -> Unit,
    onOpenLoginWebView: () -> Unit,
    onImportCookiesFile: () -> Unit,
    onClearDomainCookies: (String) -> Unit,
    onUpdateYtDlp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by remember { mutableStateOf(SettingsPage.HOME) }
    val p = BlackHoleTheme.palette
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("blackhole_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var autoResume by remember { mutableStateOf(prefs.getBoolean("auto_resume_on_start", true)) }
    var limitMb by remember { mutableIntStateOf(prefs.getInt("global_limit_mb", 0)) }
    var seedAfter by remember { mutableStateOf(prefs.getBoolean("bt_seed_after", false)) }
    var trackerCount by remember { mutableIntStateOf(app.queueManager.torrentEngine.extraTrackers.size) }
    var fetching by remember { mutableStateOf(false) }
    val pm = remember { context.getSystemService(PowerManager::class.java) }
    val batteryOk = remember { pm.isIgnoringBatteryOptimizations(context.packageName) }

    BackHandler(enabled = page != SettingsPage.HOME) {
        page = SettingsPage.HOME
    }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val forward = targetState != SettingsPage.HOME
            val enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w ->
                if (forward) w / 4 else -w / 6
            } + fadeIn(tween(220, easing = FastOutSlowInEasing))
            val exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { w ->
                if (forward) -w / 6 else w / 4
            } + fadeOut(tween(150, easing = FastOutSlowInEasing))
            enter togetherWith exit
        },
        label = "settingsPageTransition",
        modifier = modifier,
    ) { currentPage ->
    when (currentPage) {
        SettingsPage.HOME -> SettingsHomeScreen(
            cookieCount = cookieDomains.size,
            trackerCount = app.queueManager.torrentEngine.extraTrackers.size,
            onNavigate = { page = it },
            modifier = modifier,
        )
        SettingsPage.APPEARANCE -> AppearanceScreen(
            onBack = { page = SettingsPage.HOME },
            modifier = modifier,
        )
        SettingsPage.ACCOUNTS -> SubPageScaffold("Accounts & Cookies", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard(accentTinted = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Encrypted Cookie Store", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                        Text("Android Keystore AES-256-GCM. Shared automatically by HTTP (Google Drive, cloud) and yt-dlp.", fontSize = 13.sp, color = p.inkMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenLoginWebView, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)) { Text("Sign in") }
                            OutlinedButton(onClick = onImportCookiesFile, shape = CircleShape, border = BorderStroke(1.dp, p.hairline)) { Text("Import cookies.txt") }
                        }
                    }
                }
            }
            if (cookieDomains.isNotEmpty()) {
                item {
                    SwissGlassCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            cookieDomains.entries.forEachIndexed { idx, (domain, count) ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(domain, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                                        Text("$count cookies stored", fontSize = 12.sp, color = p.inkMuted)
                                    }
                                    IconButton(onClick = { onClearDomainCookies(domain) }) {
                                        Icon(Icons.Rounded.Delete, null, tint = p.err)
                                    }
                                }
                                if (idx < cookieDomains.size - 1) HorizontalDivider(color = p.hairline)
                            }
                        }
                    }
                }
            }
        }
        SettingsPage.GENERAL -> SubPageScaffold("General", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("DEFAULT FOLDER", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                        Text(baseDir, fontSize = 13.sp, color = p.ink)
                        HorizontalDivider(color = p.hairline)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-resume on startup", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                                Text("Continue interrupted tasks when BlackHole opens", fontSize = 12.sp, color = p.inkMuted)
                            }
                            Switch(checked = autoResume, onCheckedChange = {
                                autoResume = it
                                prefs.edit().putBoolean("auto_resume_on_start", it).apply()
                            })
                        }
                    }
                }
            }
        }
        SettingsPage.NOTIFICATIONS -> SubPageScaffold("Notifications", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Active Downloads", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                        Text("Shows live speed, ETA, progress, and Pause All controls.", fontSize = 12.sp, color = p.inkMuted)
                        HorizontalDivider(color = p.hairline)
                        Text("Completed Downloads", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                        Text("Includes direct Open & Share action buttons.", fontSize = 12.sp, color = p.inkMuted)
                        HorizontalDivider(color = p.hairline)
                        Text("New Anime Episodes", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                        Text("Managed inside Anime Hub → Library → Auto-check.", fontSize = 12.sp, color = p.inkMuted)
                    }
                }
            }
        }
        SettingsPage.DOWNLOAD_ENGINE -> SubPageScaffold("Download Engine", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Global Speed Limit", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = p.ink)
                        Text(if (limitMb == 0) "Currently: Unlimited" else "Currently capped at $limitMb MB/s", fontSize = 12.sp, color = p.inkMuted)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 1, 2, 5, 10, 20).forEach { cap ->
                                SwissPillFilter(
                                    text = if (cap == 0) "Unlimited" else "$cap MB/s",
                                    selected = limitMb == cap,
                                    onClick = {
                                        limitMb = cap
                                        prefs.edit().putInt("global_limit_mb", cap).apply()
                                        BandwidthLimiter.setGlobalDownloadLimit(cap * 1024L * 1024L)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Dynamic Work-Stealing", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                        Text("Up to 16 parallel threads per HTTP file with 128 KB socket reads and 512 KB batched disk writes.", fontSize = 12.sp, color = p.inkMuted)
                    }
                }
            }
        }
        SettingsPage.BITTORRENT -> SubPageScaffold("BitTorrent", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Seed after complete", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                                Text("Off saves battery & mobile data", fontSize = 12.sp, color = p.inkMuted)
                            }
                            Switch(checked = seedAfter, onCheckedChange = {
                                seedAfter = it
                                app.queueManager.torrentEngine.seedAfterComplete = it
                                prefs.edit().putBoolean("bt_seed_after", it).apply()
                            })
                        }
                        HorizontalDivider(color = p.hairline)
                        Text("Tracker Boost", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                        Text(
                            text = if (trackerCount > 0) "$trackerCount community trackers loaded" else "Fetch best community trackers to speed up slow magnets",
                            fontSize = 12.sp,
                            color = p.inkMuted,
                        )
                        Button(
                            onClick = {
                                if (!fetching) {
                                    fetching = true
                                    scope.launch {
                                        app.queueManager.torrentEngine.fetchTrackerList("https://trackerslist.com/best.txt")
                                            .onSuccess { list ->
                                                trackerCount = list.size
                                                Toast.makeText(context, "Loaded ${list.size} trackers", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err ->
                                                Toast.makeText(context, "Failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        fetching = false
                                    }
                                }
                            },
                            enabled = !fetching,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        ) {
                            Text(if (fetching) "Updating..." else "Boost Trackers")
                        }
                    }
                }
            }
        }
        SettingsPage.YTDLP -> SubPageScaffold("yt-dlp Engine", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard(accentTinted = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Video & Audio Extractor", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                        Text("Supports YouTube, X, Instagram, TikTok, Reddit, HLS/DASH, and FFmpeg merging. Update directly without reinstalling.", fontSize = 13.sp, color = p.inkMuted)
                        Button(
                            onClick = onUpdateYtDlp,
                            enabled = !isUpdatingYtDlp,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                        ) {
                            Text(if (isUpdatingYtDlp) "Updating yt-dlp..." else "Update yt-dlp")
                        }
                    }
                }
            }
        }
        SettingsPage.DOCTOR -> SubPageScaffold("Doctor", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DoctorCheckRow("Background Downloads", if (batteryOk) "Unrestricted" else "Restricted", batteryOk)
                        HorizontalDivider(color = p.hairline)
                        DoctorCheckRow("Storage", "$freeSpaceText free", true)
                        HorizontalDivider(color = p.hairline)
                        DoctorCheckRow("Network", if (netUnmetered) "Wi-Fi (Unmetered)" else if (netConnected) "Cellular" else "Offline", netConnected)
                        HorizontalDivider(color = p.hairline)
                        DoctorCheckRow("Engines", "HTTP · yt-dlp · libtorrent4j", true)
                        if (!batteryOk) {
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = onRequestBatteryExemption, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent)) {
                                Text("Allow Unrestricted Background")
                            }
                        }
                    }
                }
            }
        }
        SettingsPage.ABOUT -> SubPageScaffold("About BlackHole", onBack = { page = SettingsPage.HOME }, modifier = modifier) {
            item {
                SwissGlassCard(accentTinted = true) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("BlackHole Downloader", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = p.ink)
                        Text("Version 1.0.6 · Swiss Glass", fontFamily = ArchivoFontFamily, fontSize = 12.sp, color = p.accent)
                        Spacer(Modifier.height(6.dp))
                        Text("Pure Kotlin · Jetpack Compose · No ads · No tracking · Local-first.", fontSize = 13.sp, color = p.inkMuted)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun SettingsHomeScreen(
    cookieCount: Int,
    trackerCount: Int,
    onNavigate: (SettingsPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = BlackHoleTheme.palette
    var search by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        SwissHeader(
            title = "Settings",
            trailing = {
                Surface(shape = CircleShape, color = p.glass, border = BorderStroke(1.dp, p.hairline)) {
                    Text(
                        text = "v1.0.6",
                        fontFamily = ArchivoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.inkMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            },
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search settings...", color = p.inkMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = p.inkMuted) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = p.glass,
                        unfocusedContainerColor = p.glass,
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.hairline,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Hero Accounts & Cookies card
            item {
                SwissGlassCard(accentTinted = true, onClick = { onNavigate(SettingsPage.ACCOUNTS) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(modifier = Modifier.size(42.dp), shape = CircleShape, color = p.accent.copy(alpha = 0.12f)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Key, null, tint = p.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Accounts & Cookies", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.ink)
                            Text("Saved domains · WebView · cookies.txt", fontSize = 12.sp, color = p.inkMuted)
                        }
                        if (cookieCount > 0) {
                            Surface(modifier = Modifier.size(24.dp), shape = CircleShape, color = p.accent) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$cookieCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.onAccent)
                                }
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.inkMuted)
                    }
                }
            }

            // Personal
            item {
                SettingsSectionHeader("PERSONAL")
                SwissGlassCard {
                    SettingsNavRow(Icons.Rounded.Tune, "General", "Default folder · Auto-resume") { onNavigate(SettingsPage.GENERAL) }
                    HorizontalDivider(color = p.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsNavRow(Icons.Rounded.Palette, "Appearance", "Swiss Glass · Light / Dark / AMOLED", iconTint = p.accent) { onNavigate(SettingsPage.APPEARANCE) }
                    HorizontalDivider(color = p.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsNavRow(Icons.Rounded.Notifications, "Notifications", "Completion · Failures · Anime alerts") { onNavigate(SettingsPage.NOTIFICATIONS) }
                }
            }

            // Engines
            item {
                SettingsSectionHeader("ENGINES")
                SwissGlassCard {
                    SettingsNavRow(Icons.Rounded.Bolt, "Download Engine", "Work-stealing · 16 threads · Limits") { onNavigate(SettingsPage.DOWNLOAD_ENGINE) }
                    HorizontalDivider(color = p.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsNavRow(Icons.Rounded.Hub, "BitTorrent", if (trackerCount > 0) "$trackerCount trackers · Sequential" else "Sequential · Tracker Boost") { onNavigate(SettingsPage.BITTORRENT) }
                    HorizontalDivider(color = p.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsNavRow(Icons.Rounded.PlayArrow, "yt-dlp", "Stable · FFmpeg · Best MP4") { onNavigate(SettingsPage.YTDLP) }
                }
            }

            // Maintenance
            item {
                SettingsSectionHeader("MAINTENANCE")
                SwissGlassCard {
                    SettingsNavRow(Icons.Rounded.HealthAndSafety, "Doctor", "Permissions · Battery · Storage", iconTint = p.ok) { onNavigate(SettingsPage.DOCTOR) }
                    HorizontalDivider(color = p.hairline, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsNavRow(Icons.Rounded.Info, "About BlackHole", "Local-first · Kotlin · Zero ads") { onNavigate(SettingsPage.ABOUT) }
                }
            }
        }
    }
}

@Composable
private fun AppearanceScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appearance by AppearanceStore.state.collectAsState()
    val p = BlackHoleTheme.palette

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("Appearance", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = p.ink, modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = { AppearanceStore.reset(context) },
                shape = CircleShape,
                border = BorderStroke(1.dp, p.hairline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = p.glass, contentColor = p.ink),
            ) {
                Text("Reset", fontSize = 12.sp)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Live Preview Card
            item {
                SwissGlassCard(accentTinted = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("LIVE PREVIEW · SWISS GLASS", fontFamily = ArchivoFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.accent)
                                Text("[SubsPlease] Sousou no Frieren…", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                                Text("11.4 MB/s · 01m 12s left", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                            }
                            Text("68%", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = p.ink)
                        }
                        SegmentedProgressBar(totalBytes = 100, fallbackProgress = 0.68f, segments = emptyList())
                    }
                }
            }

            // Theme Mode
            item {
                SettingsSectionHeader("THEME MODE", trailing = appearance.themeMode.label.uppercase())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = appearance.themeMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { AppearanceStore.update(context) { it.copy(themeMode = mode) } },
                            shape = RoundedCornerShape(18.dp),
                            color = p.glass,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) p.accent else p.hairline),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when (mode) {
                                                ThemeMode.LIGHT -> Color(0xFFF2F2EE)
                                                ThemeMode.DARK -> Color(0xFF14161B)
                                                ThemeMode.AMOLED -> Color(0xFF000000)
                                            },
                                        ),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .width(16.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(p.accent),
                                    )
                                }
                                Text(mode.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                            }
                        }
                    }
                }
            }

            // Accent Color
            item {
                SettingsSectionHeader("ACCENT COLOR", trailing = appearance.accentPreset.label.uppercase())
                SwissGlassCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPreset.entries.chunked(3).forEach { rowPresets ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowPresets.forEach { preset ->
                                    val selected = appearance.accentPreset == preset
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { AppearanceStore.update(context) { it.copy(accentPreset = preset) } },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        border = if (selected) BorderStroke(1.5.dp, p.accent) else null,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(if (p.isLight) preset.lightHex else preset.darkHex),
                                            )
                                            Text(preset.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Display & Units
            item {
                SettingsSectionHeader("DISPLAY & UNITS")
                SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Row Density", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                                Text("Card padding and spacing", fontSize = 12.sp, color = p.inkMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SwissPillFilter("Comfy", !appearance.compactDensity, { AppearanceStore.update(context) { it.copy(compactDensity = false) } })
                                SwissPillFilter("Compact", appearance.compactDensity, { AppearanceStore.update(context) { it.copy(compactDensity = true) } })
                            }
                        }
                        HorizontalDivider(color = p.hairline)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Speed Units", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.ink)
                                Text("Decimal or binary units", fontSize = 12.sp, color = p.inkMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SwissPillFilter("MB/s", !appearance.useBinaryUnits, { AppearanceStore.update(context) { it.copy(useBinaryUnits = false) } })
                                SwissPillFilter("MiB/s", appearance.useBinaryUnits, { AppearanceStore.update(context) { it.copy(useBinaryUnits = true) } })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val p = BlackHoleTheme.palette
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = p.ink)
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String, trailing: String? = null) {
    val p = BlackHoleTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, fontFamily = ArchivoFontFamily, fontSize = 11.sp, letterSpacing = 0.8.sp, color = p.inkMuted)
        if (trailing != null) {
            Text(trailing, fontFamily = ArchivoFontFamily, fontSize = 11.sp, letterSpacing = 0.8.sp, color = p.inkMuted)
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    val p = BlackHoleTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = iconTint ?: p.ink, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = p.ink)
            Text(subtitle, fontSize = 12.sp, color = p.inkMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = p.inkMuted)
    }
}

@Composable
private fun DoctorCheckRow(label: String, value: String, ok: Boolean) {
    val p = BlackHoleTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 14.sp, color = p.ink)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(value, fontFamily = ArchivoFontFamily, fontSize = 12.sp, color = if (ok) p.ok else p.err)
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ok) p.ok else p.err,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
