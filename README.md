# MOAI GAMER — proyecto principal

**Aplicación Android TV:** TV en Vivo, FinalBurn Neo, Flycast y Test de Gamepad. La versión experimental más reciente publicada es `v0.1.109-arm32-test`.

## Código migrado

Se está migrando el código del anterior repositorio privado `Ferdinando789/MOAI-Lite-Deluxe` a la carpeta [source/integration](source/integration) de este repositorio. Ya están disponibles aquí las actividades Arcade y Gamepad, bibliotecas Flycast, la navegación por países y categorías, configuraciones y los scripts de integración. El código de XuPER no forma parte de esta migración.

**El repositorio anterior sigue siendo una dependencia provisional para reconstruir la APK completa:** contiene los archivos históricos de compilación, recursos binarios y material de firma. **No se deben copiar públicamente claves de firma, tokens, paquetes confidenciales ni contraseñas.** Por eso no se ha eliminado ni archivado todavía.

## Canal de actualizaciones

- Endpoint nuevo: `https://raw.githubusercontent.com/Ferdinando789/MOAI-GAMER/main/updates/latest.json`
- Cliente Android actualizado (fuente): [tools/AppRelease.java](tools/AppRelease.java).
- Parche de integración para la próxima compilación: [tools/apply_update_channel.py](tools/apply_update_channel.py).
- Publicación segura: [Publicar canal de actualizaciones MOAI GAMER](.github/workflows/publish-auto-update.yml).
- Formato: APK **completa** firmada, no solo una APK base con núcleo Flycast opcional. Se exige mismo certificado, identificador Android, versión creciente y SHA-256 correcto.

### Estado real

El canal y el parche están preparados, pero **todavía no se ha compilado una versión con el nuevo cliente de actualización**. Por eso aún no se ha publicado `updates/latest.json`: hacerlo ahora produciría una actualización rota.

Para activar el canal hay que compilar y firmar una APK completa de versión superior a `0.1.109`, aplicando `tools/apply_update_channel.py`. Una vez subida como asset `MOAI-GAMER-v0.1.110-FULL.apk` a la release `v0.1.110-arm32-test`, se puede ejecutar el workflow de publicación; este valida la APK frente a la firma de v0.1.109 antes de publicar los metadatos.

La primera instalación de la versión de transición podrá ser manual. A partir de ahí, el cliente podrá **buscar y descargar** actualizaciones desde este repositorio; Android deberá confirmar la instalación.

**El identificador de la aplicación se conserva:** `com.infomak.moailite.flycastnative`. Cambiar el nombre público del proyecto no implica cambiarlo, porque hacerlo impediría actualizar sobre la instalación anterior sin pérdida de datos.

## Compilación

Actualmente [build-v0109-premium-gamepad-card.yml](.github/workflows/build-v0109-premium-gamepad-card.yml) continúa utilizando material privado del repositorio anterior. Las claves de firma no están en este repositorio público. La migración completa de compilación debe terminarse y probarse antes de retirar el repositorio antiguo.
