package com.sonson.zettaiexplorer.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * The player the session shows: "next" is always offered, and after the last track it goes back to the first one (of the shuffled
 * order when shuffling). Only that button loops: playback that reaches the end still stops there unless repeat is on.
 */
@OptIn(UnstableApi::class)
class LoopingNextPlayer(private val wrapped: Player) : ForwardingSimpleBasePlayer(wrapped) {
    override fun getState(): State {
        val state = super.getState()
        if (wrapped.mediaItemCount == 0) return state
        val commands = state.availableCommands.buildUpon()
            .addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .build()
        return state.buildUpon().setAvailableCommands(commands).build()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val next = seekCommand == Player.COMMAND_SEEK_TO_NEXT || seekCommand == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
        if (next && mediaItemIndex == C.INDEX_UNSET && wrapped.mediaItemCount > 0) {
            wrapped.seekToDefaultPosition(wrapped.currentTimeline.getFirstWindowIndex(wrapped.shuffleModeEnabled))
            return Futures.immediateVoidFuture()
        }
        return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
    }
}
