package com.segovia.player

import android.app.Activity
import android.net.Uri
import android.os.Bundle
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
    companion object { const val EXTRA_URL = "com.segovia.player.URL" }
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = FrameLayout(this).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        playerView = PlayerView(this).apply {
            useController = true
            controllerAutoShow = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }
        status = TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 13f
            setPadding(18, 10, 18, 10)
            setBackgroundColor(0x99000000.toInt())
            visibility = View.GONE
        }
        root.addView(playerView)
        root.addView(status, FrameLayout.LayoutParams(-1, FrameLayout.LayoutParams.WRAP_CONTENT, android.view.Gravity.TOP))
        setContentView(root)
        val url = intent.getStringExtra(EXTRA_URL)
        if (url.isNullOrBlank()) { finish(); return }
        initializePlayer(url)
    }

    private fun initializePlayer(url: String) {
        val exo = ExoPlayer.Builder(this).build()
        player = exo
        playerView.player = exo
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                status.text = when (playbackState) {
                    Player.STATE_BUFFERING -> "Cargando…"
                    Player.STATE_READY -> "Reproductor listo · decodificación seleccionada por Media3/Android"
                    Player.STATE_ENDED -> "Reproducción finalizada"
                    else -> ""
                }
                status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
            }
            override fun onPlayerError(error: PlaybackException) {
                status.text = "Error: ${error.errorCodeName}\n${error.message ?: "Sin detalles"}"
                status.visibility = View.VISIBLE
            }
        })
        exo.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        exo.prepare()
        exo.playWhenReady = true
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onDestroy() {
        playerView.player = null
        player?.release(); player = null
        super.onDestroy()
    }
}
