package com.mardous.booming.data.model

import com.mardous.booming.data.local.room.PlaylistEntity
import com.mardous.booming.data.local.room.PlaylistWithSongs
import com.mardous.booming.data.local.room.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongPlaylistStatusTest {

    private fun testSong(id: Long, title: String): Song = Song(
        id = id,
        data = "/music/$title.mp3",
        title = title,
        trackNumber = 1,
        year = 2026,
        size = 1024L,
        duration = 180_000L,
        dateAdded = 1000L,
        rawDateModified = 1000L,
        albumId = 1L,
        albumName = "Album",
        artistId = 1L,
        artistName = "Artist",
        albumArtistName = "Artist",
        genreName = "Pop"
    )

    private fun testSongEntity(playlistId: Long, song: Song): SongEntity = SongEntity(
        playlistCreatorId = playlistId,
        id = song.id,
        data = song.data,
        title = song.title,
        trackNumber = song.trackNumber,
        year = song.year,
        size = song.size,
        duration = song.duration,
        dateAdded = song.dateAdded,
        dateModified = song.rawDateModified,
        albumId = song.albumId,
        albumName = song.albumName,
        artistId = song.artistId,
        artistName = song.artistName,
        albumArtist = song.albumArtistName,
        genreName = song.genreName
    )

    private fun testPlaylist(id: Long, name: String, vararg songs: Song): PlaylistWithSongs =
        PlaylistWithSongs(
            playlistEntity = PlaylistEntity(playListId = id, playlistName = name),
            songs = songs.map { testSongEntity(id, it) }
        )

    @Test
    fun placesUnassignedSongsFirstAndListsPlaylistsForRemainingSongs() {
        val songA = testSong(1L, "Song A")
        val songB = testSong(2L, "Song B")
        val songC = testSong(3L, "Song C")
        val songD = testSong(4L, "Song D")

        val playlists = listOf(
            testPlaylist(10L, "Favorites", songA, songC),
            testPlaylist(20L, "ACG", songC)
        )

        val result = buildSongPlaylistStatuses(
            allSongs = listOf(songA, songB, songC, songD),
            playlists = playlists
        )

        assertEquals(listOf(2L, 4L, 1L, 3L), result.map { it.song.id })
        assertFalse(result[0].isInPlaylist)
        assertEquals(emptyList<String>(), result[0].playlistNames)
        assertFalse(result[1].isInPlaylist)
        assertEquals(emptyList<String>(), result[1].playlistNames)

        assertTrue(result[2].isInPlaylist)
        assertEquals(listOf("Favorites"), result[2].playlistNames)

        assertTrue(result[3].isInPlaylist)
        assertEquals(listOf("Favorites", "ACG"), result[3].playlistNames)
    }

    @Test
    fun deduplicatesPlaylistNamesAndIgnoresBlankPlaylistNames() {
        val song = testSong(1L, "Song A")
        val playlists = listOf(
            testPlaylist(10L, "   ", song),
            testPlaylist(11L, "Workout", song),
            testPlaylist(12L, "Workout", song)
        )

        val result = buildSongPlaylistStatuses(listOf(song), playlists)

        assertEquals(1, result.size)
        assertEquals(listOf("Workout"), result.single().playlistNames)
    }

    @Test
    fun handlesEmptyLibraryAndEmptyPlaylists() {
        val song = testSong(1L, "Song A")

        assertEquals(emptyList<SongPlaylistStatus>(), buildSongPlaylistStatuses(emptyList(), emptyList()))

        val allUnassigned = buildSongPlaylistStatuses(listOf(song), emptyList())
        assertEquals(1, allUnassigned.size)
        assertFalse(allUnassigned.single().isInPlaylist)
    }
}
