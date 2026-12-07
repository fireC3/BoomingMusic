/*
 * Copyright (c) 2026 Christians Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mardous.booming.data.model

import com.mardous.booming.data.local.room.PlaylistWithSongs

data class SongPlaylistStatus(
    val song: Song,
    val playlistNames: List<String>
) {
    val isInPlaylist: Boolean
        get() = playlistNames.isNotEmpty()
}

fun buildSongPlaylistStatuses(
    allSongs: List<Song>,
    playlists: List<PlaylistWithSongs>
): List<SongPlaylistStatus> {
    if (allSongs.isEmpty()) return emptyList()

    val playlistsBySongId = HashMap<Long, LinkedHashSet<String>>()
    for (playlist in playlists) {
        val playlistName = playlist.playlistEntity.playlistName.trim()
        if (playlistName.isEmpty()) continue
        for (songEntity in playlist.songs) {
            playlistsBySongId
                .getOrPut(songEntity.id) { LinkedHashSet() }
                .add(playlistName)
        }
    }

    val unassigned = ArrayList<SongPlaylistStatus>()
    val assigned = ArrayList<SongPlaylistStatus>()

    for (song in allSongs) {
        val names = playlistsBySongId[song.id]?.toList().orEmpty()
        val status = SongPlaylistStatus(song = song, playlistNames = names)
        if (status.isInPlaylist) {
            assigned.add(status)
        } else {
            unassigned.add(status)
        }
    }

    return unassigned + assigned
}
