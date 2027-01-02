# MOAI GAMER · Guía para OpenCode y Codex

Estas instrucciones se aplican a todo [Ferdinando789/MOAI-GAMER](https://github.com/Ferdinando789/MOAI-GAMER). Trabajá desde la raíz del clon. Respondé en español y mantené los textos de la interfaz en español rioplatense.

En Windows, sincronizá `main` en GitHub Desktop, abrí una terminal en la carpeta clonada y ejecutá `opencode`. OpenCode carga este archivo desde la raíz del proyecto.

## Al empezar o retomar una tarea

1. Leé [README.md](README.md), revisá la rama y comprobá qué cambió desde la última sesión.
   ```sh
   git status -sb
   git remote -v
   git fetch origin
   git log -5 --oneline --decorate
   git diff --stat
   git diff --cached --stat
   ```
2. Si estás en `main` con el árbol limpio, sincronizá con `git pull --ff-only origin main`. Si hay trabajo local o una rama en curso, revisalo antes de integrar cambios. Conservá los archivos ajenos y evitá sobrescribir el historial.
3. Para tareas simultáneas usá ramas y directorios de trabajo separados. OpenCode y Codex comparten lo que se sube a GitHub. Los cambios sin subir y las conversaciones pueden quedar solo en el equipo de origen.
4. Consultá los JSON de actualización y el flujo de compilación vigente antes de elegir una versión. Si cambian rutas, canales o decisiones de arquitectura, actualizá esta guía y el README.

## Producto y compatibilidad

MOAI GAMER es una aplicación Android TV para TV en vivo, YouTube opcional, FinalBurn Neo, Flycast y prueba de mandos. Conservá el foco visible, la navegación con cruceta, Aceptar y Atrás, la compatibilidad táctil y el regreso al menú. XuPER queda excluido. El proyecto se compila independientemente de MOAI-Lite-Deluxe.

La referencia de esta guía es **v0.1.143**, código 143, Android 7 o superior (API 24). Ambas variantes comparten el identificador `com.infomak.moailite.flycastnative` y el certificado. Son alternativas de instalación. El espacio de nombres Java sigue siendo `com.infomak.moailite`.

| Edición | ABI de Android | Canal en main | Etiqueta de Release | Archivo |
| --- | --- | --- | --- | --- |
| ARM32 | armeabi-v7a | [latest.json](updates/latest.json) | `v{versión}-arm32-test` | `MOAI-GAMER-v{versión}-FULL.apk` |
| ARM64 | arm64-v8a | [latest-arm64.json](updates/latest-arm64.json) | `v{versión}-arm64-test` | `MOAI-GAMER-v{versión}-ARM64.apk` |

Sustituí `{versión}` por un número como `0.1.143`. El sufijo histórico `FULL` permite que los clientes ARM32 anteriores reconozcan la actualización ligera. Conservá las URL que ya validan los clientes instalados. La actualización automática mantiene la arquitectura. Para pasar a ARM64 hay que instalar esa edición manualmente en un Android compatible. Un procesador de 64 bits puede ejecutar Android de 32 bits.

## Dónde hacer cada cambio

| Área | Fuentes que conviene revisar |
| --- | --- |
| Base Android, permisos, reproductor y navegación | [source/android](source/android), en particular `app/src/main/AndroidManifest.xml` y `app/src/main/java/com/infomak/moailite/` |
| Inicio, marca, TV, países, categorías y fuentes | [source/integration/gamer](source/integration/gamer), `apply_gamer.py`, `apply_tv_sources.py`, `launcher_assets.py` |
| Arcade, ajustes y mandos | [source/integration/library](source/integration/library), `ArcadeHubActivity.java`, `ArcadeActivity.java`, `GamepadTestActivity.java`, `apply_library.py`, `apply_github_catalog.py`, `apply_settings.py` |
| Flycast nativo, interfaz y carga | [source/integration/native](source/integration/native), `integrate_flycast.py`, `fast_module.gradle` y las clases `MoaiFlycast*` de la carpeta library |
| Variante final, FinalBurn Neo y canal por arquitectura | [tools/select_arm.py](tools/select_arm.py) y `ArcadeStore.java` |
| Actualizaciones | [tools/AppRelease.java](tools/AppRelease.java), [tools/apply_update_channel.py](tools/apply_update_channel.py), `AppUpdates.java`, `AppUpdateActivity.java`, `MainActivity.java` y [updates](updates) |

La base Android se transforma durante la compilación. Seguí el orden del [flujo de compilación](.github/workflows/build-v0143.yml). Se copian la base y la integración, se añaden los recursos privados y la revisión fijada de Flycast, y se aplican los scripts de integración, versión, actualización y arquitectura. El directorio temporal llamado `MoaiLiteDeluxe` es un nombre local del proceso.

Editá la fuente o plantilla que produce el resultado final. Varios scripts copian clases completas o reemplazan texto exacto. Si cambiás esos fragmentos, revisá también sus reemplazos, aserciones y controles del flujo. Por ejemplo, el cliente final usa el archivo AppRelease de tools y ARM64 recibe cambios adicionales en select_arm.py. Los flujos de [archive/workflows](archive/workflows) son históricos.

## Motores y datos persistentes

- Mantené las APK ligeras. El flujo actual admite hasta 30 000 000 bytes por APK y verifica las bibliotecas de Arcade. Evitá incorporar Flycast, Swappy o el antiguo Flycast Libretro dentro de las APK.
- FinalBurn Neo debe usar el motor de la ABI compilada. Los catálogos de [Arcade](https://github.com/Ferdinando789/MOAI-Arcade-Catalogo) y [Flycast](https://github.com/Ferdinando789/MOAI-Flycast-Catalogo) se administran por separado.
- Flycast se descarga con consentimiento al jugar o desde **Arcade → Flycast → Núcleo**. ARM32 usa el módulo `flycast-vulkan-arm32-r1` de 39,5 MB. ARM64 usa el paquete oficial [Flycast 2.7](https://github.com/flyinghead/flycast/releases/tag/v2.7) de 36,3 MB y extrae solo las bibliotecas ARM64.
- Conservá el núcleo en `getNoBackupFilesDir()` bajo su propia revisión, independiente de `versionCode`. Reutilizá la copia válida sin red. Una actualización normal de la app no debe descargarla otra vez. Un cambio de arquitectura o motor, una eliminación o daños pueden requerir otra descarga.
- Mantené HTTPS, los orígenes permitidos, los límites de tamaño, las huellas SHA-256 del paquete y de ambas bibliotecas, la preparación temporal y la verificación antes de cargar. Al cambiar un motor, revisá también la compatibilidad JNI, las licencias, la matriz de CI y las pruebas. Preservá juegos, partidas y preferencias.

## Países desde v0.1.122

El panel derecho usa `LivePanel.java` y `BrowseStrip.java` directamente. El diseño final de TV se instala desde `source/integration/gamer/activity_main.xml`. Conservá la navegación continua, las banderas locales, el conteo posterior al filtrado y los grupos de `FavoritesStrip`. La captura aislada usa datos de ejemplo. En TV verificá la vista previa, el carrusel y la selección de grupos.

Desde v0.1.132, `SourceChannels.java` aplica 15 correcciones de logos al listado de MOAI Argentina según el ID local del canal. La referencia visual es el commit `d69f67c` de Darío. Conservá los IDs para favoritos y el filtro por fuente.

## Inicio de TV desde v0.1.121

- Revisá `HomeView`, `MainActivity`, `WeatherStore`, `HomeDeals` y `assets/home121.png`. Conservá el control de activación, el bloqueo de Kids, la calibración y el arranque opcional en el último canal.
- No solicites IP a ipwho.is sin activar la opción. La selección manual cancela la detección. Verificá red desconectada, respuesta inválida, vencimiento de pronóstico, horario por ciudad y cambios de ubicación.
- Desde v0.1.131, `WeatherStore.java` consulta Open-Meteo primero y usa `MetNorway.java` como respaldo con las coordenadas de la misma ciudad. Conservá la caché HTTP de MET Norway, la atribución y el proveedor visible en **Hora y clima**. Las alertas del SMN se retiraron en esta versión. El flujo de compilación incluye `MetNorwayTest`.
- Las promociones provienen de la web pública de Cuenta DNI y sus detalles por identificador. Comprobá las fechas, el identificador y el enlace del beneficio antes de mostrar porcentajes. Si cambia el sitio, revisá el lector y el acceso al banco. No solicites datos bancarios.
- Probá Inicio → Países → Inicio con el control, la navegación por accesos, PIN, ofertas y actualización sobre la APK anterior. La prueba aislada en la rama `test/home-121` usa la vista de Inicio y registra los destinos de los botones sin abrir las demás actividades.

- Desde v0.1.140, Inicio muestra hasta seis horas y cinco días. **OK** abre `WeatherForecastActivity` y **Configurar clima** lleva a los ajustes de ciudad. Conservá la zona horaria del pronóstico, el filtro de datos vencidos y el respaldo de MET Norway.

## Teclado desde v0.1.119

- Desde v0.1.120, comprobá que el panel ocupe cerca del 59 % del ancho en 16:9. La [prueba aislada con control remoto](https://github.com/Ferdinando789/MOAI-GAMER/actions/runs/50382138625) usa un fondo de prueba y valida el foco inicial, la escritura y el PIN.

- `MoaiKeyboard.java` ofrece Automático, MOAI Gamer y Android. Verificá flechas, OK, Atrás, mando y táctil al editar canales, YouTube, ciudades, filtros y grupos. El dictado depende del servicio Android.
- `apply_library.py` conecta el panel numérico con `PinGate`. Conservá la validación y los límites de intentos originales. No registres el PIN ni permitas voz, historial o búsquedas libres en Kids.
- Probá también crear, confirmar y cancelar el PIN y regresar al temporizador de Kids.

## YouTube opcional desde v0.1.114

- Revisá `TubeActivity.java`, `TubeUi.java` (portada, barra lateral, tarjetas y menús de TV), `TubeLibrary.java` (historial y suscripciones locales), `TubeStore.java`, `IYouTubePlugin.java` (contrato binario v1), `HeaderLayout.java` y `TubeStoreTest.java`. Moai Tube requiere API 26. Mantené API 24 para las demás funciones.
- La app descarga [Moai Tube](https://github.com/dariomadeira/moai_tube) a pedido. Guarda los archivos bajo `getNoBackupFilesDir()/moai-tube/<ABI>/<versión>`. Desde v0.1.147 el canal [moai-tube-v2.json](updates/moai-tube-v2.json) fija la versión y el SHA-256 del manifiesto. Conservá [moai-tube.json](updates/moai-tube.json) para las APK anteriores, que solo admiten hasta 1.0.15 en Kids. La versión inicial de respaldo es 1.0.14.
- Antes de aprobar un cambio revisá el código de Darío y la compatibilidad. El plugin corre con permisos de la app. Usá `python3 tools/update_tube.py VERSION` para validar los archivos de ambas ABI. Agregá `--write` para preparar el JSON, revisá el diff y subí solo ese JSON a main para ofrecer la versión. No hace falta recompilar si el contrato sigue siendo compatible.
- Probá en TV la primera descarga, búsqueda, reproducción, regreso, apertura tras actualizar la APK y **Plugin → Buscar actualización**. Desde la v0.1.116 verificá también la portada, la búsqueda con y sin servicio de voz, el avance tras reiniciar, el historial y el alta y baja de canales. Las pruebas automáticas usan archivos simulados y omiten la ejecución del DEX de terceros.

- Desde v0.1.133, la tarjeta **Seguir viendo** de Inicio usa el último video general con progreso pendiente de `TubeLibrary`. `TubeActivity` lo valida contra el historial vigente y solicita una URL nueva. `TubeCaptions` limpia duplicados al dibujar sin cambiar las pistas ni su sincronización. Probá el regreso con el control, los videos finalizados y la separación de Kids.

- Desde v0.1.136, `TubeQueue` guarda los metadatos de la cola de adultos. El avance es opcional y se decide al finalizar un video en cola. Kids no abre la cola de adultos. Probá el orden, el avance y los ajustes de subtítulos desde **Reproducción**.

- Desde v0.1.137, `TubeSearchHistory` conserva cuatro consultas de YouTube general. La pestaña **Canales** agrupa autores con un ID de canal válido a partir de los resultados de video del plugin. Probá búsqueda por texto, voz y desde recientes, borrar consultas y volver desde un canal.

- Desde v0.1.138, **Seguir viendo** muestra el progreso y abre un menú con OK. Quitar de pendientes reinicia la posición guardada y conserva el historial. La opción de reinicio sigue validando el ID contra los videos pendientes.

- Desde v0.1.139, reintentá con una URL nueva y conservá la posición de videos grabados. Elegí calidad entre las pistas de video compatibles que devuelve Media3. Probá el corte de red, una pista única, varias resoluciones y el vencimiento del temporizador Kids durante el reintento.

## MOAI Kids desde v0.1.117

- Desde v0.1.134, el selector usa las opciones de 15, 30, 60 y 90 minutos definidas en `KidsSession.DURATIONS`.

- Revisá `KidsCatalog.java`, `KidsSession.java`, `TubeActivity.java`, `TubeLibrary.java` y el control al abrir `MainActivity.java`. Nunca uses el inicio general como respaldo. Filtrá cada video por su presencia en la respuesta actual de Kids y mantené la separación de datos.
- La interfaz v1 no expone Kids. La integración usa métodos internos de Moai Tube 1.0.14, 1.0.15 y 1.0.16, incluidos `getKidsHomeObserve` y `groupsToJson`. Antes de actualizar el canal, repetí la prueba aislada de Android de la rama `test/kids-117` con el nuevo DEX verificado y revisá el adaptador. No uses secretos ni archivos de firma de la app en esa prueba.
- Verificá el foco inicial en 15 minutos después del PIN y la selección con cruceta y OK. Probá salida con PIN, pausa y vencimiento, reinicio de la app, falta de conexión y navegación con control remoto. El temporizador es de sesión y el control es interno a MOAI.

## Firma y secretos

El repositorio es público. [vault](vault) contiene únicamente los recursos y la firma cifrados. [tools/build_vault.py](tools/build_vault.py) usa scrypt y AES-256-GCM. GitHub Actions recibe `MOAI_BUILD_KEY` como secreto. Para el trabajo habitual no hace falta pedir su valor.

Nunca incluyas claves, tokens, archivos de firma ni contenido privado descifrado en commits, conversaciones, registros o artefactos. No reemplaces el certificado por una firma nueva. Rotar el secreto de cifrado requiere volver a cifrar ambos archivos y verificar la recuperación. Revisá el código que se ejecutará con secretos antes de lanzar una compilación.

## Validación

Desde la raíz, con Python 3 y el paquete cryptography, estas comprobaciones no requieren secretos reales.

```sh
git diff --check
git diff --cached --check
python tools/test_build_vault.py
```

Usá `python3` o `py -3` según el equipo. La prueba del cifrado no sustituye la compilación Android. La base sola carece de los recursos privados y de la integración generada.

Para compilar ambas variantes, usá GitHub Actions con el flujo vigente en la rama que contiene los cambios. El flujo v0.1.143 admite ejecución manual y pushes filtrados a `build/gamer-143`. Un push a otra rama puede no iniciarlo. Con GitHub CLI autenticado, reemplazá RAMA por una rama ya subida.

```sh
gh workflow run build-v0143.yml --ref RAMA
gh run list --workflow build-v0143.yml --branch RAMA --limit 3
gh run watch ID --exit-status
```

Sustituí ID por la ejecución correspondiente al commit. CI usa Java 17, Gradle 8.11.1, SDK 35 y Python. Ejecuta `:app:assembleDebug` con la firma histórica y `:app:testDebugUnitTest` con filtros para `MoaiFlycastLibraryTest`, `AppUpdatesTest`, `FlycastPersistenceTest`, `TubeStoreTest`, `TubeLibraryTest`, `KidsCatalogTest`, `MoaiKeyboardTest`, `HomeTest` y `LivePanelTest`. Si agregás pruebas, incluí sus filtros. La prueba de persistencia usa el archivo real descargado por CI. Comprobá el resultado de los dos trabajos, el paquete, la versión, la ABI, el tamaño y el certificado de referencia de v0.1.110.

En Android TV físico probá el inicio, TV, navegación, mandos, Arcade y la carga real de Flycast en ambas arquitecturas. Con un juego local, comprobá que funciona sin red después de reiniciar y de actualizar sobre una instalación anterior. Verificá que las partidas se conservan. Indicá qué pruebas se ejecutaron y cuáles siguen pendientes.

## Publicación y entrega

1. Diferenciá compilar, publicar una Release y activar el canal. Cambiar el JSON puede ofrecer una actualización a todos los usuarios de esa arquitectura. Hacelo solo dentro del alcance solicitado.
2. Para otra versión, agregá sus cambios a `source/android/app/src/main/assets/update-notes.json`. La APK incorpora ese listado y el flujo de publicación lo copia al canal correspondiente. Incrementá el código y el nombre, revisá los nombres y filtros del flujo, los controles de versión y las rutas de los artefactos. La lógica actual toma el último segmento de la versión como código. Evitá reiniciarlo al cambiar de serie.
3. La compilación genera dos artefactos. Publicá cada APK comprobada en la etiqueta correspondiente al mismo commit de código. Verificá la descarga pública, el tamaño y SHA-256 antes de activar su canal.
4. Ejecutá [publish-auto-update.yml](.github/workflows/publish-auto-update.yml) desde main una vez por arquitectura, de forma secuencial. Elegí versión y arquitectura. El flujo valida el incremento, comprueba la firma y escribe en main. Verificá que cada JSON público apunta al archivo correcto.
5. Con la opción automática activa, la app busca y descarga actualizaciones. Android pide confirmación para instalar. Probá desde la versión anterior sin borrar datos. Confirmá que el cliente actualizado deja de ofrecer la misma versión.
6. Al entregar, resumí cambios, rama, commit, pruebas y pendientes. Si se publicó, incluí enlaces por arquitectura. Para continuar en otro equipo, sincronizá la rama que contiene el trabajo.

## MoaiTok en MOAI GAMER

La tarjeta de Inicio abre MoaiTokActivity.kt del paquete de la app. El reproductor integrado de OpenTikTok usa Kotlin y AndroidX WebKit. Editá los scripts en source/android/app/src/main/assets/moaitok/ y conservá la licencia MIT. Se cargan en orden control.js, lean.js y tv.js. Ejecutá node tools/test_moaitok.cjs desde la raíz. En Android TV probá la búsqueda, los resultados, el regreso a Inicio, la pausa al salir y el puntero automático y manual con el remoto.

## TV internacional desde la 0.1.165

Moai Internacional usa exclusivamente moai_int. Reservá moai_daddylive para la compatibilidad con la preferencia anterior y las copias de seguridad. Conservá los ID moai_int: para reproducción, favoritos y filtros. SourceManager usa PluginManager con verificación SHA-256. InternationalCatalog completa país y categoría por ID y versión con el manifiesto oficial. No empaquetes listas ni DEX. Probá InternationalCatalogTest, la carga parcial, el control de adultos y la actualización desde Fuentes de canales.

## PPSSPP desde v0.1.169

- Arcade ofrece la interfaz Android de PPSSPP dentro de MOAI GAMER. El código Java fijado se adapta con `source/integration/psp/apply_ppsspp.py` y la actividad se ejecuta en el proceso `:psp`.
- `MoaiPspRuntime` descarga de GitHub una copia del paquete libre oficial PPSSPP 1.19.3. Guarda el archivo de recursos y solo la biblioteca de la ABI del proceso bajo `getNoBackupFilesDir()/ppsspp-1.19.3-r1`. Conservá las comprobaciones de tamaño, origen, SHA-256 y el guardado temporal. La revisión del motor es independiente de la versión de MOAI.
- Desde v0.1.171, el botón **Núcleo** permite desactivar el motor conservando los archivos, activarlo sin red o borrarlo y reinstalarlo. El borrado se limita a los dos directorios del núcleo.
- Probá primera descarga, apertura sin conexión, selección de juegos propios, salida con el control y conservación de datos al actualizar. El flujo de la v0.1.169 incluye una prueba de arranque y reutilización en un emulador x86_64 con Android 14. La ejecución en equipos físicos ARM32 y ARM64 requiere prueba aparte.
