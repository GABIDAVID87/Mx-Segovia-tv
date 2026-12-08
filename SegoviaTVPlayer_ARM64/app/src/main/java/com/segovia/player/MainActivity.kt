package com.segovia.player

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private val bg = Color.rgb(7, 20, 38)
    private val blue = Color.rgb(57, 169, 255)

    private lateinit var urlInput: EditText
    private lateinit var report: TextView
    private lateinit var playButton: Button
    private lateinit var crashInfo: TextView
    private lateinit var copyErrorButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            setBackgroundColor(bg)
            gravity = Gravity.CENTER_VERTICAL
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        }

        val scroll = ScrollView(this).apply {
            isFocusable = false
            isFocusableInTouchMode = false
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        }

        content.addView(TextView(this).apply {
            text = "SEGOVIA TV PLAYER"
            textSize = 30f
            setTextColor(Color.WHITE)
            setTypeface(null, 1)
        })

        content.addView(TextView(this).apply {
            text = "APK de pruebas · ARM64 · reproducción por hardware"
            textSize = 16f
            setTextColor(blue)
            setPadding(0, 8, 0, 24)
        })

        crashInfo = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(255, 210, 120))
            setPadding(0, 18, 0, 4)
            isFocusable = false
        }
        content.addView(crashInfo)

        copyErrorButton = makeButton("COPIAR ÚLTIMO ERROR", Color.rgb(160, 65, 45)) {
            if (!CrashLog.copy(this)) {
                Toast.makeText(this, "Todavía no hay errores guardados", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(copyErrorButton)

        content.addView(TextView(this).apply {
            text = "URL del video (HTTP/HTTPS)"
            textSize = 18f
            setTextColor(Color.WHITE)
        })

        urlInput = EditText(this).apply {
            hint = "https://servidor/video.mkv"
            setSingleLine(true)
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(16, 12, 16, 12)

            background = focusBackground(
                Color.rgb(24, 43, 65)
            )

            inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI

            imeOptions = EditorInfo.IME_ACTION_GO

            isFocusable = true
            isFocusableInTouchMode = true

            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO) {
                    play()
                    true
                } else {
                    false
                }
            }
        }

        content.addView(urlInput, matchWrap())

        playButton = makeButton("REPRODUCIR", blue) {
            play()
        }

        content.addView(playButton)

        content.addView(
            makeButton(
                "ANALIZAR TELEVISOR / DECODIFICADORES",
                Color.rgb(35, 89, 137)
            ) {
                report.text = DeviceDiagnostics.createReport(this)
            }
        )

        report = TextView(this).apply {
            text = "Consultando decodificadores..."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 22, 0, 12)
            isFocusable = false
        }

        content.addView(report)

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, -1)
        )

        setContentView(root)

        report.text = DeviceDiagnostics.createShortReport(this)
        refreshCrashPanel()

        // Al abrir la aplicación, el control remoto comienza
        // sobre el botón REPRODUCIR.
        playButton.post {
            playButton.requestFocus()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::crashInfo.isInitialized) refreshCrashPanel()
    }

    private fun refreshCrashPanel() {
        val savedError = CrashLog.read(this)
        if (savedError.isNullOrBlank()) {
            crashInfo.text = "No hay errores guardados."
            copyErrorButton.isEnabled = false
            copyErrorButton.alpha = 0.5f
        } else {
            val firstDetails = savedError.lineSequence()
                .filter { it.isNotBlank() }
                .take(6)
                .joinToString("\n")
            crashInfo.text = "ÚLTIMO ERROR GUARDADO\n$firstDetails\n\nEl informe completo está listo para copiar."
            copyErrorButton.isEnabled = true
            copyErrorButton.alpha = 1f
        }
    }

    private fun play() {
        val url = urlInput.text.toString().trim()

        if (
            !url.startsWith("https://", true) &&
            !url.startsWith("http://", true)
        ) {
            urlInput.error = "Ingresá una URL HTTP o HTTPS válida"
            urlInput.requestFocus()
            return
        }

        startActivity(
            Intent(this, PlayerActivity::class.java)
                .putExtra(PlayerActivity.EXTRA_URL, url)
        )
    }

    private fun matchWrap() =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

    private fun focusBackground(normalColor: Int): StateListDrawable {

        val focused = GradientDrawable().apply {
            setColor(blue)
            cornerRadius = 12f
            setStroke(3, Color.WHITE)
        }

        val normal = GradientDrawable().apply {
            setColor(normalColor)
            cornerRadius = 12f
            setStroke(2, Color.TRANSPARENT)
        }

        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_focused),
                focused
            )
            addState(
                intArrayOf(),
                normal
            )
        }
    }

    private fun makeButton(
        label: String,
        color: Int,
        action: () -> Unit
    ) = Button(this).apply {

        text = label
        isAllCaps = false
        textSize = 16f
        setTextColor(Color.WHITE)

        background = focusBackground(color)

        isFocusable = true
        isFocusableInTouchMode = true

        setOnClickListener {
            action()
        }

        layoutParams = LinearLayout.LayoutParams(
            -1,
            58
        ).apply {
            topMargin = 14
        }
    }
}
