package com.segovia.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.ui.PlayerView
import java.io.IOException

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

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
        }

        playerView = PlayerView(this).apply {
            useController = true
            controllerAutoShow = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            isFocusable = true
            isFocusableInTouchMode = true
            layoutParams = FrameLayout.LayoutParams(-1, -1)
        }

        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(18, 10, 18, 10)
            setBackgroundColor(0x99000000.toInt())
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

        // File Manager Plus u otro gestor puede enviar content:// mediante
        // ACTION_VIEW o ACTION_SEND. También conservamos el lanzamiento por URL
        // que ya utiliza MainActivity.
        val mediaUri = incomingMediaUri()
            ?: intent.getStringExtra(EXTRA_URL)?.let { Uri.parse(it) }

        if (mediaUri == null) {
            Toast.makeText(this, "No se recibió ningún archivo de video", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        initializePlayer(mediaUri)
    }

    @Suppress("DEPRECATION")
    private fun incomingMediaUri(): Uri? {
        // Caso habitual: el gestor abre el archivo con ACTION_VIEW.
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            return intent.data
        }

        // Algunos gestores envían el archivo como EXTRA_STREAM.
        if (intent.action == Intent.ACTION_SEND) {
            val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (streamUri != null) return streamUri
        }

        // Respaldo para gestores que adjuntan el URI en ClipData.
        val clip = intent.clipData
        if (clip != null && clip.itemCount > 0) {
            val clipUri = clip.getItemAt(0).uri
            if (clipUri != null) return clipUri
        }

        // Último respaldo para ACTION_VIEW u otros lanzadores.
        return intent.data
    }

    @OptIn(UnstableApi::class)
    private fun initializePlayer(uri: Uri) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setTransferListener(object : TransferListener {
                override fun onTransferInitializing(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean
                ) {
                    CrashLog.appendDiagnostic(
                        this@PlayerActivity,
                        "SOURCE_INITIALIZING uri=${safeUri(dataSpec.uri)} scheme=${dataSpec.uri.scheme} source=${source.javaClass.simpleName} position=${dataSpec.position} length=${dataSpec.length} inferredRange=${rangeFor(dataSpec)} network=$isNetwork"
                    )
                }

                override fun onTransferStart(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean
                ) {
                    val http = source as? HttpDataSource
                    CrashLog.appendDiagnostic(
                        this@PlayerActivity,
                        "SOURCE_START uri=${safeUri(http?.uri ?: dataSpec.uri)} scheme=${dataSpec.uri.scheme} source=${source.javaClass.simpleName} requestPosition=${dataSpec.position} inferredRange=${rangeFor(dataSpec)} status=${http?.responseCode ?: -1} responseHeaders=${http?.responseHeaders?.let { relevantHeaders(it) } ?: "N/A"} network=$isNetwork"
                    )
                }

                override fun onBytesTransferred(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean,
                    bytesTransferred: Int
                ) = Unit

                override fun onTransferEnd(
                    source: DataSource,
                    dataSpec: DataSpec,
                    isNetwork: Boolean
                ) {
                    CrashLog.appendDiagnostic(
                        this@PlayerActivity,
                        "SOURCE_END uri=${safeUri(dataSpec.uri)} scheme=${dataSpec.uri.scheme} source=${source.javaClass.simpleName} requestPosition=${dataSpec.position} network=$isNetwork"
                    )
                }
            })
        // DefaultDataSource admite HTTP/HTTPS, content:// y file://.
        // El permiso temporal de lectura de content:// lo concede Android
        // al iniciar esta Activity desde el gestor de archivos.
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
        player = exo
        playerView.player = exo

        CrashLog.clearDiagnostics(this)
        CrashLog.appendDiagnostic(
            this,
            "PLAYER_START scheme=${uri.scheme} uri=${safeUri(uri)} action=${intent.action}"
        )

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                CrashLog.appendDiagnostic(
                    this@PlayerActivity,
                    "PLAYBACK_STATE state=${stateName(playbackState)} positionMs=${exo.currentPosition}"
                )
                updateStatus()
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                updateStatus()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateStatus()
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                CrashLog.appendDiagnostic(
                    this@PlayerActivity,
                    "SEEK oldMs=${oldPosition.positionMs} newMs=${newPosition.positionMs} reason=$reason"
                )
                updateStatus()
            }

            override fun onPlayerError(error: PlaybackException) {
                status.text =
                    "Error: ${error.errorCodeName}\n" +
                    "${error.message ?: "Sin detalles"}"
                status.visibility = View.VISIBLE
                CrashLog.savePlaybackError(this@PlayerActivity, error)
            }
        })

        exo.addAnalyticsListener(object : AnalyticsListener {
            override fun onLoadStarted(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData
            ) {
                val spec = loadEventInfo.dataSpec
                CrashLog.appendDiagnostic(
                    this@PlayerActivity,
                    "LOAD_START uri=${safeUri(spec.uri)} scheme=${spec.uri.scheme} hasId=${spec.uri.getQueryParameter("id") != null} position=${spec.position} length=${spec.length} requestHeaders=${relevantRequestHeaders(spec.httpRequestHeaders)} type=${mediaLoadData.dataType}"
                )
            }

            override fun onLoadCompleted(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData
            ) {
                CrashLog.appendDiagnostic(
                    this@PlayerActivity,
                    "LOAD_COMPLETE uri=${safeUri(loadEventInfo.uri)} position=${loadEventInfo.dataSpec.position} length=${loadEventInfo.dataSpec.length} bytes=${loadEventInfo.bytesLoaded} durationMs=${loadEventInfo.loadDurationMs} responseHeaders=${relevantHeaders(loadEventInfo.responseHeaders)}"
                )
            }

            override fun onLoadError(
                eventTime: AnalyticsListener.EventTime,
                loadEventInfo: LoadEventInfo,
                mediaLoadData: MediaLoadData,
                error: IOException,
                wasCanceled: Boolean
            ) {
                val spec = loadEventInfo.dataSpec
                val responseError = error as? HttpDataSource.InvalidResponseCodeException
                val responseBody = responseError?.responseBody
                    ?.toString(Charsets.UTF_8)
                    ?.replace(Regex("[\\r\\n\\t]+"), " ")
                    ?.take(300)
                CrashLog.appendDiagnostic(
                    this@PlayerActivity,
                    "LOAD_ERROR uri=${safeUri(spec.uri)} scheme=${spec.uri.scheme} position=${spec.position} length=${spec.length} requestHeaders=${relevantRequestHeaders(spec.httpRequestHeaders)} bytes=${loadEventInfo.bytesLoaded} canceled=$wasCanceled error=${error.javaClass.simpleName}: ${error.message} responseBody=${responseBody ?: "N/A"} responseHeaders=${relevantHeaders(loadEventInfo.responseHeaders)}"
                )
            }
        })

        exo.setMediaItem(MediaItem.fromUri(uri))
        exo.prepare()
        exo.playWhenReady = true

        playerView.post {
            playerView.requestFocus()
            playerView.showController()
        }
    }

    private fun safeUri(uri: Uri): String =
        uri.buildUpon().clearQuery().fragment(null).build().toString()

    private fun rangeFor(dataSpec: DataSpec): String =
        if (dataSpec.position > 0L) {
            if (dataSpec.length >= 0L) {
                "bytes=${dataSpec.position}-${dataSpec.position + dataSpec.length - 1L}"
            } else {
                "bytes=${dataSpec.position}-"
            }
        } else {
            if (dataSpec.length >= 0L) {
                "bytes=0-${dataSpec.length - 1L}"
            } else {
                "bytes=0-"
            }
        }

    private fun relevantRequestHeaders(headers: Map<String, String>): String {
        val names = setOf("range", "accept", "accept-encoding")
        return headers.entries
            .filter { it.key.lowercase() in names }
            .joinToString("; ") { "${it.key}=${it.value}" }
            .ifEmpty { "N/A" }
    }

    private fun relevantHeaders(headers: Map<String, List<String>>): String {
        val names = setOf("accept-ranges", "content-range", "content-length", "content-type")
        return headers.entries
            .filter { it.key.lowercase() in names }
            .joinToString("; ") { "${it.key}=${it.value.joinToString(",")}" }
    }

    private fun stateName(state: Int): String = when (state) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> "UNKNOWN($state)"
    }

    private fun updateStatus() {
        val exo = player ?: return
        val duration = exo.duration
        val durationText =
            if (duration == C.TIME_UNSET || duration <= 0L) "Desconocida"
            else formatTime(duration)
        val positionText = formatTime(exo.currentPosition)
        val seekable = exo.isCurrentMediaItemSeekable
        val live = exo.isCurrentMediaItemLive
        val stateText = when (exo.playbackState) {
            Player.STATE_BUFFERING -> "Cargando"
            Player.STATE_READY -> "Reproduciendo"
            Player.STATE_ENDED -> "Finalizado"
            Player.STATE_IDLE -> "En espera"
            else -> "Desconocido"
        }
        status.text =
            "Estado: $stateText\n" +
            "Duración: $durationText\n" +
            "Posición: $positionText\n" +
            "Permite búsqueda: ${if (seekable) "SÍ" else "NO"}\n" +
            "Transmisión en directo: ${if (live) "SÍ" else "NO"}"
        status.visibility = View.VISIBLE
    }

    private fun formatTime(milliseconds: Long): String {
        if (milliseconds < 0L) return "--:--"
        val totalSeconds = milliseconds / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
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
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    private fun seekForward() {
        val exo = player ?: return
        if (!exo.isCurrentMediaItemSeekable) {
            updateStatus()
            playerView.showController()
            return
        }
        val duration = exo.duration
        val target = exo.currentPosition + SEEK_INTERVAL
        val position = if (duration != C.TIME_UNSET && duration > 0L) {
            target.coerceAtMost(duration)
        } else target
        exo.seekTo(position)
        playerView.showController()
        updateStatus()
    }

    private fun seekBackward() {
        val exo = player ?: return
        if (!exo.isCurrentMediaItemSeekable) {
            updateStatus()
            playerView.showController()
            return
        }
        val target = (exo.currentPosition - SEEK_INTERVAL).coerceAtLeast(0L)
        exo.seekTo(target)
        playerView.showController()
        updateStatus()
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
