# Láser Fachadas · Android (Kotlin + CameraX)

Proyecto Android para inspecciones visuales de superficies inmóviles desde el exterior usando un puntero láser rojo o verde. Se proporciona el código íntegro, recursos y archivos de construcción para producir un APK de depuración instalable.

> **Estado de entrega:** fuente completa empaquetada. No se ha generado ni verificado un APK aquí: el entorno de autoría no incluye Android SDK ni Gradle y no puede descargar estas herramientas. Se ejecutó una prueba autónoma del detector con fotogramas YUV sintéticos y se verificó sintácticamente el código Kotlin. La compilación completa y la prueba con una cámara física quedan pendientes; no se afirma lo contrario.

## Recorrido de la aplicación

1. **Inicio** → categorías «Captura láser en tiempo real» e «Imágenes / proyectos guardados».
2. **Captura** → CameraX abre cámara posterior dentro de la app. El teléfono debe permanecer inmóvil. Tras 7 fotogramas de calibración, se detectan cambios cromáticos/lumínicos compactos, se produce una diana roja con centro blanco y punto rojo y se enumera debajo. «Deshacer último punto», «Limpiar todo» y «Finalizar» están disponibles en pantalla.
3. **Revisión** → pantalla partida 50/50: imagen marcada arriba; formulario obligatorio abajo. El nombre general, Problema, Lugar y Breve descripción de **cada** número se validan antes de guardar.
4. **Guardados** → lista con nombre, miniatura y cantidad de puntos; al abrir, zoom por pinza, desplazamiento y toque sobre cada marcador para consultar/editar campos. «Guardar cambios» persiste los datos.
5. **Exportaciones** → JPEG compuesto (base + dianas y números) en `Pictures/LaserFachadas` y PDF A4 en `Download/LaserFachadas`. El PDF usa como encabezado el nombre de la captura, la foto marcada en la mitad superior, una línea divisoria y las fichas `n: Problema`, `Lugar`, `Breve descripción` abajo. Si no entran, continúan ordenadas en páginas adicionales.

## Requisitos

- Android 12 (API 31) o superior, cámara posterior y permiso de cámara.
- Android Studio con Android SDK Platform 36, JDK 17 o superior compatible con Gradle 8.13, y acceso a Internet la primera vez para descargar el Gradle y las dependencias de AndroidX.
- El proyecto utiliza CameraX 1.6.2, AndroidX Activity 1.11.0 y Android Gradle Plugin 8.13.2.

## Compilar APK

Abrir **esta carpeta `LaserFachadas`** como proyecto en Android Studio, esperar la sincronización y elegir **Build → Build APK(s)**. El APK de depuración se genera en:

`app/build/outputs/apk/debug/app-debug.apk`

También puede compilarse desde terminal, una vez instalado el SDK:

- Linux/macOS: `./gradlew assembleDebug`
- Windows: `gradlew.bat assembleDebug`

Para instalar desde Android Studio, conectar el teléfono, activar depuración USB e iniciar la app desde **Run**. Para instalación manual: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (o transferir el APK al teléfono e instalarlo autorizando esa fuente de instalación).

### Arranque de Gradle

El archivo `gradle/wrapper/gradle-wrapper.jar` incluido **no es el wrapper oficial de Gradle**: como no se pudo descargar el binario oficial en este entorno, se entrega un pequeño lanzador Java, cuyo código fuente legible está en `gradle/wrapper/GradleWrapperMain.java`. El lanzador descarga **exclusivamente Gradle 8.13** desde `services.gradle.org`, verifica el SHA-256 oficial `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`, lo descomprime en la caché de usuario y ejecuta Gradle. En un entorno con Gradle instalado, también puede reemplazarse por el wrapper oficial con `gradle wrapper --gradle-version 8.13 --distribution-type bin`.

## Diseño técnico

