# Experiencia de Qetara en desarrollo · 16 de diciembre de 2026

Qetara sirve para continuar una tarea entre equipos cercanos. Quien envía debe poder comprobar a quién llegará lo que ha preparado. Quien recibe debe decidir si acepta, saber qué llegó y poder encontrarlo después. El chat de sesión y Flash cubren necesidades diferentes. Flash resuelve un intercambio puntual sin cuenta y sin configurar una sesión normal.

La [comparación de versiones](FLASH_UX-2026-12-16.md) detalla qué ofrece F-Droid en 1.4.5, código 12. Los cambios de esta revisión son locales. La rama [fix/multiple-file-selection](https://github.com/IntelogNatanael/Qetara/tree/fix/multiple-file-selection) ya estaba integrada al comenzar la revisión. Se conservó la selección múltiple y se amplió la comprobación de adjuntos con nombres iguales. La [propuesta sobre Chat y Canal en PC](https://github.com/IntelogNatanael/Qetara/pull/2) también formaba parte de la base. Las diez [propuestas abiertas](https://github.com/IntelogNatanael/Qetara/pulls) consultadas correspondían a actualizaciones automáticas de dependencias. Se dejaron fuera de esta revisión.

## Android

Se usaron el archivo de [Figma de dev-UNSA](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B) y la aplicación compilada. Las referencias de Chat, Flash y consentimiento corresponden a los nodos `22:24`, `28:586` y `4:22`. Conectar y Descargas utilizan los componentes y colores del proyecto. La apariencia elegida se mantiene. Las capturas de abajo son del emulador y contienen datos de prueba.

| Al escribir una dirección propia | Al retirar un adjunto | Al leer mensajes anteriores |
| --- | --- | --- |
| ![Se reconoce una segunda IP local y se explica qué dirección usar](images/android-direccion-propia-es.png) | ![Cada nombre tiene un control para quitar solo ese archivo](images/android-revisar-adjuntos-es.png) | ![Flash ofrece volver al mensaje nuevo sin interrumpir la lectura](images/android-flash-lectura-es.png) |

| Al hacer esto | Qué debe ocurrir |
| --- | --- |
| Conectar con un PC | El acceso a Misma Wi-Fi permite continuar desde la petición de permiso de Wi-Fi Direct. La búsqueda automática se puede detener, reiniciar y sustituir sin aceptar resultados tardíos. Una dirección del propio equipo se identifica antes de conectar. |
| Introducir un código y un PIN | El formulario para un receptor manual comienza vacío. La sesión en uso se mantiene hasta aplicar los dos valores juntos. Una transferencia activa impide el cambio. Renovar conserva el borrador compatible. Para cerrar se pide confirmación. |
| Pasar de Conectar a Chat | Ver la dirección de un equipo, tener un receptor local y haber confirmado la sesión son estados distintos. Aplicar los datos de sesión permite elegir el siguiente paso. |
| Preparar un mensaje o varios adjuntos | Cada pestaña conserva su contenido. La revisión distingue cada posición incluso con nombres repetidos. Un cambio de destinatarios en Chat con contenido preparado requiere revisión antes de enviar. Aceptar el cambio nunca envía el borrador. |
| Escribir cerca del límite | El contador deja espacio para la última línea con teclado y letra grande. Pegar más de lo que cabe conserva el texto anterior y avisa. El límite del Chat se expresa en unidades UTF-16. Flash conserva su límite de 16 KiB en UTF-8. |
| Cancelar o publicar | Una respuesta tardía no reabre una tarea de mensaje cancelada. Canal distingue una publicación en el dispositivo de las confirmaciones de otros participantes. La interfaz indica si quedaron entregas pendientes, canceladas o sin confirmar. |
| Recibir y volver a abrir | Los avisos distinguen progreso, fallo y recepción. La acción de archivos recibidos abre la biblioteca aunque la aplicación ya esté abierta. Si Android no crea la copia pública automática, Qetara indica dónde quedó el original. Guardar una copia abre el selector del sistema y comprueba el destino antes de escribir. |
| Conversar en Flash | La búsqueda filtra mensajes, nombres de archivo y equipos de la vista actual. Responder comprueba la sesión, pide permiso para trasladar contenido preparado y abre el editor. Los mensajes nuevos quedan a la vista cuando se sigue el final. Al leer más arriba se conserva la posición y un botón permite ir al resultado o a la transferencia. El editor permite enviar el texto y los archivos por separado. |

Cada intercambio de Flash conserva la comparación y aprobación en ambos extremos. La aplicación mantiene hasta 20 resultados por activación en total. Para conservar conversaciones se usa Chat. No se cambió la ruta de red del sistema ni se añadieron permisos.

### Una corrección que se ve en pantalla

Los dos ejemplos muestran una ventana de prueba con el teclado abierto, texto al 200 %, tres adjuntos y un borrador de 2.000 unidades. Son dos compilaciones locales de la revisión. La segunda emplea la marca de prueba «Ágj9» al final para comprobar trazos por encima y por debajo de la línea. Las capturas se limitan a la aplicación.

| Antes de mover el contador | Con el contador junto al destinatario |
| --- | --- |
| ![El contador ocupa dos líneas y oculta lo escrito](images/android-chat-200-antes-es.png) | ![El final del mensaje y el botón de envío se ven completos](images/android-chat-200-despues-es.png) |

### Cómo repetir el recorrido móvil

Usa un emulador de pruebas desechable con API 33 o posterior, teclado virtual habilitado y espacio para los dos APK. Los escenarios usan el selector de idioma por aplicación del sistema, el portapapeles y archivos sintéticos. Las comprobaciones usan acciones de accesibilidad, eventos de teclado y funciones de prueba que registran la respuesta a cada acción. Las pruebas de interfaz no demuestran por sí solas la entrega por red.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
$serial = 'emulator-5582'
adb -s $serial install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s $serial install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
.\scripts\verify-android-ux.ps1 -Serial $serial -PullCaptures
```

Sustituye el número por el emulador que hayas reservado. El [script](../scripts/verify-android-ux.ps1) exige un emulador, comprueba el idioma y lo restablece al terminar. En `app/build/reports/ux` deja una carpeta por ejecución con un CSV y el registro de cada escenario. La opción `-PullCaptures` añade las capturas y los manifiestos que genere cada prueba. Para aislar un fallo, usa por ejemplo `-Language es -Scenario mobile-messages-ui -ChatScale '2.0'`.

### Evidencia móvil

- Pasaron 371 pruebas unitarias de Android en modo debug. Lint terminó sin errores, con las mismas dos advertencias en debug y en release. Android solo usa el selector de idioma propio de la aplicación desde API 33. Para recibir archivos se cuenta el espacio disponible sin suponer que el sistema liberará cachés de otras aplicaciones.
- El primer bloque reunió 182 comprobaciones en 16 recorridos. En cada idioma pasaron 24 de Chat y Canal, 6 de conexión, 10 de selección de archivos, 36 de confirmaciones y errores de Flash, 5 de idioma y 10 de apertura de archivos.
- El segundo bloque aportó 106 comprobaciones adicionales de Flash. En cada idioma pasaron 14 de conversación y edición, 30 de texto y 9 de adjuntos. **El total de ambos bloques es 288** sin sumar los recorridos de Chat al 200 % repetidos durante la corrección. Los bloques corresponden a compilaciones sucesivas, no a 288 pruebas independientes de red.
- Se probó un Pixel 8 virtual con Android 16, API 36. Las pruebas de Chat y Canal limitaron el espacio a 360 × 740 dp. Para el texto de 2.000 unidades se compararon los píxeles de la última línea con esa misma línea escrita sola y con la misma fuente. Se repitió la comparación después de rechazar una edición demasiado larga.
- En la actividad real se escribió la IP del propio emulador con el teclado numérico. Se vieron tanto el error como el botón desactivado. Se abrió la biblioteca mediante la acción que lleva el aviso, con la aplicación cerrada y ya abierta. Se comprobó la ruta de esa acción directamente, sin pulsar una notificación del sistema.
- Se preparó un texto de 51 bytes con acentos y un emoji en la biblioteca de prueba. Tras elegir Guardar una copia en Descargas del sistema, el archivo inicial, el recibido y la copia tenían el mismo SHA-256, `bb5b58b6f8b17f3bf2b76e5e8ffdc3488562fd93cc69ef099b7828762003aa39`. Al cancelar otra copia y volver a abrir el selector, ambos archivos conservaron su contenido.
- Los permisos, la VPN indicada en pantalla y los mensajes recibidos en los recorridos de interfaz se simulan. Quedan fuera de esa evidencia las radios de teléfonos físicos, otros proveedores de documentos y las políticas de una VPN concreta. La [lista de pruebas de campo](FLASH_UX-2026-12-16.md#pruebas-de-campo-pendientes-antes-de-distribuir) describe cómo contrastar esos casos.

## Escritorio

Revisamos las pantallas de [Flash en español](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B?node-id=28-511) e [inglés](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B?node-id=28-658), Canal (`10:5`) y consentimiento (`4:22`) de dev-UNSA. Las imágenes de esta sección se generaron con los componentes de Compose y datos de prueba. Muestran los dos tamaños de trabajo, 1160 × 800 y 800 × 620.

| Conversación de Flash | Chat de sesión |
| --- | --- |
| ![El editor y la conversación de Flash están visibles a la vez](images/pc-flash-conversacion-es.png) | ![El chat muestra a quién va dirigido y permite activar la recepción de respuestas](images/pc-chat-respuestas-es.png) |

- En Flash, el historial está junto al editor o a un clic en la ventana compacta. Se puede buscar, ver el texto completo, copiar y responder. Al cambiar de equipo con contenido pendiente, el usuario decide si desea llevarlo al otro equipo. Si mientras tanto termina un envío, se respeta lo que se haya escrito después.
- Una aprobación corresponde a una solicitud concreta. Al cambiar la solicitud se vuelve a pedir que se compare el código. En una ventana compacta se puede recorrer la lista de 128 archivos manteniendo visibles el código y las acciones, incluso al 200 %. La transferencia activa conserva su propio control de cancelación.
- En Mensajes, cada conversación tiene su borrador y su indicador de actividad pendiente de leer. La interfaz distingue entre pedir un archivo de Canal y haberlo recibido. Si la recepción está apagada, se muestra cómo activarla.
- Compartir permite revisar el lote, retirar un elemento y conservar el resto si un archivo desaparece. La barra inferior mantiene a la vista el destinatario y la acción de envío. Las búsquedas de una red o un puerto anteriores se descartan. Una búsqueda incompleta no basta para marcar un equipo como ausente.

| Comparar el código al 200 % | Cancelar un envío | Activar la recepción en Canal |
| --- | --- | --- |
| ![El código y los botones quedan accesibles](images/pc-flash-verificar-200-es.png) | ![El progreso y Cancelar quedan sobre el editor](images/pc-flash-transferencia-es.png) | ![El pie explica cómo publicar el adjunto o enviar solo el texto](images/pc-canal-recibir-es.png) |

![Antes de enviar el lote se indica el equipo y el número de archivos](images/pc-compartir-grupo-es.png)

### Cómo repetir el recorrido de escritorio

```powershell
.\gradlew.bat -PqetaraDesktopOnly=true "-PpreviewScenario=interactions" "-PpreviewOutput=.local/desktop-ux" :protocol:test :pc:test :pc:designPreview
```

Se superaron 178 pruebas de escritorio y 76 de protocolo. Se habilitan por separado dos pruebas con emulador y una de descubrimiento UDP en una LAN física. Los 21 recorridos de interfaz incluyen cinco de navegación, Chat, Canal, archivos y aprobación, además de ocho de Flash por cada tamaño. Los recorridos envían eventos de puntero y teclado a escenas de Compose fuera de pantalla. Así se reprodujo y corrigió un fallo al pulsar Responder con el editor oculto en modo compacto. Las escenas no prueban la integración con el gestor de ventanas del sistema ni la entrega por red.
