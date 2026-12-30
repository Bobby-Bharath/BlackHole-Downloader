package com.project.download.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.download.core.model.DownloadCategory
import com.project.download.core.model.DownloadQueue
import com.project.download.core.model.DownloadRequest
import com.project.download.core.model.EngineType
import com.project.download.core.model.ProbeResult
import com.project.download.core.rules.AutoOrganizeEngine
import com.project.download.core.service.FormatUtils
import com.project.download.engine.ytdlp.YtDlpManager
import com.project.download.engine.ytdlp.YtDlpVideoInfo
import com.project.download.ui.theme.BlackHoleTheme
import com.project.download.ui.theme.ArchivoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadPopupSheet(
    initialUrl: String,
    probe: suspend (String, Map<String, String>) -> Result<ProbeResult>,
    fetchYtDlpInfo: (suspend (String) -> Result<YtDlpVideoInfo>)? = null,
    hasSavedCookies: (String) -> Boolean = { false },
    queues: List<DownloadQueue> = emptyList(),
    onCreateQueue: ((String, Int, Boolean) -> Unit)? = null,
    availableBytes: Long = -1L,
    checkDuplicate: (suspend (String) -> Boolean)? = null,
    onConfirm: (DownloadRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val p = BlackHoleTheme.palette

    var url by remember { mutableStateOf(initialUrl) }
    val multiUrls = remember(url) {
        url.lineSequence()
            .map { it.trim() }
            .filter {
                it.startsWith("http://", true) ||
                    it.startsWith("https://", true) ||
                    it.startsWith("magnet:", true)
            }
            .distinct()
            .toList()
    }
    val importTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { text ->
                val found = text.lineSequence().map { it.trim() }
                    .filter {
                        it.startsWith("http://", true) ||
                            it.startsWith("https://", true) ||
                            it.startsWith("magnet:", true)
                    }
                    .joinToString("\n")
                if (found.isNotBlank()) url = found
            }
        }
    }

    var selectedEngine by remember {
        mutableStateOf(
            when {
                initialUrl.trim().startsWith("magnet:", true) ||
                    initialUrl.trim().substringBefore('?').endsWith(".torrent", true) -> EngineType.TORRENT
                YtDlpManager.isYtDlpCandidate(initialUrl) -> EngineType.YTDLP
                else -> EngineType.HTTP
            },
        )
    }
    val useYtDlp = selectedEngine == EngineType.YTDLP
    val isTorrent = selectedEngine == EngineType.TORRENT

    var selectedPreset by remember { mutableStateOf(YtDlpManager.DEFAULT_PRESETS.first()) }
    var fileName by remember { mutableStateOf(guessName(initialUrl)) }
    var fileNameEdited by remember { mutableStateOf(false) }
    var selectedCategory by remember {
        mutableStateOf(
            when (selectedEngine) {
                EngineType.YTDLP -> DownloadCategory.VIDEO
                EngineType.TORRENT -> DownloadCategory.TORRENT
                EngineType.HTTP -> AutoOrganizeEngine.categorize(fileName)
            },
        )
    }
    var categoryEdited by remember { mutableStateOf(false) }
    var selectedQueueId by remember(queues) { mutableStateOf(queues.firstOrNull()?.id ?: 1L) }
    var customDir by remember { mutableStateOf<String?>(null) }
    var showCreateQueueDialog by remember { mutableStateOf(false) }
    var pendingSelectQueueName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(queues, pendingSelectQueueName) {
        val targetName = pendingSelectQueueName ?: return@LaunchedEffect
        val match = queues.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
        if (match != null) {
            selectedQueueId = match.id
            pendingSelectQueueName = null
        }
    }
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            val resolved = resolveTreeUriToPath(treeUri)
            if (resolved != null) {
                customDir = resolved
            } else {
                android.widget.Toast.makeText(context, "Could not resolve folder path; using default", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    var isDuplicate by remember { mutableStateOf(false) }
    var threadCount by remember { mutableFloatStateOf(8f) }
    var wifiOnly by remember { mutableStateOf(false) }

    var showAdvanced by remember { mutableStateOf(false) }
    var referer by remember { mutableStateOf("") }
    var userAgent by remember { mutableStateOf("") }
    var cookieHeader by remember { mutableStateOf("") }

    var isProbing by remember { mutableStateOf(false) }
    var probedSize by remember { mutableStateOf<Long?>(null) }
    var supportsResume by remember { mutableStateOf<Boolean?>(null) }
    var probeError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(url, selectedEngine) {
        val trimmed = url.trim()
        if (trimmed.startsWith("magnet:", true)) {
            if (selectedEngine != EngineType.TORRENT) selectedEngine = EngineType.TORRENT
            isProbing = false
            probeError = null
            if (checkDuplicate != null) isDuplicate = checkDuplicate(trimmed)
            return@LaunchedEffect
        }
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return@LaunchedEffect

        if (checkDuplicate != null) {
            isDuplicate = checkDuplicate(trimmed)
        }

        if (isTorrent) {
            isProbing = false
            probeError = null
            return@LaunchedEffect
        }

        if (useYtDlp) {
            if (!categoryEdited) {
                selectedCategory = if (selectedPreset.isAudioOnly) DownloadCategory.AUDIO else DownloadCategory.VIDEO
            }
            if (fetchYtDlpInfo != null) {
                isProbing = true
                probeError = null
                fetchYtDlpInfo(trimmed)
                    .onSuccess { info ->
                        if (!fileNameEdited && info.title.isNotBlank()) {
                            fileName = info.title
                        }
                    }
                    .onFailure { err ->
                        probeError = err.message
                    }
                isProbing = false
            }
            return@LaunchedEffect
        }

        isProbing = true
        probeError = null
        val headers = buildHeaders(referer, userAgent, cookieHeader)
        probe(trimmed, headers)
            .onSuccess { result ->
                probedSize = result.totalBytes
                supportsResume = result.supportsRanges
                if (!fileNameEdited && result.fileName.isNotBlank()) {
                    fileName = result.fileName
                }
                if (!categoryEdited) {
                    selectedCategory = AutoOrganizeEngine.categorize(fileName, result.mimeType)
                }
            }
            .onFailure { err ->
                probeError = err.message
            }
        isProbing = false
    }

    val statusText = when {
        isProbing -> "Checking link…"
        isTorrent -> "BitTorrent · Magnet / .torrent"
        useYtDlp -> "yt-dlp · ${selectedPreset.label}"
        probedSize != null || supportsResume != null -> buildString {
            if ((probedSize ?: -1L) > 0L) append(FormatUtils.formatBytes(probedSize!!))
            else append("Size unknown")
            if (supportsResume != null) {
                append("  ·  ")
                append(if (supportsResume == true) "Multi-thread & Resume" else "Single stream")
            }
        }
        else -> "Paste a direct link, video URL, or magnet"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(p.inkMuted.copy(alpha = 0.28f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header: Title + READY badge + subtitle + close circle button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "New Download",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = p.ink,
                        )
                        if (isProbing) {
                            SmoothOrbitalLoader(
                                color = p.accent,
                                size = 18.dp,
                                strokeWidth = 2.2.dp,
                            )
                        } else if (multiUrls.isNotEmpty() && probeError == null) {
                            Surface(
                                color = p.ok,
                                shape = CircleShape,
                            ) {
                                Text(
                                    text = if (multiUrls.size > 1) "${multiUrls.size} LINKS" else "READY",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        fontFamily = ArchivoFontFamily,
                        color = p.inkMuted,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(p.glassStrong)
                        .border(1.dp, p.hairline, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = p.ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Segmented Engine Selector Pill (Direct HTTP | yt-dlp | Torrent)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(p.ink.copy(alpha = 0.06f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    EngineType.HTTP to "Direct HTTP",
                    EngineType.YTDLP to "yt-dlp",
                    EngineType.TORRENT to "Torrent",
                ).forEach { (engine, label) ->
                    val selected = selectedEngine == engine
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) p.ink else Color.Transparent)
                            .clickable {
                                selectedEngine = engine
                                if (!categoryEdited) {
                                    selectedCategory = when (engine) {
                                        EngineType.YTDLP -> if (selectedPreset.isAudioOnly) DownloadCategory.AUDIO else DownloadCategory.VIDEO
                                        EngineType.TORRENT -> DownloadCategory.TORRENT
                                        EngineType.HTTP -> AutoOrganizeEngine.categorize(fileName)
                                    }
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) p.canvas else p.inkMuted,
                        )
                    }
                }
            }

            // Saved cookies badge
            if (hasSavedCookies(url.trim())) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(p.ok.copy(alpha = 0.12f))
                        .border(1.dp, p.ok.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = p.ok,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Saved cookies active",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.ok,
                    )
                }
            }

            // Quality / format picker (yt-dlp mode)
            if (useYtDlp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUALITY / FORMAT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = p.inkMuted,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        YtDlpManager.DEFAULT_PRESETS.forEach { preset ->
                            SwissPillFilter(
                                text = preset.label,
                                selected = selectedPreset.id == preset.id,
                                onClick = {
                                    selectedPreset = preset
                                    if (!categoryEdited) {
                                        selectedCategory = if (preset.isAudioOnly) {
                                            DownloadCategory.AUDIO
                                        } else {
                                            DownloadCategory.VIDEO
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Warnings
            if (probeError != null) {
                Surface(
                    color = p.err.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.err.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = "Probe note: $probeError",
                        fontSize = 12.sp,
                        color = p.err,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (isDuplicate) {
                Surface(
                    color = p.warn.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.warn.copy(alpha = 0.30f)),
                ) {
                    Text(
                        text = "This link is already in your active/queued downloads.",
                        fontSize = 12.sp,
                        color = p.warn,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (availableBytes > 0L && (probedSize ?: 0L) > availableBytes) {
                Surface(
                    color = p.err.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, p.err.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = "Low storage: need ${FormatUtils.formatBytes(probedSize!!)}, only ${FormatUtils.formatBytes(availableBytes)} free.",
                        fontSize = 12.sp,
                        color = p.err,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Accent-tinted LINK OR MAGNET Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.accent.copy(alpha = if (p.isLight) 0.08f else 0.14f))
                    .border(
                        1.dp,
                        p.accent.copy(alpha = if (p.isLight) 0.22f else 0.32f),
                        RoundedCornerShape(20.dp),
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (multiUrls.size > 1) "LINKS (${multiUrls.size} DETECTED)" else "LINK OR MAGNET",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = p.accent,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.glassStrong)
                            .border(1.dp, p.hairline, CircleShape)
                            .clickable { importTxtLauncher.launch(arrayOf("text/*", "*/*")) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Import TXT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.ink,
                        )
                    }
                }
                BasicTextField(
                    value = url,
                    onValueChange = { url = it },
                    textStyle = TextStyle(
                        color = p.ink,
                        fontSize = 13.sp,
                        fontFamily = ArchivoFontFamily,
                        lineHeight = 18.sp,
                    ),
                    cursorBrush = SolidColor(p.accent),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (url.isBlank()) {
                            Text(
                                text = "https://… or magnet:?xt=urn:btih:… (one per line for batch)",
                                color = p.inkMuted,
                                fontSize = 13.sp,
                                fontFamily = ArchivoFontFamily,
                            )
                        }
                        innerTextField()
                    },
                )
            }

            // FILE NAME Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.glass)
                    .border(1.dp, p.hairline, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "FILE NAME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = p.inkMuted,
                    )
                    Text(
                        text = customDir?.let { shortPathLabel(it) } ?: "/Downloads/${selectedCategory.folderName}",
                        fontSize = 11.sp,
                        fontFamily = ArchivoFontFamily,
                        color = if (customDir != null) p.accent else p.inkMuted,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(p.glassStrong)
                            .border(1.dp, p.hairline, CircleShape)
                            .clickable { folderPickerLauncher.launch(null) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (customDir != null) "Change folder" else "Choose folder",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.ink,
                        )
                    }
                    if (customDir != null) {
                        Text(
                            text = "Reset",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.inkMuted,
                            modifier = Modifier.clickable { customDir = null },
                        )
                    }
                }
                BasicTextField(
                    value = fileName,
                    onValueChange = {
                        fileName = it
                        fileNameEdited = true
                        if (!categoryEdited) {
                            selectedCategory = AutoOrganizeEngine.categorize(it)
                        }
                    },
                    textStyle = TextStyle(
                        color = p.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    cursorBrush = SolidColor(p.accent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        if (fileName.isBlank()) {
                            Text(
                                text = "Auto-detected from link or headers",
                                color = p.inkMuted,
                                fontSize = 14.sp,
                            )
                        }
                        innerTextField()
                    },
                )
            }

            // Category Pills
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CATEGORY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = p.inkMuted,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DownloadCategory.entries.forEach { cat ->
                        SwissPillFilter(
                            text = cat.displayName,
                            selected = selectedCategory == cat,
                            dotColor = p.categoryDot(cat),
                            onClick = {
                                selectedCategory = cat
                                categoryEdited = true
                            },
                        )
                    }
                }
            }

            // Queue Pills + inline Create Custom Queue
            if (queues.isNotEmpty() || onCreateQueue != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "QUEUE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = p.inkMuted,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        queues.forEach { q ->
                            SwissPillFilter(
                                text = if (q.isPaused) "${q.name} (Paused)" else q.name,
                                selected = selectedQueueId == q.id,
                                dotColor = if (q.isPaused) p.warn else null,
                                onClick = { selectedQueueId = q.id },
                            )
                        }
                        if (onCreateQueue != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(p.accent.copy(alpha = 0.12f))
                                    .border(1.dp, p.accent.copy(alpha = 0.35f), CircleShape)
                                    .clickable { showCreateQueueDialog = true }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = "+ New Queue",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.accent,
                                )
                            }
                        }
                    }
                }
            }

            // Grouped Parallel Threads + Wi-Fi only card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.glass)
                    .border(1.dp, p.hairline, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (selectedEngine == EngineType.HTTP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Parallel Threads",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.ink,
                        )
                        Text(
                            text = "${threadCount.toInt()} threads",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ArchivoFontFamily,
                            color = p.accent,
                        )
                    }
                    Slider(
                        value = threadCount,
                        onValueChange = { threadCount = it },
                        valueRange = 1f..16f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = p.accent,
                            activeTrackColor = p.accent,
                            inactiveTrackColor = p.ink.copy(alpha = 0.12f),
                        ),
                    )
                    HorizontalDivider(color = p.hairline, thickness = 1.dp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (selectedEngine == EngineType.HTTP) 4.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Wi-Fi only",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.ink,
                    )
                    Switch(
                        checked = wifiOnly,
                        onCheckedChange = { wifiOnly = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = p.canvas,
                            checkedTrackColor = p.ink,
                            uncheckedThumbColor = p.inkMuted,
                            uncheckedTrackColor = p.ink.copy(alpha = 0.10f),
                            uncheckedBorderColor = p.hairline,
                        ),
                    )
                }
            }

            // Advanced Headers toggle
            TextButton(
                onClick = { showAdvanced = !showAdvanced },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = p.inkMuted,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Advanced headers (Cookie, Referer, User-Agent)",
                    fontSize = 12.sp,
                    color = p.inkMuted,
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = p.accent,
                    unfocusedBorderColor = p.hairline,
                    focusedTextColor = p.ink,
                    unfocusedTextColor = p.ink,
                    focusedLabelColor = p.accent,
                    unfocusedLabelColor = p.inkMuted,
                    cursorColor = p.accent,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = referer,
                        onValueChange = { referer = it },
                        label = { Text("Referer") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = { Text("User-Agent") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = cookieHeader,
                        onValueChange = { cookieHeader = it },
                        label = { Text("Cookie") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            val canSubmit = multiUrls.isNotEmpty()
            fun buildRequest(startPaused: Boolean): DownloadRequest {
                val baseHeaders = buildHeaders(referer, userAgent, cookieHeader)
                val finalHeaders = if (useYtDlp) {
                    baseHeaders + mapOf(
                        "X-YtDlp-Format" to selectedPreset.formatSelector,
                        "X-YtDlp-AudioMp3" to (selectedPreset.id == "audio_mp3").toString(),
                    )
                } else {
                    baseHeaders
                }
                return DownloadRequest(
                    url = url.trim(),
                    fileName = fileName.trim().ifBlank { null },
                    destinationDir = customDir,
                    category = selectedCategory,
                    headers = finalHeaders,
                    maxThreads = threadCount.toInt(),
                    startPaused = startPaused,
                    wifiOnly = wifiOnly,
                    engineType = selectedEngine,
                    queueId = selectedQueueId,
                )
            }
            fun submitAll(startPaused: Boolean) {
                if (multiUrls.size > 1) {
                    multiUrls.forEach { singleUrl ->
                        val isMagnet = singleUrl.startsWith("magnet:", true)
                        onConfirm(
                            DownloadRequest(
                                url = singleUrl,
                                destinationDir = customDir,
                                category = selectedCategory,
                                headers = buildHeaders(referer, userAgent, cookieHeader),
                                maxThreads = threadCount.toInt(),
                                startPaused = startPaused,
                                wifiOnly = wifiOnly,
                                engineType = if (isMagnet) EngineType.TORRENT else selectedEngine,
                                queueId = selectedQueueId,
                            ),
                        )
                    }
                } else {
                    onConfirm(buildRequest(startPaused = startPaused))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { submitAll(startPaused = true) },
                    enabled = canSubmit,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, p.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = p.glassStrong,
                        contentColor = p.ink,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text("Queue Paused", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }

                Button(
                    onClick = { submitAll(startPaused = false) },
                    enabled = canSubmit,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = p.accent,
                        contentColor = p.onAccent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        text = if (multiUrls.size > 1) "Add ${multiUrls.size}" else "Download",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }

    if (showCreateQueueDialog && onCreateQueue != null) {
        var newName by remember { mutableStateOf("") }
        var maxConc by remember { mutableStateOf("2") }
        var startPausedQ by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreateQueueDialog = false },
            containerColor = p.glassStrong,
            title = { Text("New Custom Queue", color = p.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Queue name (e.g. Anime, Night)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = maxConc,
                        onValueChange = { maxConc = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Max parallel downloads") },
                        singleLine = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = startPausedQ, onCheckedChange = { startPausedQ = it })
                        Text("Start paused", color = p.ink, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newName.trim()
                        if (trimmed.isNotEmpty()) {
                            pendingSelectQueueName = trimmed
                            onCreateQueue(trimmed, (maxConc.toIntOrNull() ?: 2).coerceIn(1, 10), startPausedQ)
                            showCreateQueueDialog = false
                        }
                    },
                    enabled = newName.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateQueueDialog = false }) { Text("Cancel", color = p.inkMuted) }
            },
        )
    }
}

private fun resolveTreeUriToPath(treeUri: android.net.Uri): String? {
    val docId = runCatching { android.provider.DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
    val parts = docId.split(":", limit = 2)
    if (parts.isEmpty()) return null
    val volume = parts[0]
    val rel = parts.getOrElse(1) { "" }.trimStart('/')
    val root = android.os.Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    return if (volume.equals("primary", ignoreCase = true)) {
        if (rel.isEmpty()) root else "$root/$rel"
    } else {
        null
    }
}

private fun shortPathLabel(path: String): String {
    val root = android.os.Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    return if (path.startsWith(root)) path.removePrefix(root).ifBlank { "/" } else path
}

private fun buildHeaders(referer: String, userAgent: String, cookie: String): Map<String, String> =
    buildMap {
        if (referer.isNotBlank()) put("Referer", referer.trim())
        if (userAgent.isNotBlank()) put("User-Agent", userAgent.trim())
        if (cookie.isNotBlank()) put("Cookie", cookie.trim())
    }

private fun guessName(url: String): String {
    val trimmed = url.trim()
    if (trimmed.startsWith("magnet:", ignoreCase = true)) {
        val dn = Regex("[?&]dn=([^&]+)", RegexOption.IGNORE_CASE).find(trimmed)?.groupValues?.get(1)
        if (!dn.isNullOrBlank()) {
            return runCatching { java.net.URLDecoder.decode(dn, "UTF-8") }.getOrDefault(dn)
        }
        return ""
    }
    val clean = trimmed.substringBefore('?').substringBefore('#').substringAfterLast('/', "")
    return clean.takeIf { it.isNotBlank() && !it.equals("download", ignoreCase = true) } ?: ""
}
