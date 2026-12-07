# Notas sobre el paquete MX Player entregado

- Archivo conservado: `third_party/mxplayer-3.1.0-ffmpeg-v4.2-src.tar.gz`
- Directorio raíz dentro del archivo: `ffmpeg-open-source/`
- README del proveedor: describe FFmpeg, FriBidi, mp3lame y libsmb2 y señala `jni/rebuild-ffmpeg-open-source.sh` como punto de entrada histórico.
- El árbol contiene scripts NDK y archivos `Application.mk` / `Android.mk`; no contiene una app Android de reproducción lista para instalar.
- La configuración inspeccionada fija Android API 21 y el script `build.sh` usa `ndk-build`. Por eso se conserva intacto y se separa del primer APK funcional hasta adaptar y validar su compilación con un NDK moderno.
