package com.laura.music

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    private lateinit var future: ListenableFuture<MediaController>
    private var player by mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        future = MediaController.Builder(this, token).buildAsync()
        future.addListener({ if (!future.isCancelled) player = future.get() }, ContextCompat.getMainExecutor(this))
        setContent {
            LauraTheme {
                Surface(Modifier.fillMaxSize(), color = Bg) { player?.let { App(it) } }
            }
        }
    }

    override fun onDestroy() {
        MediaController.releaseFuture(future)
        super.onDestroy()
    }
}

data class Now(val id: String?, val title: String, val artist: String, val art: Any?, val playing: Boolean,
    val pos: Long, val dur: Long, val shuffle: Boolean, val repeat: Int, val queue: List<String>, val index: Int, val error: Boolean)

fun Player.snapshot() = Now(currentMediaItem?.mediaId, mediaMetadata.title?.toString() ?: "", mediaMetadata.artist?.toString() ?: "",
    mediaMetadata.artworkData ?: mediaMetadata.artworkUri, isPlaying, currentPosition, duration.coerceAtLeast(0), shuffleModeEnabled, repeatMode,
    List(mediaItemCount) { getMediaItemAt(it).mediaMetadata.title.toString() }, currentMediaItemIndex, playerError != null)

fun greeting() = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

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
fun App(player: Player) {
    val context = LocalContext.current
    val provider = remember { LocalProvider(context.applicationContext) }
    val catalog = remember { DemoCatalog(context.applicationContext) }
    var recent by remember { mutableStateOf(provider.recent()) }
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var liked by remember { mutableStateOf(provider.liked()) }
    var now by remember { mutableStateOf(player.snapshot()) }
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var full by remember { mutableStateOf(false) }

    suspend fun load() { tracks = withContext(Dispatchers.IO) { catalog.tracks() + provider.tracks() } }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(now.id, now.playing) {
        val id = now.id
        if (id != null && now.playing) { provider.addRecent(id); recent = provider.recent() }
    }
    LaunchedEffect(player) { while (true) { now = player.snapshot(); delay(300) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        provider.add(uris)
        scope.launch { load() }
    }
    fun like(id: String) { liked = if (id in liked) liked - id else liked + id; provider.saveLiked(liked) }
    fun play(list: List<Track>, i: Int) {
        player.setMediaItems(list.map { it.toMediaItem() }, i, 0); player.prepare(); player.play()
    }

    BackHandler(full) { full = false }

    val tabs = listOf("Home" to Icons.Default.Home, "Search" to Icons.Default.Search, "Liked" to Icons.Default.Favorite)
    Box {
    Scaffold(containerColor = Bg, bottomBar = {
        Column {
            if (now.id != null) Column(Modifier.background(Surf).clickable { full = true }) {
                LinearProgressIndicator({ if (now.dur > 0) now.pos.toFloat() / now.dur else 0f }, Modifier.fillMaxWidth())
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Art(now.art, Modifier.size(48.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(now.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(now.artist, color = Muted, maxLines = 1)
                    }
                    Btn(if (now.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause") {
                        if (player.isPlaying) player.pause() else { player.prepare(); player.play() }
                    }
                }
            }
            NavigationBar(containerColor = Surf) {
                tabs.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(tab == i, { tab = i }, { Icon(icon, name) }, label = { Text(name) })
                }
            }
        }
    }) { pad ->
        val shown = when (tab) {
            1 -> tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
            2 -> tracks.filter { it.uri.toString() in liked }
            else -> tracks
        }
        Column(Modifier.padding(pad).padding(horizontal = 20.dp)) {
            Row(Modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(listOf(greeting(), "Search", "Liked songs")[tab], Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Btn(Icons.Default.Add, "Add music", Lime) { picker.launch(arrayOf("audio/*")) }
            }
            if (tab == 1) OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Song or artist") })
            if (shown.isEmpty()) Text("Nothing here yet.", color = Muted)
            if (tab == 0) HomeScreen(tracks, recent, liked, now.id) { list, i ->
                player.shuffleModeEnabled = false; play(list, i)
            } else LazyColumn {
                items(shown, key = { it.uri.toString() }) { t ->
                    val id = t.uri.toString()
                    Row(Modifier.fillMaxWidth().clickable { play(shown, shown.indexOf(t)) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Art(t.art, Modifier.size(56.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(t.title, color = if (id == now.id) Lime else Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, color = Muted, maxLines = 1)
                        }
                        Btn(Icons.Default.PlaylistAdd, "Add to queue", Muted) { player.addMediaItem(t.toMediaItem()) }
                        Btn(if (id in liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Like", Violet) { like(id) }
                    }
                }
            }
        }
    }
    AnimatedVisibility(full, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        NowPlaying(player, now, now.id in liked, { now.id?.let(::like) }) { full = false }
    }
    }
}

@Composable
fun NowPlaying(player: Player, now: Now, liked: Boolean, onLike: () -> Unit, onClose: () -> Unit) {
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
                    Text(now.artist, color = Muted)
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
                FilledIconButton({ if (player.isPlaying) player.pause() else { player.prepare(); player.play() } }, Modifier.size(72.dp)) {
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
