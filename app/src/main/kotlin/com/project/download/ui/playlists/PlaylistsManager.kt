package com.project.download.ui.playlists

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.project.download.core.service.FormatUtils
import com.project.download.ui.components.GlassCircleIconButton
import com.project.download.ui.components.SwissGlassCard
import com.project.download.ui.components.openInFileManager
import com.project.download.ui.theme.ArchivoFontFamily
import com.project.download.ui.theme.BlackHoleTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class PlaylistItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val filePath: String,
    val mimeType: String = "video/*",
    val sizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
)

data class MediaPlaylist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val items: List<PlaylistItem> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

object PlaylistStore {
    private const val PREFS = "blackhole_playlists"
    private const val KEY = "playlists_json"
    private val _playlists = MutableStateFlow<List<MediaPlaylist>>(emptyList())
    val playlists: StateFlow<List<MediaPlaylist>> = _playlists.asStateFlow()

    fun load(context: Context) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val itObj = itemsArr.getJSONObject(j)
                            add(
                                PlaylistItem(
                                    id = itObj.optString("id", UUID.randomUUID().toString()),
                                    title = itObj.optString("title"),
                                    filePath = itObj.optString("filePath"),
                                    mimeType = itObj.optString("mimeType", "video/*"),
                                    sizeBytes = itObj.optLong("sizeBytes", 0L),
                                    addedAt = itObj.optLong("addedAt", System.currentTimeMillis()),
                                ),
                            )
                        }
                    }
                    add(
                        MediaPlaylist(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Playlist"),
                            description = obj.optString("description", ""),
                            items = items,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        ),
                    )
                }
            }
        }.onSuccess { _playlists.value = it }
    }

    private fun save(context: Context, list: List<MediaPlaylist>) {
        _playlists.value = list
        val arr = JSONArray()
        list.forEach { pl ->
            val itemsArr = JSONArray()
            pl.items.forEach { item ->
                itemsArr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("filePath", item.filePath)
                        put("mimeType", item.mimeType)
                        put("sizeBytes", item.sizeBytes)
                        put("addedAt", item.addedAt)
                    },
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("description", pl.description)
                    put("items", itemsArr)
                    put("createdAt", pl.createdAt)
                },
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, arr.toString())
            .apply()
    }

    fun createPlaylist(
        context: Context,
        name: String,
        description: String = "",
        initialItems: List<PlaylistItem> = emptyList(),
    ): MediaPlaylist {
        val cleanName = name.trim().ifBlank { "New Playlist" }
        val playlist = MediaPlaylist(
            name = cleanName,
            description = description.trim(),
            items = initialItems.distinctBy { it.filePath },
        )
        save(context, listOf(playlist) + _playlists.value)
        return playlist
    }

    fun deletePlaylist(context: Context, playlistId: String) {
        save(context, _playlists.value.filterNot { it.id == playlistId })
    }

    fun addItems(context: Context, playlistId: String, newItems: List<PlaylistItem>) {
        val updated = _playlists.value.map { pl ->
            if (pl.id != playlistId) pl
            else {
                val existingPaths = pl.items.map { it.filePath }.toSet()
                val toAdd = newItems.filterNot { it.filePath in existingPaths }
                pl.copy(items = pl.items + toAdd)
            }
        }
        save(context, updated)
    }

    fun removeItem(context: Context, playlistId: String, itemId: String) {
        val updated = _playlists.value.map { pl ->
            if (pl.id != playlistId) pl
            else pl.copy(items = pl.items.filterNot { it.id == itemId })
        }
        save(context, updated)
    }

    fun moveItem(context: Context, playlistId: String, fromIndex: Int, toIndex: Int) {
        val updated = _playlists.value.map { pl ->
            if (pl.id != playlistId) pl
            else {
                if (fromIndex !in pl.items.indices || toIndex !in pl.items.indices) pl
                else {
                    val mutable = pl.items.toMutableList()
                    val item = mutable.removeAt(fromIndex)
                    mutable.add(toIndex, item)
                    pl.copy(items = mutable)
                }
            }
        }
        save(context, updated)
    }

    fun shareAsM3u(context: Context, playlist: MediaPlaylist) {
        runCatching {
            val dir = File(context.cacheDir, "playlists").apply { mkdirs() }
            val safeName = playlist.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "playlist" }
            val m3u = File(dir, "$safeName.m3u")
            val content = buildString {
                appendLine("#EXTM3U")
                appendLine("#PLAYLIST:${playlist.name}")
                playlist.items.forEach { item ->
                    appendLine("#EXTINF:-1,${item.title}")
                    appendLine(item.filePath)
                }
            }
            m3u.writeText(content)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", m3u)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/x-mpegurl"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share playlist (.m3u)"))
        }.onFailure { err ->
            Toast.makeText(context, "Could not export playlist: ${err.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openMediaItem(context: Context, item: PlaylistItem) {
        runCatching {
            val file = File(item.filePath)
            if (!file.exists()) {
                Toast.makeText(context, "File not found on disk yet", Toast.LENGTH_SHORT).show()
                return
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Play with"))
        }.onFailure { err ->
            Toast.makeText(context, "Could not open media: ${err.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsSheet(
    onDismiss: () -> Unit,
) {
    val p = BlackHoleTheme.palette
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playlists by PlaylistStore.playlists.collectAsState()
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    var showCreateDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedPlaylist != null) {
        selectedPlaylistId = null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (selectedPlaylist != null) {
                        GlassCircleIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = { selectedPlaylistId = null },
                            size = 36.dp,
                        )
                    }
                    Column {
                        Text(
                            text = selectedPlaylist?.name ?: "Playlists",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = p.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (selectedPlaylist != null) {
                                "${selectedPlaylist.items.size} items · ${FormatUtils.formatBytes(selectedPlaylist.items.sumOf { it.sizeBytes })}"
                            } else {
                                "${playlists.size} saved playlists"
                            },
                            fontFamily = ArchivoFontFamily,
                            fontSize = 11.sp,
                            color = p.inkMuted,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (selectedPlaylist == null) {
                        GlassCircleIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "New Playlist",
                            onClick = { showCreateDialog = true },
                            active = true,
                            size = 36.dp,
                        )
                    } else {
                        GlassCircleIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Export M3U",
                            onClick = { PlaylistStore.shareAsM3u(context, selectedPlaylist) },
                            size = 36.dp,
                        )
                    }
                    GlassCircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        size = 36.dp,
                    )
                }
            }

            AnimatedContent(
                targetState = selectedPlaylist,
                transitionSpec = {
                    val forward = targetState != null
                    val enter = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w ->
                        if (forward) w / 5 else -w / 5
                    } + fadeIn(tween(200, easing = FastOutSlowInEasing))
                    val exit = slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { w ->
                        if (forward) -w / 6 else w / 6
                    } + fadeOut(tween(140, easing = FastOutSlowInEasing))
                    enter togetherWith exit
                },
                label = "playlistNav",
            ) { current ->
                if (current == null) {
                    if (playlists.isEmpty()) {
                        SwissGlassCard(accentTinted = true) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(p.accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PlaylistPlay, null, tint = p.accent, modifier = Modifier.size(26.dp))
                                }
                                Text("No playlists yet", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink)
                                Text(
                                    text = "Create one here or open any batch torrent's Files tab and tap Save Playlist.",
                                    fontSize = 12.sp,
                                    color = p.inkMuted,
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { showCreateDialog = true },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Create Playlist")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(playlists, key = { _, pl -> pl.id }) { _, pl ->
                                SwissGlassCard(
                                    modifier = Modifier
                                        .animateItem()
                                        .clickable { selectedPlaylistId = pl.id },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(p.accent.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.PlaylistPlay, null, tint = p.accent, modifier = Modifier.size(24.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = "${pl.items.size} items · ${FormatUtils.formatBytes(pl.items.sumOf { it.sizeBytes })}",
                                                fontFamily = ArchivoFontFamily,
                                                fontSize = 11.sp,
                                                color = p.inkMuted,
                                            )
                                        }
                                        IconButton(onClick = { PlaylistStore.shareAsM3u(context, pl) }) {
                                            Icon(Icons.Rounded.Share, "Share M3U", tint = p.inkMuted, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { PlaylistStore.deletePlaylist(context, pl.id) }) {
                                            Icon(Icons.Rounded.Delete, "Delete", tint = p.err, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (current.items.isEmpty()) {
                        SwissGlassCard {
                            Text(
                                text = "This playlist is empty. Save episodes or media files from a batch torrent to fill it.",
                                fontSize = 13.sp,
                                color = p.inkMuted,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(current.items, key = { _, item -> item.id }) { idx, item ->
                                val isAudio = item.mimeType.startsWith("audio/")
                                val badgeColor = if (isAudio) Color(0xFF0284C7) else p.accent
                                Surface(
                                    modifier = Modifier.fillMaxWidth().animateItem(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = p.glass,
                                    border = BorderStroke(1.dp, p.hairline),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(badgeColor.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = if (isAudio) Icons.Rounded.AudioFile else Icons.Rounded.Movie,
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "#${idx + 1} · ${FormatUtils.formatBytes(item.sizeBytes)}",
                                                fontFamily = ArchivoFontFamily,
                                                fontSize = 11.sp,
                                                color = p.inkMuted,
                                            )
                                        }
                                        if (idx > 0) {
                                            IconButton(
                                                onClick = { PlaylistStore.moveItem(context, current.id, idx, idx - 1) },
                                                modifier = Modifier.size(28.dp),
                                            ) { Icon(Icons.Rounded.ArrowUpward, "Move up", tint = p.inkMuted, modifier = Modifier.size(16.dp)) }
                                        }
                                        if (idx < current.items.lastIndex) {
                                            IconButton(
                                                onClick = { PlaylistStore.moveItem(context, current.id, idx, idx + 1) },
                                                modifier = Modifier.size(28.dp),
                                            ) { Icon(Icons.Rounded.ArrowDownward, "Move down", tint = p.inkMuted, modifier = Modifier.size(16.dp)) }
                                        }
                                        GlassCircleIconButton(
                                            icon = Icons.Rounded.FolderOpen,
                                            contentDescription = "Open in File Manager",
                                            onClick = { openInFileManager(context, item.filePath) },
                                            tint = p.inkMuted,
                                            size = 30.dp,
                                        )
                                        GlassCircleIconButton(
                                            icon = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play",
                                            onClick = { PlaylistStore.openMediaItem(context, item) },
                                            tint = p.ok,
                                            size = 32.dp,
                                        )
                                        IconButton(
                                            onClick = { PlaylistStore.removeItem(context, current.id, item.id) },
                                            modifier = Modifier.size(28.dp),
                                        ) { Icon(Icons.Rounded.Delete, "Remove", tint = p.inkMuted, modifier = Modifier.size(16.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = p.glassStrong,
            title = { Text("New Playlist", color = p.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Playlist name") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        PlaylistStore.createPlaylist(context, name, desc)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel", color = p.inkMuted) }
            },
        )
    }
}
