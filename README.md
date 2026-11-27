# Láser Fachadas · Android (Kotlin + CameraX)

Proyecto Android para inspecciones visuales de superficies inmóviles desde el exterior usando un puntero láser rojo o verde[cite: 13]. Se proporciona el código íntegro, recursos y archivos de construcción para generar, descargar e instalar un APK de depuración instalable[cite: 13].

## Qué incluye esta entrega

- `app/` — proyecto Android nativo en Kotlin con CameraX, visor táctil con marcadores numerados (`ImageBoardView`, `MarkerOverlayView`, `MarkerRenderer`), persistencia local de proyectos y exportación a imagen JPEG y PDF A4[cite: 3, 13].
- `.github/workflows/compilar-apk.yml` — compilación automática del APK debug con GitHub Actions y publicación como artifact descargable[cite: 4].
- `tools/smoke/` y `tools/smoke-test-laser.sh` — pruebas de humo y comprobación del detector láser[cite: 3, 13].
- `INVENTARIO.txt` y `VERIFICACION.txt` — registros de inventario y verificación del proyecto[cite: 3].

## Estado verificado del proyecto

- **Compilación Android:** el workflow de GitHub Actions **Compilar APK** compila correctamente el proyecto (`./gradlew assembleDebug`) y publica el artifact `app-debug-apk` con el APK debug instalable[cite: 10, 11].
- **Pendiente de probar:** instalación y ejecución en un dispositivo Android físico, cámara posterior en condiciones reales, detección láser en distintas luces/superficies y recorrido completo de captura, edición y exportación[cite: 13].

## Cómo descargar e instalar el APK compilado

1. Ingresar a la pestaña **Actions** del repositorio en GitHub[cite: 10, 11].
2. Abrir la ejecución exitosa más reciente de **Compilar APK** (ícono verde)[cite: 10, 11].
3. Ir hasta la sección **Artifacts** al final de la página.
4. Descargar **`app-debug-apk`** (GitHub entrega el artifact como archivo `.zip`).
5. Descomprimir el `.zip` para obtener **`app-debug.apk`**.
6. Transferir el APK al celular Android (si no se descargó directamente allí), abrirlo desde **Archivos / Descargas** y autorizar **Instalar apps desconocidas** desde ese navegador o gestor de archivos si Android lo solicita. Una vez instalado, abrir **Láser Fachadas**.

> El APK generado con `assembleDebug` es una **compilación de prueba (debug)**, no una versión firmada para publicación en Google Play[cite: 13]. La compilación correcta no sustituye las pruebas en un celular real[cite: 13].

## Cómo volver a compilar sin Android Studio

El repositorio incluye un workflow listo para construir el APK en los servidores de GitHub[cite: 4].

1. Abrir la pestaña **Actions** en GitHub[cite: 10, 11].
2. En la barra lateral izquierda, seleccionar **Compilar APK**[cite: 5].
3. Elegir **Run workflow** (o hacer un `push` a la rama `main`), mantener `main` y confirmar.
4. Esperar a que la nueva ejecución termine en verde.
5. Descargar el artifact **`app-debug-apk`** siguiendo los pasos de la sección anterior.

**Detalles técnicos de la compilación automática:**

- Sistema de construcción: GitHub Actions sobre `ubuntu-latest`.
- Java: Temurin JDK 21[cite: 7].
- Gradle: wrapper 8.13 (`./gradlew assembleDebug`)[cite: 3, 7].
- APK generado: `app/build/outputs/apk/debug/app-debug.apk`, publicado mediante `actions/upload-artifact@v4` bajo el nombre `app-debug-apk`[cite: 13].

En caso de fallo en una futura compilación, abrir la ejecución fallida, entrar al job **build**, desplegar el paso con error y revisar el log.

## Recorrido de la aplicación

1. **Inicio** → categorías «Captura láser en tiempo real» e «Imágenes / proyectos guardados»[cite: 13].
2. **Captura** → CameraX abre cámara posterior dentro de la app. El teléfono debe permanecer inmóvil. Tras 7 fotogramas de calibración, se detectan cambios cromáticos/lumínicos compactos, se produce una diana roja con centro blanco y punto rojo y se enumera debajo. «Deshacer último punto», «Limpiar todo» y «Finalizar» están disponibles en pantalla[cite: 13].
3. **Revisión** → pantalla partida 50/50: imagen marcada arriba; formulario obligatorio abajo. El nombre general, Problema, Lugar y Breve descripción de **cada** número se validan antes de guardar[cite: 13].
4. **Guardados** → lista con nombre, miniatura y cantidad de puntos; al abrir, zoom por pinza, desplazamiento y toque sobre cada marcador para consultar/editar campos. «Guardar cambios» persiste los datos[cite: 13].
5. **Exportaciones** → JPEG compuesto (base + dianas y números) en `Pictures/LaserFachadas` y PDF A4 en `Download/LaserFachadas`. El PDF usa como encabezado el nombre de la captura, la foto marcada en la mitad superior, una línea divisoria y las fichas `n: Problema`, `Lugar`, `Breve descripción` abajo. Si no entran, continúan ordenadas en páginas adicionales[cite: 13].

## Requisitos y compilación local

- Android 12 (API 31) o superior, cámara posterior y permiso de cámara[cite: 13].
- Android Studio con Android SDK Platform 36, JDK 17 o superior compatible con Gradle 8.13 (JDK 21 utilizado en la compilación automática en GitHub Actions), y acceso a Internet la primera vez para descargar el Gradle y las dependencias de AndroidX[cite: 7, 13].
- El proyecto utiliza CameraX 1.6.2, AndroidX Activity 1.11.0 y Android Gradle Plugin 8.13.2[cite: 13].

