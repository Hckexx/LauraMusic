package com.laura.music

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persistent storage. Uses the same preferences file and keys as Phase 1. */
class LibraryStore(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun importedUris(): Set<String> = prefs.getStringSet("uris", emptySet())!!.toSet()
    fun addImported(uris: List<String>) = prefs.edit().putStringSet("uris", importedUris() + uris).apply()

    fun liked(): Set<String> = prefs.getStringSet("liked", emptySet())!!.toSet()
    fun saveLiked(ids: Set<String>) = prefs.edit().putStringSet("liked", ids).apply()

    fun recent(): List<String> = lines("recent")
    fun addRecent(id: String) = saveLines("recent", (listOf(id) + (recent() - id)).take(12))

    fun recentSearches(): List<String> = lines("searches")
    fun saveRecentSearches(searches: List<String>) = saveLines("searches", searches)

    fun playlists(): List<Playlist> = runCatching {
        val array = JSONArray(prefs.getString("playlists", "[]"))
        List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val songs = item.getJSONArray("songs")
            Playlist(item.getString("id"), item.getString("name"), List(songs.length()) { songs.getString(it) })
        }
    }.getOrDefault(emptyList())

    fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()
        playlists.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name).put("songs", JSONArray(it.songIds)))
        }
        prefs.edit().putString("playlists", array.toString()).apply()
    }

    private fun lines(key: String) = prefs.getString(key, "")!!.split("\n").filter { it.isNotEmpty() }
    private fun saveLines(key: String, values: List<String>) =
        prefs.edit().putString(key, values.joinToString("\n")).apply()
}
