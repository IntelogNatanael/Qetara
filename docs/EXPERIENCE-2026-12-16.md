# Experiencia de Qetara en desarrollo · 16 de diciembre de 2026

Este informe describe las revisiones de desarrollo y las pruebas de campo realizadas ese día. Para identificar el APK firmado y los resultados del escritorio con la configuración final, consulta la [validación de 1.5.0](VALIDATION-1.5.0.md).

Qetara sirve para continuar una tarea entre equipos cercanos. Quien envía debe poder comprobar a quién llegará lo que ha preparado. Quien recibe debe decidir si acepta, saber qué llegó y poder encontrarlo después. El chat de sesión y Flash cubren necesidades diferentes. Flash resuelve un intercambio puntual sin cuenta y sin configurar una sesión normal.

La [comparación de versiones](FLASH_UX-2026-12-16.md) detalla qué ofrece F-Droid en 1.4.5, código 12. En el momento de las pruebas, estos cambios eran locales. La rama [fix/multiple-file-selection](https://github.com/IntelogNatanael/Qetara/tree/fix/multiple-file-selection) ya estaba integrada al comenzar la revisión. Se conservó la selección múltiple y se amplió la comprobación de adjuntos con nombres iguales. La [propuesta sobre Chat y Canal en PC](https://github.com/IntelogNatanael/Qetara/pull/2) también formaba parte de la base. Las diez [propuestas abiertas](https://github.com/IntelogNatanael/Qetara/pulls) consultadas correspondían a actualizaciones automáticas de dependencias. Se dejaron fuera de esta revisión. En la consulta del 16 de diciembre, [GitHub](https://github.com/IntelogNatanael/Qetara) no mostraba incidencias abiertas ni bifurcaciones públicas.

## Qué revisar primero

- Para probar el flujo, sigue la [guía de uso](USER_GUIDE.md) y el ejemplo de [una misma conversación en dos pantallas](#un-mismo-chat-en-las-dos-pantallas). En Flash cada mensaje o lote requiere comparar el código y aprobar en ambos equipos. Chat mantiene una sesión para intercambios continuos.
- Para comprobar la [opción de pantalla encendida y el tamaño del texto](#pantalla-encendida-y-letra-grande-en-el-oppo), abre los detalles de Flash en Android. Revisa también el [aviso de Windows y la prueba conjunta](#repetición-con-la-ayuda-de-reposo).
- Para diagnosticar un equipo ausente, compara los resultados [con y sin Proton Free en el PC](#prueba-con-proton-free-en-windows). La búsqueda por IP funcionó en un sentido mientras que Windows denegó el otro. La ayuda de la app permite probar desde el otro extremo.
- Para evaluar una publicación, revisa las [comprobaciones en el OPPO](#comprobación-de-la-interfaz-en-un-teléfono-físico), las [pruebas de escritorio](#cómo-repetir-el-recorrido-de-escritorio), la [prueba de Chat y Canal por Wi-Fi](#probar-chat-y-canal-por-wi-fi), las [reconstrucciones del APK](#código-para-la-prueba-conjunta) y las [pruebas de campo pendientes](FLASH_UX-2026-12-16.md#pruebas-de-campo-pendientes-antes-de-distribuir).

## Android

Se usaron el archivo de [Figma de dev-UNSA](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B) y la aplicación compilada. Las referencias de Chat, Flash y consentimiento corresponden a los nodos `22:24`, `28:586` y `4:22`. Conectar y Descargas utilizan los componentes y colores del proyecto. La apariencia elegida se mantiene. Las capturas de abajo son del emulador y contienen datos de prueba.

| Al escribir una dirección propia | Al retirar un adjunto | Al leer mensajes anteriores |
| --- | --- | --- |
| ![Se reconoce una segunda IP local y se explica qué dirección usar](images/android-direccion-propia-es.png) | ![Cada nombre tiene un control para quitar solo ese archivo](images/android-revisar-adjuntos-es.png) | ![Flash ofrece volver al mensaje nuevo sin interrumpir la lectura](images/android-flash-lectura-es.png) |

| Al hacer esto | Qué debe ocurrir |
| --- | --- |
| Conectar con un PC | El acceso a Misma Wi-Fi permite continuar desde la petición de permiso de Wi-Fi Direct. La búsqueda automática se puede detener, reiniciar y sustituir sin aceptar resultados tardíos. Una dirección del propio equipo se identifica antes de conectar. |
| Introducir un código y un PIN | El formulario para un receptor manual comienza vacío. La sesión en uso se mantiene hasta aplicar los dos valores juntos. Una transferencia activa impide el cambio. Renovar conserva el borrador compatible. Para cerrar se pide confirmación. |
| Pasar de Conectar a Chat | Pedir el código y el PIN del PC o esperar la aprobación de otro Android son pasos normales. Aplicar los datos prepara la sesión local. La confirmación de entrega corresponde al receptor. |
| Leer el chat de sesión | El encabezado identifica el destino del próximo envío y permite cambiar de equipo. Si dos nombres coinciden, se muestra la IP. Un anuncio nuevo no desplaza a otro equipo de la lista por superar el antiguo límite de ocho entradas LAN. El estado de la burbuja sustituye los avisos de envío en la misma vista. Las respuestas se muestran al final y el lector puede volver desde el historial con el contador de mensajes nuevos. |
| Borrar el historial | El diálogo distingue entre todos los chats directos y el canal Wi-Fi. Se conservan los nuevos mensajes recibidos mientras se confirma o se ofrece deshacer. La cancelación solo alcanza al envío afectado. |
| Preparar un mensaje o varios adjuntos | Cada pestaña conserva su contenido. La revisión distingue cada posición incluso con nombres repetidos. Un cambio de destinatarios en Chat con contenido preparado requiere revisión antes de enviar. Aceptar el cambio nunca envía el borrador. |
| Escribir cerca del límite | El contador deja espacio para la última línea con teclado y letra grande. Pegar más de lo que cabe conserva el texto anterior y avisa. El límite del Chat se expresa en unidades UTF-16. Flash conserva su límite de 16 KiB en UTF-8. |
| Cancelar o publicar | Una respuesta tardía no reabre una tarea de mensaje cancelada. Canal distingue una publicación en el dispositivo de las confirmaciones de otros participantes. La interfaz indica si quedaron entregas pendientes, canceladas o sin confirmar. |
| Recibir y volver a abrir | Los avisos distinguen progreso, fallo y recepción. La acción de archivos recibidos abre la biblioteca aunque la aplicación ya esté abierta. Si Android no crea la copia pública automática, Qetara indica dónde quedó el original. Guardar una copia abre el selector del sistema y comprueba el destino antes de escribir. |
| Conversar en Flash | La búsqueda filtra mensajes, nombres de archivo y equipos de la vista actual. Responder comprueba la sesión, pide permiso para trasladar contenido preparado y abre el editor. Los mensajes nuevos quedan a la vista cuando se sigue el final. Al leer más arriba se conserva la posición y un botón permite ir al resultado o a la transferencia. El editor permite enviar el texto y los archivos por separado. |

Cada intercambio de Flash conserva la comparación y aprobación en ambos extremos. La aplicación mantiene hasta 20 resultados por activación en total. Para conservar conversaciones se usa Chat. No se cambió la ruta de red del sistema ni se añadieron permisos.

### Flash con el tema oscuro

La elección de apariencia del usuario se conserva. En este emulador Qetara seguía la apariencia del sistema. Con el tema oscuro pasaron otras 65 comprobaciones en español. Se repitieron las pruebas de conexión, conversación de Flash, texto y adjuntos. Se comprobó la restauración del tema al terminar. El tercer ejemplo muestra un error de búsqueda simulado y la ayuda para una VPN activa.

| Conversación por equipo | Archivo y mensaje al 200 % | Dirección sin respuesta |
| --- | --- | --- |
| ![Conversación con tres mensajes, un equipo seleccionado y el editor](images/android-flash-oscuro-es.png) | ![Revisar el adjunto y elegir entre enviar el archivo o el mensaje](images/android-flash-adjunto-oscuro-es.png) | ![La dirección sigue disponible para reintentar y se explica el acceso a la red local](images/android-flash-vpn-oscuro-es.png) |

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

Sustituye el número por el emulador que hayas reservado. El [script](../scripts/verify-android-ux.ps1) exige un emulador, comprueba el idioma y lo restablece al terminar. En `app/build/reports/ux` deja una carpeta por ejecución con un CSV y el registro de cada escenario. La opción `-PullCaptures` añade las capturas y los manifiestos que genere cada prueba. Si se pierde la conexión con el emulador, se conserva el resumen parcial. Solo cuentan como superados los recorridos con un resultado positivo, un número de comprobaciones mayor que cero y el código final correcto de Android. Para aislar un fallo, usa por ejemplo `-Language es -Scenario mobile-messages-ui -ChatScale '2.0'`.

### Evidencia móvil

- En la primera fase pasaron 393 pruebas unitarias de Android en modo debug. Se comprobaron, entre otros casos, la búsqueda sin respuesta, la conservación del borrador al reactivar Flash y la cancelación de una tarea sin interrumpir el envío de otro mensaje.
- El análisis Lint de las variantes `debug` y `release` terminó con cero errores y dos advertencias en cada caso. El selector de idioma por aplicación usa `localeConfig` desde API 33. La recepción comprueba el espacio libre actual. Lint sugiere considerar también el espacio recuperable de la caché. La compilación sin firma mantiene el mínimo API 24, el objetivo API 36 y las 17 declaraciones de permisos del APK de F-Droid. Se comprobó la alineación con `zipalign -c -P 16 4`.
- **El APK de depuración del clon limpio `2497c8c` superó 300 comprobaciones en 22 recorridos**. En cada idioma pasaron 24 de Chat y Canal en tres tamaños de texto, 10 de conexión, 10 de selección de archivos, 36 de confirmaciones y errores de Flash, 15 de conversación y edición en Flash, 31 de texto, 9 de adjuntos, 5 de idioma y 10 de apertura de archivos. Son 150 por idioma, sin sumar repeticiones ni pruebas de red. Se comprobó que al terminar se restaurara el idioma original de la prueba.
- Durante una ejecución, el hilo de instrumentación leyó los recursos antes de que terminara de arrancar la aplicación. Se añadió una espera del hilo principal al inicio de las pruebas. Los doce arranques siguientes en español y los doce en inglés superaron las cinco comprobaciones de idioma. En el escenario de letra grande se solicitaban medidas de los caracteres cuando la etiqueta era visible pero el sistema aún no proporcionaba los datos. La prueba espera esos datos y sigue exigiendo la visibilidad de cada carácter del final del nombre.
- Se probó un Pixel 8 virtual con Android 16, API 36. Las pruebas de Chat y Canal limitaron el espacio a 360 × 740 dp. Para el texto de 2.000 unidades se compararon los píxeles de la última línea con esa misma línea escrita sola y con la misma fuente. Se repitió la comparación después de rechazar una edición demasiado larga.
- En la actividad real se escribió la IP del propio emulador con el teclado numérico. Se vieron tanto el error como el botón desactivado. Se abrió la biblioteca mediante la acción que lleva el aviso, con la aplicación cerrada y ya abierta. Se comprobó la ruta de esa acción directamente, sin pulsar una notificación del sistema.
- Se preparó un texto de 51 bytes con acentos y un emoji en la biblioteca de prueba. Tras elegir Guardar una copia en Descargas del sistema, el archivo inicial, el recibido y la copia tenían el mismo SHA-256, `bb5b58b6f8b17f3bf2b76e5e8ffdc3488562fd93cc69ef099b7828762003aa39`. Al cancelar otra copia y volver a abrir el selector, ambos archivos conservaron su contenido.
- Los permisos, la VPN y el contenido de los recorridos de interfaz se simulan. La [prueba con Proton Free en Windows](#prueba-con-proton-free-en-windows) utilizó dos equipos reales. La [lista de pruebas de campo](FLASH_UX-2026-12-16.md#pruebas-de-campo-pendientes-antes-de-distribuir) identifica las combinaciones aún pendientes.

### Comprobación de la interfaz en un teléfono físico

En un OPPO con Android 16, tema oscuro y teclado del sistema, se ejecutaron 12 recorridos en `ff21075`, `cb4fbee` y `eab3bde`. En cada revisión pasaron 128 comprobaciones. En `eab3bde` se registraron 226 capturas y 636 comprobaciones adicionales de elementos, dimensiones y texto. La instrumentación usó el identificador aislado de laboratorio y datos sintéticos. El tamaño de letra se cambió dentro de la actividad de prueba. Estas comprobaciones no transfirieron datos ni reemplazaron el portapapeles del teléfono. Los resultados por Wi-Fi se describen por separado.

| Recorrido | Español | Inglés | Qué se comprobó |
| --- | --- | --- | --- |
| Chat y Canal | 36 | 36 | Teclado al 100 %, 160 % y 200 %, confirmación de sesión, búsqueda entre más de ocho equipos, adjuntos, límite de texto y lectura con respuestas nuevas. |
| Conversación de Flash | 9 | 9 | Orden, búsqueda, respuesta, dos equipos con el mismo nombre y búsqueda por dirección tras una denegación local. |
| Archivos de Flash | 9 | 9 | Selección, retirada individual, envío disponible y bloqueo durante la transferencia. |
| Compartir | 10 | 10 | Uno, tres y cinco archivos en tres tamaños de letra. Revisión de nombres largos y retirada de elementos repetidos. |

| Últimas respuestas en Flash | Leer el chat sin saltos | Filtrar por IP con letra al 200 % |
| --- | --- | --- |
| ![Burbujas de Flash y destino del próximo envío](images/android-flash-chat-fisico-es.png) | ![Lectura con dos mensajes nuevos y el borrador intacto](images/android-chat-nuevos-es.png) | ![Equipo encontrado por dirección con el teclado abierto](images/android-chat-filtro-200-es.png) |

En la primera revisión del teléfono, una tarjeta de inicio quedaba cortada por el editor con el teclado abierto. En `cb4fbee`, con la letra al 200 %, la tercera línea de un borrador corto quedaba a medio mostrar. En `eab3bde` el editor puede crecer cuando el historial está vacío. Con el teclado abierto y letra grande, **Revisar sesión** abre Conectar. La [captura del OPPO](images/android-chat-revisar-200-es.png) permite comprobar que se leen las tres líneas y que Enviar sigue desactivado. Al confirmar se envió el texto original, incluidos los saltos de línea. El selector se puede filtrar por nombre o dirección. También se comprobó que **Guardar nombre** en Flash conserva el alias al salir y volver a entrar.

### Pantalla encendida y letra grande en el OPPO

En Flash, abre **Detalles → Mantener la pantalla encendida**. Solo afecta a la activación actual y empieza desactivada. La pantalla puede seguir mostrando el chat si alguien se acerca y aumenta el consumo de batería. Se puede bloquear el teléfono a mano. Con la actividad en segundo plano, Android puede volver a apagar la pantalla. Qetara usa [la opción de la ventana visible](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on) y mantiene los mismos permisos.

| Detalles al 100 % | Detalles al 200 % |
| --- | --- |
| ![El interruptor de pantalla encendida en los detalles de Flash](images/android-flash-pantalla-es.png) | ![El interruptor, el título y los dos botones de Flash ampliados](images/android-flash-pantalla-200-es.png) |

Al comparar las primeras capturas al 100 % y al 200 % se vio que el contenido detrás del diálogo se ampliaba, pero su título conservaba el tamaño original. El diálogo se presenta en una ventana propia. Desde `7704eef`, los 21 diálogos de Android que usan [este componente](../app/src/main/java/com/example/wifidrop/QetaraAlertDialog.kt) reciben la escala de lectura de la aplicación. La prueba del OPPO midió el título de **Flash activo** en las dos escalas y exigió que su altura aumentara más de un 20 %. También comprobó un área táctil de al menos 48 dp de alto al 100 %, que la opción siguiera activa al cerrar Detalles, que se pudiera apagar, que se liberara al detener Flash y que otra activación empezara con la opción desactivada.

Con ese código se completaron 13 comprobaciones en español y 13 en inglés. Se usaron conversaciones ficticias, el idioma por aplicación y una copia de laboratorio. El idioma anterior de esa copia se restableció al terminar. La prueba no modificó el portapapeles ni la escala del sistema. Se probó el comportamiento de la opción con la pantalla despierta. [El ensayo de bloqueo](#el-oppo-con-la-pantalla-bloqueada) midió la respuesta por Wi-Fi por separado. La opción no garantiza conectividad con el móvil bloqueado.

Para repetir el recorrido en un emulador preparado como se indicó arriba, ejecuta `.\scripts\verify-android-ux.ps1 -Serial $serial -Scenario flash-conversation-ui -PullCaptures`. Comprueba en ambos manifiestos que `font_scales` incluye 1 y 2 y que aparece `dialog_text_grows_with_the_parent_reading_scale`.

## Escritorio

Revisamos las pantallas de [Flash en español](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B?node-id=28-511) e [inglés](https://www.figma.com/design/KRV4r4m1p1fSOFZOHOMV0B?node-id=28-658), Canal (`10:5`) y consentimiento (`4:22`) de dev-UNSA. Las imágenes de esta sección se generaron con los componentes de Compose y datos de prueba. Incluyen las ventanas de 1160 × 800 y 800 × 620, además de las pruebas con poca altura.

| Conversación de Flash | Chat de sesión |
| --- | --- |
| ![El editor y la conversación de Flash están visibles a la vez](images/pc-flash-conversacion-es.png) | ![El chat muestra a quién va dirigido y permite activar la recepción de respuestas](images/pc-chat-respuestas-es.png) |

- Al entrar en Flash se muestran el nombre visible y la carpeta de recepción. El nombre que se anuncia se mantiene durante la activación. Si se cambia en Ajustes, el nuevo nombre se usa en la siguiente activación. Si no hay equipos, **Buscar equipos** y **Buscar por IP** aparecen junto al editor. Escribir una dirección no inicia la conexión. Al pulsar Intro se busca una vez. El usuario elige el equipo.
- En Flash, el historial está junto al editor o a un clic en la ventana compacta. Se puede buscar, ver el texto completo, copiar y responder. Al cambiar de equipo con contenido pendiente, el usuario decide si desea llevarlo al otro equipo. Si mientras tanto termina un envío, se respeta lo que se haya escrito después.
- Una aprobación corresponde a una solicitud concreta. Al cambiar la solicitud se vuelve a pedir que se compare el código. En una ventana compacta se puede recorrer la lista de 128 archivos manteniendo visibles el código y las acciones, incluso al 200 %. La transferencia activa conserva su propio control de cancelación.
- En Mensajes, cada conversación tiene su borrador y su indicador de actividad pendiente de leer. La interfaz distingue entre pedir un archivo de Canal y haberlo recibido. Si la recepción está apagada, se muestra cómo activarla.
- La sesión activa permite leer los datos para introducirlos en el otro equipo. El PIN vuelve a ocultarse al cambiar la sesión o perder el foco de la ventana.
- Al buscar equipos Windows excluye los adaptadores reconocidos como VPN o virtuales. Este criterio se aplica al crear la lista de direcciones de la sesión habitual y al anunciar Flash. La ruta de cada conexión sigue dependiendo de Windows. La búsqueda por IP permanece disponible. Al detectar un cambio de red, tanto la actualización manual como la automática retiran el estado de disponibilidad de la red anterior. Los mensajes y borradores se conservan.
- Compartir permite revisar el lote, retirar un elemento y conservar el resto si un archivo desaparece. La barra inferior mantiene a la vista el destinatario y la acción de envío. Las búsquedas de una red o un puerto anteriores se descartan. Una búsqueda incompleta no basta para marcar un equipo como ausente.

| Comparar el código al 200 % | Cancelar un envío | Activar la recepción en Canal |
| --- | --- | --- |
| ![El código y los botones quedan accesibles](images/pc-flash-verificar-200-es.png) | ![El progreso y Cancelar quedan sobre el editor](images/pc-flash-transferencia-es.png) | ![El pie explica cómo publicar el adjunto o enviar solo el texto](images/pc-canal-recibir-es.png) |

![Antes de enviar el lote se indica el equipo y el número de archivos](images/pc-compartir-grupo-es.png)

La aplicación de escritorio utiliza el idioma del sistema. La navegación, los estados de recepción y búsqueda, los errores y los controles de sesión y de archivos siguen la misma selección de español o inglés que Flash. Los textos escritos por los participantes y los nombres de archivo se conservan. El formato de red no depende del idioma. Esta revisión se centra en la interfaz gráfica.

| Flash en inglés | Compartir en inglés |
| --- | --- |
| ![Flash y la navegación de la aplicación comparten idioma](images/pc-flash-en.png) | ![La selección y los datos de sesión aparecen en inglés](images/pc-compartir-en.png) |

### Cambiar el nombre sin perder el final

Al insertar texto al principio de un nombre completo, el campo de Windows podía cortar la última parte. En Android ocurría lo mismo al editar un apodo. La revisión `df67bc2` conserva el valor anterior si el cambio no cabe. El editor de apodos permite desplazarse con letra grande y teclado abierto. En ambos clientes se comprueba el límite al guardar y al rellenar los datos del próximo envío.

En el ensayo de escritorio, un nombre de 64 unidades termina en «FIN». Se coloca el cursor cerca del inicio, se intenta añadir una letra y se comprueba el nombre entero, incluido el sufijo. Después se selecciona todo y se confirma que el campo acepta un reemplazo. La comprobación se ejecutó en español y en inglés. También se probaron nombres con un emoji de dos unidades justo en el límite y justo por encima de él.

La cola de Chat de Android asignaba el valor de reserva «peer» a destinatarios sin etiqueta. Eso ocultaba la dirección durante el reintento. Ahora la cola y el historial conservan la ausencia de etiqueta para que se use la IP. Si el equipo realmente se llama «peer», se respeta su nombre.

### Pegar en un editor vacío

Pegar podía ser la primera acción en Flash. En el paquete inicial de Windows, al hacerlo antes de dar foco al editor, Compose usaba las medidas del párrafo vacío para situar el cursor al final del texto nuevo. La etiqueta y el borrador se superponían. Un segundo pegado podía perderse. La corrección permite que se mida el texto antes de colocar el cursor.

| Tras el segundo pegado en la prueba que fallaba | Con el foco y el cursor recuperados |
| --- | --- |
| ![La etiqueta tapa parte del mensaje y falta el segundo texto](images/pc-flash-pegar-antes-es.png) | ![Los dos bloques de texto y la nueva línea se conservan](images/pc-flash-pegar-despues-es.png) |

Al pegar, el aviso aparece una sola vez. La línea de ayuda mantiene visibles los atajos o el contador si el texto se acerca al límite. La nueva prueba arranca sin destinatario y sin pulsar el editor. Pega un texto con acentos, dos líneas y un emoji, escribe un signo, vuelve a pegar y pulsa Intro. Se comprueban las dos lecturas del portapapeles de prueba, el texto exacto y la ausencia de envíos. También se comprueba si el hilo de eventos de la interfaz lanzó alguna excepción durante el recorrido.

### Dos confirmaciones seguidas en el mismo chat

En la compilación `bf3106e`, Android recibió los dos archivos y sus SHA-256 coincidieron. En Windows se registraron los dos resultados, pero falló el siguiente dibujo de la interfaz de prueba. El desplazamiento automático forzaba una nueva medición mientras Compose aplicaba las filas del lote.

Se reprodujo en la ventana de 1160 × 800 añadiendo dos resultados entre cuadros. El caso `batch-completes-between-frames` falló con las bibliotecas de aquel ZIP. En la corrección se solicita la posición del último mensaje para el próximo cálculo de la lista. Si se está leyendo más arriba, se mantiene el anclaje del elemento visible. Se usa el mismo mecanismo en Chat, Canal y Flash.

La interfaz también distingue una solicitud rechazada, una que caducó y una entrega sin confirmar. Solo el último caso indica que la confirmación pudo perderse después de guardar los datos. Una solicitud entrante de texto se describe como mensaje sin mostrar el nombre de transporte. Si los bytes recibidos no forman texto válido, se conserva el archivo con su nombre.

### Qué pasó con el último envío

En la ventana compacta, el último resultado del chat seleccionado puede estar debajo del editor. Un envío fallido, rechazado, caducado o sin confirmar tiene un acceso al detalle junto a **Chat**. El detalle se puede cerrar con **Esc**. El borrador y el destinatario se mantienen. Si hay actividad de otros equipos, el acceso al chat puede indicar cuántos resultados hay fuera del chat actual sin mostrar su contenido. La búsqueda se limita a la conversación visible hasta que eliges ampliarla.

| Aviso junto al chat | Detalles sin repetir el envío |
| --- | --- |
| ![El editor mantiene el borrador y anuncia que falta la confirmación](images/pc-flash-sin-confirmar-es.png) | ![El diálogo permite consultar y copiar el texto](images/pc-flash-sin-confirmar-detalle-es.png) |

### Cómo repetir el recorrido de escritorio

El [script de comprobación de escritorio](../scripts/verify-desktop-ux.ps1) recorre las dos interfaces de idioma. Guarda las acciones aprobadas en `pc/build/reports/ux/<fecha>/passed.csv`. Si las dependencias ya están disponibles, se puede añadir `-Offline`.

```powershell
.\scripts\verify-desktop-ux.ps1 -IncludeLayouts
```

Sin `-IncludeLayouts`, ejecuta solo las interacciones. Con la opción activada, comprueba también el inventario y el SHA-256 de las capturas para 31 escenarios, cuatro tamaños de ventana, tres escalas de texto y dos idiomas. Esas comprobaciones detectan capturas incompletas o alteradas. Para valorar la legibilidad y el espacio de cada control hay que examinar la imagen.

```powershell
.\gradlew.bat -PqetaraDesktopOnly=true "-PpreviewScenario=interactions" "-PpreviewOutput=.local/desktop-ux" :protocol:test :pc:test :pc:designPreview
```

Para probar ventanas de poca altura, ejecuta los siguientes comandos una vez por idioma. Las medidas indican el área de Compose sin el marco de Windows.

```powershell
foreach ($language in 'es', 'en') {
    .\gradlew.bat -PqetaraDesktopOnly=true "-PpreviewLocale=$language" "-PpreviewScenario=small-interactions" "-PpreviewOutput=.local/desktop-small-$language" :pc:designPreview
    .\gradlew.bat -PqetaraDesktopOnly=true "-PpreviewLocale=$language" "-PpreviewSmallWindows=true" "-PpreviewFontScale=2" "-PpreviewScenario=flash-off,flash-no-receiver,flash-approval-many,files-dialog,channel-ready" "-PpreviewOutput=.local/desktop-200-$language" :pc:designPreview
}
```

En `5787719` pasaron 207 pruebas ordinarias de escritorio. Con las 103 de protocolo y las 399 de Android suman 709 pruebas ordinarias. Otras cuatro pruebas de integración requieren un segundo dispositivo y se ejecutan aparte.

Con las bibliotecas del ZIP de `5787719`, las 207 pruebas de escritorio también pasaron en inglés con AWT, incluidas las cinco de arrastre de archivos. En cada idioma se probaron siete interacciones generales, quince de Flash en ventana amplia, dieciséis en ventana compacta y cuatro en una ventana baja, 84 en total. El script completó además el inventario de 744 capturas. Las capturas contienen datos de prueba.

En `ff21075` y `cb4fbee` se probaron las bibliotecas de los respectivos ZIP portátiles en inglés. En la segunda revisión se completaron las 202 pruebas sin omisiones, incluidas las cinco de arrastre de archivos con AWT. Los 37 recorridos de interfaz gráfica se repitieron en español e inglés. Incluyen siete de navegación, Chat, Canal, visibilidad del PIN, copia de sesión, archivos y aprobación, además de quince de Flash por cada tamaño. Para reproducir la segunda serie añade `-PpreviewLocale=en` y cambia el directorio de salida. Los recorridos envían eventos de puntero y teclado a escenas de Compose fuera de pantalla. Así se reprodujo y corrigió un fallo al pulsar Responder con el editor oculto en modo compacto. Las escenas no prueban la integración con el gestor de ventanas del sistema ni la entrega por red.

## Entre Android y escritorio

### Pasar una sesión de Windows a Android

1. En el PC, crea una sesión y activa la recepción. En Android, abre **Conectar**, elige **Misma Wi-Fi** y selecciona ese PC.
2. En Windows, pulsa **Copiar sesión**. Si aparecen varias conexiones, elige la IP del PC que ves en Android. **Copiar sin IP** sirve si ya seleccionaste el equipo y no quieres incluir una dirección. El texto incluye el código y el PIN. Compártelo solo con el destinatario.
3. Si tienes el texto en el teléfono, pulsa **Pegar código o sesión**. Qetara no sincroniza portapapeles. También puedes escribir ambos campos a mano. Se aceptan los formatos de escritorio en español e inglés, aunque el idioma de Android sea distinto.
4. Revisa el equipo, el código y el PIN. El botón para usar la sesión confirma los campos juntos. Puedes descartar el borrador. Para aceptar la solicitud del PC comprueba primero la huella de identidad en **Ajustes**.

Antes, Android convertía todo el bloque en un solo código con las letras y cifras de las etiquetas, la IP y el puerto. Ahora, una dirección diferente, un puerto incompatible o un texto incompleto dejan los campos anteriores intactos y muestran una indicación. El puerto de la sesión habitual en Android es `8988`. Flash tiene su propia activación y no usa este código ni este PIN.

| Seleccionar una dirección en Windows | Comprobar el destino en Android |
| --- | --- |
| ![Al copiar se puede elegir Wi-Fi, VPN o compartir los datos sin una dirección](images/pc-copiar-sesion-es.png) | ![La vista previa muestra el dispositivo y la IP junto al botón de confirmación, con el PIN oculto](images/android-pegar-sesion-es.png) |

Durante la recepción en Windows, los campos de sesión mantienen su contraste y quedan en modo de solo lectura. Con datos ficticios se comparó la imagen de los dígitos antes y después de pulsar **Ver**. Al simular la pérdida del foco, al volver y al sustituir la sesión, la imagen del PIN coincidió con la de los seis puntos iniciales.

### Cuando cambia la red

La primera pregunta al buscar un equipo es si sigue accesible desde la red actual. Una búsqueda anterior puede haber dejado un nombre y una IP. Si una búsqueda completa no obtiene respuesta, Conectar conserva la selección anterior, explica qué comprobar y ofrece volver a buscar. Cancelar la búsqueda o cambiar de red mientras se realiza no basta para declarar ausente a un equipo. Una comunicación posterior con él actualiza su estado.

En Windows, Flash vuelve a consultar las interfaces en cada búsqueda. Si un adaptador virtual aceptaba el único envío de difusión, el resultado podía parecer una búsqueda sin respuesta aunque el aviso de Wi-Fi hubiera fallado. Las pruebas con interfaces simuladas comprueban qué destinos se eligen con Wi-Fi y Ethernet simultáneas, VPN, interfaces de punto a punto y adaptadores virtuales. Se prefiere la difusión local de cada interfaz. La difusión limitada queda como recurso para una interfaz física sin dirección de difusión y sin túneles detectados.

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

En un cuarto caso, la VPN de laboratorio permitía la conexión local. Windows recibió el datagrama UDP y el receptor de prueba lo dejó sin contestar. Android registró `NO_REPLY`. La búsqueda manual por TCP en la misma dirección encontró el equipo. Este ensayo separa el fallo de los anuncios de un bloqueo de la conexión. No atribuye a la VPN el silencio del receptor.

Las capturas anteriores corresponden a la VPN de laboratorio en Android. Su estado se observa en la interfaz de Qetara. La prueba siguiente utilizó Proton en el ordenador.

### Prueba con Proton Free en Windows

Se usó un teléfono físico con Android 16 y el mismo PC en una red Wi-Fi de confianza. El usuario conectó y desconectó Proton en Windows. Android permaneció sin VPN. Se usaron nombres, mensajes y archivos de prueba en una aplicación de laboratorio con identificador propio. Los puertos redirigidos por USB coordinaron las comprobaciones de Flash. La búsqueda y los datos de estas pruebas circularon por Wi-Fi.

| Estado del PC | Búsqueda y resultado |
| --- | --- |
| Antes de la VPN | La activación y la búsqueda manual descubrieron sesiones nuevas por difusión UDP en ambos sentidos. Pasaron texto y dos archivos por sentido. |
| Con Proton Free activo | El adaptador de Wi-Fi conservaba una ruta al teléfono. La búsqueda automática quedó sin respuesta. Windows denegó una conexión TCP saliente a la IP del teléfono. Android encontró el PC por IP, se compararon los códigos y el PC recibió el texto. El teléfono mostró **Entregado**. La respuesta desde el PC no pudo salir. |
| Con el diagnóstico de red nuevo y Proton todavía activo | El controlador de Windows distinguió la denegación local de una búsqueda sin respuesta. Conservó el borrador. Nadie quedó seleccionado y la prueba no envió contenido. |
| Después de desconectar Proton | El mismo controlador volvió a encontrar el teléfono por difusión y por IP. Pasaron las cuatro comprobaciones de descubrimiento UDP con la selección de adaptadores de producción. Los cuatro archivos coincidieron con sus SHA-256. Los mensajes conservaron espacios, saltos de línea y caracteres Unicode. Rechazar conservó el borrador. |

En el intento bloqueado, la excepción del sistema fue `SocketException: Permission denied: getsockopt`. Este diagnóstico describe una denegación local en ese sentido. El silencio de una búsqueda UDP por sí solo no identifica su causa. Tampoco se puede concluir que todas las versiones o conexiones de Proton Free se comportarán igual. No se cambiaron las rutas, el cortafuegos ni los ajustes de acceso local. Los [pasos de la guía](USER_GUIDE.md#si-usas-proton-vpn) incluyen la búsqueda desde el otro extremo.

Las capturas muestran el aviso nuevo tras una denegación simulada en cada interfaz. Las direcciones son ficticias. **Mostrar mi IP para recibir** enseña al usuario una dirección local para iniciar el envío desde el otro equipo. La IP escrita, el borrador y la selección se mantienen al consultar la ayuda.

| Android | Windows en ventana compacta |
| --- | --- |
| ![La IP propia aparece solo tras solicitarla](images/android-flash-ip-recepcion-es.png) | ![La ayuda de recepción muestra la IP de Wi-Fi y omite la del túnel](images/pc-flash-ip-recepcion-es.png) |

### Repeticiones con el teléfono físico

Con Android `eab3bde` y las bibliotecas de Windows `0ca07ee`, sin el adaptador de Proton activo, 9 de 13 recorridos adicionales finalizaron en los dos extremos. En una ronda completa pasaron los cuatro recorridos, incluidos búsqueda UDP, Chat y Canal, dos lotes en sentidos opuestos y conversación de Flash. Los tres intercambios completos de lotes aportaron doce comprobaciones SHA-256. Un lote empezaba con un archivo de cero bytes.

| Recorrido incompleto | Qué se observó |
| --- | --- |
| Sesión habitual, prueba 70 | El laboratorio agotó su tiempo de espera. Falta un resultado completo. |
| Sesión habitual, prueba 72 | El primer envío llegó al 100 %. Durante la repetición, Windows registró un reinicio de la conexión y Android un fin de flujo. El teléfono estaba en estado `Dozing` cuando se consultó después del fallo. |
| Lotes de Flash, prueba 74 | Se recibió en Android el lote con un archivo vacío. La recepción en Windows se interrumpió en el lote de vuelta. Android indicó `Awake` al principio y al final. |
| Texto de Flash, prueba 77 | Windows agotó el tiempo de espera. Android marcó como correcto un recorrido con solo uno de sus dos textos confirmados. La comprobación conjunta falló. La pantalla estaba activa al inicio y al final. |

El cliente de la prueba de sesión usó un intento por operación para poder observar cada corte. El valor inicial del escritorio para la sesión habitual es tres intentos ante errores de transporte recuperables. En Flash no se vuelve a enviar el contenido automáticamente.

Las repeticiones completas no descartan estas interrupciones. Los registros no permiten atribuirlas todas al reposo, a la red o al almacenamiento. Desde `7ff55ba`, la [instrumentación de texto](FLASH_SOCKET_QA.md#texto-de-flash-por-wi-fi-con-control-por-usb) exige los recuentos completos y conserva el resultado de fallo cuando el escritorio interrumpe el ensayo.

### El OPPO con la pantalla bloqueada

El usuario bloqueó el OPPO. Android informó de `mWakefulness=Dozing` con alimentación por USB y `mDeviceIdleMode=false`. La prueba se refiere a la pantalla en reposo. El modo de ahorro profundo, con el teléfono desconectado del cable, sigue pendiente.

La aplicación Android de laboratorio seguía en `eab3bde`, con las comprobaciones reforzadas de `7ff55ba`. En Windows se usó `5787719`. Se comprobó que los JAR de escritorio y protocolo de este ensayo y los del ZIP de `5787719` eran idénticos. Los contenidos se transmitieron por Wi-Fi. USB transportó las órdenes del ensayo.

| Recorrido | Resultado |
| --- | --- |
| Sesión habitual | Se comprobaron Chat, Canal, un texto de 2.000 unidades, el rechazo, la aprobación y los archivos en ambos sentidos, sin recibos duplicados. |
| Lotes de Flash | Pasaron dos recorridos de cuatro archivos cada uno, incluido uno que comenzó con un archivo vacío. Las ocho huellas coincidieron. |
| Conversación de Flash | Se confirmaron dos mensajes enviados por Android y uno recibido, el rechazo y el adjunto. Se conservó el borrador rechazado. |
| Descubrimiento | En dos recorridos Android encontró al PC al activar Flash y el PC encontró a Android al reactivarse. Tras una espera de 10,5 segundos, el canal de control USB no respondió a la orden `STOP` en 30 segundos. Se interrumpió la prueba antes de las consultas manuales. |

Los cuatro recorridos de intercambio indicaron `Dozing` al comienzo y al final. Durante la espera de la prueba de descubrimiento, Android seguía indicando servicio en primer plano e `isFrozen=false`. Estos indicadores por sí solos no demuestran que todos los hilos del proceso estuvieran atendiendo peticiones.

Para separar la parada del efecto del reposo, un segundo cliente de prueba hizo tres consultas por IP con el motor de Flash de Windows y un límite de 4,5 segundos por respuesta. No envió archivos ni participó en las consultas UDP del controlador principal. En una primera prueba, las dos últimas consultas coincidían con una parada solicitada. Para la comparación se amplió la espera previa a esa orden de 10,5 a 32,5 segundos. Las tres consultas de la tabla terminaron antes de pedir la parada en ambos recorridos.

| Estado del OPPO | A los 2,2 s | A los 15,8 s | A los 25,5 s | Después de solicitar la parada |
| --- | --- | --- | --- | --- |
| Pantalla en reposo | Respuesta en 209 ms | Sin respuesta | Sin respuesta | Se cortó el canal de control. |
| Pantalla activa | Respuesta en 28 ms | Respuesta en 179 ms | Respuesta en 102 ms | Pasaron las cuatro comprobaciones de descubrimiento, incluidas las dos búsquedas manuales. |

Es una comparación de un teléfono y un PC en la misma Wi-Fi sin Proton activo. El resultado es compatible con una interrupción tras bloquear el teléfono. No identifica si el origen está en la gestión de energía, el proceso, la red u otro componente. Tampoco demuestra que se haya activado [Doze de Android](https://developer.android.com/training/monitoring-device-state/doze-standby). Los ensayos usaron el servicio en primer plano sin una actividad visible. Los tiempos son mediciones de diagnóstico y no una estimación general del rendimiento.

### Repetición con la ayuda de reposo

Windows sugiere abrir Flash con las pantallas encendidas si una búsqueda queda sin respuesta. La búsqueda por IP conserva la dirección para probar de nuevo. Si el sistema deniega el acceso, el aviso es distinto. La [guía de Flash](FLASH.md#si-el-móvil-deja-de-responder-con-la-pantalla-apagada) explica cuándo usar el interruptor del móvil.

![Windows conserva la dirección después de una búsqueda sin respuesta y permite mostrar la dirección de recepción](images/pc-flash-reposo-es.png)

Con el OPPO despierto y sin VPN en Windows, se completaron cinco pruebas en `ee4366a` y se repitieron con éxito las cinco en `df67bc2`, después del cambio de los nombres de equipo. La tabla resume cada serie. Android usó una variante de laboratorio con identificador y manifiesto propios. El código de la aplicación se comparó con la revisión de la entrega. Se usaron los motores y controladores reales con aprobaciones de prueba. Las órdenes viajaron por USB y los datos por la Wi-Fi compartida.

| Recorrido | Qué se observó en los dos equipos |
| --- | --- |
| Chat y Canal | Se rechazaron las primeras solicitudes, se aprobaron las siguientes y se compararon los archivos. Pasó el mensaje de 2.000 unidades y se comprobó que el reintento no duplicara las recepciones. |
| Archivos de Flash | Dos rondas de dos archivos por sentido, una con un primer archivo vacío. Los ocho SHA-256 coincidieron con los originales. |
| Mensajes de Flash | Llegaron dos mensajes del móvil y uno del PC. Se conservaron texto, espacios y saltos de línea. Un rechazo conservó el borrador. También pasaron un adjunto y la reactivación de Flash. |
| Búsqueda de Flash | Ambos encontraron al otro al activar Flash y al repetir la búsqueda con identificadores nuevos. Se usó difusión UDP en la red local sin introducir ninguna IP. |

Se validaron los informes de las dos sesiones de interfaz y, para cada revisión, los de las cuatro pruebas de red y la repetición con el archivo vacío. Se retiraron los paquetes temporales del OPPO. No quedaron redirecciones de prueba.

Después de los ensayos se actualizó únicamente **Qetara Prueba** mediante `adb install -r`. Se compararon los SHA-256 de los APK instalados con sus originales, el identificador de usuario de Android de cada aplicación y la fecha de primera instalación. Ambas copias mantuvieron su identidad y fecha de instalación. La oficial conservó el APK publicado por F-Droid. Estas comprobaciones no requieren leer mensajes ni archivos del usuario.

### Recuperar una búsqueda sin respuesta

En una repetición de `ff21075` sin VPN, Android encontró al PC. Después de reiniciar Flash en Windows, el PC agotó la espera sin encontrar al teléfono. La búsqueda siguiente funcionó. Los mensajes y los archivos por IP también llegaron. Esa secuencia apunta a un fallo intermitente de descubrimiento y no demuestra en qué punto se perdió la consulta o su respuesta.

En `cb4fbee`, si la primera consulta UDP salió y todavía no hay respuesta válida, Flash intenta de nuevo al cabo de 1,5 segundos. Mantiene el mismo identificador aleatorio y el límite original de diez segundos. Solo repite en direcciones de difusión que funcionaron en el primer intento y continúan disponibles. Una denegación en el primer intento no desencadena un segundo envío por esa dirección. La consulta nunca transporta mensajes, archivos ni borradores.

Las [ocho pruebas de recuperación](../protocol/src/test/kotlin/com/example/wifidrop/protocol/flash/FlashDiscoveryRetryTest.kt) incluyen perder el primer datagrama, contestar a tiempo, desactivar Flash, cambiar de dirección de difusión y recuperar una respuesta tardía si falla el reintento. También cubren el cambio a una búsqueda por IP cuando aún se están leyendo los adaptadores. Con el OPPO y el PC se completaron las cuatro comprobaciones de búsqueda por Wi-Fi, sin recurrir a direcciones manuales. Se probaron el envío y el rechazo de texto y dos archivos en cada sentido.

### Probar Chat y Canal por Wi-Fi

En el [ensayo de sesión habitual](FLASH_SOCKET_QA.md#sesión-habitual-por-wi-fi-con-control-por-usb) solo el control y la preparación de las credenciales temporales usaron USB. Los dos receptores WDRP escucharon en sus direcciones Wi-Fi, con los puertos de prueba 39892 y 39893. No se hicieron redirecciones de esos dos puertos. Tanto Android como Windows registraron `LAN_TCP`. La prueba anterior de bucle local se conserva para comparar redes y depurar sin anunciar el equipo.

Android leyó la sesión de Windows y permitió revisar ambos campos antes de aplicarlos. Se rechazó el primer mensaje y el primer archivo. Después de la aprobación se comprobó Chat con 2.000 unidades UTF-16, incluido un emoji, y Canal con mensajes, ofertas y solicitudes de archivos en los dos sentidos. Los archivos de 131.073 y 131.075 bytes coincidieron con los originales. Reutilizar el identificador de un envío confirmado no añadió otro mensaje ni otra copia.

### Mostrar el motivo de un rechazo de sesión

En una repetición de la sesión con `cb4fbee`, Windows recibió `Connection reset` al comprobar el primer rechazo. Volvió a funcionar por USB y por Wi-Fi. Al revisar la secuencia se detectó que Android podía cerrar el socket cuando el primer mensaje o los metadatos del archivo seguían en tránsito. Esa carrera es compatible con lo observado. No se registró el tráfico de la red.

Desde `b82111b`, Android envía primero el rechazo. Antes de cerrar puede descartar, sin descifrar ni guardar, como máximo la primera trama cifrada que el emisor ya estaba enviando. La espera total se limita a un segundo, incluso si la longitud llega por partes. Las [cinco pruebas de cierre](../app/src/test/java/com/example/wifidrop/RejectedFrameTest.kt) incluyen un remitente que termina de escribir después de la respuesta, una trama fragmentada y un cierre prematuro. Cuando el emisor recibe ese rechazo explícito no lo trata como una conexión interrumpida que se pueda reintentar.

En `eab3bde` y con las bibliotecas del ZIP de Windows `cb4fbee`, las cinco rondas consecutivas de sesión habitual por Wi-Fi y la repetición por USB pasaron. En cada una, tanto el primer mensaje como el primer archivo devolvieron el motivo de rechazo. Después de la aprobación se comprobaron el texto, los archivos, la nueva confirmación y la ausencia de duplicados. La prueba exige ambos rechazos y no reintenta automáticamente.

Las rondas primera y quinta incluyeron además el descubrimiento de Flash, mensajes, un rechazo con borrador intacto y dos archivos por sentido. Las ocho comprobaciones de descubrimiento se completaron en la red local sin indicar una dirección IP. Se comprobaron las ocho entregas de archivos por SHA-256. En un ensayo aparte se verificaron otras cuatro por USB. Estas repeticiones no garantizan el resultado en otras redes ni con la VPN activa.

### Revisar el destino después de reiniciar Flash

Si reinicias Flash en el otro equipo, su IP puede seguir siendo la misma. Antes de pasar a la nueva sesión, aparece la confirmación que se ve a continuación. **Cancelar** deja el contenido preparado para el destinatario anterior. **Usar nueva sesión** cambia el destino y conserva el contenido sin enviarlo.

![Revisión de la nueva sesión y de la dirección y puerto del destinatario](images/android-flash-nueva-sesion-es.png)

### Buscar, leer y contestar

Al introducir una IP en Flash se puede pulsar Intro. La búsqueda termina con un resultado que se puede elegir o con ayuda para reintentar. Al volver al formulario en la misma activación se conserva la dirección. En el chat, los mensajes del mismo equipo se agrupan bajo un encabezado común. En escritorio, las columnas del editor y la conversación se alternan en ventanas pequeñas. Al cambiar entre ellas se mantiene el punto de lectura.

![Conversación de texto y archivos en una ventana amplia de Windows](images/pc-flash-intercambio-es.png)

| Elegir después de buscar | Volver al final del chat |
| --- | --- |
| ![Nombre, IP y puerto del equipo que respondió](images/pc-flash-ip-es.png) | ![Hay mensajes más recientes y se conserva la lectura anterior](images/pc-flash-volver-es.png) |

### Las dos versiones frente al mismo escritorio

Se instaló el APK publicado de F-Droid en un emulador sin Qetara. Después se instaló la variante optimizada de prueba (`.preview`) sin reemplazar el paquete estable. Se comprobaron los SHA-256 de ambos APK instalados. Solo una de las dos aplicaciones recibía a la vez. El otro extremo utilizó el controlador y las bibliotecas del ZIP de Windows construido desde `bf3106e`. La conexión pasaba por el adaptador del emulador y una redirección local de ADB.

| APK de F-Droid 1.4.5 | Vista previa de Android |
| --- | --- |
| ![La acción para buscar queda debajo del borde visible del formulario](images/android-flash-ip-publicada-es.png) | ![Intro muestra el nombre y la dirección del equipo que respondió](images/android-flash-ip-previa-es.png) |
| ![Actividad reciente en la versión publicada con la respuesta arriba](images/android-flash-chat-publicada-es.png) | ![Mensajes ordenados de arriba abajo, con el destinatario, Responder y Copiar](images/android-flash-chat-previa-es.png) |

La primera fila muestra dónde terminó cada recorrido después de escribir la dirección. En la versión publicada se ocultó el teclado y hubo que desplazar el cuadro para ver el botón de búsqueda. En la vista previa se pulsó Intro desde el campo enfocado. El resultado mostró nombre y dirección antes de elegirlo. En la segunda fila se ven el mismo mensaje y la misma respuesta. Se utilizó **Ver todos** en la vista previa para incluir las dos direcciones del emulador.

En ambos recorridos el PC recibió el mensaje y Android recibió la respuesta con acentos y emoji. Se mantuvieron la misma pantalla y el mismo tamaño de letra del emulador. También se envió un lote desde Windows a cada aplicación. Los archivos de 58 y 262.147 bytes en Descargas coincidieron con los originales por SHA-256 en las dos pruebas.

### Un mismo chat en las dos pantallas

En el siguiente recorrido se conectó la vista previa optimizada de Android al escritorio `f2cc8f0` de la carpeta portátil. Se usaron el controlador, el editor, la conversación y la ventana de aprobación de producción. Se enviaron eventos de teclado y ratón a una escena de Compose fuera de pantalla. El marco usó datos simulados de navegación, un portapapeles en memoria y dos archivos de ejemplo en lugar de abrir el selector de Windows. El PC solo escuchaba en bucle local. Dos redirecciones de ADB mantuvieron el mismo puerto e identidad de cada interlocutor de ida y vuelta.

1. Windows encontró el teléfono por TCP. Se eligió el equipo desde la conversación, se pegó el mensaje en el editor vacío y se envió con **Ctrl + Intro**.
2. En Android se pulsó **Responder**. El teclado se abrió con el destinatario preparado. Tras la respuesta, **Copiar** en el escritorio devolvió el texto exacto.
3. Desde Windows se enviaron un TXT de 53 bytes y un CSV de 50 bytes. Se comprobó que los cuatro resultados pertenecían al mismo interlocutor y que el editor ya no tenía adjuntos. Se compararon por SHA-256 los dos archivos recibidos en Android. La lista completa se dibujó correctamente después del lote.

| Windows tras confirmar los dos archivos | Descargas en la conversación de Android |
| --- | --- |
| ![Dos mensajes y dos archivos confirmados en la conversación de Flash del PC](images/flash-conjunto-pc-es.png) | ![Los dos archivos con Abrir y Guardar una copia, junto a los dos mensajes](images/flash-conjunto-android-es.png) |

En un envío adicional se rechazó la solicitud desde el teléfono. La vista del PC conservó el texto como borrador y marcó la solicitud como rechazada. Android mostró el resultado sin añadir el contenido del mensaje rechazado. Los mensajes anteriores se conservaron en los dos extremos. Las horas de las capturas usan las zonas locales de cada dispositivo.

| Borrador en Windows tras el rechazo | Resultado en Android |
| --- | --- |
| ![El borrador sigue en el editor y la nueva entrada indica Solicitud rechazada](images/flash-rechazo-pc-es.png) | ![El receptor ve que la solicitud no se completó](images/flash-rechazo-android-es.png) |

### Un intercambio real y un acuse perdido

Con la aplicación Android abierta se buscó la IP de Windows y se eligió el equipo. Se envió «Hola desde Android» y se recibió «¡Recibido en Windows! Gracias 🙂». Se compararon los códigos y se aprobaron las solicitudes en ambos extremos. En Windows se utilizó el controlador de escritorio con una interfaz de prueba. Las capturas corresponden al teléfono emulado.

| Mensaje y respuesta | Entrega sin confirmar |
| --- | --- |
| ![Intercambio de texto con Windows](images/interop-flash-respuesta-es.png) | ![Android conserva el texto y recomienda comprobar si llegó antes de repetir](images/interop-flash-acuse-es.png) |

En la segunda prueba se interrumpió la sesión del receptor tras guardar el contenido, antes de que el emisor pudiera confirmar la entrega. Este caso explica por qué no conviene volver a enviar automáticamente el texto. El receptor ya lo había recibido.

En este laboratorio, la redirección de retorno de ADB presentaba la dirección `127.0.0.1` y la salida usaba `10.0.2.2`. Para ver ambas direcciones juntas se utilizó **Ver todos**. En una red con varias interfaces, dos entradas con el mismo nombre no demuestran por sí solas que se trate del mismo equipo. Qetara mantiene separadas las combinaciones de sesión, dirección y puerto.

El [recorrido de interoperabilidad](FLASH_SOCKET_QA.md#recorrido-con-un-emulador-desechable) comprueba la búsqueda, la sesión normal, los lotes y el servicio Android de Flash. Pasó tres veces seguidas con el APK de depuración del clon limpio. Cada ejecución comprobó cinco recorridos. Se probaron el descubrimiento con y sin respuesta UDP, la sesión de Chat y Canal, el lote de archivos de Flash y el servicio de texto de Flash. Los lotes intercambiaron dos archivos en cada sentido. Se verificaron los cuatro contenidos con SHA-256. En la sesión normal se comprobó la ausencia de avisos duplicados al reintentar. Además se compiló el escritorio y el protocolo de la etiqueta `v1.4.5` por separado y se conectaron con el Android en desarrollo. Los lotes de dos archivos por dirección pasaron. Con esta configuración mixta se observaron pérdidas intermitentes de la respuesta a la búsqueda o del último acuse. En una serie de tres recorridos de texto con el escritorio publicado, dos terminaron completos. En el restante, Android solo pudo confirmar uno de sus dos envíos. Estos resultados no permiten estimar la frecuencia de ese problema en una red Wi-Fi física.

### Qué ocurre si Windows tiene ocupado un archivo

Durante la compilación limpia de `7ff55ba`, Windows denegó el cambio de nombre de un archivo ya verificado. La prueba preparaba doce archivos llamados igual, usaba cuatro hilos y conservaba un documento anterior. Con recibos de sesión, el fallo apareció en 4 de 150 rondas. Las 150 rondas sin recibos terminaron correctamente. Esto permite reproducir el síntoma. No identifica qué proceso tenía abierto el archivo.

En `376bf01` Windows vuelve a intentar únicamente el cambio de nombre si recibe `AccessDeniedException`. Las cuatro esperas suman 120 ms. Se comprueba la reserva antes de mover el archivo y se evita borrar un destino que haya cambiado. El envío y el registro del recibo se hacen una sola vez. La comprobación usa los atributos disponibles del archivo. Cuando el sistema omite el identificador, las marcas de tiempo, el tipo y el tamaño ayudan a detectar cambios. No equivalen a un bloqueo exclusivo frente a otros programas.

Se repitieron 300 rondas de cada caso, con 7.200 archivos en total. Se comprobaron los contenidos individuales y, con recibos, la recuperación de cada intento. Pasaron además 40 pruebas que mantenían abierto el destino durante 13 ms sin permitir su sustitución. Se verificó una sola llamada de preparación por archivo. Las pruebas unitarias cubren la modificación del destino, la interrupción de la espera y la denegación permanente.

En `6ab7e1c` Flash distingue los fallos de espacio y guardado local de la pérdida de red. Si falta espacio, se comprueba el receptor. La prueba con una entrada que impide crear la carpeta temporal conserva esa entrada sin dar por recibida la transferencia. El diagnóstico de almacenamiento no se aplica a la lectura del socket ni al último acuse.

### Fiabilidad de las entregas

- Al buscar un receptor con la sesión habitual, cerrar la escritura del socket antes de leer la respuesta podía terminar la conexión demasiado pronto. Ahora ambos clientes esperan la respuesta del protocolo. Se reprodujo el fallo al conectar Windows con el receptor Android.
- Si el emisor pierde la conexión después de guardar el archivo en Windows, el receptor conserva la copia y registra la recepción una sola vez. La prueba de reintento comprueba el contenido y el número de avisos. La pérdida del acuse no implica que el emisor conozca el resultado.
- En Flash, el eco de una búsqueda propia podía ocupar el intervalo de respuesta cuando los dos equipos iniciaban la búsqueda a la vez. Se probó el orden de los dos mensajes con sockets UDP en bucle local. Se mantiene el límite de respuestas.
- Con poco espacio en el emulador, el registro de Android mostró que el sistema retiró un archivo de prueba de la caché entre la oferta y el envío. Flash ahora prepara mensajes y adjuntos en una carpeta privada excluida de las copias de seguridad. Se comprobó la limpieza al enviar, quitar y volver a adjuntar el mismo archivo. En un arranque en frío se comprobó también que desaparecieron un texto temporal y una copia preparada. El original permaneció en su lugar.
- La recepción de un mensaje y la recepción de su confirmación son dos hechos distintos. En las pruebas mixtas el escritorio 1.4.5 guardó un mensaje de 35 bytes que Android no pudo confirmar. El nuevo emisor muestra **Entrega sin confirmar** y mantiene el texto escrito después. Nunca repite el contenido automáticamente. El nuevo receptor deja que el cliente lea la respuesta antes de cerrar, con un límite de medio segundo. Las búsquedas por IP pueden repetir una vez la consulta si se interrumpe la lectura de la respuesta.

## Comprobaciones previas a la distribución

Las compilaciones locales conservan el nombre de versión 1.4.5 y el código 12 del proyecto. La versión que se instala desde F-Droid sigue correspondiendo a la etiqueta `v1.4.5`.

### Código para la prueba conjunta

#### Entrega de prueba df67bc2

Los dos clientes y el protocolo se compilaron desde `df67bc2a03101efb39f4ae096031e0173ba5018c`. La aplicación oficial y la de prueba se pueden tener instaladas a la vez. El código de versión se conserva solo para ensayar la compilación. La comprobación local de [la receta](../scripts/audit-release.ps1) detecta 102 rutas de Android o de compilación que cambiaron desde [la revisión publicada](FLASH_UX-2026-12-16.md#qué-recibe-hoy-una-persona-que-instala-qetara). La receta pública sigue fijada en `93cad15`. Las versiones de protocolo son WDRP 4 y Flash 1.

| Qué se comprobó | Resultado |
| --- | --- |
| Android | 403 pruebas en depuración y las mismas 403 en la variante de publicación. El archivo de inicio externo volvió a habilitar las pruebas JVM de publicación. Lint terminó sin errores, con avisos sobre `localeConfig` y `usableSpace` en ambas variantes. |
| Android sin firma | En un clon de Windows, otro de Ubuntu y la prueba de compilación de F-Droid en Ubuntu se obtuvieron tres APK idénticos de 3.858.924 bytes y 391 entradas. El escáner de F-Droid comprobó el código y el APK. La receta local de prueba apunta a este commit y omite la descarga del binario publicado. |
| Qetara Prueba | 3.867.576 bytes. Se verificaron el identificador terminado en `.preview`, la firma de prueba y la revisión integrada. La versión de Android mínima es 24 y la de destino, 36. Los tres APK inspeccionados, el oficial, el de Windows sin firma y la vista previa, pasaron el control de alineación de 16 KiB y declaran los mismos 17 permisos una vez normalizado el prefijo de la aplicación. |
| Escritorio y protocolo | Pasaron 208 pruebas de escritorio y 105 del protocolo. Con Android suman 716 pruebas ordinarias, contando cada caso una vez. Los cuatro escenarios que necesitan dos dispositivos se probaron aparte. Se repitieron las 208 pruebas en inglés con AWT y las bibliotecas del ZIP. |
| Interfaz | Pasaron 42 interacciones de escritorio en cada idioma. Se cotejaron las firmas PNG, las dimensiones y los SHA-256 de 744 capturas. Cada combinación de escena, tamaño, idioma y escala produjo una imagen distinta. En el OPPO, las 128 comprobaciones de `eab3bde` y las 26 de `7704eef` documentan revisiones anteriores. Los [cinco recorridos de red](#repetición-con-la-ayuda-de-reposo) se repitieron con `df67bc2`. |
| Actualización gradual | Se repitieron [20 rondas entre versiones](FLASH_SOCKET_QA.md#compatibilidad-de-flash-entre-dos-versiones) con las fuentes del protocolo de `93cad15` y el JAR de `df67bc2` del ZIP portátil. En ambos sentidos, pasaron 160 casos en total, incluidos 40 rechazos sin guardar. El recuento independiente encontró 160 archivos de contenido en las demás pruebas y confirmó todos sus hashes. El contador de la primera prueba experimental se corrigió para excluir el directorio de preparación vacío y seguir detectando cualquier archivo parcial. Son dos motores en bucle local. |
| Windows portátil | Los 190 archivos del ZIP se verificaron contra el directorio original y el extraído. Los JAR de escritorio y protocolo coinciden con los utilizados para la prueba física. El ejecutable completó la transferencia y la reanudación en bucle local. Los dos archivos de 2.097.409 bytes dieron el mismo SHA-256. |

| Archivo | SHA-256 |
| --- | --- |
| APK sin firma de Windows, Ubuntu y la compilación de prueba con F-Droid | `6058630f6204cc70b75a171bab66d6b7bb50ba3dc0170b460d849f4aecdc2308` |
| Qetara Prueba, APK instalado | `1f59fd6884fd7703000a82fcc8d18c30b4ae5a19ee6cadc5059ed14476bfe56b` |
| ZIP portátil de Windows | `0d893c28f7ed43e465de723559389be64d2bc8c35c867e4a378a04fcaef2d349` |
| Ejecutable de Windows | `717239bf8e2889d0eee74e4a160d40225ff7d394d53b828170dfb46f4d377eaf` |
| Fuentes de `df67bc2` en ZIP | `663c7d630bef68f02bbe133caf74b5b3eea66b8c92eba9cf3e287532dfd35b7a` |
| Transferencia local del ejecutable | `cf4617bec94b4dfb9c8596c1e4b58af7c241b4a61c416d4c478426d3cfedd7fc` |

Para reproducir el APK sin firma, usa el commit de la tabla en un clon de Git limpio y ejecuta el [script de compilación](../scripts/build-android-release.ps1). La revisión de Git se incluye en el APK. El ZIP de fuentes sirve para leer el código. El siguiente commit añade las guías, los resultados y una prueba independiente de compatibilidad sin cambiar las aplicaciones.

#### Prueba anterior a la opción de pantalla encendida

La revisión `5787719fb541faa98048f104beb7de21900504ad` contiene las [fuentes de Android](../app/src/main), el [escritorio](../pc/src/main) y el [protocolo](../protocol/src/main). Las capturas del OPPO identificadas como `eab3bde` son anteriores al ajuste del texto de búsqueda, los avisos de almacenamiento y la protección del destino reservado. Cada recorrido físico indica la combinación que se puso a prueba. El nombre de versión y el código se conservan para comprobar el proceso de desarrollo. Antes de publicar hace falta una versión nueva.

| Elemento | Comprobación |
| --- | --- |
| Android, Windows | El [script de compilación](../scripts/build-android-release.ps1) partió de un clon limpio. Ejecutó las 50 tareas sin reutilizar salidas. Se comprobaron la revisión interna, la alineación, API mínima 24, destino 36 y los mismos permisos declarados que en la versión de F-Droid. |
| Android, Ubuntu | Un segundo clon limpio ejecutó las 50 tareas de `:app:assembleRelease`. Se comparó el APK sin firma con el de Windows mediante `cmp`. |
| F-Droid en Ubuntu | La receta local conserva el módulo y la tarea de la versión 12, apunta al clon y commit de prueba y omite la descarga del APK publicado. Se usó `fdroidserver 2.4.5`. Se verificaron las fuentes con actualización de firmas del escáner, el APK generado en Windows y el de `fdroid build --test --stop --no-refresh --no-tarball --scan-binary`. Pasaron los escaneos y la comparación binaria. Solo se retiraron los archivos del lanzador de Gradle y la configuración de firma en la copia de compilación de F-Droid. |
| Resultado reproducido | Los tres APK sin firma tienen 391 entradas y 3.857.244 bytes. El SHA-256 común es `ffc4fc298dc44a2ae338068dcff28b34befa1cb7e160cd857103fad62615b495`. La variante instalable de prueba cambia el identificador, etiqueta, sufijo de versión y firma. Su huella es distinta. |
| Windows portátil | Los 190 archivos extraídos se compararon por SHA-256 con la carpeta de compilación. La suma del ZIP es `ef368e4b701fa525b3f233326f3773df9f6aa18d4b527228a34488c7bd6f469e`. El ejecutable realizó una transferencia completa en bucle local y reanudó la segunda desde el 35 %. Los dos archivos de 2.097.409 bytes tienen el SHA-256 `cec3169dd85a8f2e4c3cba8e13c4a06e7379442ff0ad96bd4437ebec6c1a9055`. |

En los clones limpios pasaron las 103 pruebas del protocolo y las 399 de Android en depuración. Para repetirlas con las clases de la variante de publicación se activó temporalmente `HostTestBuilder.enable` en `beforeVariants` desde un archivo de inicio de Gradle externo al proyecto. `:app:testReleaseUnitTest` pasó las mismas 399 pruebas. Se compararon las clases, los nombres y los resultados con el inventario de la prueba conjunta. Se cuentan una sola vez. Estas pruebas JVM ejercitan las clases antes de la optimización del APK. La vista previa optimizada se instaló por separado y se verificaron su firma, identificador, revisión y permisos.

En una primera ejecución en el clon de Windows `0ca07ee`, el caso `emptyFileIsAcceptedOnlyAfterBothConfirmations` devolvió `unconfirmed` en el emisor. El informe de ese intento no permitía saber si el receptor lo había guardado. El mismo motor completó 1.200 transferencias en bucle local con dos aprobaciones, una recepción por archivo vacío y confirmación en ambos extremos. Pasaron las 96 pruebas al repetir la suite en el clon limpio y de nuevo con el caso reforzado. Ahora se comprueba que el archivo existe, que su nombre y su SHA-256 coinciden y que hay una única recepción. En caso de fallo se muestran los resultados de ambos extremos. La causa inicial sigue sin determinarse. Para repetir la prueba física con un lote que empieza por un archivo vacío, consulta la [guía de integración](FLASH_SOCKET_QA.md).

En ambas variantes Lint terminó con cero errores y dos avisos. Android anterior a la API 33 ignora `localeConfig` y sigue el idioma del sistema. La comprobación previa de espacio usa `usableSpace`, sin contar la posible liberación de cachés. Kotlin también advirtió del uso de las interfaces anteriores de portapapeles de Compose y `NetworkInfo` de Android. Los avisos siguen visibles.

Las compilaciones de Linux se ejecutaron en Ubuntu bajo WSL, con JDK 21, SDK 36, Gradle 9.1.0, dependencias locales y un único trabajador. Un primer ensayo se interrumpió y otro no pudo resolver AAPT2 sin conexión. Se comprobó el JAR de Linux `9.0.0-14304508` por SHA-256 (`ab04484e27480404a32df818c1da12bebaceadab4895f50880153dfaad84e748`) y se indicó a Gradle el ejecutable extraído con `-Pandroid.aapt2FromMavenOverride`. Esta opción solo afectó al proceso de prueba. El resultado acredita la coincidencia local de los APK sin firmar. La publicación y la comprobación en los servidores de F-Droid son pasos pendientes.

### Android tras la revisión de Chat y Canal

Se reconstruyó `c7a0103e52595d965d42567acb90cbc5ebfb9b5c`. El código del escritorio y el del protocolo coinciden con los de la carpeta portátil `f2cc8f0`. Se repitieron las comprobaciones de permisos, niveles de API, alineación y origen del APK. El campo de revisión en `META-INF/version-control-info.textproto` identifica ese commit completo.

| Cómo se generó el APK sin firmar | Comparación |
| --- | --- |
| Windows con el [script de compilación](../scripts/build-android-release.ps1), clon limpio y sin caché de tareas | 50 tareas ejecutadas. El APK mide 3.834.540 bytes y su SHA-256 es `9189822b32eefef0a50ab1669540cbe96234bfe7fc7e628ce2f9d37dd5b3b1ac`. |
| Ubuntu con Gradle, clon limpio y sin caché de tareas | 50 tareas ejecutadas. El resultado coincidió byte por byte con el de Windows. |
| Ubuntu con fdroidserver 2.4.5, receta local y `fdroid build --test --stop --no-refresh --no-tarball --scan-binary` | La comparación byte por byte con el APK de Windows pasó. El escáner de fuentes con firmas actualizadas y los análisis de ambos APK terminaron sin errores. Antes y después de compilar se verificó que F-Droid solo hubiese retirado la configuración de firma y los tres archivos del lanzador de Gradle. |

### Referencia anterior y empaquetado de Windows

Las tres primeras reconstrucciones de Android usaron `2497c8ce1439ceafda3f1d838dd2c809212c7552`. En ese punto el código de producción de Android y del protocolo coincidía con `fcdf8b9`. Las pruebas de escritorio posteriores identifican la revisión usada en cada caso.

| Comprobación | Resultado |
| --- | --- |
| Fuentes sin directorio Git | El APK sin firma contiene 391 entradas. Comparadas una a una con las del clon limpio, 390 coinciden exactamente. Solo cambia `META-INF/version-control-info.textproto`, que identifica el commit cuando está disponible. |
| Windows, clon limpio | El [script del proyecto](../scripts/build-android-release.ps1) compiló las 50 tareas sin reutilizar la caché de tareas. El APK sin firmar mide 3.839.176 bytes y su SHA-256 es `0c6d8ea64aec39ad31d947b9e19e557ce51e1162d726ddcf7ca652d0ce2750d4`. |
| Ubuntu, clon limpio | La compilación directa con `:app:assembleRelease` ejecutó las 50 tareas. Se usaron JDK 21, el SDK 36 y la misma caché temporal de dependencias que en el ensayo de F-Droid, sin reutilizar salidas de tareas. El APK sin firma coincidió byte por byte con el de Windows. |
| Escáner local de F-Droid | Con fdroidserver 2.4.5, la revisión de fuentes con actualización de firmas y el examen del APK de Windows terminaron con código de salida 0. En el árbol de trabajo de F-Droid solo se retiraron la configuración de firma y los tres archivos del lanzador de Gradle. |
| Compilación con F-Droid en Ubuntu | Se ejecutó `fdroid build --test --stop --no-refresh --no-tarball --scan-binary io.github.intelognatanael.qetara:12` con Gradle 9.1.0 sin conexión y el SDK 36. Se comprobó el árbol de fuentes antes y después de compilar. El escaneo del APK terminó correctamente. La comparación con `cmp` confirmó que el resultado sin firma era idéntico al de Windows, byte por byte. |
| Windows, primer paquete | El [proceso de empaquetado](../scripts/package.ps1) pasó desde el clon limpio de `2497c8c`. Se verificaron los 291 archivos del manifiesto y los 190 archivos de la aplicación extraída. Pasaron los 31 recorridos de interfaz disponibles entonces por idioma. |
| Windows, paquete con la corrección de pegado | Se extrajeron las fuentes de `bf3106e` en otra carpeta y se ejecutaron las pruebas del protocolo y del escritorio, `:pc:packageUberJarForCurrentOS` y `:pc:createDistributable` con `-PqetaraDesktopOnly=true`. Se compararon los 190 archivos extraídos con los de la compilación y se verificaron los 271 archivos del manifiesto de fuentes de Temurin. Las 33 comprobaciones por idioma usaron las 35 bibliotecas del ZIP y una JVM limitada a sus nueve módulos. Esta compilación permitió detectar el fallo de actualización posterior al lote. |
| Windows, ZIP de prueba `f2cc8f0` | Se compiló `f2cc8f056362a0a86ae8a96213bd543fbba153ef` con el mismo procedimiento de escritorio y sin recompilar Android. Las 35 comprobaciones de interfaz por idioma pasaron con las bibliotecas extraídas y la JVM limitada a los módulos del ZIP. Los 190 archivos se compararon por SHA-256 con los del paquete. Se verificaron las fuentes del entorno de ejecución y las copias de la carpeta de entrega. El SHA-256 del ZIP local es `9ad807a00159120183d27b6d3fc317fece2c363700e78381315353f5b9abfe20`. |
| Reanudación desde el ejecutable | Se ejecutó `Qetara.exe --no-gui --self-test` con datos sintéticos. Tras probar el envío completo, se preparó un archivo parcial con el 35 % de los datos y se comprobó que el envío se reanudara en ese punto. Ambos archivos medían 2.097.409 bytes y tenían el mismo SHA-256. |

Para el ensayo se copió la receta de Qetara, se sustituyeron el repositorio por un clon local y el commit por el de esta prueba, y se omitió la descarga del APK de 1.4.5. El binario público corresponde a otro commit. La prueba conserva el subdirectorio `app` y la tarea de Gradle de la receta. Se mantuvieron intactos el repositorio de metadatos de F-Droid, las etiquetas y la clave de distribución.

Para una publicación nueva se necesita asignar otro código de versión, construir desde el commit que se vaya a etiquetar, verificar el APK firmado frente a la reconstrucción y comprobar el índice público después de que F-Droid lo procese. El [procedimiento de 1.4.5](RELEASE-CLOSURE-1.4.5.md) documenta la secuencia de la última versión publicada.
