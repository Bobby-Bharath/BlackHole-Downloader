package com.project.download.ui.anime

import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.project.download.ProjectDownloadApp
import com.project.download.work.EpisodeCheckWorker
import com.project.download.ui.theme.BlackHoleTheme
import com.project.download.core.database.AnimeBindingEntity
import com.project.download.core.database.AnimeSourceEntity
import com.project.download.core.model.DownloadCategory
import com.project.download.core.model.DownloadRequest
import com.project.download.core.model.EngineType
import com.project.download.core.rules.AutoOrganizeEngine
import java.io.File
import com.project.download.feature.anime.AniListClient
import com.project.download.feature.anime.AniListMedia
import com.project.download.feature.anime.ReleaseTitleParser
import com.project.download.feature.anime.RssSourceProvider
import com.project.download.feature.anime.SourceReleaseItem
import kotlinx.coroutines.launch

private enum class AnimeSection(val label: String) {
    LIBRARY("Library"),
    DISCOVER("AniList"),
    SOURCES("Sources"),
}

private const val ANILIST_PREFS = "anilist_prefs"
private const val KEY_ANILIST_TOKEN = "access_token"

@Composable
fun AnimeHubScreen(
    app: ProjectDownloadApp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animeDao = remember { app.database.animeDao() }
    val aniListClient = remember { AniListClient() }

    val bindings by animeDao.observeBindings().collectAsState(initial = emptyList())
    val sources by animeDao.observeSources().collectAsState(initial = emptyList())

    val prefs = remember { context.getSharedPreferences(ANILIST_PREFS, Context.MODE_PRIVATE) }
    var anilistToken by remember { mutableStateOf(prefs.getString(KEY_ANILIST_TOKEN, "").orEmpty()) }
    var autoCheckEnabled by remember { mutableStateOf(prefs.getBoolean("auto_check_eps", false)) }
    var showTokenDialog by remember { mutableStateOf(false) }
    var showAddSourceDialog by remember { mutableStateOf(false) }

    var section by remember { mutableStateOf(AnimeSection.LIBRARY) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var anilistResults by remember { mutableStateOf<List<AniListMedia>>(emptyList()) }
    var releaseResults by remember { mutableStateOf<List<SourceReleaseItem>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var selectedQuality by remember { mutableStateOf<String?>(null) }
    var selectedCodec by remember { mutableStateOf<String?>(null) }
    var selectedAudio by remember { mutableStateOf<String?>(null) }
    var selectedBatchOnly by remember { mutableStateOf<Boolean?>(null) }

    fun resetFilters() {
        selectedGroup = null
        selectedQuality = null
        selectedCodec = null
        selectedAudio = null
        selectedBatchOnly = null
    }

    fun runSourceSearch(queryText: String, mergeIntoExisting: Boolean = false, keepGroup: String? = null) {
        val enabled = sources.filter { it.enabled }
        if (enabled.isEmpty()) {
            Toast.makeText(context, "Add an RSS source feed first", Toast.LENGTH_SHORT).show()
            return
        }
        isSearching = true
        if (!mergeIntoExisting) {
            resetFilters()
        }
        scope.launch {
            val collected = mutableListOf<SourceReleaseItem>()
            enabled.forEach { src ->
                RssSourceProvider(src.name, src.rssUrlTemplate)
                    .search(queryText, maxPages = 3)
                    .onSuccess { collected.addAll(it) }
                    .onFailure { err ->
                        Toast.makeText(context, "${src.name}: ${err.message}", Toast.LENGTH_SHORT).show()
                    }
            }
            if (mergeIntoExisting) {
                val existingKeys = releaseResults.mapTo(mutableSetOf()) { it.magnetUrl ?: it.downloadUrl }
                val newItems = collected.filter { existingKeys.add(it.magnetUrl ?: it.downloadUrl) }
                releaseResults = releaseResults + newItems
                selectedGroup = keepGroup
                Toast.makeText(
                    context,
                    if (newItems.isNotEmpty()) "Found ${newItems.size} more release(s) for $keepGroup" else "No additional releases found for $keepGroup",
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                releaseResults = collected
            }
            isSearching = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimeSection.entries.forEach { item ->
                FilterChip(
                    selected = section == item,
                    onClick = { section = item },
                    label = { Text(item.label) },
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showTokenDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = "AniList OAuth token",
                    tint = if (anilistToken.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                )
            }
        }

        when (section) {
            AnimeSection.LIBRARY -> LibrarySection(
                bindings = bindings,
                hasToken = anilistToken.isNotBlank(),
                autoCheckEnabled = autoCheckEnabled,
                onToggleAutoCheck = { enabled ->
                    autoCheckEnabled = enabled
                    prefs.edit().putBoolean("auto_check_eps", enabled).apply()
                    EpisodeCheckWorker.schedulePeriodic(context, enabled)
                    Toast.makeText(
                        context,
                        if (enabled) "Auto-checking RSS every 6h for new episodes" else "Auto-check disabled",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onCheckNow = {
                    EpisodeCheckWorker.runOnceNow(context)
                    Toast.makeText(context, "Checking configured feeds for new episodes...", Toast.LENGTH_SHORT).show()
                },
                onUpdateWatched = { binding, newCount ->
                    val clamped = if (binding.totalEpisodes != null) {
                        newCount.coerceIn(0, binding.totalEpisodes!!)
                    } else {
                        newCount.coerceAtLeast(0)
                    }
                    scope.launch {
                        animeDao.updateWatchedCount(binding.anilistId, clamped)
                        if (anilistToken.isNotBlank()) {
                            aniListClient.syncProgress(anilistToken, binding.anilistId, clamped)
                                .onSuccess {
                                    Toast.makeText(context, "Synced Ep $clamped to AniList", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, "Sync failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                },
                onSearchSourcesFor = { title ->
                    searchQuery = title
                    section = AnimeSection.SOURCES
                    runSourceSearch(title)
                },
                onDelete = { id -> scope.launch { animeDao.deleteBinding(id) } },
            )

            AnimeSection.DISCOVER -> DiscoverAniListSection(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                isSearching = isSearching,
                results = anilistResults,
                onSearch = {
                    if (searchQuery.isBlank()) return@DiscoverAniListSection
                    isSearching = true
                    scope.launch {
                        aniListClient.searchAnime(searchQuery)
                            .onSuccess { anilistResults = it }
                            .onFailure { err ->
                                Toast.makeText(context, "AniList error: ${err.message}", Toast.LENGTH_SHORT).show()
                            }
                        isSearching = false
                    }
                },
                onBind = { media ->
                    scope.launch {
                        animeDao.upsertBinding(
                            AnimeBindingEntity(
                                anilistId = media.id,
                                title = media.title,
                                coverUrl = media.coverUrl,
                                totalEpisodes = media.totalEpisodes,
                                status = media.status,
                            ),
                        )
                        Toast.makeText(context, "Added \"${media.title}\" to Library", Toast.LENGTH_SHORT).show()
                    }
                },
            )

            AnimeSection.SOURCES -> SourcesSection(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                sources = sources,
                isSearching = isSearching,
                results = releaseResults,
                selectedGroup = selectedGroup,
                selectedQuality = selectedQuality,
                selectedCodec = selectedCodec,
                selectedAudio = selectedAudio,
                selectedBatchOnly = selectedBatchOnly,
                onSelectGroup = { selectedGroup = it },
                onSelectQuality = { selectedQuality = it },
                onSelectCodec = { selectedCodec = it },
                onSelectAudio = { selectedAudio = it },
                onSelectBatchOnly = { selectedBatchOnly = it },
                onFetchAllForGroup = { group ->
                    val combined = "$group ${searchQuery.trim()}".trim()
                    runSourceSearch(combined, mergeIntoExisting = true, keepGroup = group)
                },
                onAddSource = { showAddSourceDialog = true },
                onToggleSource = { id, enabled -> scope.launch { animeDao.setSourceEnabled(id, enabled) } },
                onDeleteSource = { id -> scope.launch { animeDao.deleteSource(id) } },
                onSearchSources = { runSourceSearch(searchQuery) },
                onDownloadItem = { item, preferMagnet, folderOverride ->
                    scope.launch {
                        val chosenUrl = if (preferMagnet && !item.magnetUrl.isNullOrBlank()) {
                            item.magnetUrl!!
                        } else {
                            item.downloadUrl
                        }
                        val isTorrent = chosenUrl.startsWith("magnet:", true) ||
                            chosenUrl.endsWith(".torrent", true)
                        val seriesName = AutoOrganizeEngine.sanitizeFileName(
                            searchQuery.trim().ifBlank { item.parsed.cleanTitle },
                        )
                        val typeFolder = folderOverride ?: detectAnimeBucket(item.parsed.rawTitle)
                        val destDir = File(
                            File(File(app.queueManager.defaultBaseDir(), "Anime"), seriesName),
                            typeFolder,
                        ).path
                        app.queueManager.enqueue(
                            DownloadRequest(
                                url = chosenUrl,
                                fileName = item.parsed.rawTitle.takeIf { it.isNotBlank() },
                                destinationDir = destDir,
                                category = DownloadCategory.VIDEO,
                                engineType = if (isTorrent) EngineType.TORRENT else EngineType.HTTP,
                            ),
                        )
                        val label = if (preferMagnet) "Magnet queued" else "Queued"
                        Toast.makeText(context, "$label → Anime/$seriesName/$typeFolder", Toast.LENGTH_SHORT).show()
                    }
                },
                onBatchDownload = { items, folderName, preferMagnet ->
                    scope.launch {
                        val seriesName = AutoOrganizeEngine.sanitizeFileName(
                            searchQuery.trim().ifBlank { items.firstOrNull()?.parsed?.cleanTitle ?: "Series" },
                        )
                        val destDir = File(
                            File(File(app.queueManager.defaultBaseDir(), "Anime"), seriesName),
                            AutoOrganizeEngine.sanitizeFileName(folderName),
                        ).path
                        items.forEach { item ->
                            val chosenUrl = if (preferMagnet && !item.magnetUrl.isNullOrBlank()) {
                                item.magnetUrl!!
                            } else {
                                item.downloadUrl
                            }
                            val isTorrent = chosenUrl.startsWith("magnet:", true) ||
                                chosenUrl.endsWith(".torrent", true)
                            app.queueManager.enqueue(
                                DownloadRequest(
                                    url = chosenUrl,
                                    fileName = item.parsed.rawTitle.takeIf { it.isNotBlank() },
                                    destinationDir = destDir,
                                    category = DownloadCategory.VIDEO,
                                    engineType = if (isTorrent) EngineType.TORRENT else EngineType.HTTP,
                                ),
                            )
                        }
                        Toast.makeText(
                            context,
                            "Batch queued ${items.size} items → Anime/$seriesName/$folderName",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            )
        }
    }

    if (showTokenDialog) {
        var tokenDraft by remember { mutableStateOf(anilistToken) }
        AlertDialog(
            onDismissRequest = { showTokenDialog = false },
            title = { Text("AniList Access Token") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste your AniList OAuth2 access token to sync watched progress automatically. Search works without a token.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = tokenDraft,
                        onValueChange = { tokenDraft = it },
                        label = { Text("Bearer Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        anilistToken = tokenDraft.trim()
                        prefs.edit().putString(KEY_ANILIST_TOKEN, anilistToken).apply()
                        showTokenDialog = false
                        Toast.makeText(context, if (anilistToken.isNotBlank()) "AniList token saved" else "Token cleared", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTokenDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddSourceDialog) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSourceDialog = false },
            title = { Text("Add RSS Source Feed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Configure any RSS/XML feed URL. Use {query} where the search term should go.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Source name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = template,
                        onValueChange = { template = it },
                        label = { Text("RSS URL template (https://...?q={query})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            animeDao.insertSource(
                                AnimeSourceEntity(
                                    name = name.trim().ifBlank { "Custom Feed" },
                                    rssUrlTemplate = template.trim(),
                                ),
                            )
                        }
                        showAddSourceDialog = false
                    },
                    enabled = template.trim().startsWith("http"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSourceDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LibrarySection(
    bindings: List<AnimeBindingEntity>,
    hasToken: Boolean,
    autoCheckEnabled: Boolean,
    onToggleAutoCheck: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onUpdateWatched: (AnimeBindingEntity, Int) -> Unit,
    onSearchSourcesFor: (String) -> Unit,
    onDelete: (Int) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BlackHoleTheme.palette.glass, contentColor = BlackHoleTheme.palette.ink),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-check new episodes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Checks RSS feeds every 6h & notifies you",
                            style = MaterialTheme.typography.labelSmall,
                            color = BlackHoleTheme.palette.inkMuted,
                        )
                    }
                    TextButton(onClick = onCheckNow) { Text("Check") }
                    Switch(checked = autoCheckEnabled, onCheckedChange = onToggleAutoCheck)
                }
            }
        }

        if (bindings.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Your Anime Library is empty", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Switch to AniList tab to search & bind series.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlackHoleTheme.palette.inkMuted,
                        )
                    }
                }
            }
        }

        items(bindings, key = { it.anilistId }) { binding ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BlackHoleTheme.palette.glass, contentColor = BlackHoleTheme.palette.ink),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!binding.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = binding.coverUrl,
                                contentDescription = binding.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(76.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = binding.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            val totalLabel = binding.totalEpisodes?.toString() ?: "?"
                            Text(
                                text = "Downloaded: ${binding.downloadedCount} · Watched: ${binding.watchedCount}/$totalLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = BlackHoleTheme.palette.inkMuted,
                            )
                        }
                        IconButton(onClick = { onDelete(binding.anilistId) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { onUpdateWatched(binding, binding.watchedCount - 1) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrement watched")
                        }
                        Text("Ep ${binding.watchedCount}", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { onUpdateWatched(binding, binding.watchedCount + 1) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increment watched")
                        }
                        if (hasToken) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = "AniList sync active",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(onClick = { onSearchSourcesFor(binding.title) }) {
                            Text("Find Releases")
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun DiscoverAniListSection(
    query: String,
    onQueryChange: (String) -> Unit,
    isSearching: Boolean,
    results: List<AniListMedia>,
    onSearch: () -> Unit,
    onBind: (AniListMedia) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                label = { Text("Search AniList") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onSearch, enabled = !isSearching && query.isNotBlank()) {
                Icon(Icons.Rounded.Search, contentDescription = null)
            }
        }

        if (isSearching) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(results, key = { it.id }) { media ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = BlackHoleTheme.palette.glass, contentColor = BlackHoleTheme.palette.ink),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!media.coverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = media.coverUrl,
                                contentDescription = media.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(68.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(media.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val eps = media.totalEpisodes?.let { "$it eps" } ?: "Ongoing"
                            val score = media.averageScore?.let { " · $it% score" } ?: ""
                            Text(
                                text = "$eps$score · ${media.status ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BlackHoleTheme.palette.inkMuted,
                            )
                        }
                        Button(onClick = { onBind(media) }) {
                            Text("Bind")
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SourcesSection(
    query: String,
    onQueryChange: (String) -> Unit,
    sources: List<AnimeSourceEntity>,
    isSearching: Boolean,
    results: List<SourceReleaseItem>,
    selectedGroup: String?,
    selectedQuality: String?,
    selectedCodec: String?,
    selectedAudio: String?,
    selectedBatchOnly: Boolean?,
    onSelectGroup: (String?) -> Unit,
    onSelectQuality: (String?) -> Unit,
    onSelectCodec: (String?) -> Unit,
    onSelectAudio: (String?) -> Unit,
    onSelectBatchOnly: (Boolean?) -> Unit,
    onFetchAllForGroup: (String) -> Unit,
    onAddSource: () -> Unit,
    onToggleSource: (Long, Boolean) -> Unit,
    onDeleteSource: (Long) -> Unit,
    onSearchSources: () -> Unit,
    onDownloadItem: (SourceReleaseItem, Boolean, String?) -> Unit,
    onBatchDownload: (List<SourceReleaseItem>, String, Boolean) -> Unit,
) {
    val grouped = remember(results) { ReleaseTitleParser.groupByReleaseGroup(results) }
    val qualityOptions = remember(results) {
        results.flatMap { listOfNotNull(it.parsed.resolution, it.parsed.sourceType) }.distinct().sorted()
    }
    val codecOptions = remember(results) {
        results.flatMap { listOfNotNull(it.parsed.codec, it.parsed.bitDepth) }.distinct().sorted()
    }
    val audioOptions = remember(results) {
        results.flatMap { listOfNotNull(it.parsed.audioFormat, it.parsed.audioTag) }.distinct().sorted()
    }

    val visibleItems = remember(results, selectedGroup, selectedQuality, selectedCodec, selectedAudio, selectedBatchOnly) {
        results.filter { item ->
            val p = item.parsed
            val groupOk = selectedGroup == null || p.releaseGroup == selectedGroup
            val qualityOk = selectedQuality == null || p.resolution == selectedQuality || p.sourceType == selectedQuality
            val codecOk = selectedCodec == null || p.codec == selectedCodec || p.bitDepth == selectedCodec
            val audioOk = selectedAudio == null || p.audioFormat == selectedAudio || p.audioTag == selectedAudio
            val batchOk = selectedBatchOnly == null || p.isBatch == selectedBatchOnly
            groupOk && qualityOk && codecOk && audioOk && batchOk
        }
    }

    var showTagFilters by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }

    if (showBatchDialog && visibleItems.isNotEmpty()) {
        var bucketFolder by remember(visibleItems) {
            mutableStateOf(detectAnimeBucket(visibleItems.first().parsed.rawTitle))
        }
        var preferMagnet by remember { mutableStateOf(true) }
        val presets = listOf("Season 01", "Season 02", "Season 03", "Movie", "OVA", "Specials")
        val seriesPreview = AutoOrganizeEngine.sanitizeFileName(
            query.trim().ifBlank { visibleItems.first().parsed.cleanTitle },
        )

        AlertDialog(
            onDismissRequest = { showBatchDialog = false },
            title = { Text("Batch Queue (${visibleItems.size} releases)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Save folder:\nAnime/$seriesPreview/$bucketFolder",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlackHoleTheme.palette.accent,
                    )
                    OutlinedTextField(
                        value = bucketFolder,
                        onValueChange = { bucketFolder = it },
                        label = { Text("Season / Movie / OVA folder") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = bucketFolder == preset,
                                onClick = { bucketFolder = preset },
                                label = { Text(preset) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Prefer Magnet links", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = preferMagnet, onCheckedChange = { preferMagnet = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBatchDownload(visibleItems, bucketFolder.trim().ifBlank { "Season 01" }, preferMagnet)
                        showBatchDialog = false
                    },
                ) {
                    Text("Queue All (${visibleItems.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDialog = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    label = { Text("Search configured feeds") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = onSearchSources, enabled = !isSearching) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Configured RSS Sources (${sources.size})", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = onAddSource) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Feed")
                }
            }
        }

        items(sources, key = { "src_${it.id}" }) { src ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BlackHoleTheme.palette.glass, contentColor = BlackHoleTheme.palette.ink),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(src.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = src.rssUrlTemplate,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = src.enabled, onCheckedChange = { onToggleSource(src.id, it) })
                    IconButton(onClick = { onDeleteSource(src.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete source")
                    }
                }
            }
        }

        if (isSearching) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        if (grouped.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Showing ${visibleItems.size} of ${results.size} releases",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (visibleItems.size > 1) {
                                TextButton(onClick = { showBatchDialog = true }) {
                                    Text("Batch All (${visibleItems.size})")
                                }
                            }
                            if (selectedGroup != null && selectedGroup != "Unknown") {
                                TextButton(onClick = { onFetchAllForGroup(selectedGroup) }) {
                                    Text("Missing ($selectedGroup)")
                                }
                            }
                        }
                    }

                    // Release Group chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { onSelectGroup(null) },
                            label = { Text("All (${results.size})") },
                        )
                        grouped.forEach { (group, list) ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { onSelectGroup(if (selectedGroup == group) null else group) },
                                label = { Text("$group (${list.size})") },
                            )
                        }
                        FilterChip(
                            selected = showTagFilters,
                            onClick = { showTagFilters = !showTagFilters },
                            label = { Text(if (showTagFilters) "Hide Filters" else "Filters") },
                        )
                    }

                    // Collapsible dynamic Quality / Codec / Sound / Type chips
                    if (showTagFilters) {

                    // Dynamic Quality chips
                    if (qualityOptions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Quality:", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                            qualityOptions.forEach { opt ->
                                FilterChip(
                                    selected = selectedQuality == opt,
                                    onClick = { onSelectQuality(if (selectedQuality == opt) null else opt) },
                                    label = { Text(opt) },
                                )
                            }
                        }
                    }

                    // Dynamic Compression / Video Codec chips
                    if (codecOptions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Codec:", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                            codecOptions.forEach { opt ->
                                FilterChip(
                                    selected = selectedCodec == opt,
                                    onClick = { onSelectCodec(if (selectedCodec == opt) null else opt) },
                                    label = { Text(opt) },
                                )
                            }
                        }
                    }

                    // Dynamic Sound / Audio chips
                    if (audioOptions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Sound:", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                            audioOptions.forEach { opt ->
                                FilterChip(
                                    selected = selectedAudio == opt,
                                    onClick = { onSelectAudio(if (selectedAudio == opt) null else opt) },
                                    label = { Text(opt) },
                                )
                            }
                        }
                    }

                    // Single vs Batch toggle
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedBatchOnly == null,
                            onClick = { onSelectBatchOnly(null) },
                            label = { Text("All Types") },
                        )
                        FilterChip(
                            selected = selectedBatchOnly == false,
                            onClick = { onSelectBatchOnly(if (selectedBatchOnly == false) null else false) },
                            label = { Text("Single Ep") },
                        )
                        FilterChip(
                            selected = selectedBatchOnly == true,
                            onClick = { onSelectBatchOnly(if (selectedBatchOnly == true) null else true) },
                            label = { Text("Batches") },
                        )
                    }
                    } // end showTagFilters
                }
            }
        }

        items(visibleItems, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BlackHoleTheme.palette.glass, contentColor = BlackHoleTheme.palette.ink),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "[${item.parsed.releaseGroup}] ${item.parsed.cleanTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = buildList {
                                add(item.sourceName)
                                item.sizeText?.let { add(it) }
                                item.seeders?.let { add("S:$it") }
                            }.joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (item.parsed.badges.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            item.parsed.badges.forEach { badge ->
                                SuggestionChip(onClick = {}, label = { Text(badge) })
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!item.magnetUrl.isNullOrBlank()) {
                            Button(
                                onClick = { onDownloadItem(item, true, null) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Magnet")
                            }
                        }
                        OutlinedButton(
                            onClick = { onDownloadItem(item, false, null) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (item.downloadUrl.endsWith(".torrent", true)) ".torrent" else "Download")
                        }
                    }
                }
            }
        }
    }
}

private fun detectAnimeBucket(rawTitle: String): String {
    val seasonMatch = Regex("\\bS(\\d{1,2})\\b|Season\\s*(\\d{1,2})", RegexOption.IGNORE_CASE).find(rawTitle)
    if (seasonMatch != null) {
        val num = (seasonMatch.groupValues[1].ifBlank { seasonMatch.groupValues[2] }).toIntOrNull()
        if (num != null) return String.format("Season %02d", num)
    }
    return when {
        Regex("\\bmovie\\b", RegexOption.IGNORE_CASE).containsMatchIn(rawTitle) -> "Movie"
        Regex("\\bova\\b|\\boad\\b", RegexOption.IGNORE_CASE).containsMatchIn(rawTitle) -> "OVA"
        Regex("\\bspecial(s)?\\b|\\bsp\\b", RegexOption.IGNORE_CASE).containsMatchIn(rawTitle) -> "Specials"
        else -> "Season 01"
    }
}
