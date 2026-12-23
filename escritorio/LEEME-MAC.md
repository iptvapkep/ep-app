# EP para Mac (y base para Windows/iPhone)

App de escritorio con la misma interfaz que el APK de Android (versión 0.6.8): Compose Multiplatform + VLC.

## Qué necesitas en la Mac
1. **VLC** instalado (gratis, videolan.org). EP lo usa para reproducir video.
2. Para compilar: **JDK 17 o más nuevo** (por ejemplo Temurin) y este proyecto. No hace falta Xcode ni cuenta de Apple.

## Compilar en la Mac
```
./gradlew :desktopApp:packageDmg -PnovaServerUrl=https://HOST:PUERTO
```
Queda en `desktopApp/build/compose/binaries/main/dmg/EP-1.0.0.dmg`. Sin `-PnovaServerUrl` la app pide la dirección en el login.
Para probar sin empaquetar: `./gradlew :desktopApp:run -PnovaServerUrl=...`

La app no va firmada (no hay cuenta de pago). La primera vez: clic derecho sobre EP > Abrir > Abrir.

## Sin Mac propia
`.github/workflows/mac.yml` (en la raíz del repositorio) compila el .dmg en un Mac virtual de GitHub (Apple Silicon e Intel). Hace falta subir este proyecto a un repositorio tuyo y guardar la dirección como secret `EP_SERVER_URL`.

## Actualizar cuando cambie la app de Android
El código de las pantallas NO se edita aquí: se genera desde el código Android.
```
python3 port/port.py RUTA/app/src/main  desktopApp/src/main
```
Lo que es solo de escritorio vive en `port/overrides/` (VLC, almacenamiento, cifrado, ventana).

## Qué cambia respecto a Android
- Reproductor: VLC (sin calidad manual; audio y subtítulos sí). Sin PiP.
- Sin búsqueda por voz; el tráiler abre YouTube en el navegador; sin notificaciones de recordatorios.
- Atrás = tecla Esc. Flechas del teclado mueven el foco como el control remoto.
- Datos (cuenta cifrada, perfiles) en `~/Library/Application Support/EP`.

## Estado de prueba
Probado en Linux con servidor simulado: login, perfiles, inicio, detalle y reproducción. NO probado en una Mac real.
