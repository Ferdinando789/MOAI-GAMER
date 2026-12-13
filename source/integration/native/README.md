# Flycast opcional en MOAI GAMER

Desde la versión 0.1.112, la APK ARM32 incluye la interfaz y las clases Java de [Flycast](https://github.com/flyinghead/flycast). El núcleo nativo se obtiene únicamente por solicitud del usuario.

La revisión `flycast-vulkan-arm32-r1` identifica la carpeta dentro de `getNoBackupFilesDir()`. El número de versión de MOAI no interviene en la ruta. El instalador comprueba la huella SHA-256 del archivo y de las dos bibliotecas extraídas, y activa el directorio preparado mediante un cambio de nombre. Las bibliotecas se vuelven a validar antes de cargarse en el proceso. No se instala una segunda aplicación.

## Prueba en Android TV

1. Actualizar desde v0.1.111 conservando los datos y comprobar TV y FinalBurn Neo sin descargar Flycast.
2. Iniciar un juego local de Flycast y confirmar la descarga. Probar audio, vídeo y mando.
3. Cerrar MOAI, cortar la conexión y volver a iniciar el juego. Repetir tras una actualización compatible.
4. Eliminar solo el núcleo y confirmar que se conservan los juegos y las partidas.

## Licencia

Flycast se distribuye bajo GNU GPL, versión 2 o posterior. Antes de redistribuir la APK combinada, hay que cumplir los términos de la licencia, incluir avisos y ofrecer el código fuente correspondiente del trabajo combinado. No se incluyen ROM ni BIOS comerciales.
