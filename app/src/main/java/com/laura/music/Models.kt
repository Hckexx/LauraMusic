package com.laura.music

// Pure Kotlin (no Android imports), so this file is covered by unit tests.

enum class Source { DEVICE, DEMO, ONLINE }

data class Song(
    /** Playback URI. Also the key saved for likes, recents and playlists. */
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val albumKey: String = "",
    val artUri: String? = null,
    val durationMs: Long = 0,
    val disc: Int = 0,
    val track: Int = 0,
    val source: Source = Source.DEVICE,
    /** Other saved URIs that point to this same song. */
    val aliases: List<String> = emptyList()
) {
    val isDemo get() = source == Source.DEMO
    fun isIn(ids: Collection<String>) = id in ids || aliases.any { it in ids }
}

data class Album(val key: String, val title: String, val artist: String, val songs: List<Song>) {
    val artUri get() = songs.firstNotNullOfOrNull { it.artUri }
    val isDemo get() = songs.all { it.isDemo }
}

data class Artist(val name: String, val songs: List<Song>, val albums: List<Album>) {
    val artUri get() = songs.firstNotNullOfOrNull { it.artUri }
    val isDemo get() = songs.all { it.isDemo }
}

data class Playlist(val id: String, val name: String, val songIds: List<String> = emptyList())

data class SearchResults(val songs: List<Song>, val artists: List<Artist>, val albums: List<Album>) {
    val isEmpty get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty()
}

fun artistKey(name: String) = name.trim().lowercase()

private val albumOrder = compareBy<Song>(
    { it.disc }, { if (it.track > 0) it.track else Int.MAX_VALUE }, { it.title.lowercase() }
)

fun albumsOf(songs: List<Song>): List<Album> = songs.filter { it.albumKey.isNotEmpty() }
    .groupBy { it.albumKey }
    .map { (key, list) ->
        val artist = list.distinctBy { artistKey(it.artist) }.singleOrNull()?.artist ?: "Various artists"
        Album(key, list.first().album, artist, list.sortedWith(albumOrder))
    }
    .sortedBy { it.title.lowercase() }

fun artistsOf(songs: List<Song>): List<Artist> {
    val albums = albumsOf(songs)
    return songs.groupBy { artistKey(it.artist) }
        .map { (key, list) ->
            Artist(list.first().artist, list.sortedBy { it.title.lowercase() },
                albums.filter { album -> album.songs.any { artistKey(it.artist) == key } })
        }
        .sortedBy { it.name.lowercase() }
}

/** Every word of the query must appear somewhere in the item's text. */
fun search(songs: List<Song>, query: String): SearchResults {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return SearchResults(emptyList(), emptyList(), emptyList())
    fun matches(text: String) = text.lowercase().let { t -> words.all { it in t } }
    return SearchResults(
        songs.filter { matches("${it.title} ${it.artist} ${it.album}") },
        artistsOf(songs).filter { matches(it.name) },
        albumsOf(songs).filter { matches("${it.title} ${it.artist}") }
    )
}

fun withRecentSearch(recent: List<String>, query: String): List<String> {
    val q = query.trim().replace('\n', ' ')
    if (q.isEmpty()) return recent
    return (listOf(q) + recent.filterNot { it.equals(q, ignoreCase = true) }).take(10)
}

/** Saved ids to songs, keeping the saved order and skipping unavailable ones. */
fun resolve(ids: Collection<String>, songs: List<Song>): List<Song> {
    val byId = HashMap<String, Song>()
    songs.forEach { song -> byId[song.id] = song; song.aliases.forEach { byId[it] = song } }
    return ids.mapNotNull { byId[it] }.distinctBy { it.id }
}

fun unavailableIds(ids: Collection<String>, songs: List<Song>): List<String> {
    val known = songs.flatMapTo(HashSet()) { listOf(it.id) + it.aliases }
    return ids.filterNot { it in known }
}

fun toggleLike(liked: Set<String>, song: Song): Set<String> =
    if (song.isIn(liked)) liked - (song.aliases + song.id).toSet() else liked + song.id

fun List<Playlist>.created(id: String, name: String): List<Playlist> =
    if (name.isBlank()) this else this + Playlist(id, name.trim())

fun List<Playlist>.renamed(id: String, name: String): List<Playlist> =
    if (name.isBlank()) this else map { if (it.id == id) it.copy(name = name.trim()) else it }

fun List<Playlist>.deleted(id: String): List<Playlist> = filterNot { it.id == id }

fun List<Playlist>.withSong(id: String, song: Song): List<Playlist> =
    map { if (it.id == id && !song.isIn(it.songIds)) it.copy(songIds = it.songIds + song.id) else it }

fun List<Playlist>.withoutSongs(id: String, songIds: Collection<String>): List<Playlist> =
    map { p -> if (p.id == id) p.copy(songIds = p.songIds.filterNot { it in songIds }) else p }

/**
 * A file added with "Add music" is often also found by the device scan. Show it once,
 * and remember the added URI so existing likes and recents still match.
 */
fun mergeImported(device: List<Song>, imported: List<Song>): List<Song> {
    fun key(s: Song) =
        if (s.durationMs > 0) "${s.title.lowercase()}|${artistKey(s.artist)}|${s.durationMs / 1000}" else null
    val merged = device.toMutableList()
    val index = HashMap<String, Int>()
    merged.forEachIndexed { i, s -> key(s)?.let { index.putIfAbsent(it, i) } }
    imported.forEach { song ->
        val i = key(song)?.let { index[it] }
        if (i == null) merged.add(song) else merged[i] = merged[i].copy(aliases = merged[i].aliases + song.id)
    }
    return merged
}

fun cleanTag(value: String?, fallback: String): String =
    value?.trim()?.takeUnless { it.isEmpty() || it == "<unknown>" } ?: fallback

/** "3/12" -> 3 */
fun leadingNumber(value: String?): Int = value?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0
