# Pruebas de interacción entre Android y escritorio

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

Los cuatro recorridos usan sockets reales. Las decisiones de consentimiento se ejercitan con acciones de prueba. ADB redirige los puertos 39891 a 39893 para los intercambios de contenido y la prueba de texto usa también el puerto 8989. Desde el emulador, [10.0.2.2 conduce al bucle local del ordenador](https://developer.android.com/studio/run/emulator-networking-address). El recorrido de descubrimiento se ejecuta antes de crear esas redirecciones. Los avisos UDP se dirigen al alias del PC. La difusión a través de un router físico requiere una prueba en esa red.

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

## Teléfono físico en la misma Wi-Fi: archivos por LAN, control por USB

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

La variable de activación conserva su nombre histórico también para el teléfono. Exigir las mismas comprobaciones de hashes y resultados del escenario anterior, además de `TRANSPORT LAN_TCP` en JUnit PC y `LAN TCP payload` en la instrumentación. Al terminar, quitar únicamente el forward de control creado para esta sesión:

```powershell
adb -s $qaSerial forward --remove tcp:39891
```
