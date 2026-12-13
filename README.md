# MOAI GAMER para Android TV

[Descargar la APK completa v0.1.111 para ARM32](https://github.com/Ferdinando789/MOAI-GAMER/releases/download/v0.1.111-arm32-test/MOAI-GAMER-v0.1.111-FULL.apk)

Incluye TV en vivo, FinalBurn Neo, Flycast y prueba de mandos. Requiere Android 7 (API 24) o superior con soporte para aplicaciones ARM de 32 bits.

## Instalación y actualizaciones

Para probar la actualización automática, iniciá la v0.1.110 con conexión a Internet y esperá el aviso en la pantalla principal. Si usás la v0.1.109, instalá la APK completa manualmente sin desinstalar la aplicación. Se conserva el paquete Android `com.infomak.moailite.flycastnative` y la firma. El núcleo Flycast está dentro de la APK completa.

Con la opción **Buscar y descargar automáticamente** activada, la aplicación comprueba el [canal de GitHub](updates/latest.json) al abrir la pantalla principal. Podés buscar una actualización manualmente desde Ajustes. Android pide autorización para instalar aplicaciones externas y confirma cada instalación. Si ya tenés la v0.1.111, la aplicación esperará una versión superior.

## Compilación

El [flujo de compilación de la v0.1.111](.github/workflows/build-v0111.yml) parte de [la base Android](source/android) y ejecuta los scripts de [integración](source/integration). Los valores originales de la base se sustituyen durante el proceso. La compilación ARM32 usa Java 17, Gradle 8.11.1 y una revisión fija de Flycast. Se excluye XuPER.

El flujo aplica [el cliente del canal](tools/AppRelease.java), ejecuta las pruebas de actualizaciones y biblioteca Flycast, comprueba el paquete, la versión y la presencia del núcleo, y compara el certificado con la APK publicada de la v0.1.110 antes de entregar el artefacto.

## Recursos y firma

La compilación usa [los recursos y la firma cifrados](vault) de este repositorio. Ya no necesita acceso a MOAI-Lite-Deluxe. El núcleo ARM32 se descarga de MOAI-Flycast-Catalogo y se valida con SHA-256. Las recetas anteriores se conservan como texto en [el archivo histórico](archive/workflows).

GitHub Actions utiliza el secreto de repositorio `MOAI_BUILD_KEY` para abrir ambos archivos mediante scrypt y AES-256-GCM. Guardá una copia segura de la clave fuera de GitHub. GitHub no permite volver a leer el secreto. Para cambiarlo hay que volver a cifrar ambos archivos con la clave nueva antes de sustituir el secreto. Nunca publiques la clave ni los archivos descifrados.

Para comprobar el proceso, ejecutá **Compilar MOAI GAMER 0.1.111 ARM32 completa** desde Actions en `main`. El resultado es un artefacto de prueba. La ejecución no modifica Releases ni el canal de actualizaciones.

Para versiones posteriores hay que incrementar la versión y el código, compilar, comprobar la firma y subir la APK completa a Releases. Después ejecutar [Publicar canal de actualizaciones](.github/workflows/publish-auto-update.yml) desde main con la versión numérica.
