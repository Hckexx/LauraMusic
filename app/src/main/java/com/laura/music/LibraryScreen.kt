package com.laura.music

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val sections = listOf("Songs", "Albums", "Artists", "Playlists")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(library: LibraryViewModel, ui: SongUi, onAllow: () -> Unit, onAddFiles: () -> Unit) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var deviceOnly by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val songs = remember(library.songs, deviceOnly) {
        if (deviceOnly) library.songs.filter { !it.isDemo } else library.songs
    }

    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEachIndexed { i, name -> FilterChip(section == i, { section = i }, { Text(name) }) }
        }
        if (section != 3) FilterChip(deviceOnly, { deviceOnly = !deviceOnly }, { Text("Hide demo music") })
        if (library.loading) LinearProgressIndicator(Modifier.fillMaxWidth())

        val albums = remember(songs) { albumsOf(songs) }
        val artists = remember(songs) { artistsOf(songs) }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (!library.hasPermission) item { PermissionCard(library.permissionBlocked, onAllow) }
            library.problem?.let { item { Text(it, color = Violet) } }
            val empty = when (section) { 0 -> songs.isEmpty(); 1 -> albums.isEmpty(); 2 -> artists.isEmpty(); else -> false }
            if (empty && !library.loading) item {
                EmptyState("Nothing here yet", "Add audio files, or copy music to your phone and refresh.", "Add music", onAddFiles)
            }
            when (section) {
                0 -> {
                    if (songs.isNotEmpty()) item { PlayButtons(songs, ui) }
                    items(songs, key = { it.id }) { song -> SongRow(song, ui, { ui.play(songs, songs.indexOf(song)) }) }
                }
                1 -> items(albums, key = { it.key }) { TileRow(it.tile()) { ui.open(Page.AlbumPage(it.key)) } }
                2 -> items(artists, key = { artistKey(it.name) }) { TileRow(it.tile(), round = true) { ui.open(Page.ArtistPage(it.name)) } }
                else -> {
                    item {
                        Button({ creating = true }, Modifier.padding(vertical = 8.dp)) {
                            Icon(Icons.Default.Add, null); Text("New playlist", Modifier.padding(start = 6.dp))
                        }
                    }
                    if (library.playlists.isEmpty()) item {
                        EmptyState("No playlists yet", "Create one, then add songs from any song's menu.")
                    }
                    items(library.playlists, key = { it.id }) { playlist ->
                        val found = resolve(playlist.songIds, library.songs)
                        val count = if (found.size == 1) "1 song" else "${found.size} songs"
                        val page = Page.PlaylistPage(playlist.id)
                        TileRow(Tile(playlist.name, count, found.firstNotNullOfOrNull { it.artUri }, page)) { ui.open(page) }
                    }
                }
            }
        }
    }
    if (creating) NameDialog("New playlist", "", { creating = false }) { library.createPlaylist(it) }
}

@Composable
fun LikedScreen(library: LibraryViewModel, ui: SongUi) {
    val songs = remember(library.songs, library.liked) { library.songs.filter { it.isIn(library.liked) } }
    val missing = remember(library.songs, library.liked) { unavailableIds(library.liked, library.songs).size }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        if (songs.isEmpty()) item {
            if (library.loading) LoadingState("Reading your music…")
            else EmptyState("No liked songs yet", "Tap the heart on any song to keep it here.")
        } else item { PlayButtons(songs, ui) }
        items(songs, key = { it.id }) { song -> SongRow(song, ui, { ui.play(songs, songs.indexOf(song)) }) }
        if (missing > 0 && !library.loading) item {
            Text("$missing liked file(s) are currently unavailable.", Modifier.padding(vertical = 12.dp), color = Muted)
        }
    }
}
