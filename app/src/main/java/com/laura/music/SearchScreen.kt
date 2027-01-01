package com.laura.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(model: SearchViewModel, library: LibraryViewModel, ui: SongUi) {
    val focus = LocalFocusManager.current
    val query = model.query
    val scope = model.scope
    val results = remember(library.songs, query, scope) {
        val pool = when (scope) {
            SearchScope.ALL -> library.songs
            SearchScope.DEVICE -> library.songs.filter { it.source == Source.DEVICE }
            SearchScope.ONLINE -> emptyList()
        }
        search(pool, query)
    }
    // Opening or playing a result saves the search.
    val resultUi = SongUi(
        ui.currentId, ui.liked,
        { list, i -> model.saveSearch(); ui.play(list, i) },
        { list, i -> model.saveSearch(); ui.playInOrder(list, i) },
        ui.shuffle, ui.playNext, ui.addToQueue, ui.like, ui.addToPlaylist,
        { page -> model.saveSearch(); ui.open(page) }
    )

    Column {
        OutlinedTextField(
            query, model::updateQuery, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Songs, artists or albums") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) Btn(Icons.Default.Close, "Clear", Muted) { model.updateQuery("") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { model.saveSearch(); focus.clearFocus() })
        )
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchScope.entries.forEach {
                FilterChip(scope == it, { model.scope = it }, { Text(it.label) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (query.isBlank()) {
                if (model.recent.isEmpty()) item {
                    EmptyState("Find your music", "Search songs, artists and albums in your library.")
                } else {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SectionTitle("Recent searches", Modifier.weight(1f))
                            TextButton({ model.clearHistory() }) { Text("Clear history") }
                        }
                    }
                    items(model.recent) { text ->
                        Row(Modifier.fillMaxWidth().clickable { model.updateQuery(text) }, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, null, tint = Muted)
                            Text(text, Modifier.weight(1f).padding(horizontal = 12.dp))
                            Btn(Icons.Default.Close, "Remove search", Muted) { model.forget(text) }
                        }
                    }
                }
                return@LazyColumn
            }

            if (scope != SearchScope.ONLINE) {
                if (library.loading && library.songs.isEmpty()) item { LoadingState("Reading your music…") }
                else if (results.isEmpty) item {
                    EmptyState("No matches", "Nothing in your library matches \"${query.trim()}\".")
                }
                library.problem?.let { item { Text(it, color = Violet) } }
                if (results.artists.isNotEmpty()) {
                    item { SectionTitle("Artists") }
                    items(results.artists.take(5)) { TileRow(it.tile(), round = true) { resultUi.open(Page.ArtistPage(it.name)) } }
                }
                if (results.albums.isNotEmpty()) {
                    item { SectionTitle("Albums") }
                    items(results.albums.take(5)) { TileRow(it.tile()) { resultUi.open(Page.AlbumPage(it.key)) } }
                }
                if (results.songs.isNotEmpty()) {
                    item { SectionTitle("Songs") }
                    items(results.songs, key = { "library:" + it.id }) { song ->
                        SongRow(song, resultUi, { resultUi.play(results.songs, results.songs.indexOf(song)) })
                    }
                }
            }

            if (scope != SearchScope.DEVICE) {
                item { SectionTitle("Online catalogue") }
                when (val state = model.online) {
                    OnlineState.Idle -> {}
                    OnlineState.Unavailable -> item {
                        Text("No online music service is connected yet.", color = Muted)
                    }
                    OnlineState.Loading -> item { LoadingState("Searching online…") }
                    OnlineState.Failed -> item {
                        EmptyState("Online search failed", "Check your connection.", "Try again") { model.retry() }
                    }
                    is OnlineState.Results -> {
                        if (state.songs.isEmpty()) item { Text("No online matches.", color = Muted) }
                        items(state.songs, key = { "online:" + it.id }) { song ->
                            SongRow(song, resultUi, { resultUi.play(state.songs, state.songs.indexOf(song)) })
                        }
                    }
                }
            }
        }
    }
}
