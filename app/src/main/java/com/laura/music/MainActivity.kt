package com.laura.music

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var future: ListenableFuture<MediaController>
    private var player by mutableStateOf<MediaController?>(null)
    private val library: LibraryViewModel by viewModels()
    private val search: SearchViewModel by viewModels()
    private val nav: NavViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        future = MediaController.Builder(this, token).buildAsync()
        future.addListener({ if (!future.isCancelled) player = future.get() }, ContextCompat.getMainExecutor(this))
        setContent {
            LauraTheme {
                Surface(Modifier.fillMaxSize(), color = Bg) { player?.let { App(it, library, search, nav) } }
            }
        }
    }

    // Picks up new or deleted files and permission changes made while away.
    override fun onResume() {
        super.onResume()
        library.refresh()
    }

    override fun onDestroy() {
        MediaController.releaseFuture(future)
        super.onDestroy()
    }
}

fun greeting() = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

private fun Player.playAll(songs: List<Song>, index: Int) {
    if (songs.isEmpty()) return
    setMediaItems(songs.map { it.toMediaItem() }, index.coerceIn(0, songs.lastIndex), 0)
    prepare()
    play()
}

private fun Player.insert(song: Song, next: Boolean) {
    val wasEmpty = mediaItemCount == 0
    val at = if (next && !wasEmpty) currentMediaItemIndex + 1 else mediaItemCount
    addMediaItem(at, song.toMediaItem())
    if (wasEmpty) prepare()
}

@Composable
fun App(player: Player, library: LibraryViewModel, search: SearchViewModel, nav: NavViewModel) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(player.snapshot()) }
    var full by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Song?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val pages = rememberSaveableStateHolder()

    LaunchedEffect(player) { while (true) { now = player.snapshot(); delay(300) } }
    LaunchedEffect(now.id, now.playing) {
        val id = now.id
        if (id != null && now.playing) library.played(id)
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(now.error, now.id) {
        if (now.error) {
            val message = "Couldn't play ${now.title}. It may have been moved or deleted."
            // Launched separately so skipping to the next song doesn't dismiss it.
            scope.launch { snackbar.showSnackbar(message) }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach {
            runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        library.importFiles(uris.map { it.toString() })
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            library.permissionBlocked =
                (context as? Activity)?.shouldShowRequestPermissionRationale(audioPermission) == false
        }
        library.refresh()
    }
    val allow = {
        if (library.permissionBlocked) context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        ) else permission.launch(audioPermission)
    }
    val addFiles = { picker.launch(arrayOf("audio/*")) }

    // Remembered so song lists don't redraw on every playback position tick.
    val ui = remember(player, now.id, library.liked) { SongUi(
        currentId = now.id,
        liked = library.liked,
        play = { songs, i -> player.playAll(songs, i) },
        playInOrder = { songs, i -> player.shuffleModeEnabled = false; player.playAll(songs, i) },
        shuffle = { songs ->
            if (songs.isNotEmpty()) {
                player.shuffleModeEnabled = true
                player.playAll(songs, songs.indices.random())
            }
        },
        playNext = { player.insert(it, next = true) },
        addToQueue = { player.insert(it, next = false) },
        like = library::like,
        addToPlaylist = { adding = it },
        open = { nav.open(it) }
    ) }
    val current = remember(now.id, library.songs) { now.id?.let { resolve(listOf(it), library.songs).firstOrNull() } }

    // The last handler declared wins, so the full player closes first.
    BackHandler(nav.canGoBack) { nav.back() }
    BackHandler(full) { full = false }

    val tabs = listOf(
        "Home" to Icons.Default.Home, "Search" to Icons.Default.Search,
        "Library" to Icons.Default.LibraryMusic, "Liked" to Icons.Default.Favorite
    )
    Box {
        Scaffold(
            containerColor = Bg,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column {
                    if (now.id != null) MiniPlayer(player, now) { full = true }
                    NavigationBar(containerColor = Surf) {
                        tabs.forEachIndexed { i, (name, icon) ->
                            NavigationBarItem(nav.tab == i, { nav.select(i) }, { Icon(icon, name) }, label = { Text(name) })
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).padding(horizontal = 20.dp).fillMaxSize()) {
                Crossfade(nav.current, label = "page") { page ->
                    pages.SaveableStateProvider(page.toString()) {
                        when (page) {
                            is Page.Root -> Column {
                                Row(Modifier.padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(listOf(greeting(), "Search", "Library", "Liked songs")[page.tab], Modifier.weight(1f),
                                        style = MaterialTheme.typography.headlineLarge)
                                    if (page.tab == 0 || page.tab == 2) {
                                        Btn(Icons.Default.Refresh, "Refresh library", Muted) { library.refresh() }
                                        Btn(Icons.Default.Add, "Add music", Lime) { addFiles() }
                                    }
                                }
                                when (page.tab) {
                                    0 -> HomeScreen(library, ui) { allow() }
                                    1 -> SearchScreen(search, library, ui)
                                    2 -> LibraryScreen(library, ui, { allow() }, { addFiles() })
                                    else -> LikedScreen(library, ui)
                                }
                            }
                            is Page.AlbumPage -> AlbumScreen(page.key, library, ui) { nav.back() }
                            is Page.ArtistPage -> ArtistScreen(page.name, library, ui) { nav.back() }
                            is Page.PlaylistPage -> PlaylistScreen(page.id, library, ui) { nav.back() }
                            is Page.Curated -> CuratedScreen(page.title, library, ui) { nav.back() }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(full, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            NowPlaying(
                player, now, current, current?.isIn(library.liked) == true,
                onLike = { current?.let(library::like) },
                onOpen = { full = false; nav.open(it) },
                onClose = { full = false }
            )
        }
    }

    adding?.let { song ->
        AddToPlaylistDialog(
            song, library.playlists, { adding = null },
            onAdd = { library.addToPlaylist(it, song) },
            onCreate = { library.createPlaylist(it, song) }
        )
    }
}
