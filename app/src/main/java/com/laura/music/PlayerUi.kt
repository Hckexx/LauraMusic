package com.laura.music

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil.compose.AsyncImage

data class Now(val id: String?, val title: String, val artist: String, val art: Any?, val playing: Boolean,
    val pos: Long, val dur: Long, val shuffle: Boolean, val repeat: Int, val queue: List<String>, val index: Int, val error: Boolean)

fun Player.snapshot() = Now(currentMediaItem?.mediaId, mediaMetadata.title?.toString() ?: "", mediaMetadata.artist?.toString() ?: "",
    mediaMetadata.artworkData ?: mediaMetadata.artworkUri, isPlaying, currentPosition, duration.coerceAtLeast(0), shuffleModeEnabled, repeatMode,
    List(mediaItemCount) { getMediaItemAt(it).mediaMetadata.title.toString() }, currentMediaItemIndex, playerError != null)

private fun Player.toggle() {
    if (isPlaying) pause() else { prepare(); play() }
}

@Composable
fun MiniPlayer(player: Player, now: Now, onOpen: () -> Unit) {
    Column(Modifier.background(Surf).clickable(onClick = onOpen)) {
        LinearProgressIndicator({ if (now.dur > 0) now.pos.toFloat() / now.dur else 0f }, Modifier.fillMaxWidth())
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(now.art, Modifier.size(48.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(now.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(now.artist, color = Muted, maxLines = 1)
            }
            Btn(if (now.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause") { player.toggle() }
            Btn(Icons.Default.SkipNext, "Next") { player.seekToNext() }
        }
    }
}

@Composable
fun NowPlaying(
    player: Player, now: Now, song: Song?, liked: Boolean, onLike: () -> Unit,
    onOpen: (Page) -> Unit, onClose: () -> Unit
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    Box(Modifier.fillMaxSize().background(Bg)) {
    if (android.os.Build.VERSION.SDK_INT >= 31 && now.art != null)
        AsyncImage(now.art, null, Modifier.fillMaxSize().blur(70.dp), alpha = .45f, contentScale = ContentScale.Crop)
    LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x552A2142), Bg))).safeDrawingPadding()
        .padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Row(Modifier.fillMaxWidth()) { Btn(Icons.Default.KeyboardArrowDown, "Close", onClick = onClose) }
            Crossfade(now.id, animationSpec = tween(450), label = "artwork") { _ ->
                Art(now.art, Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f))
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(now.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(now.artist, Modifier.clickable { onOpen(Page.ArtistPage(now.artist)) }, color = Muted)
                    if (song != null && song.albumKey.isNotEmpty())
                        Text(song.album, Modifier.clickable { onOpen(Page.AlbumPage(song.albumKey)) }, color = Muted,
                            style = MaterialTheme.typography.bodySmall)
                    if (song?.isDemo == true) Text("DEMO", color = Violet, style = MaterialTheme.typography.labelSmall)
                }
                Btn(if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Like", Violet, onLike)
            }
            if (now.error) Text("This file could not be played. It may have been moved or deleted.", color = Violet)
            Slider(drag ?: now.pos.toFloat(), { drag = it }, valueRange = 0f..now.dur.toFloat().coerceAtLeast(1f),
                onValueChangeFinished = { drag?.let { player.seekTo(it.toLong()) }; drag = null })
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(time(now.pos), color = Muted); Text("-" + time((now.dur - now.pos).coerceAtLeast(0)), color = Muted)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                Btn(Icons.Default.Shuffle, "Shuffle", if (now.shuffle) Lime else Muted) { player.shuffleModeEnabled = !now.shuffle }
                Btn(Icons.Default.SkipPrevious, "Previous") { player.seekToPrevious() }
                FilledIconButton({ player.toggle() }, Modifier.size(72.dp)) {
                    Icon(if (now.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", Modifier.size(36.dp))
                }
                Btn(Icons.Default.SkipNext, "Next") { player.seekToNext() }
                Btn(if (now.repeat == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Repeat",
                    if (now.repeat == Player.REPEAT_MODE_OFF) Muted else Lime) { player.repeatMode = (now.repeat + 1) % 3 }
            }
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Queue", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton({ player.clearMediaItems(); onClose() }) { Text("Clear") }
            }
        }
        items(now.queue.size) { i ->
            Row(Modifier.fillMaxWidth().clickable { player.seekTo(i, 0); player.play() }, verticalAlignment = Alignment.CenterVertically) {
                Text(now.queue[i], Modifier.weight(1f), color = if (i == now.index) Lime else Ink, maxLines = 1)
                if (i > 0) Btn(Icons.Default.KeyboardArrowUp, "Move up", Muted) { player.moveMediaItem(i, i - 1) }
                Btn(Icons.Default.Close, "Remove", Muted) { player.removeMediaItem(i) }
            }
        }
    }
    }
}
