# MOAI Flycast Vulkan interno — compilación experimental

Este módulo integra las clases, recursos y biblioteca nativa de [Flycast](https://github.com/flyinghead/flycast) dentro de **una única APK de MOAI Lite Deluxe**, sin lanzar otra aplicación. Se emplea la versión de Flycast fijada en el workflow y se aplican parches propios de navegación Android TV, explorador y selección exclusiva de Vulkan.

## Instalación opcional (fase de pruebas)

En este primer prototipo, `libflycast.so` **está dentro de la APK** para asegurar la carga nativa en Android 14. El botón «Instalar» **activa** el motor; «Desinstalar» lo **desactiva**, pero no reduce el tamaño de la APK ni descarga/elimina físicamente un archivo nativo. La instalación realmente descargable y eliminable sigue pendiente de verificar antes de ofrecerla como tal.

La APK usa deliberadamente un identificador de paquete diferente, `com.infomak.moailite.flycastnative`, y una clave de prueba para no reemplazar la instalación habitual ni publicar en el canal de actualización automática.

## Pruebas pendientes

1. Verificar carga de `NativeGLActivity` desde el menú ARCADE sin Flycast independiente instalado.
2. Confirmar renderizador Vulkan desde el menú de vídeo, sin cambio silencioso a GLES.
3. Comprobar remoto de Google TV y gamepad.
4. Abrir `psp` y seleccionar juegos Dreamcast `.chd`, `.cdi` o conjunto `.gdi`.
5. Comprobar sonido, persistencia de carpetas, regresar a MOAI y funcionamiento de FinalBurn Neo e IPTV.
6. Recuperar las modificaciones más recientes de MOAI antes de integrar a su paquete estable.

## Licencia

Flycast se distribuye bajo GNU GPL, versión 2 o posterior. Antes de redistribuir la APK combinada, hay que cumplir los términos de la licencia, incluir avisos y ofrecer el código fuente correspondiente del trabajo combinado. No se incluyen ROM ni BIOS comerciales.
