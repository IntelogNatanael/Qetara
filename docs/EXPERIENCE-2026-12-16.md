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

- Pasaron 379 pruebas unitarias de Android en modo debug. Se incluyeron pruebas de búsquedas que terminan sin respuesta, de selección de destino y de borradores después de reactivar Flash.
- **Una compilación previa al último ajuste del aviso de destinatario superó 292 comprobaciones en 22 recorridos**. En cada idioma pasaron 24 de Chat y Canal en tres tamaños de texto, 7 de conexión, 10 de selección de archivos, 36 de confirmaciones y errores de Flash, 15 de conversación y edición en Flash, 30 de texto, 9 de adjuntos, 5 de idioma y 10 de apertura de archivos. Son 146 por idioma, sin sumar otro ensayo ni las pruebas de red.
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

La aplicación de escritorio utiliza el idioma del sistema. La navegación, los estados de recepción y búsqueda, los errores y los controles de sesión y de archivos siguen la misma selección de español o inglés que Flash. Los textos escritos por los participantes y los nombres de archivo se conservan. El formato de red no depende del idioma. Esta revisión se centra en la interfaz gráfica.

| Flash en inglés | Compartir en inglés |
| --- | --- |
| ![Flash y la navegación de la aplicación comparten idioma](images/pc-flash-en.png) | ![La selección y los datos de sesión aparecen en inglés](images/pc-compartir-en.png) |

### Cómo repetir el recorrido de escritorio

```powershell
.\gradlew.bat -PqetaraDesktopOnly=true "-PpreviewScenario=interactions" "-PpreviewOutput=.local/desktop-ux" :protocol:test :pc:test :pc:designPreview
```

Se superaron 183 pruebas de escritorio y 83 de protocolo. Se habilitan por separado tres pruebas con emulador y una de descubrimiento UDP en una LAN física. Los 29 recorridos de interfaz se repitieron en español e inglés. Incluyen cinco de navegación, Chat, Canal, archivos y aprobación, además de doce de Flash por cada tamaño. Para reproducir la segunda serie añade `-PpreviewLocale=en` y cambia el directorio de salida. Los recorridos envían eventos de puntero y teclado a escenas de Compose fuera de pantalla. Así se reprodujo y corrigió un fallo al pulsar Responder con el editor oculto en modo compacto. Las escenas no prueban la integración con el gestor de ventanas del sistema ni la entrega por red.

## Entre Android y escritorio

### Cuando cambia la red

La primera pregunta al buscar un equipo es si sigue accesible desde la red actual. Una búsqueda anterior puede haber dejado un nombre y una IP. Si una búsqueda completa no obtiene respuesta, Conectar conserva la selección anterior, explica qué comprobar y ofrece volver a buscar. Cancelar la búsqueda o cambiar de red mientras se realiza no basta para declarar ausente a un equipo. Una comunicación posterior con él actualiza su estado.

En Flash se puede buscar por IP aunque la red no entregue los avisos automáticos. La respuesta se presenta como una opción. Para empezar a compartir sigue haciendo falta elegir el equipo y comparar el código en ambos lados. Si la IP vuelve a pertenecer a otra activación de Flash, el borrador conserva su destinatario anterior hasta confirmar el cambio. Un nuevo intento fallido por IP retira la referencia antigua de esa dirección y puerto, salvo que haya llegado una respuesta más reciente o que la propia aplicación esté ocupada.

