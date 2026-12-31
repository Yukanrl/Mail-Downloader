# 🐱 Mali

Descargador de video y audio desde **YouTube, Twitter / X e Instagram**, para Windows y Android. Usa [yt-dlp](https://github.com/yt-dlp/yt-dlp).

## Características

- Descarga en video (MP4) o solo audio (MP3).
- Calidad a elección: mejor disponible, 1080p, 720p, 480p o 360p.
- Nombre de archivo personalizable, sin sobrescribir los existentes.
- Barra de progreso y botón para cancelar.
- Actualización automática de yt-dlp al abrir.
- Tema oscuro, botones redondeados e icono propio.

### Android

- Menú lateral (botón ☰ o gestos de deslizar).
- Inicio y cierre de sesión en Instagram y Twitter / X.
- Recibe enlaces con **Compartir** desde otras apps.
- El mensaje parpadea y el teléfono vibra al terminar.
- Botones para abrir el archivo o la carpeta de descargas.
- Guarda en `Descargas/Mali`.

## Instalación

### Android (7.0 o superior)

1. Descarga `Mali.apk` desde **Releases**.
2. Ábrelo y permite instalar apps desconocidas.
3. Si no se instala sobre una versión anterior, desinstala primero la anterior.

### Windows

1. Deja `descargador_youtube.py`, `compilar.bat`, `mali.ico` y `mali.png` en la misma carpeta.
2. Ejecuta `compilar.bat` (si falta Python, lo instala y debes ejecutarlo otra vez).
3. Abre `dist\Mali.exe`. El primer inicio necesita internet.

## Uso

1. Pega el enlace.
2. Elige formato, calidad y, si quieres, un nombre.
3. Presiona **Descargar**.

## Notas

- Se necesita conexión a internet.
- En Android, mantén la app abierta mientras descarga.
- Algunos contenidos exigen iniciar sesión y los sitios pueden cambiar o bloquear descargas.
- Las sesiones dan acceso a tus cuentas: no compartas sus archivos.

## Créditos

- [yt-dlp](https://github.com/yt-dlp/yt-dlp)
- [youtubedl-android](https://github.com/yausername/youtubedl-android) (licencia GPL-3.0)
- [FFmpeg](https://ffmpeg.org) y [Deno](https://deno.com)

## Uso responsable

Descarga solo contenido propio, de licencia libre o que tengas permiso para guardar, y respeta los términos de cada sitio.
