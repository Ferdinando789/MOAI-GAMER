# MOAI GAMER para Android TV

[Descargar la APK completa v0.1.110 para ARM32](https://github.com/Ferdinando789/MOAI-GAMER/releases/download/v0.1.110-arm32-test/MOAI-GAMER-v0.1.110-FULL.apk)

Incluye TV en vivo, FinalBurn Neo, Flycast y prueba de mandos. Requiere Android 7 (API 24) o superior con soporte para aplicaciones ARM de 32 bits.

## Instalación y actualizaciones

Instalá la v0.1.110 manualmente sobre la v0.1.109 sin desinstalarla. Se conserva el paquete Android `com.infomak.moailite.flycastnative` y la firma. El núcleo Flycast está dentro de la APK completa.

Con la opción **Buscar y descargar automáticamente** activada, la aplicación comprueba el [canal de GitHub](updates/latest.json) al abrir la pantalla principal. Podés buscar una actualización manualmente desde Ajustes. Android pide autorización para instalar aplicaciones externas y confirma cada instalación. Si ya tenés la v0.1.110, la aplicación esperará una versión superior.

## Compilación

El [flujo de compilación de la v0.1.110](.github/workflows/build-v0110.yml) parte de [la base Android](source/android) y ejecuta los scripts de [integración](source/integration). Los valores originales de la base se sustituyen durante el proceso. La compilación ARM32 usa Java 17, Gradle 8.11.1 y una revisión fija de Flycast. Se excluye XuPER.

El flujo aplica [el cliente del canal](tools/AppRelease.java), ejecuta las pruebas de actualizaciones y biblioteca Flycast, comprueba el paquete, la versión y la presencia del núcleo, y compara el certificado con la v0.1.109 antes de entregar el artefacto.

La compilación requiere acceso privado mediante `MOAI_SOURCE_TOKEN`. Los recursos, componentes privados y binarios se conservan en la rama aislada `gamer-build-resources-v110` de MOAI-Lite-Deluxe. La firma sigue usando el archivo privado de v0.1.39. No eliminar ni hacer público ese repositorio. Ya no se descargan el código v0.1.53 ni los cuatro parches históricos. El núcleo ARM32 procede de MOAI-Flycast-Catalogo.

Para versiones posteriores hay que incrementar la versión y el código, compilar, comprobar la firma y subir la APK completa a Releases. Después ejecutar [Publicar canal de actualizaciones](.github/workflows/publish-auto-update.yml) desde main con la versión numérica.
