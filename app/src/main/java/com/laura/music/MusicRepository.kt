package com.laura.music

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LibraryData(val songs: List<Song>, val problem: String?)

/** Combines device, added and demo songs. One failing source does not hide the others. */
class MusicRepository(context: Context, store: LibraryStore) {
    private val device = DeviceSongSource(context)
    private val imported = ImportedSongSource(context, store)
    private val demo = DemoCatalog(context)

    suspend fun load(): LibraryData = withContext(Dispatchers.IO) {
        val deviceSongs = runCatching { device.songs() }
        val importedSongs = runCatching { imported.songs() }
        val demoSongs = runCatching { demo.songs() }
        val local = mergeImported(deviceSongs.getOrDefault(emptyList()), importedSongs.getOrDefault(emptyList()))
        val failed = listOf(deviceSongs, importedSongs, demoSongs).any { it.isFailure }
        LibraryData(
            local.sortedBy { it.title.lowercase() } + demoSongs.getOrDefault(emptyList()),
            if (failed) "Some music could not be loaded. Tap refresh to try again." else null
        )
    }
}
