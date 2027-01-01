package com.laura.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import java.io.File

val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

fun hasAudioPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

/** Every music file Android's MediaStore knows about. */
class DeviceSongSource(private val context: Context) : SongSource {
    override fun songs(): List<Song> {
        if (!hasAudioPermission(context)) return emptyList()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK
        )
        val cursor = context.contentResolver.query(
            collection, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null
        ) ?: error("Android's media library is unavailable")
        val albumArt = Uri.parse("content://media/external/audio/albumart")
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val albumId = c.getLong(4)
                    val album = cleanTag(c.getString(3), "")
                    val number = c.getInt(6) // disc * 1000 + track
                    add(
                        Song(
                            id = ContentUris.withAppendedId(collection, c.getLong(0)).toString(),
                            title = cleanTag(c.getString(1), "Unknown title"),
                            artist = cleanTag(c.getString(2), "Unknown artist"),
                            album = album,
                            albumKey = if (album.isEmpty()) "" else "device:$albumId",
                            artUri = ContentUris.withAppendedId(albumArt, albumId).toString(),
                            durationMs = c.getLong(5),
                            disc = number / 1000,
                            track = number % 1000
                        )
                    )
                }
            }
        }
    }
}

/** Files picked with "Add music". Ones that can no longer be opened are left out. */
class ImportedSongSource(private val context: Context, private val store: LibraryStore) : SongSource {
    override fun songs(): List<Song> = store.importedUris().mapNotNull { read(Uri.parse(it)) }

    private fun fileName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
        }
    }.getOrNull()

    private fun read(uri: Uri): Song? {
        val readable = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (!readable) return null

        val retriever = MediaMetadataRetriever()
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var duration = 0L
        var track = 0
        var disc = 0
        val cover = File(context.cacheDir, "art_" + uri.toString().hashCode())
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            track = leadingNumber(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER))
            disc = leadingNumber(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER))
            if (!cover.exists()) retriever.embeddedPicture?.let { cover.writeBytes(it) }
        } catch (_: Exception) {
            // Unreadable tags: fall back to the file name below.
        } finally {
            retriever.release()
        }
        val artistName = cleanTag(artist, "Unknown artist")
        val albumName = cleanTag(album, "")
        return Song(
            id = uri.toString(),
            // MediaStore names untagged files the same way, so duplicates still merge.
            title = cleanTag(title, fileName(uri) ?: "Unknown title"),
            artist = artistName,
            album = albumName,
            albumKey = if (albumName.isEmpty()) "" else "file:${artistKey(artistName)}|${albumName.lowercase()}",
            artUri = cover.takeIf { it.exists() }?.let { Uri.fromFile(it).toString() },
            durationMs = duration,
            disc = disc,
            track = track
        )
    }
}
