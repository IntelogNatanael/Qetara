# Pruebas de interacción entre Android y escritorio

## Compatibilidad de Flash entre dos versiones

[FlashCompatibility.java](../scripts/FlashCompatibility.java) permite probar las dos direcciones durante una actualización gradual. Se ejecuta con JDK 21 y dos JAR locales del protocolo. Cada motor se carga por separado, escucha solo en la dirección de bucle local y usa un puerto efímero. La prueba no anuncia equipos por UDP, abre aplicaciones ni lee el portapapeles.

Cada ronda hace ocho intercambios. En cada dirección comprueba el descubrimiento por IP, un mensaje con espacios y saltos de línea, uno de 16 KiB con caracteres de cuatro bytes, un lote con dos nombres iguales y el rechazo de un mensaje. En el lote, uno de los archivos está vacío y el otro tiene 65.553 bytes. Se comparan ambas ofertas, los códigos antes de aceptar, el número de confirmaciones y los SHA-256 recibidos. Un rechazo tiene que terminar en ambos extremos sin guardar contenido.

Para probar las versiones publicadas 1.4.5 y 1.5.0, ejecuta desde la raíz del repositorio el ejemplo siguiente en PowerShell. Necesitas acceso a las etiquetas `v1.4.5` y `v1.5.0` y las dependencias de Gradle. Se crea un directorio temporal nuevo con dos copias del código y los resultados de prueba. Usa solo JAR de fuentes de confianza.

```powershell
$qa = Join-Path ([IO.Path]::GetTempPath()) ("qetara-compat-" + [guid]::NewGuid().ToString("N"))
$null = New-Item -ItemType Directory -Path $qa
foreach ($revision in 'v1.4.5','v1.5.0') {
    $tree = Join-Path $qa $revision
    git archive --format=zip "--output=$tree.zip" $revision
    if ($LASTEXITCODE -ne 0) { throw "Historial incompleto" }
    [IO.Compression.ZipFile]::ExtractToDirectory("$tree.zip", $tree)
    .\gradlew.bat -p $tree -PqetaraDesktopOnly=true :protocol:jar
    if ($LASTEXITCODE -ne 0) { throw "Error al compilar $revision" }
}
.\gradlew.bat -p "$qa/v1.5.0" -PqetaraDesktopOnly=true :pc:createDistributable
if ($LASTEXITCODE -ne 0) { throw "No se creó la distribución de Windows" }
$lib = Join-Path $qa 'v1.5.0/pc/build/compose/binaries/main/app/Qetara/app'
$deps = @(Get-ChildItem -LiteralPath $lib -File | Where-Object {
    $_.Name -like 'kotlin-stdlib-2.2.10-*.jar' -or $_.Name -like 'noise-java-0.0.1-*.jar'
})
if ($deps.Count -ne 2) { throw "Revisar las bibliotecas de la distribución" }
$old = Join-Path $qa 'v1.4.5/protocol/build/libs/protocol-1.4.5.jar'
$new = Join-Path $qa 'v1.5.0/protocol/build/libs/protocol-1.5.0.jar'
java --class-path ($deps.FullName -join ';') .\scripts\FlashCompatibility.java $old $new "$qa/results" 1
if ($LASTEXITCODE -ne 0) { throw "Intercambio incompleto" }
```

La última cifra indica cuántas rondas ejecutar. Para repetirlas con los mismos JAR elige una ruta de salida nueva. Las líneas `PASS` incluyen el sentido, el caso y las huellas del contenido aceptado. Los motores comparten la misma máquina. El ensayo de las interfaces, la Wi-Fi física y las restricciones de una VPN se realiza por separado.

## Recorrido con un emulador desechable

Instala las dos compilaciones de depuración de esta rama en un emulador sin datos personales. Cierra cualquier sesión de Flash en el emulador. El ordenador necesita JDK 21, el SDK de Android, `adb` en el PATH y los puertos de prueba libres. Sustituye el número del emulador por el tuyo.

```powershell
$serial = 'emulator-5582'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :pc:testClasses
adb -s $serial install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s $serial install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
.\gradlew.bat :pc:emulatorInteractions "-PqaEmulator=$serial"
```

