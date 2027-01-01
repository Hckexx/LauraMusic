package com.laura.music

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

data class Track(val uri: Uri, val title: String, val artist: String, val art: File? = null, val album: String = "") {
    fun toMediaItem() = MediaItem.Builder().setMediaId(uri.toString()).setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist)
            .setAlbumTitle(album).setArtworkUri(art?.let { Uri.fromFile(it) }).build())
        .build()
}

/** Implement this to add another catalogue source later. Call off the main thread. */
interface MusicProvider { fun tracks(): List<Track> }

class LocalProvider(private val context: Context) : MusicProvider {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private fun saved() = prefs.getStringSet("uris", emptySet())!!.toSet()
    fun add(uris: List<Uri>) = prefs.edit().putStringSet("uris", saved() + uris.map { it.toString() }).apply()
    fun liked(): Set<String> = prefs.getStringSet("liked", emptySet())!!.toSet()
    fun saveLiked(ids: Set<String>) = prefs.edit().putStringSet("liked", ids).apply()

    fun recent() = prefs.getString("recent", "")!!.split("\n").filter { it.isNotEmpty() }
    fun addRecent(id: String) = prefs.edit().putString("recent", (listOf(id) + (recent() - id)).take(12).joinToString("\n")).apply()

    override fun tracks() = listOf(demo()) + saved().map { read(Uri.parse(it)) }.sortedBy { it.title.lowercase() }

    private fun read(uri: Uri): Track {
        val r = MediaMetadataRetriever()
        var title: String? = null
        var artist: String? = null
        val cover = File(context.cacheDir, "art_" + uri.toString().hashCode())
        try {
            r.setDataSource(context, uri)
            title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            if (!cover.exists()) r.embeddedPicture?.let { cover.writeBytes(it) }
        } catch (_: Exception) {
        } finally { r.release() }
        return Track(uri, title ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Unknown", artist ?: "Unknown artist", cover.takeIf { it.exists() })
    }

    private fun demo(): Track {
        val file = File(context.filesDir, "demo.wav")
        if (!file.exists()) {
            val n = 8000 * 20
            val b = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
            b.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray()).putInt(16)
                .putShort(1).putShort(1).putInt(8000).putInt(16000).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(n * 2)
            repeat(n) { b.putShort((3000 * (sin(2 * PI * 220 * it / 8000) + sin(2 * PI * 330 * it / 8000))).toInt().toShort()) }
            file.writeBytes(b.array())
        }
        return Track(Uri.fromFile(file), "Demo tone", "Built-in test sound")
    }
}