La prueba se hizo en Windows y un Pixel 8 virtual con Android 16. En Windows se iniciaron el receptor de sesión y el motor de Flash en la interfaz de bucle local. El emulador puede alcanzar esa interfaz mediante [la dirección especial 10.0.2.2](https://developer.android.com/studio/run/emulator-networking-address). Esta dirección solo corresponde al laboratorio. En una red doméstica se usa la IP que muestra el otro equipo.

Una aplicación de prueba separada creó una [VPN limitada a Qetara de depuración](https://developer.android.com/reference/android/net/VpnService.Builder#addAllowedApplication(java.lang.String)) en el emulador. La primera ruta de prueba dirigió al túnel el tráfico para el receptor, sin reenviarlo. En la segunda solo entraba al túnel una dirección de documentación y el receptor volvió a ser accesible. Se comprobó en Android qué ruta estaba activa. La utilidad no forma parte de Qetara.

| Flujo | VPN con el acceso al PC bloqueado | VPN con el acceso al PC permitido |
| --- | --- | --- |
| Conectar | ![Selección anterior, ayuda de VPN y opción Volver a buscar](images/interop-lan-sin-respuesta-es.png) | ![Android vuelve a encontrar Qetara Windows y permite introducir el código y el PIN](images/interop-lan-restablecida-es.png) |
| Flash | ![La búsqueda por IP indica que el PC no respondió y permite reintentar](images/interop-flash-sin-respuesta-es.png) | ![El usuario puede elegir la activación que acaba de responder](images/interop-flash-restablecido-es.png) |

Las tres comprobaciones consecutivas con una VPN de laboratorio dieron estos resultados. El envío de descubrimiento UDP se dirigió a la dirección del PC. La consulta por IP usó TCP.

| Política de la VPN | UDP | IP por TCP |
| --- | --- | --- |
| Permite el acceso al PC | Encontrado | Mismo identificador y puerto |
| Descarta la ruta al PC | Sin respuesta | Fallo, sin equipo seleccionable |
| Permite de nuevo el acceso al PC | Encontrado | Mismo identificador y puerto |

Las capturas proceden de la aplicación durante el ensayo de red. La VPN estaba activa en los dos casos. No se cambió la configuración de VPN del ordenador ni se forzó una ruta en Qetara. Siguen pendientes las pruebas en dos equipos físicos con un router Wi-Fi, con aislamiento entre clientes y con proveedores de VPN concretos.

### Buscar, leer y contestar

Al introducir una IP en Flash se puede pulsar Intro. La búsqueda termina con un resultado que se puede elegir o con ayuda para reintentar. Al volver al formulario en la misma activación se conserva la dirección. En el chat, los mensajes del mismo equipo se agrupan bajo un encabezado común. En escritorio, las columnas del editor y la conversación se alternan en ventanas pequeñas. Al cambiar entre ellas se mantiene el punto de lectura.

![Conversación de texto y archivos en una ventana amplia de Windows](images/pc-flash-intercambio-es.png)

| Elegir después de buscar | Volver al final del chat |
| --- | --- |
| ![Nombre, IP y puerto del equipo que respondió](images/pc-flash-ip-es.png) | ![Hay mensajes más recientes y se conserva la lectura anterior](images/pc-flash-volver-es.png) |

### Un intercambio real y un acuse perdido

Con la aplicación Android abierta se buscó la IP de Windows y se eligió el equipo. Se envió «Hola desde Android» y se recibió «¡Recibido en Windows! Gracias 🙂». Se compararon los códigos y se aprobaron las solicitudes en ambos extremos. En Windows se utilizó el controlador de escritorio con una interfaz de prueba. Las capturas corresponden al teléfono emulado.

| Mensaje y respuesta | Entrega sin confirmar |
| --- | --- |
| ![Intercambio de texto con Windows](images/interop-flash-respuesta-es.png) | ![Android conserva el texto y recomienda comprobar si llegó antes de repetir](images/interop-flash-acuse-es.png) |

En la segunda prueba se interrumpió la sesión del receptor tras guardar el contenido, antes de que el emisor pudiera confirmar la entrega. Este caso explica por qué no conviene volver a enviar automáticamente el texto. El receptor ya lo había recibido.

En este laboratorio, la redirección de retorno de ADB presentaba la dirección `127.0.0.1` y la salida usaba `10.0.2.2`. Para ver ambas direcciones juntas se utilizó **Ver todos**. En una red con varias interfaces, dos entradas con el mismo nombre no demuestran por sí solas que se trate del mismo equipo. Qetara mantiene separadas las combinaciones de sesión, dirección y puerto.

El [recorrido de interoperabilidad](FLASH_SOCKET_QA.md#recorrido-con-un-emulador-desechable) comprueba la búsqueda, la sesión normal, los lotes y el servicio Android de Flash. Pasó tres veces seguidas durante la revisión. Además se compiló el escritorio y el protocolo de la etiqueta `v1.4.5` por separado y se conectaron con el Android en desarrollo. Los lotes de dos archivos por dirección pasaron. Con esta configuración mixta se observaron pérdidas intermitentes de la respuesta a la búsqueda o del último acuse. En una serie de tres recorridos de texto con el escritorio publicado, dos terminaron completos. En el restante, Android solo pudo confirmar uno de sus dos envíos. Estos resultados no permiten estimar la frecuencia de ese problema en una red Wi-Fi física.

### Fiabilidad de las entregas

- Al buscar un receptor con la sesión habitual, cerrar la escritura del socket antes de leer la respuesta podía terminar la conexión demasiado pronto. Ahora ambos clientes esperan la respuesta del protocolo. Se reprodujo el fallo al conectar Windows con el receptor Android.
- Si el emisor pierde la conexión después de guardar el archivo en Windows, el receptor conserva la copia y registra la recepción una sola vez. La prueba de reintento comprueba el contenido y el número de avisos. La pérdida del acuse no implica que el emisor conozca el resultado.
- En Flash, el eco de una búsqueda propia podía ocupar el intervalo de respuesta cuando los dos equipos iniciaban la búsqueda a la vez. Se probó el orden de los dos mensajes con sockets UDP en bucle local. Se mantiene el límite de respuestas.
- Con poco espacio en el emulador, el registro de Android mostró que el sistema retiró un archivo de prueba de la caché entre la oferta y el envío. Flash ahora prepara mensajes y adjuntos en una carpeta privada excluida de las copias de seguridad. Se comprobó la limpieza al enviar, quitar y volver a adjuntar el mismo archivo. En un arranque en frío se comprobó también que desaparecieron un texto temporal y una copia preparada. El original permaneció en su lugar.
- La recepción de un mensaje y la recepción de su confirmación son dos hechos distintos. En las pruebas mixtas el escritorio 1.4.5 guardó un mensaje de 35 bytes que Android no pudo confirmar. El nuevo emisor muestra **Entrega sin confirmar** y mantiene el texto escrito después. Nunca repite el contenido automáticamente. El nuevo receptor deja que el cliente lea la respuesta antes de cerrar, con un límite de medio segundo. Las búsquedas por IP pueden repetir una vez la consulta si se interrumpe la lectura de la respuesta.
