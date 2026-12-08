package com.segovia.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.widget.Toast
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Stores fatal errors, playback errors and temporary playback diagnostics.
 */
object CrashLog {
    private const val PREFS = "segovia_crash_log"
    private const val KEY_LAST_ERROR = "last_error"
    private const val KEY_DIAGNOSTICS = "playback_diagnostics"
    @Volatile private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                save(appContext, "CIERRE INESPERADO", thread.name, throwable)
                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, throwable)
                } else {
                    Process.killProcess(Process.myPid())
                    exitProcess(10)
                }
            }
            installed = true
        }
    }

    fun savePlaybackError(context: Context, throwable: Throwable) {
        save(
            context.applicationContext,
            "ERROR DE REPRODUCCIÓN MEDIA3",
            Thread.currentThread().name,
            throwable
        )
    }

    @Synchronized
    fun clearDiagnostics(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_DIAGNOSTICS)
            .commit()
    }

    @Synchronized
    fun appendDiagnostic(context: Context, message: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val date = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
        val previous = prefs.getString(KEY_DIAGNOSTICS, null).orEmpty()
        val updated = (previous + "\n[$date] $message").takeLast(18000)
        prefs.edit().putString(KEY_DIAGNOSTICS, updated).commit()
    }

    fun read(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ERROR, null)

    fun copy(context: Context): Boolean {
        val error = read(context) ?: return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Error Segovia TV Player", error))
        Toast.makeText(context, "Informe copiado. Pegalo en este chat.", Toast.LENGTH_LONG).show()
        return true
    }

    /**
     * Copies this app process's MatroskaExtractor index diagnostics from logcat
     * into the saved report. The extractor module cannot call CrashLog directly.
     */
    private fun readMatroskaIndexDiagnostics(): String? {
        var logProcess: java.lang.Process? = null
        return try {
            logProcess = Runtime.getRuntime().exec(
                arrayOf("logcat", "-d", "-v", "time", "-s", "MatroskaExtractor:I")
            )
            val allLines = logProcess.inputStream.bufferedReader().useLines { sequence ->
                sequence.filter { it.contains("INDEX_DIAG_") }.toList()
            }
            if (allLines.isEmpty()) return null

            // Keep seek/index decisions first; Cluster traces are supporting context.
            val priorityMarkers = listOf(
                "INDEX_DIAG_EXTRACTOR_SEEK",
                "INDEX_DIAG_CUES_SELECT",
                "INDEX_DIAG_CUES_MAP",
                "INDEX_DIAG_VLC_SELECT",
                "INDEX_DIAG_CUE_POSITION",
                "INDEX_DIAG_CUE_TIME"
            )
            val priority = allLines.filter { line ->
                priorityMarkers.any { marker -> line.contains(marker) }
            }.takeLast(70)
            val clusterContext = allLines.filter { line ->
                line.contains("INDEX_DIAG_CLUSTER_HEADER") ||
                    line.contains("INDEX_DIAG_CLUSTER_TIMECODE") ||
                    line.contains("INDEX_DIAG_VLC_POINT")
            }.takeLast(14)

            val selected = (priority + clusterContext).distinct()
            val result = if (selected.isNotEmpty()) {
                // Restore the original log order after selecting the useful records.
                val selectedSet = selected.toHashSet()
                allLines.filter { it in selectedSet }
            } else {
                allLines.takeLast(24)
            }
            result.joinToString("\n").takeLast(6500).ifBlank { null }
        } catch (error: Exception) {
            "INDEX_DIAG_CAPTURE_ERROR=${error.javaClass.simpleName}:${error.message}"
        } finally {
            logProcess?.destroy()
        }
    }

    private fun save(context: Context, title: String, threadName: String, throwable: Throwable) {
        val writer = StringWriter()
        throwable.printStackTrace(PrintWriter(writer))
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val diagnostics = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DIAGNOSTICS, null)
        val indexDiagnostics = readMatroskaIndexDiagnostics()
        val report = buildString {
            appendLine("=== SEGOVIA TV PLAYER - INFORME DE ERROR ===")
            appendLine("Fecha: $date")
            appendLine("Tipo: $title")
            appendLine("Hilo: $threadName")
            appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            append(writer.toString().take(2200))
            if (!diagnostics.isNullOrBlank()) {
                appendLine()
                appendLine("=== DIAGNÓSTICO DE REPRODUCCIÓN ===")
                appendLine(diagnostics.takeLast(3500))
            }
            if (!indexDiagnostics.isNullOrBlank()) {
                appendLine()
                appendLine("=== ÍNDICE MATROSKA (INDEX_DIAG) ===")
                appendLine(indexDiagnostics)
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_ERROR, report)
            .commit()
    }
}
