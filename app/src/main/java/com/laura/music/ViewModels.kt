package com.laura.music

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LibraryStore(app)
    private val repository = MusicRepository(app, store)

    var songs by mutableStateOf(emptyList<Song>())
        private set
    var loading by mutableStateOf(true)
        private set
    var problem by mutableStateOf<String?>(null)
        private set
    var hasPermission by mutableStateOf(hasAudioPermission(app))
        private set
    /** True once Android will no longer show the permission dialog. */
    var permissionBlocked by mutableStateOf(false)
    var liked by mutableStateOf(store.liked())
        private set
    var recentIds by mutableStateOf(store.recent())
        private set
    var playlists by mutableStateOf(store.playlists())
        private set

    private var job: Job? = null
    private var again = false

    /** Safe to call often: a call during a running scan queues one more scan. */
    fun refresh() {
        hasPermission = hasAudioPermission(getApplication())
        if (hasPermission) permissionBlocked = false
        if (job?.isActive == true) {
            again = true
            return
        }
        job = viewModelScope.launch {
            do {
                again = false
                loading = true
                val data = repository.load()
                songs = data.songs
                problem = data.problem
            } while (again)
            loading = false
        }
    }

    fun importFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        store.addImported(uris)
        refresh()
    }

    fun like(song: Song) {
        liked = toggleLike(liked, song)
        store.saveLiked(liked)
    }

    fun played(id: String) {
        store.addRecent(id)
        recentIds = store.recent()
    }

    fun createPlaylist(name: String, first: Song? = null) {
        val id = UUID.randomUUID().toString()
        var next = playlists.created(id, name)
        if (first != null) next = next.withSong(id, first)
        save(next)
    }

    fun renamePlaylist(id: String, name: String) = save(playlists.renamed(id, name))
    fun deletePlaylist(id: String) = save(playlists.deleted(id))
    fun addToPlaylist(id: String, song: Song) = save(playlists.withSong(id, song))
    fun removeFromPlaylist(id: String, songIds: Collection<String>) = save(playlists.withoutSongs(id, songIds))

    private fun save(next: List<Playlist>) {
        playlists = next
        store.savePlaylists(next)
    }
}

enum class SearchScope(val label: String) { ALL("All"), DEVICE("On device"), ONLINE("Online") }

sealed interface OnlineState {
    data object Idle : OnlineState
    data object Unavailable : OnlineState
    data object Loading : OnlineState
    data class Results(val songs: List<Song>) : OnlineState
    data object Failed : OnlineState
}

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LibraryStore(app)
    private val catalogue: OnlineCatalogue = NoOnlineCatalogue

    var query by mutableStateOf("")
        private set
    var scope by mutableStateOf(SearchScope.ALL)
    var recent by mutableStateOf(store.recentSearches())
        private set
    var online by mutableStateOf(initialState())
        private set

    private var job: Job? = null

    private fun initialState(): OnlineState =
        if (catalogue.name == null) OnlineState.Unavailable else OnlineState.Idle

    fun updateQuery(value: String) {
        query = value
        searchOnline(wait = true)
    }

    fun retry() = searchOnline(wait = false)

    private fun searchOnline(wait: Boolean) {
        job?.cancel()
        if (catalogue.name == null || query.isBlank()) {
            online = initialState()
            return
        }
        online = OnlineState.Loading
        val text = query
        job = viewModelScope.launch {
            if (wait) delay(350)
            online = try {
                OnlineState.Results(catalogue.search(text))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                OnlineState.Failed
            }
        }
    }

    fun saveSearch() = save(withRecentSearch(recent, query))
    fun forget(text: String) = save(recent - text)
    fun clearHistory() = save(emptyList())

    private fun save(next: List<String>) {
        recent = next
        store.saveRecentSearches(next)
    }
}

sealed interface Page {
    data class Root(val tab: Int) : Page
    data class AlbumPage(val key: String) : Page
    data class ArtistPage(val name: String) : Page
    data class PlaylistPage(val id: String) : Page
    data class Curated(val title: String) : Page
}

class NavViewModel : ViewModel() {
    var tab by mutableStateOf(0)
        private set
    private val stack = mutableStateListOf<Page>()
    val current: Page get() = stack.lastOrNull() ?: Page.Root(tab)
    val canGoBack get() = stack.isNotEmpty() || tab != 0

    fun select(index: Int) {
        stack.clear()
        tab = index
    }

    fun open(page: Page) {
        if (current != page) stack.add(page)
    }

    fun back() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else tab = 0
    }
}
