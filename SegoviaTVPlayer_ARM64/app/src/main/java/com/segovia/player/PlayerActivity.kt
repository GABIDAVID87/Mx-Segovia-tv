package com.segovia.player

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : Activity() {

    companion object {
        const val EXTRA_URL = "com.segovia.player.URL"
        private const val SEEK_INTERVAL = 10_000L
    }

    private var player: ExoPlayer? = null

    private lateinit var playerView: PlayerView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
        }

        playerView = PlayerView(this).apply {

            useController = true
            controllerAutoShow = true

            setShowBuffering(
                PlayerView.SHOW_BUFFERING_ALWAYS
            )

            isFocusable = true
            isFocusableInTouchMode = true

            layoutParams = FrameLayout.LayoutParams(
                -1,
                -1
            )
        }

        status = TextView(this).apply {

            setTextColor(Color.WHITE)
            textSize = 13f

            setPadding(
                18,
                10,
                18,
                10
            )

            setBackgroundColor(
                0x99000000.toInt()
            )

            visibility = View.GONE

            isFocusable = false
            isClickable = false
        }

        root.addView(playerView)

        root.addView(
            status,
            FrameLayout.LayoutParams(
                -1,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        setContentView(root)

        val url = intent.getStringExtra(EXTRA_URL)

        if (url.isNullOrBlank()) {
            finish()
            return
        }

        initializePlayer(url)
    }

    private fun initializePlayer(url: String) {

        val exo = ExoPlayer.Builder(this).build()

        player = exo

        playerView.player = exo

        exo.addListener(object : Player.Listener {

            override fun onPlaybackStateChanged(
                playbackState: Int
            ) {

                status.text = when (playbackState) {

                    Player.STATE_BUFFERING ->
                        "Cargando…"

                    Player.STATE_READY ->
                        "Reproductor listo · decodificación seleccionada por Media3/Android"

                    Player.STATE_ENDED ->
                        "Reproducción finalizada"

                    else -> ""
                }

                status.visibility =
                    if (status.text.isEmpty()) {
                        View.GONE
                    } else {
                        View.VISIBLE
                    }
            }

            override fun onPlayerError(
                error: PlaybackException
            ) {

                status.text =
                    "Error: ${error.errorCodeName}\n" +
                    "${error.message ?: "Sin detalles"}"

                status.visibility = View.VISIBLE
            }
        })

        exo.setMediaItem(
            MediaItem.fromUri(Uri.parse(url))
        )

        exo.prepare()
        exo.playWhenReady = true

        playerView.post {
            playerView.requestFocus()
            playerView.showController()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {

        if (event.action == KeyEvent.ACTION_DOWN) {

            val exo = player

            when (event.keyCode) {

                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    togglePlayback()
                    return true
                }

                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    exo?.play()
                    return true
                }

                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    exo?.pause()
                    return true
                }

                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    seekForward()
                    return true
                }

                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    seekBackward()
                    return true
                }

                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER -> {

                    if (!playerView.isControllerFullyVisible) {
                        playerView.showController()
                        return true
                    }
                }

                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN -> {

                    if (!playerView.isControllerFullyVisible) {
                        playerView.showController()
                        return true
                    }
                }

                KeyEvent.KEYCODE_DPAD_RIGHT -> {

                    if (!playerView.isControllerFullyVisible) {
                        seekForward()
                        return true
                    }
                }

                KeyEvent.KEYCODE_DPAD_LEFT -> {

                    if (!playerView.isControllerFullyVisible) {
                        seekBackward()
                        return true
                    }
                }

                KeyEvent.KEYCODE_BACK -> {

                    if (playerView.isControllerFullyVisible) {
                        playerView.hideController()
                    } else {
                        finish()
                    }

                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun togglePlayback() {
        val exo = player ?: return

        if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
    }

    private fun seekForward() {
        val exo = player ?: return

        val duration = exo.duration

        val target = exo.currentPosition + SEEK_INTERVAL

        exo.seekTo(
            if (duration > 0) {
                target.coerceAtMost(duration)
            } else {
                target
            }
        )

        playerView.showController()
    }

    private fun seekBackward() {
        val exo = player ?: return

        val target = exo.currentPosition - SEEK_INTERVAL

        exo.seekTo(
            target.coerceAtLeast(0L)
        )

        playerView.showController()
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {

        playerView.player = null

        player?.release()
        player = null

        super.onDestroy()
    }
}
