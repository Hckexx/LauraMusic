package com.laura.music

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/** A source of songs. Call off the main thread. */
interface SongSource { fun songs(): List<Song> }

/**
 * A legitimate online music provider plugs in here. Returned songs must use
 * Source.ONLINE, and their id must be a stream URL the provider allows the app to play.
 */
interface OnlineCatalogue {
    /** Provider name, or null when none is connected. */
    val name: String?
    suspend fun search(query: String): List<Song>
}

object NoOnlineCatalogue : OnlineCatalogue {
    override val name: String? = null
    override suspend fun search(query: String): List<Song> = emptyList()
}

fun Song.toMediaItem(): MediaItem {
    val uri = Uri.parse(id)
    return MediaItem.Builder().setMediaId(id).setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
                .setArtworkUri(artUri?.let { Uri.parse(it) }).build()
        )
        .build()
}