El [ejecutor](../pc/src/test/kotlin/com/example/wifidrop/pc/EmulatorInteractions.kt) usa `--no-rebind` y retira solo las redirecciones que ha creado. Comprueba el resultado de JUnit y de la instrumentación Android tras cada recorrido. Los informes de Android se guardan en `pc/build/reports/interop`. Si una prueba falla, se interrumpe el recorrido.

| Recorrido | Comprobaciones |
| --- | --- |
| `flash-emulator-discovery` | Android envía una consulta UDP directa al alias del PC y comprueba el identificador temporal y el puerto de la respuesta. Busca al mismo equipo por TCP y verifica que sigue apareciendo una sola vez, sin iniciar transferencias. El emulador y el PC usan UDP 39895. El PC reserva un puerto TCP temporal. |
| `session-sockets` | El PC y Android usan receptores WDRP en direcciones de bucle local, credenciales efímeras y almacenes de identidad separados. La prueba entrega el texto que produce **Copiar sesión** al editor de Android por el canal de control del laboratorio. Comprueba los dos valores sin aplicarlos ni usar el portapapeles del PC. Después deniega un mensaje y un archivo, comprueba la instrucción para aprobar en el teléfono, acepta la nueva solicitud y confirma de nuevo tras el intercambio. Prueba Chat al límite de 2.000 unidades, Canal Wi-Fi, ofertas y solicitudes de archivos en ambos sentidos. Compara los archivos byte a byte y repite los mismos identificadores para detectar duplicados. |
| `flash-sockets` | Dos archivos por dirección. Comprueba una comparación de código por lote, contenido, confirmaciones y limpieza de los archivos temporales. |
| `flash-text-service-sockets` | El servicio Android y el controlador de escritorio intercambian texto. Se comprueba la edición durante el envío, el rechazo y el reintento. El servicio adjunta un documento local antes del primer mensaje, lo envía tras un rechazo de texto y comprueba el original y la limpieza de cada copia. La reactivación inmediata conserva el adjunto pendiente y su destino anterior para solicitar confirmación. Genera otra identidad, deja la conversación vacía y no selecciona ningún receptor. |

El recorrido de descubrimiento se ejecuta dos veces en la suite. Primero se comprueba que Windows conteste por UDP y TCP. En la segunda comprobación, un socket de prueba en Windows recibe el datagrama pero no responde. Android debe terminar la búsqueda sin listar equipos y luego encontrar el identificador y el puerto correctos por TCP al introducir la IP. Se conserva el registro de cada comprobación. Para ejecutar solo esta segunda parte, usa `-PqaDiscovery=manual`.

