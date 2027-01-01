# MOAI GAMER para Android TV

## Descargas de prueba v0.1.143

**Estado de MOAI Kids.** El catálogo cargó sin cuenta. En la [prueba de reproducción en el emulador de GitHub](https://github.com/Ferdinando789/MOAI-GAMER/actions/runs/50330883575), YouTube exigió iniciar sesión para verificar que no era un bot en los cinco videos consultados. La reproducción sin cuenta en un televisor físico está pendiente de verificación.

| Edición | Compatibilidad de Android | Canal |
| --- | --- | --- |
| [ARM32](https://github.com/Ferdinando789/MOAI-GAMER/releases/download/v0.1.143-arm32-test/MOAI-GAMER-v0.1.143-FULL.apk) | armeabi-v7a | [32 bits](updates/latest.json) |
| [ARM64](https://github.com/Ferdinando789/MOAI-GAMER/releases/download/v0.1.143-arm64-test/MOAI-GAMER-v0.1.143-ARM64.apk) | arm64-v8a | [64 bits](updates/latest-arm64.json) |

Requiere Android 7 o superior. Elegí según las aplicaciones que admite Android. Algunos TV Box con procesador de 64 bits ejecutan Android de 32 bits. Las instalaciones anteriores siguen en ARM32. Para cambiar a ARM64 en un equipo compatible instalá manualmente esa edición. Ambas usan el mismo paquete y no se instalan en paralelo.

## Presentación navideña

Al abrir MOAI GAMER aparece el moái navideño centrado con nieve y destellos. La intro dura tres segundos y da paso a Inicio. Podés saltarla con **OK**. El mismo moái aparece en el ícono del menú de Android TV.

## Moai Internacional

Desde la 0.1.165, **Moai Internacional** agrupa dos catálogos de Darío: el que ya usabas y [moai_int](https://github.com/dariomadeira/moai_int). En **TV en vivo → Países → Australia** podés elegir Noticias o Deportes. Cada fuente conserva sus identificadores. Dos emisiones con el mismo nombre pueden venir de proveedores distintos.

En **Configuración → Fuentes de canales**, el interruptor y **Actualizar Moai Internacional** se aplican a los dos catálogos. Si uno falla, podés seguir viendo el otro. La lista de canales depende del catálogo publicado y de tus filtros.

## MoaiTok

Abrí **MoaiTok** desde Inicio. Usá **↑ ↓** para cambiar de video y **OK** para pausar o seguir. Con **←** abrís la lupa durante la reproducción. **Atrás** abre la barra con **Rompecabezas** seleccionado. Si aparece la mira sobre el deslizador, tocá **OK**, mové la pieza con las flechas y volvé a tocar **OK** para soltarla. Si la mira no aparece, usá **Atrás → OK** y ubicala con la cruceta.

El reproductor de [OpenTikTok](https://github.com/y4z1c1/opentiktok) está integrado en la app. Requiere Android System WebView actualizado. El historial de navegación y la sesión pertenecen a MOAI GAMER.

## MOAI Kids

La v0.1.134 agregó 90 minutos a las opciones de 15, 30 y 60 minutos.

## YouTube

En **Reproducción** podés abrir la cola, activar el avance automático o elegir el tamaño, el fondo y el idioma preferido de los subtítulos. Agregá videos a la cola desde sus opciones y elegí **Administrar en la cola** para cambiar el orden o quitar un video. Kids mantiene la reproducción manual.

La búsqueda guarda las últimas cuatro consultas en el equipo y permite borrarlas. Los resultados tienen pestañas **Videos** y **Canales**. La segunda agrupa los canales identificados en los videos encontrados.

Si se interrumpe un video, **Reintentar** solicita una URL nueva y retoma la posición guardada en videos grabados. **Calidad** aparece en los controles cuando el reproductor detecta más de una resolución compatible.

## YouTube en Inicio

Desde v0.1.133, **Seguir viendo** aparece cuando hay un video de YouTube pendiente. En la tarjeta podés ver el progreso cuando se conoce la duración. Con OK podés continuar, empezar de nuevo o quitar el video de pendientes sin borrarlo del historial. El reproductor limpia las líneas duplicadas de los subtítulos.

## Listado de TV en vivo

La v0.1.132 actualizó 15 logos de MOAI Argentina en el listado y las vistas que usan el mismo catálogo.

## Clima

La v0.1.143 ajusta la altura de las tarjetas por hora para mostrar completo el porcentaje de lluvia y mantiene **Configurar clima** en una línea.

La v0.1.142 incorporó una cabecera compacta, una curva de temperatura para las seis horas visibles y tarjetas de cinco días con los datos centrados. Las mínimas se muestran en azul y las máximas en ámbar.

Inicio muestra las próximas seis horas y los cinco días siguientes. Pulsá **OK** en la tarjeta para abrir el pronóstico y recorré el listado con las flechas. Con MET Norway, las mínimas y máximas se estiman de las muestras disponibles y la fila horaria puede omitir la probabilidad de lluvia.

El pronóstico usa [Open‑Meteo](https://open-meteo.com/) y recurre a [MET Norway Locationforecast](https://api.met.no/weatherapi/locationforecast/2.0/documentation) si falla la consulta principal. Ambas fuentes usan la misma ciudad elegida o detectada por IP. En **Hora y clima** figura el proveedor del último pronóstico. MET Norway publica estos datos con licencia CC BY 4.0 y la app respeta su caché HTTP.

## Informes con el control remoto

En **Ajustes → Canales, extensiones y copias → Diagnóstico de plugins**, usá ↑ y ↓ para recorrer el historial y ← y → para elegir un botón. Con **Exportar TXT** guardás el diagnóstico. Las flechas también funcionan en **Informe del último cierre**.

## Países

![Panel de Países en Android con canales de ejemplo](docs/paises-tv.png)

En **TV EN VIVO** el contador refleja los canales del filtro actual. Movete a los lados para recorrer países y categorías. Bajá hasta **Tus Favoritos** y pulsá OK para elegir un grupo. Mantené OK para editarlo. El corazón de la vista previa agrega o quita el canal.

## Inicio

![Inicio del emulador con datos de ejemplo para Buenos Aires](docs/inicio-tv.png)

Con **OK** en **Países** entrás a los canales. **Inicio** vuelve al panel. Si tenés activado **Arrancar en el último canal**, se respeta esa preferencia. También podés abrir Tus Favoritos, YouTube, MOAI Kids, Arcade y Dreamcast. Kids conserva el PIN y el temporizador.

**Clima.** Seleccioná la tarjeta y elegí **Detectar mi ciudad por IP**. Al aceptar, ipwho.is estima tu ciudad por la IP pública al iniciar y cada hora de uso. Open-Meteo recibe coordenadas aproximadas y ofrece el pronóstico en la hora local de la ciudad. Una VPN puede alterar la ubicación. Podés elegir otra ciudad manualmente para desactivar la detección. Antes de activarla se conserva tu selección anterior o se usa Buenos Aires.

**Promociones.** Se muestran beneficios del [Banco Provincia para Cuenta DNI](https://www.bancoprovincia.com.ar/cuentadni/contenidos/cdniBeneficios/). Elegí una tarjeta para leer días, topes y condiciones, o **Ver todas** para consultar el listado. Las ofertas dependen de la conexión y de la publicación del banco. Verificá el comercio y la vigencia antes de comprar. Los valores de la captura corresponden al momento de la prueba.

## Teclado de MOAI

Desde la v0.1.120 el teclado de búsqueda ocupa aproximadamente el 59 % del ancho en una TV 16:9. La tecla seleccionada aparece en azul.

![Teclado compacto en el emulador Android con fondo de prueba](docs/teclado-tv.png)

En **Configuración → Teclado**, Automático elige MOAI en Android TV y equipos sin pantalla táctil. También podés elegir MOAI Gamer o Android. El ajuste solo afecta a la aplicación.

- Abrí Buscar en canales o YouTube. Movete con las flechas, escribí con OK o A y elegí **Buscar**. Atrás o B cancela. Para dictar, elegí **Buscar por voz** si tu equipo tiene reconocimiento de voz.
- **↑ abc** cambia las mayúsculas y **á # ?** muestra tildes y símbolos. Para quitar el filtro de canales elegí **Borrar todo** y **Buscar**.
- El teclado también permite editar ciudades, filtros y nombres de grupos de favoritos. El PIN usa un panel numérico enmascarado sin dictado.

## Instalación y actualizaciones

Actualizá sobre tu instalación sin desinstalar ni borrar los datos. Las versiones 0.1.110 y 0.1.111 reconocen la descarga por el sufijo histórico `FULL.apk`. Desde la v0.1.112 el archivo es ligero. Se mantienen la firma y el paquete `com.infomak.moailite.flycastnative`.

### YouTube opcional · Android 8 o superior

Al recorrer **Inicio** con la cruceta, la portada cambia con el video seleccionado. Pulsá **OK** para ver las opciones. Desde el reproductor, **Atrás** regresa a la selección. Desde la grilla, vuelve al menú lateral.

- **Continuar** muestra videos pendientes. Elegí retomar desde el tiempo indicado o empezar de nuevo. El avance se guarda cada 15 segundos, al pausar y al salir. Los vivos y los videos terminados quedan fuera de esta lista.
- **Historial** conserva hasta 150 videos en el dispositivo, del más reciente al más antiguo. **Borrar historial** también elimina el avance después de pedir confirmación. Los guardados y las suscripciones se conservan.
- **Suscribirme** desde las opciones de un video guarda el canal sin cuenta de Google. En **Suscripciones** podés ver novedades. **Mis canales** permite abrir un canal o dejar de seguirlo.
- **Buscar → Buscar por voz** usa el servicio de reconocimiento de Android en español de Argentina. Según el equipo, ese servicio puede procesar el audio en línea. Si no está disponible, usá el teclado.

Si todavía no tenés el complemento, entrá a **YouTube → Descargar y abrir**. MOAI obtiene [Moai Tube de Darío](https://github.com/dariomadeira/moai_tube/releases/tag/v1.0.14) desde GitHub y verifica sus archivos. La primera descarga ocupa unos 28,2 MB en ARM32 o 36,1 MB en ARM64. Podés buscar, reproducir y guardar referencias a videos. Necesitás Internet para verlos.

Al actualizar MOAI sobre la misma arquitectura se conserva el plugin. **YouTube → Plugin → Buscar actualización** consulta el [canal independiente](updates/moai-tube-v2.json). Desde MOAI GAMER v0.1.147 ese canal ofrece Moai Tube 1.0.16. Las versiones anteriores conservan el canal compatible con Kids. Descarga el complemento solo si hay una versión aprobada más nueva. **Reparar** fuerza una descarga. Borrar los datos, desinstalar o cambiar la arquitectura puede requerir otra descarga.

### MOAI Kids · prueba en v0.1.118

Entrá en **YouTube → MOAI Kids**. Si no tenés un PIN de adultos, crealo y volvé a elegir MOAI Kids. Después del PIN, **15 minutos** queda resaltado. Usá ↑ y ↓ para elegir 15, 30 o 60 minutos y confirmá con **OK**. **Volver** cancela sin iniciar la sesión. El reloj corre incluso durante pausas. Al vencer, se detiene la reproducción y se pide el PIN para salir de la sección. El PIN protege el modo dentro de MOAI y no bloquea Android ni otras aplicaciones.

**Secciones** muestra las categorías devueltas por el catálogo infantil. No hay búsqueda general, canales, videos relacionados ni vivos. Los favoritos, el historial y el progreso están separados. Solo se muestran videos presentes en la consulta infantil actual, por lo que un favorito puede desaparecer cuando cambia la portada.

Es una integración independiente para usar con supervisión adulta. No replica todas las protecciones de la app oficial. La [prueba sin cuenta](https://github.com/Ferdinando789/MOAI-GAMER/actions/runs/50328648135) utilizó Android 11 AOSP y Moai Tube 1.0.14. Otras versiones del plugin requieren validación. Si el catálogo falla, podés reintentar o salir con el PIN.

### Flycast opcional

Al iniciar un juego de Flycast por primera vez, elegí **Descargar y jugar**. También podés usar **Arcade → Flycast → Núcleo**. ARM32 descarga 39,5 MB y requiere 175 MB libres durante la preparación. ARM64 descarga 36,3 MB de Flycast 2.7 oficial y requiere 70 MB libres. Solo se extraen las bibliotecas correspondientes. Al cambiar de arquitectura, necesitás descargar los motores compatibles una vez.

Al actualizar desde la v0.1.111 Android reemplaza la APK que incluía el motor. Desde la v0.1.112 el núcleo se guarda en los datos privados de MOAI GAMER. Las actualizaciones normales lo conservan mientras sea compatible. Podés verificarlo o eliminarlo desde **Núcleo**. Si desinstalás MOAI, borrás los datos o eliminás el núcleo, tendrás que descargarlo otra vez.

### Actualización de la APK

Con la opción **Buscar y descargar automáticamente** activada, la aplicación comprueba el canal de GitHub de su arquitectura al abrir la pantalla principal. Podés buscar una actualización manualmente desde Ajustes. En **Actualizaciones de MOAI GAMER**, la barra muestra el avance de la descarga. **Novedades de versión** muestra los cambios de la versión instalada y, cuando hay una actualización, los de la versión disponible. Android pide autorización para instalar aplicaciones externas y confirma cada instalación. Las compilaciones de prueba solo se ofrecen automáticamente cuando se activa el canal de cada arquitectura.

## Compilación

El [flujo de compilación de la v0.1.143](.github/workflows/build-v0143.yml) parte de [la base Android](source/android) y ejecuta los scripts de [integración](source/integration). Los valores originales de la base se sustituyen durante el proceso. La compilación de ambas variantes usa Java 17, Gradle 8.11.1 y una revisión fija de Flycast. Se excluye XuPER.

El flujo aplica [el cliente del canal](tools/AppRelease.java), ejecuta las pruebas de actualizaciones y biblioteca Flycast, comprueba el paquete, la versión y la ausencia de núcleos incluidos y la reutilización del motor descargado, y compara el certificado con la APK publicada de la v0.1.110 antes de entregar el artefacto.

## Recursos y firma

La compilación usa [los recursos y la firma cifrados](vault) de este repositorio. Ya no necesita acceso a MOAI-Lite-Deluxe. Para las pruebas de integridad, el núcleo ARM32 se descarga de MOAI-Flycast-Catalogo y se valida con SHA-256. Las recetas anteriores se conservan como texto en [el archivo histórico](archive/workflows).

GitHub Actions utiliza el secreto de repositorio `MOAI_BUILD_KEY` para abrir ambos archivos mediante scrypt y AES-256-GCM. Guardá una copia segura de la clave fuera de GitHub. GitHub no permite volver a leer el secreto. Para cambiarlo hay que volver a cifrar ambos archivos con la clave nueva antes de sustituir el secreto. Nunca publiques la clave ni los archivos descifrados.

Para comprobar el proceso, ejecutá **Compilar MOAI GAMER 0.1.143 ARM32 y ARM64** desde Actions en `main`. Se genera un artefacto por arquitectura. La ejecución no modifica Releases ni el canal de actualizaciones.

Para versiones posteriores hay que incrementar la versión y el código, compilar, comprobar la firma y subir la APK ligera a Releases. Después ejecutar [Publicar canal de actualizaciones](.github/workflows/publish-auto-update.yml) desde main con la versión numérica y la arquitectura de destino, una vez por canal.
