package com.laura.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/** What song lists need from the rest of the app. */
class SongUi(
    val currentId: String?,
    val liked: Set<String>,
    val play: (List<Song>, Int) -> Unit,
    /** Like play, but turns shuffle off first. */
    val playInOrder: (List<Song>, Int) -> Unit,
    val shuffle: (List<Song>) -> Unit,
    val playNext: (Song) -> Unit,
    val addToQueue: (Song) -> Unit,
    val like: (Song) -> Unit,
    val addToPlaylist: (Song) -> Unit,
    val open: (Page) -> Unit
) {
    fun isCurrent(song: Song) = currentId != null && song.isIn(listOf(currentId))
}

/** A card on a shelf. */
data class Tile(val title: String, val subtitle: String, val art: String?, val page: Page)

fun Album.tile() = Tile(title, if (isDemo) "Demo · $artist" else artist, artUri, Page.AlbumPage(key))
fun Artist.tile() = Tile(name, if (isDemo) "Demo artist" else "Artist", artUri, Page.ArtistPage(name))

fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun Btn(icon: ImageVector, label: String, tint: Color = Ink, onClick: () -> Unit) =
    IconButton(onClick) { Icon(icon, label, tint = tint) }

@Composable
fun Art(data: Any?, modifier: Modifier) =
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Violet, Surf))), Alignment.Center) {
        Icon(Icons.Default.MusicNote, null, tint = Lime)
        if (data != null) AsyncImage(data, "Artwork", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(top = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.titleLarge)

@Composable
fun EmptyState(title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.MusicNote, null, Modifier.size(40.dp), tint = Violet)
        Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, Modifier.padding(top = 4.dp), color = Muted, textAlign = TextAlign.Center)
        if (action != null) Button(onAction, Modifier.padding(top = 16.dp)) { Text(action) }
    }
}

@Composable
fun LoadingState(text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Text(text, Modifier.padding(top = 12.dp), color = Muted)
    }
}

@Composable
fun PermissionCard(blocked: Boolean, onAllow: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Raised).padding(20.dp)) {
        Text("See the music on this phone", style = MaterialTheme.typography.titleMedium)
        Text(
            if (blocked) "Audio access is turned off. Enable Music and audio for Laura Music in Settings."
            else "Allow audio access and Laura will list your songs, albums and artists.",
            Modifier.padding(top = 4.dp), color = Muted
        )
        Button(onAllow, Modifier.padding(top = 12.dp)) { Text(if (blocked) "Open Settings" else "Allow access") }
    }
}

@Composable
fun SongRow(
    song: Song, ui: SongUi, onClick: () -> Unit,
    number: Int? = null, onRemove: (() -> Unit)? = null
) {
    var menu by remember { mutableStateOf(false) }
    val liked = song.isIn(ui.liked)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (number != null) Text("$number", Modifier.width(32.dp), color = Muted)
        else Art(song.artUri, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(song.title, color = if (ui.isCurrent(song)) Lime else Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val details = listOfNotNull(
                if (song.isDemo) "DEMO" else null,
                song.artist,
                if (song.durationMs > 0) time(song.durationMs) else null
            )
            Text(details.joinToString(" · "), color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall)
        }
        Btn(if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Like", Violet) { ui.like(song) }
        Box {
            Btn(Icons.Default.MoreVert, "More options", Muted) { menu = true }
            DropdownMenu(menu, { menu = false }) {
                @Composable
                fun item(text: String, action: () -> Unit) =
                    DropdownMenuItem(text = { Text(text) }, onClick = { menu = false; action() })
                item("Play next") { ui.playNext(song) }
                item("Add to queue") { ui.addToQueue(song) }
                item("Add to playlist") { ui.addToPlaylist(song) }
                item("Go to artist") { ui.open(Page.ArtistPage(song.artist)) }
                if (song.albumKey.isNotEmpty()) item("Go to album") { ui.open(Page.AlbumPage(song.albumKey)) }
                if (onRemove != null) item("Remove from playlist", onRemove)
            }
        }
    }
}

@Composable
fun PlayButtons(songs: List<Song>, ui: SongUi) {
    Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button({ ui.playInOrder(songs, 0) }, enabled = songs.isNotEmpty()) {
            Icon(Icons.Default.PlayArrow, null); Text("Play", Modifier.padding(start = 6.dp))
        }
        OutlinedButton({ ui.shuffle(songs) }, enabled = songs.isNotEmpty()) {
            Icon(Icons.Default.Shuffle, null); Text("Shuffle", Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
fun Shelf(title: String, tiles: List<Tile>, round: Boolean = false, onOpen: (Page) -> Unit) {
    Column {
        SectionTitle(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(tiles) { tile ->
                val size = if (round) 100.dp else 148.dp
                Column(Modifier.width(size).clickable { onOpen(tile.page) }) {
                    Art(tile.art, Modifier.size(size).then(if (round) Modifier.clip(CircleShape) else Modifier))
                    Text(tile.title, Modifier.padding(top = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tile.subtitle, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** A list row for an artist, album or playlist. */
@Composable
fun TileRow(tile: Tile, round: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(tile.art, Modifier.size(56.dp).then(if (round) Modifier.clip(CircleShape) else Modifier))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(tile.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tile.subtitle, color = Muted, maxLines = 1, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.KeyboardArrowRight, null, tint = Muted)
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it.take(60) }, singleLine = true, label = { Text("Playlist name") }) },
        confirmButton = { TextButton({ onSave(name); onDismiss() }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song, playlists: List<Playlist>, onDismiss: () -> Unit,
    onAdd: (String) -> Unit, onCreate: (String) -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        NameDialog("New playlist", "", onDismiss, onCreate)
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                if (playlists.isEmpty()) item { Text("You have no playlists yet.", color = Muted) }
                items(playlists, key = { it.id }) { playlist ->
                    val added = song.isIn(playlist.songIds)
                    Text(
                        if (added) "${playlist.name}  ✓" else playlist.name,
                        Modifier.fillMaxWidth().clickable(enabled = !added) { onAdd(playlist.id); onDismiss() }
                            .padding(vertical = 14.dp),
                        color = if (added) Muted else Ink
                    )
                }
            }
        },
        confirmButton = { TextButton({ creating = true }) { Text("New playlist") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}
