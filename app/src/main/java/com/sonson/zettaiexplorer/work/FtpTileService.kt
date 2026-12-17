package com.sonson.zettaiexplorer.work

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.sonson.zettaiexplorer.MainActivity
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.ftp.FtpFailure
import com.sonson.zettaiexplorer.data.ftp.FtpState
import com.sonson.zettaiexplorer.ui.AppLink
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The quick settings tile that starts and stops the FTP server (the tiles are the squares of the pull-down panel; a tile is a small
 * service the system binds to while the panel is open, like a widget that only shows a state and takes a tap).
 *
 * It starts the server the way the page does with its switches left at their defaults (read and write). The notification permission
 * is asked by the page, never by a tile: without it the tap opens the FTP page instead, so a running server is never unseen.
 */
class FtpTileService : TileService() {
    private val container get() = (application as ZettaiExplorerApp).container
    private var scope = MainScope()
    private var following: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        following = scope.launch { container.ftpShare.state.collect(::show) }
    }

    override fun onStopListening() {
        following?.cancel()
        following = null
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        when (container.ftpShare.state.value) {
            is FtpState.On -> container.appScope.launch { container.ftpShare.stop() }
            is FtpState.Off -> {
                val allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (allowed) FtpService.start(this, readOnly = false) else openPage()
            }
        }
    }

    private fun openPage() {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(AppLink.ExtraTarget, AppLink.Ftp.target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    }

    private fun show(state: FtpState) {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_ftp)
        tile.label = getString(R.string.ftp_title)
        when (state) {
            is FtpState.On -> {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = "${state.address}:${state.port}"
            }
            is FtpState.Off -> {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = when (state.failure) {
                    FtpFailure.NoNetwork -> getString(R.string.ftp_tile_no_network)
                    FtpFailure.CouldNotStart -> getString(R.string.ftp_tile_failed)
                    null -> null
                }
            }
        }
        tile.updateTile()
    }
}
