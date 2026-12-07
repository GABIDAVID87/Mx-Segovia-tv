package com.segovia.player

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import android.view.WindowManager

object DeviceDiagnostics {
    private val interestingTypes = listOf("video/dolby-vision", "video/hevc", "video/avc", "video/av01", "video/x-vnd.on2.vp9")

    fun createShortReport(context: Context): String {
        val codecs = findDolbyVisionDecoders()
        return "Equipo: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "Decodificadores Dolby Vision anunciados: ${codecs.size}\n" +
            if (codecs.isEmpty()) "Android no anuncia un decodificador video/dolby-vision en esta consulta." else codecs.joinToString("\n") { it.first }
    }

    fun createReport(context: Context): String {
        val out = StringBuilder()
        out.append("DIAGNÓSTICO SEGOVIA TV PLAYER\n")
        out.append("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}\nABI: ${Build.SUPPORTED_ABIS.joinToString()}\n\n")
        out.append("CAPACIDADES HDR DE LA PANTALLA\n")
        if (Build.VERSION.SDK_INT >= 24) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val hdr = wm.defaultDisplay.hdrCapabilities
            val names = hdr.supportedHdrTypes.mapNotNull {
                when (it) {
                    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                    else -> "HDR tipo $it"
                }
            }
            out.append("Tipos HDR reportados: ${if (names.isEmpty()) "ninguno" else names.joinToString()}\n")
            out.append("Luminancia máxima: ${hdr.desiredMaxLuminance} nits aprox.\n")
        } else out.append("API anterior a 24: HDR no consultable por esta API.\n")
        out.append("\nDECODIFICADORES DE HARDWARE DISPONIBLES\n")
        val list = MediaCodecList(MediaCodecList.ALL_CODECS)
        list.codecInfos.filter { !it.isEncoder }.forEach { codec ->
            val supported = interestingTypes.filter { type -> codec.supportedTypes.any { it.equals(type, true) } }
            if (supported.isNotEmpty()) {
                out.append("\n${codec.name} (${if (codec.isHardwareAccelerated) "hardware" else "software/no identificado como hardware"})\n")
                supported.forEach { type ->
                    out.append("  $type")
                    if (type == "video/dolby-vision") {
                        val caps = runCatching { codec.getCapabilitiesForType(type) }.getOrNull()
                        val profiles = caps?.profileLevels?.map { "perfil=${it.profile}, nivel=${it.level}" }.orEmpty()
                        if (profiles.isNotEmpty()) out.append(" · ${profiles.joinToString()}")
                    }
                    out.append("\n")
                }
            }
        }
        out.append("\nNOTA: esta lista muestra lo que Android anuncia. No garantiza que un perfil Dolby Vision concreto (P7/P8, MEL/FEL) pueda reproducirse ni que la salida HDMI/panel esté en Dolby Vision. Hay que probar archivos de muestra y verificar el modo HDR del televisor.\n")
        return out.toString()
    }

    private fun findDolbyVisionDecoders(): List<Pair<String, MediaCodecInfo>> =
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { info ->
            !info.isEncoder && info.supportedTypes.any { it.equals("video/dolby-vision", true) }
        }.map { it.name to it }
}