Se ejecutan cinco comprobaciones con sockets reales, dos de descubrimiento y tres de intercambio. Las decisiones de consentimiento se ejercitan con acciones de prueba. ADB redirige los puertos 39891 a 39893 para los intercambios de contenido y la prueba de texto usa también el puerto 8989. Desde el emulador, [10.0.2.2 conduce al bucle local del ordenador](https://developer.android.com/studio/run/emulator-networking-address). El recorrido de descubrimiento se ejecuta antes de crear esas redirecciones. Los avisos UDP se dirigen al alias del PC. La difusión a través de un router físico requiere una prueba en esa red.

### Aislar el efecto de una VPN de laboratorio

Para ejecutar únicamente el descubrimiento, añade `-PqaDiscovery=allowed` al comando de Gradle. Con una VPN de prueba que descarte el tráfico de Qetara hacia el alias del ordenador, usa `-PqaDiscovery=blocked`. Para simular una respuesta UDP que se pierde, mantén el acceso local permitido y usa `-PqaDiscovery=manual`. El parámetro indica el resultado esperado. La prueba no instala ni configura una VPN. Verifica la ruta en el emulador antes y después, y vuelve a ejecutar `allowed` para comprobar la recuperación.

| Ruta al PC | Consulta UDP | Conexión por IP |
| --- | --- | --- |
| Permitida | `FOUND` | `FOUND` con la misma activación |
| Permitida, con el receptor UDP en silencio | `NO_REPLY` | `FOUND` con la misma IP, puerto e identificador |
| Descartada en el túnel | `NO_REPLY` | `FAILED`, sin equipo seleccionable |

Un fallo aislado sin una prueba positiva inicial y otra de recuperación no permite atribuir el problema a la VPN.

## Prueba de lotes por separado

Esta prueba usa el controlador de lotes de escritorio, `FlashOutgoingBatch` de Android y el motor Flash real en ambos procesos. Envía dos archivos por dirección (128 KiB y 512 KiB + 31 bytes), compara un código Noise por lote en ambos equipos (dos comparaciones en total) y exige igualdad SHA-256 del contenido recibido. Solo crea archivos de prueba en carpetas temporales propias; no abre actividades ni usa descargas existentes.

Por defecto la prueba cruza sockets TCP reales mediante ADB en un emulador. El modo opcional para un teléfono físico envía los archivos directamente por la red local y usa ADB solo para el control. Ambos modos buscan los pares explícitamente por dirección/puerto; no comprueban descubrimiento UDP, el servicio Android, permisos de notificaciones ni interacción visual. En PC se comprueba que activar pide una búsqueda, que activar de nuevo es idempotente y que la acción de volver a buscar sigue disponible. Solo el modo con teléfono físico aporta evidencia de transferencia por la red local real.

## Preparación

Usar un emulador o teléfono de prueba y la aplicación con ID `io.github.intelognatanael.qetara`. La aplicación y su APK de instrumentación deben estar compilados e instalados con firmas compatibles. No instalar sobre la aplicación histórica `com.example.wifidrop`. El runner de instrumentación habitual conserva su escenario anterior si se omite el argumento `scenario`.

Preparar `JAVA_HOME`, `ANDROID_HOME` y `adb` según [HANDOFF: preparar y comprobar el entorno](HANDOFF.md#preparar-y-comprobar-el-entorno). Compilar antes de iniciar el runner, sin otro Gradle simultáneo:

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :pc:testClasses
```

Instalar los APK compatibles en el emulador de prueba y configurar en una terminal (cambiar `$qaSerial` por ese emulador):

```powershell
$qaSerial = 'emulator-5580'
adb -s $qaSerial forward --no-rebind tcp:39891 tcp:39891
adb -s $qaSerial forward --no-rebind tcp:39892 tcp:39892
adb -s $qaSerial reverse --no-rebind tcp:39893 tcp:39893
adb -s $qaSerial shell am instrument -w -r -e scenario flash-sockets io.github.intelognatanael.qetara.test/com.example.wifidrop.ReceivedFileOpenInstrumentation
```

El runner espera la conexión del test PC durante dos minutos. Mientras sigue esperando, ejecutar en otra terminal:

```powershell
$env:QETARA_FLASH_EMULATOR_QA = '1'
.\gradlew.bat :pc:test --rerun --tests com.example.wifidrop.pc.FlashEmulatorSocketTest
Remove-Item Env:QETARA_FLASH_EMULATOR_QA
```

El test se omite en ejecuciones ordinarias sin esa variable. Revisar tanto el resultado JUnit PC y sus cuatro hashes en `pc/build/test-results/test/TEST-com.example.wifidrop.pc.FlashEmulatorSocketTest.xml` como `result=PASS`, `files_received=2`, `files_sent=2` y `created_fixtures_removed=true` en la instrumentación. Un fallo o timeout no es una prueba aprobada. Los puertos 39891–39893 deben estar libres y reservarse solo para esta sesión.

Al terminar, retirar únicamente los tres reenvíos creados por esta prueba:

```powershell
adb -s $qaSerial forward --remove tcp:39891
adb -s $qaSerial forward --remove tcp:39892
adb -s $qaSerial reverse --remove tcp:39893
```

## Sesión habitual por Wi-Fi con control por USB

El recorrido `session-lan-sockets` comprueba Chat, Canal y archivos de la sesión habitual con los mismos casos de rechazo, reintento y deduplicación de `session-sockets`. Solo el control de la prueba viaja por USB. Android escucha en su IP privada en TCP 39892 y el PC en la suya en TCP 39893. La prueba intercambia credenciales temporales por el canal de control, compara el contenido en los dos sentidos y usa directorios e identidades de laboratorio. No inicia Flash ni busca otros equipos.

Usa una red local de confianza y dos direcciones IPv4 privadas en la misma subred. Comprueba que los tres puertos estén libres y que no haya otras redirecciones de pruebas. Si el firewall impide el intercambio, registra el resultado. Conserva la configuración de seguridad de los dos equipos.

Para un teléfono con la aplicación oficial, prepara un clon de prueba. Dentro de `android.buildTypes` de `app/build.gradle.kts` añade un bloque `debug` con `applicationIdSuffix = ".lab"` y `versionNameSuffix = "-lab"`. Cambia la etiqueta del manifiesto del clon a **Qetara Laboratorio** para distinguir las copias. Compila los dos APK de depuración y verifica sus identificadores y certificados antes de instalarlos. El ejemplo usa el identificador aislado `io.github.intelognatanael.qetara.lab`. Compila también `:pc:testClasses` antes de iniciar el servidor de control, que espera 90 segundos.

En la primera terminal, con el teléfono de prueba conectado, ejecuta lo siguiente.

```powershell
$qaSerial = '<serie del teléfono de prueba>'
$runner = 'io.github.intelognatanael.qetara.lab.test/com.example.wifidrop.ReceivedFileOpenInstrumentation'
adb -s $qaSerial forward --no-rebind tcp:39891 tcp:39891
if ($LASTEXITCODE -ne 0) { throw 'El puerto de control no está disponible' }
try {
    adb -s $qaSerial shell am instrument -w -r -e scenario session-lan-sockets $runner
} finally {
    adb -s $qaSerial forward --remove tcp:39891
}
```

En una segunda terminal de PowerShell sin variables previas de pruebas de sesión, especifica las dos direcciones. El cliente rechaza nombres DNS, direcciones públicas, la dirección local como destino y direcciones de red o difusión. Activar a la vez el modo de emulador y este modo detiene la prueba.

```powershell
$env:QETARA_SESSION_LAN_QA = '1'
$env:QETARA_SESSION_PC_HOST = '<IPv4 Wi-Fi de Windows>'
$env:QETARA_SESSION_ANDROID_HOST = '<IPv4 Wi-Fi de Android>'
try {
    .\gradlew.bat :pc:test --rerun --tests com.example.wifidrop.pc.SessionEmulatorSocketTest
} finally {
    Remove-Item Env:QETARA_SESSION_LAN_QA, Env:QETARA_SESSION_PC_HOST, Env:QETARA_SESSION_ANDROID_HOST
}
```

Exige `TRANSPORT LAN_TCP` en la salida de la prueba de escritorio y `transport=LAN_TCP`, `result=PASS` y `created_fixtures_removed=true` en Android. El registro de Gradle se guarda también en `pc/build/test-results/test`. El caso de bucle local continúa utilizando `session-sockets` y `QETARA_SESSION_EMULATOR_QA`, con `ADB_FORWARDED` en ambas salidas.

## Texto de Flash por Wi-Fi con control por USB

Usa una instalación aislada de pruebas, en una red local de confianza. El teléfono y el PC deben poder recibir conexiones TCP en el puerto 8989. Comprueba que ninguna otra instancia de Qetara esté recibiendo. El puerto 39891 de USB solo coordina las dos pruebas. Los mensajes y el documento de ejemplo viajan por la red local. Este recorrido utiliza el servicio Android y el controlador del escritorio. Las aprobaciones de prueba están automatizadas.

Con la instrumentación de esta revisión, en una primera terminal de PowerShell, ejecuta lo siguiente. El comando corresponde al paquete de depuración estándar. Si se ha añadido el sufijo `.lab`, usa `io.github.intelognatanael.qetara.lab.test` antes de la barra.

```powershell
$qaSerial = '<serial USB del teléfono de pruebas>'
$pcHost = '<IPv4 Wi-Fi de Windows>'
adb -s $qaSerial forward --no-rebind tcp:39891 tcp:39891
if ($LASTEXITCODE -ne 0) { throw 'El puerto de control no está libre' }
try {
    adb -s $qaSerial shell am instrument -w -r -e scenario flash-text-service-sockets -e pc-host $pcHost io.github.intelognatanael.qetara.test/com.example.wifidrop.ReceivedFileOpenInstrumentation
} finally {
    adb -s $qaSerial forward --remove tcp:39891
}
```

En una segunda terminal, inicia la prueba de Windows mientras Android espera al cliente.

```powershell
$env:QETARA_FLASH_TEXT_EMULATOR_QA = '1'
$env:QETARA_FLASH_ANDROID_HOST = '<IPv4 Wi-Fi del teléfono>'
try {
    .\gradlew.bat :pc:test --rerun --tests com.example.wifidrop.pc.FlashTextEmulatorSocketTest
} finally {
    Remove-Item Env:QETARA_FLASH_TEXT_EMULATOR_QA, Env:QETARA_FLASH_ANDROID_HOST
}
```

- Comprueba en el XML de Windows que la prueba se ejecutó sin omisiones ni fallos y que aparece `TRANSPORT LAN_TCP`. Se comparan el contenido exacto en ambos sentidos, el borrador tras el rechazo y el archivo adjunto.
- Exige en Android `texts_received=1`, `texts_delivered=2`, `texts_refused=1`, `attachment_confirmed_and_cleaned=true`, `created_received_files_removed=true`, `process_state_restored=true`, `result=PASS` e `INSTRUMENTATION_CODE: -1`.
- Si el cliente se detiene a mitad del intercambio, envía `ABORT` por el canal de control cuando es posible. Un cierre parcial, incluso si se liberan los recursos, cuenta como fallo. Para comparar con la pantalla apagada, registra el estado de energía antes y después de la prueba y deja los ajustes de batería sin cambios. La pantalla apagada por sí sola no demuestra que Android haya entrado en reposo profundo.

## Flash por Wi-Fi con control por USB

Usar las IPv4 locales actuales del teléfono y del PC. En este modo solo se reenvía el puerto de control 39891: no crear el forward 39892 ni el reverse 39893 del escenario de emulador. El motor escucha temporalmente en las interfaces locales: TCP 39892 en Android y TCP 39893 en PC. Comprobar que esos puertos estén libres y accesibles entre ambos equipos; si la red o el firewall bloquean la conexión, registrar ese obstáculo sin desactivar el firewall ni cambiar políticas globales.

Con los APK compatibles ya instalados, iniciar el runner en la primera terminal:

```powershell
$qaSerial = '<serial USB del teléfono>'
$pcHost = '<IPv4 Wi-Fi del PC>'
adb -s $qaSerial forward --no-rebind tcp:39891 tcp:39891
adb -s $qaSerial shell am instrument -w -r -e scenario flash-sockets -e pc-host $pcHost io.github.intelognatanael.qetara.test/com.example.wifidrop.ReceivedFileOpenInstrumentation
```

En la segunda terminal, antes de que expire la espera de dos minutos:

```powershell
$env:QETARA_FLASH_EMULATOR_QA = '1'
$env:QETARA_FLASH_ANDROID_HOST = '<IPv4 Wi-Fi del teléfono>'
.\gradlew.bat :pc:test --rerun --tests com.example.wifidrop.pc.FlashEmulatorSocketTest
Remove-Item Env:QETARA_FLASH_ANDROID_HOST
Remove-Item Env:QETARA_FLASH_EMULATOR_QA
```

Para repetir el recorrido con un archivo vacío, inicia una nueva instrumentación y establece `$env:QETARA_FLASH_EMPTY_FILE_QA = '1'` antes de ejecutar la tarea de Windows. Al finalizar elimina esa variable con `Remove-Item Env:QETARA_FLASH_EMPTY_FILE_QA`. El primer archivo de Windows debe tener cero bytes y SHA-256 `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855`. Comprueba también el segundo archivo y la respuesta en el sentido contrario. La prueba exige los cuatro hashes, dos autorizaciones de lote independientes y el mensaje `PASS zero-byte file verified before the second item`.

La variable de activación conserva su nombre histórico también para el teléfono. Exigir los mismos hashes y resultados del escenario anterior, además de `TRANSPORT LAN_TCP` en Windows y `LAN TCP payload` en Android. Al terminar, quitar únicamente el reenvío de control creado para esta sesión.

```powershell
adb -s $qaSerial forward --remove tcp:39891
```
