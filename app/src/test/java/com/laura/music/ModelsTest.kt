package com.laura.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    private fun song(
        id: String, title: String = id, artist: String = "Ann", album: String = "One",
        track: Int = 0, disc: Int = 0, duration: Long = 60_000
    ) = Song(id, title, artist, album, if (album.isEmpty()) "" else "k:$album",
        durationMs = duration, disc = disc, track = track)

    @Test fun albumsAreOrderedByDiscThenTrackWithUnnumberedLast() {
        val songs = listOf(
            song("none"), song("d2", disc = 2, track = 1), song("b", disc = 1, track = 2), song("a", disc = 1, track = 1)
        )
        assertEquals(listOf("none", "a", "b", "d2"), albumsOf(songs).single().songs.map { it.id })
        val sameDisc = listOf(song("none"), song("two", track = 2), song("one", track = 1))
        assertEquals(listOf("one", "two", "none"), albumsOf(sameDisc).single().songs.map { it.id })
    }

    @Test fun compilationAndSongsWithoutAlbum() {
        val songs = listOf(song("a"), song("b", artist = "Bo"), song("c", album = ""))
        assertEquals("Various artists", albumsOf(songs).single().artist)
        assertEquals(listOf("Ann", "Bo"), artistsOf(songs).map { it.name })
    }

    @Test fun searchNeedsEveryWordAndIgnoresCase() {
        val songs = listOf(song("1", "Neon Rain", "Kaito"), song("2", "Rain Dance", "Mira"))
        assertEquals(listOf("1"), search(songs, "  RAIN kaito ").songs.map { it.id })
        assertEquals(listOf("Mira"), search(songs, "mir").artists.map { it.name })
        assertTrue(search(songs, "   ").isEmpty)
    }

    @Test fun recentSearchesMoveToFrontAndAreCapped() {
        assertEquals(listOf("Rain", "sun"), withRecentSearch(listOf("sun", "rain"), " Rain "))
        assertEquals(10, withRecentSearch((1..10).map { "$it" }, "new").size)
        assertEquals(listOf("a"), withRecentSearch(listOf("a"), "  "))
    }

    @Test fun playlistOperations() {
        val a = song("a")
        var lists = emptyList<Playlist>().created("p", " Mix ").withSong("p", a).withSong("p", a)
        assertEquals(Playlist("p", "Mix", listOf("a")), lists.single())
        lists = lists.renamed("p", "New").renamed("p", "  ")
        assertEquals("New", lists.single().name)
        assertTrue(lists.withoutSongs("p", listOf("a")).single().songIds.isEmpty())
        assertTrue(lists.deleted("p").isEmpty())
    }

    @Test fun importedDuplicateKeepsOldLikesAndPlaylistEntries() {
        val merged = mergeImported(
            listOf(song("media", "Tune")),
            listOf(song("picked", "tune"), song("other", "Else"))
        )
        assertEquals(listOf("media", "other"), merged.map { it.id })
        assertEquals(listOf("media"), resolve(listOf("picked", "media"), merged).map { it.id })
        assertTrue(merged.first().isIn(setOf("picked")))
        assertTrue(toggleLike(setOf("picked"), merged.first()).isEmpty())
        assertEquals(listOf("gone"), unavailableIds(listOf("picked", "gone"), merged))
    }

    @Test fun unknownDurationIsNeverMerged() {
        val merged = mergeImported(listOf(song("a", "T", duration = 0)), listOf(song("b", "T", duration = 0)))
        assertEquals(2, merged.size)
    }

    @Test fun tagCleanup() {
        assertEquals("x", cleanTag("<unknown>", "x"))
        assertEquals("x", cleanTag("  ", "x"))
        assertEquals(3, leadingNumber("3/12"))
        assertEquals(0, leadingNumber(null))
    }
}
