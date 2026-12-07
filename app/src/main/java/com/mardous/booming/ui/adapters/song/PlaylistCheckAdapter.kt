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

package com.mardous.booming.ui.adapters.song

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentActivity
import androidx.recyclerview.widget.RecyclerView
import com.mardous.booming.R
import com.mardous.booming.coil.DEFAULT_SONG_IMAGE
import com.mardous.booming.data.model.Song
import com.mardous.booming.data.model.SongPlaylistStatus
import com.mardous.booming.extensions.isActivated
import com.mardous.booming.extensions.loadPaletteImage
import com.mardous.booming.extensions.media.asSectionName
import com.mardous.booming.extensions.media.songInfo
import com.mardous.booming.extensions.resolveColor
import com.mardous.booming.extensions.resources.primaryColor
import com.mardous.booming.extensions.showToast
import com.mardous.booming.ui.ISongCallback
import com.mardous.booming.ui.component.base.AbsMultiSelectAdapter
import com.mardous.booming.ui.component.base.MediaEntryViewHolder
import com.mardous.booming.ui.component.menu.OnClickMenu
import com.mardous.booming.ui.screen.player.PlayerViewModel
import com.mardous.booming.util.Preferences
import me.zhanghai.android.fastscroll.PopupTextProvider
import org.koin.androidx.viewmodel.ext.android.getViewModel

