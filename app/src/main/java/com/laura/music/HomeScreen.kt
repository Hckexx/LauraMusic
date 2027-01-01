package com.laura.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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

/** Curated demo collections, by song title. */
private val curated = mapOf(
    "Night Drive" to listOf("Neon Rain", "Violet Hour", "Undertow", "Signal"),
    "Focus Flow" to listOf("Green Light", "Harbour", "Soft Static", "Citrus Sky")
)

fun curatedSongs(title: String, songs: List<Song>): List<Song> =
    curated[title].orEmpty().mapNotNull { name -> songs.find { it.isDemo && it.title == name } }

@Composable
fun HomeScreen(library: LibraryViewModel, ui: SongUi, onAllow: () -> Unit) {
    val songs = library.songs
    val albums = remember(songs) { albumsOf(songs) }
    val artists = remember(songs) { artistsOf(songs) }
    val recent = remember(songs, library.recentIds) { resolve(library.recentIds, songs) }
    val recommended = remember(songs, library.recentIds, library.liked) {
        val favourites = songs.filter { it.isIn(library.liked) }.map { it.artist }.toSet()
        songs.filter { it.albumKey.isNotEmpty() && !it.isIn(library.recentIds) }
            .sortedByDescending { it.artist in favourites }.take(8)
    }
    val local = remember(songs) { songs.filter { !it.isDemo } }
    val playlists = remember(songs) {
        curated.keys.mapNotNull { title ->
            curatedSongs(title, songs).firstOrNull()?.let {
                Tile(title, "Demo playlist", it.artUri, Page.Curated(title))
            }
        }
    }
    val hero = albums.firstOrNull { !it.isDemo } ?: albums.firstOrNull()

    LazyColumn(verticalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!library.hasPermission) item { PermissionCard(library.permissionBlocked, onAllow) }
        if (library.loading && songs.isEmpty()) item { LoadingState("Reading your music…") }
        hero?.let { album -> item { Hero(album) { ui.open(Page.AlbumPage(album.key)) } } }
        if (albums.isNotEmpty()) item { Shelf("Albums and playlists", albums.take(12).map { it.tile() } + playlists, onOpen = ui.open) }
        if (recent.isNotEmpty()) item { SongShelf("Recently played", recent, ui) }
        if (recommended.isNotEmpty()) item { SongShelf("Recommended for you", recommended, ui) }
        if (artists.isNotEmpty()) item { Shelf("Artists", artists.take(12).map { it.tile() }, round = true, onOpen = ui.open) }
        if (local.isNotEmpty()) item { SongShelf("Your music", local.take(30), ui) }
    }
}

@Composable
private fun Hero(album: Album, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(28.dp)).clickable(onClick = onClick)) {
        Art(album.artUri, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(if (album.isDemo) "FEATURED DEMO ALBUM" else "FROM YOUR LIBRARY", color = Lime,
                style = MaterialTheme.typography.labelMedium)
            Text(album.title, style = MaterialTheme.typography.headlineSmall)
            Text(album.artist, color = Ink.copy(alpha = .75f))
        }
    }
}

@Composable
private fun SongShelf(title: String, songs: List<Song>, ui: SongUi) {
    Column {
        SectionTitle(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(songs, key = { it.id }) { song ->
                Column(Modifier.width(128.dp).clickable { ui.playInOrder(songs, songs.indexOf(song)) }) {
                    Art(song.artUri, Modifier.size(128.dp))
                    Text(song.title, Modifier.padding(top = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (ui.isCurrent(song)) Lime else Ink)
                    Text(if (song.isDemo) "Demo · ${song.artist}" else song.artist, color = Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