| Archivo | Responsabilidad |
|---|---|
| `vision/LaserDetector.kt` | Conversión puntual YUV_420_888, fondo temporal, máscara roja/verde, agrupación 8 vecinos, filtro de tamaño/formato, estado por pulsos, debouncing, rotación de coordenadas. |
| `ui/CaptureActivity.kt` | CameraX `Preview` + `ImageAnalysis` + `ImageCapture` bajo un mismo `ViewPort`, control de flujo, undo/clear y foto final. |
| `ui/MarkerRenderer.kt` | Dianas y números con un único estilo para cámara/visor/JPEG/PDF. |
| `ui/MarkerOverlayView.kt` | Marcadores superpuestos a cámara en coordenadas normalizadas. |
| `ui/ImageBoardView.kt` | Visor táctil editable, selección de puntos, zoom y desplazamiento. |
| `ui/ReviewActivity.kt` | Partición 50/50, formularios obligatorios y guardado transaccional. |
| `ui/GalleryActivity.kt`, `ui/DetailActivity.kt` | Proyectos guardados, lectura, edición, guardado y exportación. |
| `data/ProjectRepository.kt`, `core/Models.kt` | JPEG sin marcas + JSON por proyecto, serialización, validación, actualización atómica de fichas. |
| `export/ProjectExporter.kt` | JPEG marcado y PDF A4 multipágina con Android `PdfDocument`; guardado moderno por `MediaStore`. |

### Exactitud temporal y espacial

- La cámara entrega **fotogramas**, no eventos ópticos continuos; un pulso de apenas 1–5 ms **puede no quedar registrado** si ocurre entre exposiciones. El algoritmo detecta los pulsos **que sí aparecen en un fotograma** y registra una sola coordenada por aparición; no puede prometer precisión temporal imposible con una cámara móvil genérica.
- `STRATEGY_KEEP_ONLY_LATEST` evita cola de fotogramas antiguos. Se analiza YUV sin pasar cada fotograma por JPEG. Se evalúa cada 2 píxeles para buscar componentes y luego se refina el centroide en un vecindario del búfer **a resolución completa** con ponderación de brillo. La precisión depende del punto óptico, muestreo y exposición; no hay garantía metrológica de píxel exacto.
- Un componente debe ser puntual/compacto, cambiar respecto del fondo y tener crominancia compatible con rojo o verde. Se emite **una sola marca por pulso continuo**, se rearma tras dos fotogramas sin candidato y se exige 120 ms entre marcas.
- CameraX agrupa la vista previa, el análisis y la foto en un `UseCaseGroup` con un `ViewPort` común. Los puntos se guardan como pares normalizados `(x,y)` orientados a la pantalla para alinear la foto y los overlays.
- La foto de referencia se toma al pulsar **Finalizar**, no en el instante de cada pulso. Por eso es obligatorio **no mover el teléfono ni la escena** hasta terminar. Cambios de enfoque/exposición, superficies muy brillantes o reflejos pueden provocar falsos positivos o no detecciones.
- No debe apuntarse un láser a personas, ojos, vehículos ni superficies reflectantes; usar un puntero de baja potencia permitido legalmente.

### Almacenamiento y privacidad

Los proyectos se guardan solo en el almacenamiento interno privado de la aplicación, bajo `filesDir/inspections/<UUID>/{photo.jpg,data.json}`. No requieren cuenta, conexión de red ni permisos de almacenamiento. Los archivos exportados se publican por MediaStore y quedan visibles en la galería / carpeta Descargas. Desinstalar la app elimina los proyectos internos si no se exportaron. No se incluyen servicios en línea.

## Verificaciones

### Prueba del algoritmo sin Android

Con Kotlin CLI instalado ejecutar `./tools/smoke-test-laser.sh`.

La prueba genera cuadros YUV sintéticos y valida: detección de un nuevo destello, ausencia de estelas al mover el punto, rearme después de dos cuadros vacíos y mapeo de coordenadas en 0/90/180/270 grados. Resultado en el entorno de autoría:

`OK: destello; anti-estela; rearmado; rotaciones 0/90/180/270`

### Pruebas imprescindibles en teléfono (no ejecutadas aquí)

1. Cámara posterior, permiso y vista estable en retrato, colocada en un trípode.
2. Puntero rojo/verde sobre fachada: pulsos aislados, desplazamientos rápidos, reflejos y luz diurna/nocturna.
3. Validar `Deshacer`, `Limpiar`, numeración, alineación de dianas en pantalla y en foto tomada.
4. Pulsar `Finalizar`, comprobar dos mitades, intentar guardar cada campo vacío y luego completo.
5. Abrir desde Guardados, tocar todos los marcadores, editar y volver a abrir para verificar persistencia.
6. Descargar imagen, exportar PDF y revisar en galerías/lectores diferentes. Probar muchos puntos y textos extensos para verificar paginación.

## Limitaciones conocidas

Sin un teléfono real de referencia no es posible garantizar captura de pulsos subfotograma, latencia de milisegundos, precisión absoluta de píxeles o comportamiento idéntico entre sensores. La app está planteada para la inspección visual; **no sustituye mediciones topográficas, técnicas ni de seguridad**. No se generó un APK firmado de publicación.