@SuppressLint("NotifyDataSetChanged")
class PlaylistCheckAdapter(
    private val activity: FragmentActivity,
    private val callback: ISongCallback? = null
) : AbsMultiSelectAdapter<RecyclerView.ViewHolder, Song>(activity, R.menu.menu_media_selection), PopupTextProvider {

    private sealed class ListItem {
        abstract val stableId: Long

        data class Header(
            override val stableId: Long,
            val title: String,
            val count: Int,
            val isUnassigned: Boolean
        ) : ListItem()

        data class SongRow(
            val status: SongPlaylistStatus,
            val songIndex: Int
        ) : ListItem() {
            override val stableId: Long get() = status.song.id
        }
    }

    private var items: List<ListItem> = emptyList()
    private var songs: List<Song> = emptyList()

    private val errorColor by lazy {
        activity.resolveColor(androidx.appcompat.R.attr.colorError, activity.primaryColor())
    }
    private val primaryColor by lazy {
        activity.primaryColor()
    }
    private val playlistSeparator by lazy {
        activity.getString(R.string.playlist_name_separator)
    }

    init {
        setHasStableIds(true)
    }

    fun submitList(statuses: List<SongPlaylistStatus>) {
        val unassigned = statuses.filterNot { it.isInPlaylist }
        val assigned = statuses.filter { it.isInPlaylist }
        val orderedStatuses = unassigned + assigned

        songs = orderedStatuses.map { it.song }

        val builtItems = ArrayList<ListItem>(orderedStatuses.size + 2)
        var songIndex = 0

        if (unassigned.isNotEmpty()) {
            builtItems.add(
                ListItem.Header(
                    stableId = HEADER_UNASSIGNED_ID,
                    title = activity.getString(R.string.not_in_any_playlist),
                    count = unassigned.size,
                    isUnassigned = true
                )
            )
            for (status in unassigned) {
                builtItems.add(ListItem.SongRow(status, songIndex++))
            }
        }

        if (assigned.isNotEmpty()) {
            builtItems.add(
                ListItem.Header(
                    stableId = HEADER_ASSIGNED_ID,
                    title = activity.getString(R.string.in_playlists_section),
                    count = assigned.size,
                    isUnassigned = false
                )
            )
            for (status in assigned) {
                builtItems.add(ListItem.SongRow(status, songIndex++))
            }
        }

        items = builtItems
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is ListItem.Header -> VIEW_TYPE_HEADER
            is ListItem.SongRow -> VIEW_TYPE_SONG
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(
                inflater.inflate(R.layout.item_playlist_check_header, parent, false)
            )
            else -> SongViewHolder(
                inflater.inflate(R.layout.item_song_playlist_status, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ListItem.Header -> (holder as HeaderViewHolder).bind(item)
            is ListItem.SongRow -> (holder as SongViewHolder).bind(item)
        }
    }

    override fun getItemCount(): Int = items.size

    override fun getItemId(position: Int): Long = items[position].stableId

    override fun getIdentifier(position: Int): Song? {
        return (items.getOrNull(position) as? ListItem.SongRow)?.status?.song
    }

    override fun getName(item: Song): String = item.title

    override fun onMultipleItemAction(menuItem: MenuItem, selection: List<Song>) {
        callback?.songsMenuItemClick(selection, menuItem)
    }

    override fun getPopupText(view: View, position: Int): CharSequence {
        return when (val item = items.getOrNull(position)) {
            is ListItem.SongRow -> item.status.song.title.asSectionName(null)
            else -> ""
        }
    }

    private inner class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val headerTitle: TextView = itemView.findViewById(R.id.header_title)
        private val headerCount: TextView = itemView.findViewById(R.id.header_count)

        fun bind(item: ListItem.Header) {
            headerTitle.text = item.title
            headerTitle.setTextColor(if (item.isUnassigned) errorColor else primaryColor)
            headerCount.text = item.count.toString()
        }
    }

    private inner class SongViewHolder(itemView: View) : MediaEntryViewHolder(itemView) {
        private val playlistStatus: TextView = itemView.findViewById(R.id.playlist_status)

        private val currentRow: ListItem.SongRow?
            get() {
                val pos = bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return null
                return items.getOrNull(pos) as? ListItem.SongRow
            }

        private val sharedElements: Array<Pair<View, String>>?
            get() = if (image != null && image.isVisible) arrayOf(image to image.transitionName) else null

        init {
            menu?.setOnClickListener(object : OnClickMenu() {
                override val popupMenuRes: Int
                    get() = R.menu.menu_item_song

                override fun onPreparePopup(menu: Menu) {
                    val songClickBehavior = Preferences.songClickAction
                    menu.findItem(R.id.action_play)
                        ?.isVisible = !songClickBehavior.isAbleToPlay || Preferences.playOptionAlwaysVisible
                }

                override fun onMenuItemClick(item: MenuItem): Boolean {
                    val row = currentRow ?: return false
                    if (item.itemId == R.id.action_play) {
                        val playerViewModel = activity.getViewModel<PlayerViewModel>()
                        val playOptionBehavior = Preferences.playOptionClickBehavior
                        playerViewModel.openSongs(row.songIndex, songs, playOptionBehavior)
                        return true
                    }
                    return callback?.songMenuItemClick(row.status.song, item, sharedElements) ?: false
                }
            })
        }

        fun bind(item: ListItem.SongRow) {
            val status = item.status
            val song = status.song
            val isChecked = isChecked(song)

            isActivated = isChecked
            menu?.isGone = isChecked
            title?.text = song.title
            text?.text = song.songInfo()

            if (status.isInPlaylist) {
                val joinedNames = status.playlistNames.joinToString(playlistSeparator)
                playlistStatus.text = activity.getString(R.string.in_playlists_prefix, joinedNames)
                playlistStatus.setTextColor(primaryColor)
            } else {
                playlistStatus.setText(R.string.not_in_any_playlist)
                playlistStatus.setTextColor(errorColor)
            }

            image?.transitionName = song.id.toString()
            loadPaletteImage(song, DEFAULT_SONG_IMAGE)
        }

        override fun onClick(view: View) {
            val pos = bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return
            if (isInQuickSelectMode) {
                toggleChecked(pos)
            } else {
                val row = items.getOrNull(pos) as? ListItem.SongRow ?: return
                val songClickBehavior = Preferences.songClickAction
                val playerViewModel = activity.getViewModel<PlayerViewModel>()
                playerViewModel.openSongs(row.songIndex, songs, songClickBehavior)
                if (!songClickBehavior.isAbleToPlay) {
                    activity.showToast(R.string.added_title_to_playing_queue)
                }
            }
        }

        override fun onLongClick(view: View): Boolean {
            val pos = bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return false
            return toggleChecked(pos)
        }
    }

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_SONG = 1

        private const val HEADER_UNASSIGNED_ID = Long.MIN_VALUE
        private const val HEADER_ASSIGNED_ID = Long.MIN_VALUE + 1
    }
}
