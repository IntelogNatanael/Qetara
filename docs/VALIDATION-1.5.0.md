# Qetara 1.5.0 · código 13

Flash agrupa los mensajes y archivos por equipo. Esta versión también facilita el envío entre Android y escritorio cuando falla la búsqueda automática. Consulta los [cambios](../CHANGELOG.md) y la [guía de uso](USER_GUIDE.md).

## Fuentes y APK de Android

| Dato | Valor |
| --- | --- |
| Fuentes | [`de80088415fe1811bf5c1212a7285f233006361c`](https://github.com/IntelogNatanael/Qetara/commit/de80088415fe1811bf5c1212a7285f233006361c) |
| Árbol de Git | `af34cb92609592cf2a058518e3d3911dd39b911a` |
| Identificador | `io.github.intelognatanael.qetara` |
| Versión | 1.5.0 (13) |
| Compatibilidad | Android 7.0 (API 24) o posterior, objetivo API 36 |
| APK firmado | `Qetara-1.5.0.apk`, 3 901 847 bytes |
| SHA-256 del APK firmado | `7765f2448a553aa131cf36b048e9cacad4fa31e4b656936341a9a22d3575396f` |
| SHA-256 del APK sin firma | `45b3d412540db9bffccc67b303e182a43962d1cfc02aa3431185330af0594e2a` |
| SHA-256 del certificado | `5f5cdbfb03c1f62f7dc42aee12a5ea4a347b767ccfc268eb450ca69c98ba7a3b` |

El APK de referencia de [1.4.5 en F-Droid](https://f-droid.org/packages/io.github.intelognatanael.qetara/) coincide con el publicado en [GitHub](https://github.com/IntelogNatanael/Qetara/releases/tag/v1.4.5). Su SHA-256 es `18c686472420e45f384b1a74d7b5c540abacd5d6b2f2609d38cb1de5fb767e8f`. La 1.5.0 conserva el identificador y el certificado y sube el código de 12 a 13. Se compararon los 17 permisos declarados, las tres características de hardware, las declaraciones implícitas, los tamaños de pantalla admitidos y las arquitecturas nativas. No cambiaron.

Se verificó con `apksigner` la firma de ambos archivos para cada nivel de API del 24 al 36. El manifiesto final mantiene desactivadas las copias de seguridad y el tráfico HTTP en claro, sin marcas de depuración ni de prueba. Los dos APK exponen los mismos componentes. La actividad principal abre la aplicación y el receptor de instalación de perfiles de AndroidX requiere el permiso `android.permission.DUMP`. Los dos servicios, la actividad de Flash y los dos proveedores de contenido son internos.

## Reproducción local

1. En Windows, [el script de compilación](../scripts/build-android-release.ps1) ejecutó las 50 tareas desde un clon limpio y sin configuración de firma. Se verificó la revisión incorporada en `META-INF/version-control-info.textproto` y se conservaron los diagnósticos de R8 por separado.
2. En Ubuntu se reconstruyó el APK desde otro clon limpio, con JDK 21 y Gradle 9.1.0. La compilación de prueba con fdroidserver 2.4.5 usó un tercer árbol. Se fijó el código 13 en el commit de fuentes indicado en la tabla, con el mismo módulo y la misma tarea de Gradle que en el código 12. Se usó un repositorio local. Se omitió `Binaries` durante la compilación de prueba y se hizo la comparación de la firma por separado. La preparación de F-Droid retiró el wrapper y la configuración de firma local. Se comprobó el alcance de esos cambios antes y después de compilar.
3. Se comprobaron las reglas del escáner y se analizaron las fuentes y el APK. Pasó `fdroid build --test --stop --no-refresh --no-tarball --scan-binary io.github.intelognatanael.qetara:13`. Los tres APK sin firmar coincidieron byte a byte (3 858 920 bytes).
4. Se firmó una sola copia con Android Build Tools 36.0.0. Se comprobaron las 391 entradas originales y las tres entradas de firma de Android en `META-INF`. El APK firmado verificó con las firmas v2 y v3 y pasó `zipalign -c -P 16 4`.
5. Para cada reconstrucción se ejecutaron `apksigcopier compare --unsigned` (1.1.1) y `fdroidserver.common.verify_apks`. Tras trasladar la firma pública, las tres copias coincidieron íntegramente con el APK firmado. Esta verificación puede repetirse sin la clave privada. Consulta las [instrucciones de compilación y firma](RELEASING.md).

## Publicación en GitHub

El 17 de diciembre de 2026 a las 04:51 UTC se publicó la [versión estable](https://github.com/IntelogNatanael/Qetara/releases/tag/v1.5.0) con [Qetara-1.5.0.apk](https://github.com/IntelogNatanael/Qetara/releases/download/v1.5.0/Qetara-1.5.0.apk) y [SHA256SUMS](https://github.com/IntelogNatanael/Qetara/releases/download/v1.5.0/SHA256SUMS). La etiqueta anotada `v1.5.0` (objeto `9d3b404d7f6805bd7d30b4d616e3563231ff35a1`) apunta al commit de la tabla. Los archivos se descargaron sin iniciar sesión y coincidieron byte a byte con los originales. Se verificó la firma de la descarga y se repitió la reproducción del APK público con las tres compilaciones.

En [la rama principal](https://github.com/IntelogNatanael/Qetara/actions/runs/49974232291) y [la etiqueta](https://github.com/IntelogNatanael/Qetara/actions/runs/49978912620), los cuatro trabajos de GitHub Actions terminaron correctamente. En Android se probaron las variantes de depuración y publicación. En Ubuntu, macOS y Windows se comprobaron el protocolo, el escritorio, el empaquetado y la transferencia local.

## Detección de la actualización

Se partió de la [receta oficial](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/io.github.intelognatanael.qetara.yml) con las versiones 11 y 12. El archivo consultado tenía SHA-256 `a7d9ce351583803aebb5c49fe4406cca07f23de57d992ee6af24ecca3cf61177`. Antes de publicar se simularon las etiquetas en un clon desechable. Después de publicar se ejecutó el actualizador local con las etiquetas reales de GitHub, sin credenciales. Ambos ensayos produjeron la misma receta, con SHA-256 `f293a888c3318dea568dcacae776af7ff451579fe274878457e886c35eaf09e6`. `fdroid checkupdates --auto` añadió la versión 1.5.0 (13) con el commit de fuentes indicado arriba, conservó las dos compilaciones previas y mantuvo la clave permitida y la plantilla del binario. Pasó `fdroid lint --force-yamllint`. Se repitió el ensayo con una copia de las etiquetas publicadas y la documentación posterior a la versión. El actualizador seleccionó el mismo commit de fuentes. Una segunda ejecución sobre la receta actualizada dejó el archivo idéntico.

La [receta local](../fdroid/metadata/io.github.intelognatanael.qetara.yml) guarda una sola compilación. Su actualización se registra en un commit posterior a las fuentes para poder indicar el identificador exacto de estas. La detección, verificación y publicación de F-Droid se pueden seguir en la [receta de GitLab](https://gitlab.com/fdroid/fdroiddata/-/commits/master/metadata/io.github.intelognatanael.qetara.yml), el [monitor de compilación](https://monitor.f-droid.org/) y la [ficha pública](https://f-droid.org/packages/io.github.intelognatanael.qetara/). El ensayo local verifica la detección en un entorno aislado. La ficha pública indica qué versión puede instalarse desde F-Droid.

## Android y pruebas por Wi-Fi

Se ejecutaron las mismas 403 pruebas de Android en la JVM para cada variante, depuración y publicación. Las 64 suites de cada variante terminaron sin fallos, errores ni omisiones. Para la segunda ejecución se habilitaron las pruebas de la variante de publicación mediante un script de inicio de Gradle externo al proyecto. No se usó ese script para compilar el APK firmado.

Se compilaron el APK de depuración y el paquete de pruebas instrumentadas. Las 118 tareas terminaron y Gradle indicó que había faltado espacio para guardar tres entradas de caché durante la compilación de las pruebas instrumentadas. Se repitió el ensamblado de ambos APK desde un clon limpio con espacio suficiente. No volvieron a aparecer los errores de caché y se reprodujeron los dos SHA-256. Esta incidencia se produjo después de la verificación de las tres compilaciones del APK de publicación. El análisis estático de cada variante registró cero errores y dos advertencias. La configuración de idiomas mediante `localeConfig` se aplica desde Android 13. Las versiones anteriores siguen el idioma del sistema. En la recepción de archivos se consulta el espacio disponible mediante `usableSpace`. Lint propone tener en cuenta también el espacio de caché recuperable.

Las [pruebas de red con Android y Windows](EXPERIENCE-2026-12-16.md#repetición-con-la-ayuda-de-reposo) usaron una instalación de laboratorio con datos ficticios. La última serie de cinco pruebas por Wi-Fi pasó en `df67bc2` con el teléfono despierto. Desde ese ensayo permanecieron intactas las fuentes de Android (`app`) y las de producción del escritorio (`pc/src/main`). El protocolo incorporó un puerto de escucha opcional para las pruebas de descubrimiento. Las aplicaciones conservan el puerto predeterminado. También cambiaron la versión compartida, el entorno Java del escritorio, las pruebas y la documentación. El APK 1.5.0 firmado se verificó fuera del dispositivo.

Con [Proton Free en Windows](EXPERIENCE-2026-12-16.md#prueba-con-proton-free-en-windows), el teléfono pudo iniciar el envío al PC. El sistema denegó la conexión iniciada desde el PC. La conexión por IP también depende de la política de la red. Consulta los [pasos de diagnóstico](USER_GUIDE.md#si-usas-proton-vpn). En el OPPO se observó una interrupción después de bloquear la pantalla. La opción **Mantener la pantalla encendida** ayuda únicamente mientras se ve la sesión. Quedaron pendientes el reposo profundo sin cable y las [otras combinaciones de equipos y redes](FLASH_UX-2026-12-16.md#pruebas-de-campo-pendientes-antes-de-distribuir).

Las imágenes de Flash para la tienda proceden de la interfaz de Android en `eab3bde` con estado simulado, contactos ficticios y sin tráfico. Muestran la conversación sin búsqueda activa. Se sustituyó la primera imagen de cada idioma y se conservaron las otras tres de 1.4.5. La ficha y las novedades del código 13 están en [español](../fastlane/metadata/android/es-ES/changelogs/13.txt) e [inglés](../fastlane/metadata/android/en-US/changelogs/13.txt).

## Windows y compatibilidad con la 1.4.5

En el clon de publicación pasaron las 106 pruebas del protocolo compartido y 208 de escritorio. Otras cuatro pruebas requieren activar un emulador o equipos adicionales y se omitieron en la ejecución local. La prueba de descubrimiento usa dos puertos independientes en el mismo equipo, de modo que también funciona donde el sistema no ofrece una segunda dirección de bucle local. La prueba de recepción en Windows comprueba que ambas rutas designan el mismo archivo, incluso si una de ellas usa el nombre corto del directorio.

La recompilación final del JAR de escritorio conservó sus 236 entradas. Frente a la compilación de `6e8f4e3` solo cambió `DesktopFlashTransportKt.class`, que usa el constructor actualizado de configuración de Flash. El JAR compartido del protocolo se comprobó por separado.

Se ejecutó el portátil de Windows x64 en un entorno de prueba con carpetas aisladas. El envío y la reanudación produjeron dos copias idénticas de 2 097 409 bytes. El paquete incluye los avisos de terceros y el entorno de Java. El ejecutable carece de firma de editor de Windows. Esta versión de GitHub distribuye los binarios de Android y el código fuente de ambas aplicaciones.

El entorno de la prueba coincide con los 154 archivos de Java de la distribución. Se utilizó un lanzador de consola adicional en una copia temporal. El conjunto de 10 módulos incluye `jdk.localedata`. Los tamaños de archivo coincidieron con los del JDK de desarrollo en las seis configuraciones de idioma y región comprobadas.

- En inglés se repitieron 208 pruebas con AWT, incluidas cinco de arrastre de archivos.
- Pasaron 42 interacciones en español y 42 en inglés. Incluyen la ventana baja, la vista compacta y el intercambio por Flash.
- Se compararon 744 capturas con la compilación de `6e8f4e3`. Las 31 escenas cubren cuatro tamaños de ventana, español e inglés y texto al 100 %, 160 % y 200 %. Coincidieron directamente 708 archivos PNG. Se volvieron a generar las dos versiones en la misma carpeta para las 24 vistas del selector de archivos y las 12 vistas de Flash que diferían. Las 36 coincidieron al repetir la comparación. La comparación mide la estabilidad visual entre ambas compilaciones.
- La [prueba de compatibilidad de Flash](FLASH_SOCKET_QA.md#compatibilidad-de-flash-entre-dos-versiones) cargó por separado el protocolo de 1.4.5 y el de 1.5.0. Se completaron 20 rondas de ocho intercambios en bucle local. Se verificaron 40 mensajes de texto habituales, 40 en el límite de tamaño, 40 lotes y 40 rechazos, repartidos entre ambos sentidos. Se cotejaron 160 archivos y no quedaron archivos parciales. Esta prueba usa la conexión directa. El descubrimiento por difusión y la red física se verificaron por separado.
