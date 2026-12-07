# Segovia TV Player — APK independiente de prueba (ARM64)

Este proyecto crea una primera aplicación Android TV independiente para probar reproducción 4K por URL y consultar las capacidades multimedia que Android expone en el televisor.

## Qué hace esta primera versión

- Acepta URL HTTP/HTTPS (incluidas URL servidas por un proxy/Worker si entregan correctamente respuestas HTTP y `Range`).
- Usa AndroidX Media3/ExoPlayer y el selector de decodificadores de Android. En equipos compatibles puede seleccionar decodificación HEVC/Dolby Vision por hardware.
- Incluye diagnóstico de `MediaCodecList`, MIME `video/dolby-vision`, HEVC, AV1, HDR10, HDR10+ y HLG cuando el sistema informa esos datos.
- El APK está limitado a `arm64-v8a`.
- No modifica ni reemplaza la aplicación Segovia TV existente.

## Fuente de MX Player adjunta

El archivo original `third_party/mxplayer-3.1.0-ffmpeg-v4.2-src.tar.gz` se conserva sin modificar dentro del proyecto, con sus scripts y fuentes. El README original de ese paquete indica que incluye FFmpeg, FriBidi, LAME y libsmb2 y que su flujo histórico genera bibliotecas compartidas en `jni/libs`.

**Importante:** esta primera APK todavía no enlaza esas bibliotecas nativas de MX Player. El paquete corresponde a un sistema NDK antiguo (scripts `ndk-build`, configuración y dependencias históricas) y no es un reproductor Android completo ni una SDK de MX Player. No se debe afirmar que FFmpeg 4.2 ya esté dentro del APK. La primera prueba usa Media3 + MediaCodec para medir primero la ruta real de hardware del televisor. En la siguiente iteración se puede modernizar y compilar FFmpeg/JNI como módulo nativo separado, sin sustituir la ruta MediaCodec que mantiene la reproducción HDR existente.

## Compilar en GitHub Actions

1. Crear un repositorio y subir el contenido de esta carpeta.
2. Abrir **Actions → Build Segovia TV Player ARM64 → Run workflow**.
3. Descargar el artefacto `SegoviaTVPlayer-ARM64-debug`.
4. Instalar `app-debug.apk` en el Philips Android TV.

También se compila con `gradle :app:assembleDebug` usando JDK 17, Gradle 8.9 y Android SDK 35.

## Prueba en el televisor

1. Abrir Segovia TV Player.
2. Pulsar **Analizar televisor / decodificadores** y guardar/copiar el texto mostrado (captura de pantalla sirve para la primera prueba).
3. Introducir una URL HTTPS de un archivo de prueba y reproducir.
4. Probar primero un archivo HEVC Main10 HDR10 conocido como funcional; luego una muestra Dolby Vision Profile 8 y, por separado, Profile 7.
5. Comprobar el indicador de formato HDR/Dolby Vision del televisor. Que Android anuncie `video/dolby-vision` no demuestra por sí solo que el televisor acepte cada perfil ni que la salida esté en Dolby Vision.

## Preservación de HDR

La aplicación no fuerza conversión de color ni tone mapping propio. Entrega el contenido a Media3/MediaCodec y deja que Android/decodificador gestione los formatos que admita. No garantiza que todos los formatos HDR funcionen en todos los firmwares. Si un archivo HDR no reproduce igual que en el reproductor actual, detener las pruebas y comparar el diagnóstico antes de integrar cambios.

## Alcance Dolby Vision

- Profile 8: objetivo inicial de prueba, si el decoder del Philips anuncia soporte compatible.
- Profile 7: requiere verificar el tratamiento de BL/EL/RPU y las capacidades reales del decoder. MEL/FEL completo no se puede prometer mediante una app genérica.
- El informe de diagnóstico es orientativo; los perfiles concretos deben validarse con muestras conocidas y con el indicador de modo de imagen del televisor.

## Licencias

El código fuente de terceros adjunto se mantiene en su archivo original. Antes de distribuir un APK con bibliotecas nativas compiladas, revisar las licencias de FFmpeg y de cada biblioteca habilitada, las modificaciones de MX y las obligaciones de atribución/oferta de fuentes correspondientes. Este proyecto no incluye ni redistribuye el APK propietario de MX Player.
