# Qetara

Comparte archivos y mensajes entre tus dispositivos, sin cuentas.

Qetara conecta Android y PC por tu red local. Entre dispositivos Android también admite Wi-Fi Direct. El código está disponible bajo la [licencia MIT](LICENSE).

Descarga Android desde [F-Droid](https://f-droid.org/packages/io.github.intelognatanael.qetara/) o desde [la última entrega en GitHub](https://github.com/IntelogNatanael/Qetara/releases/latest). Las entregas incluyen el APK firmado y sus sumas SHA-256; cada etiqueta identifica sus fuentes. El [informe de validación](https://github.com/IntelogNatanael/Qetara/blob/main/docs/VALIDATION-1.4.5.md) distingue las pruebas de cada candidata y el cierre de publicación. Consulta también [la receta y el estado de F-Droid](https://github.com/IntelogNatanael/Qetara/blob/main/fdroid/README.md).

Las fuentes de desarrollo incluyen la [candidata de Flash en inglés y español](docs/FLASH_UX_BILINGUAL-2026-11-21.md),
identificada por el commit `2f8d114584ea005d0ef29b111bb268f1fd9a2856`:
arrastre de archivos en PC, acciones de envío según el contenido, eliminación
individual de adjuntos y compositor compacto. Esta candidata conserva la versión
interna 1.4.5; se distingue por su commit y los hashes de sus artefactos. No sustituye
la entrega Android estable `v1.4.5` ni su APK en F-Droid.

La [revisión de uso de diciembre](docs/EXPERIENCE-2026-12-16.md) recoge los cambios posteriores, los recorridos probados y sus límites. El [estado de distribución](docs/FLASH_UX-2026-12-16.md) compara el paquete disponible en F-Droid con GitLab y GitHub.

## Empezar

1. Abre Qetara en ambos dispositivos y conéctalos a la misma red Wi-Fi.
2. En el equipo que recibirá, prepara una sesión y deja el receptor activo.
3. En el equipo que envía, elige el destino y usa el código y PIN de esa sesión.
4. Elige uno o varios archivos y envíalos. Comprueba la confirmación antes de cerrar la aplicación.

En Android puedes compartir hacia Qetara desde otras aplicaciones. Si tu red impide que los dispositivos se vean, usa la dirección local del receptor o, entre Android, Wi-Fi Direct.

Consulta la [guía de uso](docs/USER_GUIDE.md) para conectar equipos, recuperar un envío y encontrar los archivos recibidos.

### Compartir con Flash

**Flash es opcional y empieza apagado.** Actívalo en ambos equipos para compartir texto y archivos por la red local sin escribir un código de sesión o PIN. Elige el receptor y escribe, pega texto o adjunta archivos. Texto y archivos se envían por separado. Compara la verificación de ambas pantallas y acepta una vez en cada dispositivo para cada mensaje o lote. Los archivos se transfieren en orden y conservan resultados individuales. Puedes copiar el texto enviado o recibido, seguir el progreso, cancelar y abrir los archivos. La activación termina a los 30 minutos o cuando la desactives.

Flash tiene una sesión temporal independiente; la conexión habitual, los mensajes y los controles avanzados siguen disponibles. Consulta [la guía de Flash](docs/FLASH.md), incluidos los pasos cuando la red impide descubrir equipos.

## Qué incluye

- **Android:** conexión por LAN y Wi-Fi Direct, compartir desde otras apps, mensajes directos, canal Wi-Fi y biblioteca de descargas.
- **PC:** aplicación de escritorio Compose y modo de línea de comandos, con envío, recepción y mensajes en red local.
- **Protocolo compartido:** validación de las transferencias y contrato WDRP utilizado por ambas aplicaciones.

Los archivos viajan directamente entre los dispositivos. El descubrimiento local anuncia información necesaria para encontrarlos; consulta [privacidad](docs/PRIVACY.md) y [seguridad](SECURITY.md).

## Compilar

Necesitas JDK 17 o superior (JDK 21 usado para esta entrega). Android requiere el SDK con plataforma 36; el modo de compilación exclusivo de PC no requiere ese SDK. El wrapper incluido usa Gradle 9.1.0 y comprueba su descarga con SHA-256.

En Windows:

```powershell
.\scripts\verify.ps1
.\gradlew.bat :pc:run
```

En macOS o Linux:

```sh
./gradlew :protocol:test :pc:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :pc:run
```

Para compilar solamente PC usa `./gradlew -PqetaraDesktopOnly=true :pc:run` o, en Windows, `.\scripts\verify.ps1 -DesktopOnly`.

Configura la variable de entorno ANDROID_HOME con la ubicación de tu SDK, o crea local.properties a partir de local.properties.example. La primera compilación descarga dependencias. Con caché completa puedes usar --offline.

Para crear los paquetes de distribución, consulta [la guía de publicación](docs/RELEASING.md). El empaquetado de PC incluye el runtime de Java; cada instalador se genera en su propio sistema operativo.

## Contribuir

Las mejoras deben hacer más sencilla una tarea real y mantener los datos del usuario a salvo. Lee [CONTRIBUTING.md](CONTRIBUTING.md), la [arquitectura](ARCHITECTURE.md) y los [principios de experiencia](docs/EXPERIENCE.md).

Para continuar el desarrollo, consulta la [guía de traspaso](docs/HANDOFF.md).

Para problemas de seguridad, sigue [SECURITY.md](SECURITY.md). Los recursos y dependencias de terceros conservan sus propias licencias: [avisos de terceros](THIRD_PARTY_NOTICES.md).
