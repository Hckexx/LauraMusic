package com.laura.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class MediaGroup(val title: String, val subtitle: String, val tracks: List<Track>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    tracks: List<Track>, recentIds: List<String>, liked: Set<String>, currentId: String?,
    onPlay: (List<Track>, Int) -> Unit
) {
    val demo = tracks.filter { it.album.isNotEmpty() }
    val albums = demo.groupBy { it.album }.map { MediaGroup(it.key, it.value.first().artist, it.value) }
    val artists = demo.groupBy { it.artist }.map { MediaGroup(it.key, "Artist", it.value) }
    fun pick(vararg names: String) = names.mapNotNull { n -> demo.find { it.title == n } }
    val playlists = listOf(
        MediaGroup("Night Drive", "Curated playlist", pick("Neon Rain", "Violet Hour", "Undertow", "Signal")),
        MediaGroup("Focus Flow", "Curated playlist", pick("Green Light", "Harbour", "Soft Static", "Citrus Sky"))
    ).filter { it.tracks.isNotEmpty() }
    val recent = recentIds.mapNotNull { id -> tracks.find { it.uri.toString() == id } }
    val favourites = tracks.filter { it.uri.toString() in liked }.map { it.artist }.toSet()
    val recommended = demo.filter { it.uri.toString() !in recentIds }
        .sortedByDescending { it.artist in favourites }.take(6)
    val local = tracks.filter { it.album.isEmpty() }
    var open by remember { mutableStateOf<MediaGroup?>(null) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(28.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        albums.firstOrNull()?.let { hero -> item { Hero(hero) { open = hero } } }
        item { Shelf("Albums and playlists", albums + playlists) { open = it } }
        if (recent.isNotEmpty()) item { Songs("Recently played", recent, currentId, onPlay) }
        if (recommended.isNotEmpty()) item { Songs("Recommended for you", recommended, currentId, onPlay) }
        item { Shelf("Popular artists", artists, round = true) { open = it } }
        if (local.isNotEmpty()) item { Songs("Your music", local, currentId, onPlay) }
    }

    open?.let { group ->
        ModalBottomSheet(onDismissRequest = { open = null }) {
            LazyColumn(Modifier.padding(horizontal = 24.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    Text(group.title, style = MaterialTheme.typography.headlineSmall)
                    Text(group.subtitle, color = Muted)
                    Button({ onPlay(group.tracks, 0); open = null }, Modifier.padding(vertical = 16.dp)) { Text("Play all") }
                }
                items(group.tracks) { t ->
                    Row(Modifier.fillMaxWidth().clickable { onPlay(group.tracks, group.tracks.indexOf(t)); open = null }
                        .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Art(t.art, Modifier.size(52.dp))
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(t.title, color = if (t.uri.toString() == currentId) Lime else Ink)
                            Text(t.artist, color = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(group: MediaGroup, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = onClick)) {
        Art(group.tracks.first().art, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text("FEATURED ALBUM", color = Lime, style = MaterialTheme.typography.labelMedium)
            Text(group.title, style = MaterialTheme.typography.headlineSmall)
            Text(group.subtitle, color = Ink.copy(alpha = .75f))
        }
    }
}

@Composable
private fun Shelf(title: String, groups: List<MediaGroup>, round: Boolean = false, onOpen: (MediaGroup) -> Unit) {
    Column {
        Text(title, Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(groups) { g ->
                val size = if (round) 100.dp else 148.dp
                Column(Modifier.width(size).clickable { onOpen(g) }) {
                    Art(g.tracks.first().art, Modifier.size(size).then(if (round) Modifier.clip(CircleShape) else Modifier))
                    Text(g.title, Modifier.padding(top = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(g.subtitle, color = Muted, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun Songs(title: String, songs: List<Track>, currentId: String?, onPlay: (List<Track>, Int) -> Unit) {
    Column {
        Text(title, Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(songs) { t ->
                Column(Modifier.width(128.dp).clickable { onPlay(songs, songs.indexOf(t)) }) {
                    Art(t.art, Modifier.size(128.dp))
                    Text(t.title, Modifier.padding(top = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (t.uri.toString() == currentId) Lime else Ink)
                    Text(t.artist, color = Muted, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