### Compilar APK en local

Abrir **esta carpeta `LaserFachadas`** como proyecto en Android Studio, esperar la sincronización y elegir **Build → Build APK(s)**. El APK de depuración se genera en:

`app/build/outputs/apk/debug/app-debug.apk`

También puede compilarse desde terminal, una vez instalado el SDK:

- Linux/macOS: `./gradlew assembleDebug`
- Windows: `gradlew.bat assembleDebug`

Para instalar desde Android Studio, conectar el teléfono, activar depuración USB e iniciar la app desde **Run**. Para instalación manual: `adb install -r app/build/outputs/apk/debug/app-debug.apk` (o transferir el APK al teléfono e instalarlo autorizando esa fuente de instalación)[cite: 13].

### Arranque de Gradle

El archivo `gradle/wrapper/gradle-wrapper.jar` incluido **no es el wrapper oficial de Gradle**: como no se pudo descargar el binario oficial en este entorno, se entrega un pequeño lanzador Java, cuyo código fuente legible está en `gradle/wrapper/GradleWrapperMain.java`. El lanzador descarga **exclusivamente Gradle 8.13** desde `services.gradle.org`, verifica el SHA-256 oficial `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`, lo descomprime en la caché de usuario y ejecuta Gradle. En un entorno con Gradle instalado, también puede reemplazarse por el wrapper oficial con `gradle wrapper --gradle-version 8.13 --distribution-type bin`[cite: 13].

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
| `export/ProjectExporter.kt` | JPEG marcado y PDF A4 multipágina con Android `PdfDocument`; guardado moderno por `MediaStore`[cite: 13]. |

### Exactitud temporal y espacial

- La cámara entrega **fotogramas**, no eventos ópticos continuos; un pulso de apenas 1–5 ms **puede no quedar registrado** si ocurre entre exposiciones. El algoritmo detecta los pulsos **que sí aparecen en un fotograma** y registra una sola coordenada por aparición; no puede prometer precisión temporal imposible con una cámara móvil genérica.
- `STRATEGY_KEEP_ONLY_LATEST` evita cola de fotogramas antiguos. Se analiza YUV sin pasar cada fotograma por JPEG. Se evalúa cada 2 píxeles para buscar componentes y luego se refina el centroide en un vecindario del búfer **a resolución completa** con ponderación de brillo. La precisión depende del punto óptico, muestreo y exposición; no hay garantía metrológica de píxel exacto.
- Un componente debe ser puntual/compacto, cambiar respecto del fondo y tener crominancia compatible con rojo o verde. Se emite **una sola marca por pulso continuo**, se rearma tras dos fotogramas sin candidato y se exige 120 ms entre marcas.
- CameraX agrupa la vista previa, el análisis y la foto en un `UseCaseGroup` con un `ViewPort` común. Los puntos se guardan como pares normalizados `(x,y)` orientados a la pantalla para alinear la foto y los overlays.
- La foto de referencia se toma al pulsar **Finalizar**, no en el instante de cada pulso. Por eso es obligatorio **no mover el teléfono ni la escena** hasta terminar. Cambios de enfoque/exposición, superficies muy brillantes o reflejos pueden provocar falsos positivos o no detecciones.
- No debe apuntarse un láser a personas, ojos, vehículos ni superficies reflectantes; usar un puntero de baja potencia permitido legalmente[cite: 13].

### Almacenamiento y privacidad

Los proyectos se guardan solo en el almacenamiento interno privado de la aplicación, bajo `filesDir/inspections/<UUID>/{photo.jpg,data.json}`. No requieren cuenta, conexión de red ni permisos de almacenamiento. Los archivos exportados se publican por MediaStore y quedan visibles en la galería / carpeta Descargas. Desinstalar la app elimina los proyectos internos si no se exportaron. No se incluyen servicios en línea[cite: 13].

## Verificaciones

### Prueba del algoritmo sin Android

Con Kotlin CLI instalado ejecutar `./tools/smoke-test-laser.sh`[cite: 13].

La prueba genera cuadros YUV sintéticos y valida: detección de un nuevo destello, ausencia de estelas al mover el punto, rearme después de dos cuadros vacíos y mapeo de coordenadas en 0/90/180/270 grados. Resultado en el entorno de autoría:[cite: 13]

`OK: destello; anti-estela; rearmado; rotaciones 0/90/180/270`[cite: 13]

### Pruebas imprescindibles en teléfono

1. Cámara posterior, permiso y vista estable en retrato, colocada en un trípode.
2. Puntero rojo/verde sobre fachada: pulsos aislados, desplazamientos rápidos, reflejos y luz diurna/nocturna.
3. Validar `Deshacer`, `Limpiar`, numeración, alineación de dianas en pantalla y en foto tomada.
4. Pulsar `Finalizar`, comprobar dos mitades, intentar guardar cada campo vacío y luego completo.
5. Abrir desde Guardados, tocar todos los marcadores, editar y volver a abrir para verificar persistencia.
6. Descargar imagen, exportar PDF y revisar en galerías/lectores diferentes. Probar muchos puntos y textos extensos para verificar paginación[cite: 13].

## Limitaciones conocidas

Sin un teléfono real de referencia no es posible garantizar captura de pulsos subfotograma, latencia de milisegundos, precisión absoluta de píxeles o comportamiento idéntico entre sensores. La app está planteada para la inspección visual; **no sustituye mediciones topográficas, técnicas ni de seguridad**. No se generó un APK firmado de publicación[cite: 13].
