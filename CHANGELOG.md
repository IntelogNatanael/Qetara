# Cambios en Qetara

## 1.5.0

[APK de Android y SHA-256](https://github.com/IntelogNatanael/Qetara/releases/tag/v1.5.0) · [Verificación y compatibilidad](docs/VALIDATION-1.5.0.md)

- Android distingue una sesión abierta de un destinatario preparado. El código y el PIN se aplican juntos. La búsqueda automática se puede detener y volver a iniciar. Si hay una VPN, se muestran las opciones para comprobar el acceso a la red local.
- Flash en Android agrupa los intercambios por equipo y permite buscar y responder. Conserva la posición de lectura, distingue la aprobación local de la remota y pide confirmar un cambio de destino si ya hay contenido preparado.
- Los diálogos de Android respetan el tamaño de letra elegido en Qetara. En **Flash → Detalles** puedes mantener la pantalla encendida mientras ves la sesión actual. La opción empieza desactivada y puedes bloquear el móvil cuando quieras.
- Si el móvil deja de responder, Windows sugiere abrir Flash con la pantalla encendida antes de revisar la IP y la VPN.
- En Chat, Android muestra la IP para distinguir equipos con el mismo nombre y permite buscar por nombre o dirección en listas largas. Puedes seguir las respuestas al llegar o volver con el contador de mensajes nuevos. El borrado conserva los mensajes recibidos después de abrir la confirmación.
- En Android, **Revisar sesión** deja más espacio al borrador cuando se usa letra grande con el teclado abierto. Al rechazar un primer envío, el móvil da tiempo a que llegue la explicación al remitente antes de cerrar la conexión.
- En Android se puede retirar un adjunto concreto, proteger el borrador al cambiar de equipo y guardar una copia de los archivos recibidos. Canal distingue publicación local y entregas a otros equipos.
- En escritorio, Flash permite leer y responder junto al editor, buscar con **Ctrl + F** y enviar el mensaje con **Ctrl + Intro**. Se puede pegar en el editor vacío y seguir escribiendo sin pulsarlo antes. La ventana compacta permite alternar entre el editor y la conversación sin perder la posición de lectura.
- En Windows, el chat de Flash actualiza la lista al terminar varios archivos seguidos. Una solicitud rechazada, una caducada y un envío sin confirmar muestran estados distintos.
- Flash distingue el silencio de la red de un bloqueo indicado por el sistema. Si Windows solo puede recibir, **Mostrar mi IP para recibir** ayuda a iniciar el envío desde el otro equipo sin cambiar los ajustes de la VPN.
- En ambos equipos, la búsqueda de Flash permite incluir otras conversaciones sin cambiar el destino del borrador. Si falla el guardado, el aviso indica qué revisar en el receptor.
- En Windows, recibir varios archivos con el mismo nombre a la vez podía fallar al guardarlos. Qetara vuelve a intentar el cambio de nombre si Windows lo bloquea brevemente y conserva los archivos que ya existían.
- Android recuerda el nombre que eliges para Flash. Puedes volver al nombre original antes de activarlo.
- Los dos clientes conservan el texto anterior si el nuevo nombre no cabe. Al guardar nombres y apodos largos se evitan los cortes en medio de un emoji de dos unidades. En Android, si el destinatario no tiene nombre, el reintento de Chat conserva su dirección como referencia.
- Los borradores de Chat y Canal del escritorio se conservan por conversación. La interfaz sigue el idioma del sistema en español o inglés. Al compartir archivos se puede revisar el lote, quitar un elemento y cancelar el envío.
- **Copiar sesión** en Windows y **Pegar código o sesión** en Android permiten revisar el destino y ambos datos antes de usarlos. El PIN de Windows se oculta de nuevo al cambiar la sesión o perder el foco.
- Si la primera consulta salió y nadie responde, Flash vuelve a buscar una sola vez sin ampliar la espera. También se puede buscar por IP. Los dos clientes evitan usar adaptadores de VPN reconocidos para anunciar Flash. Windows descarta resultados de la red anterior. Qetara respeta la política de acceso local del sistema.
- Un envío de Flash sin acuse final queda como **Entrega sin confirmar**. El mensaje podría haber llegado. Antes de repetirlo, comprueba la recepción con la otra persona.
- Las [pruebas de interfaz y conexión](docs/EXPERIENCE-2026-12-16.md) incluyen ambos idiomas, el teclado del emulador, cuatro tamaños de ventana en Windows y transferencias entre ambos.

## 1.4.5 — publicada

- Flash incorpora envío de texto en Android y escritorio, con aprobación en ambos equipos y acciones explícitas para copiar y pegar. Conserva espacios, saltos de línea y Unicode válido, con un límite de 16 KiB en UTF-8; los equipos anteriores pueden recibirlo como un archivo TXT.
- Las pantallas Flash reúnen la selección de receptor, archivos y texto, y distinguen los resultados de texto de los de archivo. El borrador editado durante un envío se conserva al llegar la confirmación.
- El chat Android conserva los saltos de línea internos del mensaje y explica cómo volver a escribir cuando sólo se muestra el historial guardado. Con letra grande prioriza el destinatario en un encabezado compacto; «Ir al último mensaje» pasa al menú Más para no tapar la conversación.
- En Android, las decisiones de aprobación Flash se colocan en una columna para evitar que textos ampliados se solapen. Un texto entrante que falla la integridad muestra el error de texto sin presentarse como recibido.
- Compartir sustituye el aviso transitorio «Enviando» por el resumen final del lote; la revisión de archivos está disponible también para selecciones de uno a tres elementos.
- En escritorio, las solicitudes de archivos del canal se encolan, evitan duplicados automáticos y se cancelan al revocar la sesión o salir del canal. La interfaz diferencia una solicitud aceptada de la recepción del archivo.
- Los errores de conexión bloqueada o sin ruta en escritorio orientan a revisar la red local, VPN y firewall, conservando mensajes distintos para los permisos de archivos. La interfaz de escritorio continúa en español; la cobertura bilingüe descrita en la validación corresponde a Android.
- El [informe de validación](docs/VALIDATION-1.4.5.md) describe las pruebas de identidad del receptor. La ronda S corrigió la pérdida de confirmación al conocer la identidad del mismo destino. En la ronda T se recibió un archivo de 16 MiB sin pedir otra confirmación. El informe explica el alcance de esa prueba y la [preparación de la publicación](docs/RELEASE-CLOSURE-1.4.5.md).

## 1.4.4 — publicada, 2026-10-08

- Android incorpora traducciones al español y al inglés de la interfaz, las notificaciones y los mensajes de error. Sigue el idioma del dispositivo y permite elegir el idioma de la aplicación desde Android 13.
- Las fichas de tienda incluyen el icono clásico, y la receta F-Droid configura la detección de versiones mediante etiquetas. La [validación de 1.4.4](docs/VALIDATION-1.4.4.md) conserva las evidencias de esa entrega.

## 1.4.3 — publicada, 2026-10-07

- Android activa R8 y la reducción de recursos en la variante release, conservando el identificador y la clave de distribución. Se reduce el tamaño del paquete sin cambiar intencionadamente los flujos de uso ni el protocolo.
- La entrega se prepara para atender la revisión de F-Droid. Su compilación, ejecución y reproducibilidad se acreditan sobre el nuevo commit; los resultados de 1.4.2 conservan su alcance histórico.

## 1.4.2 — 6 de octubre de 2026

- Android 16 reconoce su propia zona Wi-Fi como red disponible, utilizando las interfaces que informa el sistema. Se conserva el reconocimiento de Wi-Fi cliente cuando celular o VPN son la red predeterminada.
- Una búsqueda Flash fallida indica revisar dirección, red y disponibilidad del otro equipo. Ya no utiliza el mensaje de una entrega sin confirmar cuando aún no se envió ningún archivo.
- Paquetes Android y Windows instalados localmente, con continuidad de firma Android y de preferencias e identidad PC. El alcance de las pruebas y los hallazgos pendientes están en la [revisión de UX](docs/UX_REVIEW-2026-10-05.md).

## 1.4.1 — candidata local, 5 de octubre de 2026

- Flash permite comparar y aprobar una vez por equipo todos los archivos de un lote; los lotes posteriores requieren otra aprobación. El diálogo muestra los archivos y el tamaño total.
- Se restaura la marca clásica con fondo marfil `#FFF7ED` y símbolo azul marino `#102A43`, conservando la geometría y el tema elegido para la aplicación.
- Se establece la referencia editable de Figma en la cuenta UNSA y el equipo `dev-UNSA`. Véase la [validación de lotes](docs/FLASH_BATCH_REVIEW-2026-10-05.md).

## 1.4.0 — candidata, pendiente de publicación

- Android adopta el identificador `io.github.intelognatanael.qetara`. Se instala como una aplicación nueva junto a las versiones privadas anteriores; sus preferencias, emparejamientos e historial no se importan automáticamente. Conserva los archivos que necesites antes de desinstalar la anterior.
- Android y escritorio renuevan la interfaz con tipografía Inter incluida localmente, colores coherentes, mayor claridad de las acciones y maquetación adaptable a ventanas pequeñas y texto ampliado.
- El símbolo conserva la geometría del icono móvil. En la cabecera Android se integra con el nombre sin recuadro y comparte su color en los temas claro y oscuro.
- Al activar Flash, PC inicia automáticamente la búsqueda de receptores, como Android. La búsqueda manual sigue disponible para actualizar la lista.
- PC y Flash permiten acumular archivos y enviarlos en orden; Flash mantiene la verificación y aceptación independiente de cada archivo.
- Las selecciones sucesivas de Android conservan su orden aunque el proveedor tarde en responder. Borrar o enviar una selección invalida las importaciones pendientes sin bloquear una selección nueva.
- Flash espera el resultado del archivo anterior antes de avanzar. Cancelar detiene los pendientes incluso si la confirmación del archivo actual ya estaba en camino.
- Los archivos ausentes o ilegibles bloquean el lote antes de iniciarlo; la selección se conserva para revisarla.
- Volver a elegir la misma URI en Flash Android no duplica su copia temporal. En Windows, cambiar las mayúsculas de una ruta tampoco duplica la selección.
- Cancelar una importación Flash recoge los temporales incluso cuando la escritura acaba justo antes de volver al hilo principal.

## 1.3.1 — 7 de septiembre de 2026

Corrección de Android, compatible con Qetara PC 1.3.0.

- Abrir un archivo recibido conserva el tipo MIME del proveedor o lo recupera del nombre cuando falta. Las fotos PNG/JPEG/HEIC se proponen como imágenes y los PDF siguen siendo PDF.
- Qetara solicita «Abrir con» para elegir una aplicación compatible sin fijar una predeterminada. Android puede abrir directamente si sólo hay una aplicación compatible. El acceso concedido se limita a leer ese archivo.
- Compartir, exportar a Descargas y Guardar una copia utilizan el mismo criterio de tipo de archivo.
- Las rutas `file://` de exportaciones anteriores se convierten a URI de contenido; el proveedor sólo incorpora la carpeta pública `Download/Qetara` necesaria para esas copias.

La corrección no inspecciona los bytes para adivinar un formato: un nombre sin extensión y sin metadatos sigue teniendo un tipo desconocido. Consulta [validación móvil 1.3.1](docs/VALIDATION-1.3.1-ANDROID.md).

## 1.3.0 — 7 de septiembre de 2026

- Flash se activa expresamente en Android y PC para compartir archivos por la misma red local sin crear ni escribir credenciales. Empieza apagado y caduca a los 30 minutos.
- Ambas plataformas comparten descubrimiento, canal cifrado, verificación y aceptación por archivo, progreso, cancelación y resultado. Las solicitudes vencen y una aceptación tardía no reactiva la función.
- Flash conserva la sesión habitual y sus controles avanzados. La dirección IP local sirve como alternativa a la búsqueda cuando la red permite conexiones directas.
- Se distingue el estado cerrado de la sesión en la vista Completo de Android y se aclaran los estados de búsqueda y conexión Wi-Fi Direct.

### Privacidad de Android integrada en esta entrega

- El PIN empieza oculto en las vistas normal y Completo, con controles Mostrar y Ocultar. Cambiar de sesión, recrear la pantalla o pausar la aplicación vuelve a ocultarlo; editarlo conserva el foco. También lo oculta al perder el foco de la ventana, aunque la actividad siga activa. Mostrarlo requiere que Qetara esté activa y tenga el foco; recuperarlo no revela el PIN automáticamente.
- Los botones de copia y la selección de texto marcan el portapapeles como sensible. El contenido se conserva para pegarlo, y los sistemas compatibles pueden ocultar su vista previa.
- Android 13 y posteriores reciben la indicación de ocultar la miniatura guardada de Qetara en aplicaciones recientes. La transición en directo depende del sistema: el nuevo manejo del foco no elimina un fotograma que Android ya haya capturado. Las capturas voluntarias en primer plano siguen permitidas.
- El descubrimiento público deja de indicar si el anfitrión confía en quien consulta. La disposición del protocolo y la autenticación se mantienen compatibles.
- Las reglas de copia de seguridad excluyen explícitamente los dominios de datos privados, incluida la transferencia entre dispositivos y el almacenamiento protegido del dispositivo.

Estas mejoras se evaluaron previamente como candidatas Android 1.2.1. La compilación 05 superó seis recorridos de privacidad en emulador Android 16, con dos comprobaciones de Recientes. La validación física comenzó con una actualización autorizada de 1.0 a la compilación 04 en un CPH2743 con Android 16, conservando instalación y permisos sin borrar datos; después se instaló 05. El teléfono quedó pausado antes de verificar allí el nuevo manejo del foco. Los resultados y límites de 1.3.0 se registran en [Validación](docs/VALIDATION.md).

## 1.2.0 — 6 de septiembre de 2026

Esta actualización se centra en conservar el trabajo preparado y recuperarse de interrupciones.

- Android conserva los presentadores al recrear la pantalla y guarda el estado recuperable de la sesión y de los borradores. Girar el dispositivo no debe cambiar las credenciales ni descartar adjuntos.
- Una selección restaurada con archivos inaccesibles muestra un aviso junto al selector. La importación desde Compartir se consume una sola vez y no reaparece tras borrar la selección y girar la pantalla.
- Las preferencias heredadas alinean el modo LAN/Direct visible con la ruta elegida, conservando la vista Avanzada.
- Las selecciones de destinatarios expresas se conservan aunque un equipo deje de estar disponible; el envío espera una selección válida y no cambia silenciosamente a otro miembro.
- El emparejamiento manual con PC conserva el foco al editar código y PIN. Un destino que requiere acción del usuario deja de provocar reintentos automáticos al actualizarse el descubrimiento.
- Los avisos de Android ocupan espacio encima de la navegación. Cerrar una sesión ya no bloquea el primer toque en Chat mientras aparece la confirmación. En pantallas pequeñas, el editor conserva espacio cuando coinciden el teclado y un aviso; la descripción accesible identifica al destinatario.
- Windows permite cancelar el envío de mensajes y corta las conexiones y los lotes pendientes. Preparar otro adjunto no habilita un segundo envío simultáneo.
- Los resultados del chat se atribuyen a su conversación. Un envío parcial al canal conserva los componentes pendientes del borrador y explica el alcance de un nuevo envío manual.
- El receptor conserva un recibo del destino antes de publicar los bytes verificados. Tras un cierre de proceso en esa frontera, el mismo intento reconoce el archivo completo sin generar una segunda copia. Los recibos anteriores mantienen su formato compatible.
- Los selectores de archivos de Windows pertenecen a la ventana de Qetara y los estados tardíos del receptor no reactivan visualmente una sesión caducada.
- El empaquetado verifica los fuentes correspondientes del runtime, su inventario y versión, y los incluye en la distribución Windows.

Los resultados y los límites de esta actualización se documentan en [Validación](docs/VALIDATION.md). La evidencia anterior se conserva en [Validación de 1.1.0](docs/VALIDATION-1.1.0.md).

## 1.1.0 — 6 de septiembre de 2026

Esta versión convierte la base Android y PC en una entrega local instalable, con una experiencia de conexión, envío y recuperación más clara.

- Android organiza Conectar, Enviar, Chat, Canal y Descargas, adapta la navegación al tamaño del texto y pide permisos cuando una acción los necesita.
- La sesión se confirma antes de ofrecer el envío. La dirección manual, el transporte y el equipo seleccionado se mantienen coherentes.
- Cerrar sesión detiene la recepción y los envíos, conserva los archivos y mantiene la sesión cerrada al volver a abrir la aplicación. La reactivación espera el cierre de los trabajos anteriores.
- Los adjuntos y borradores conservan su contexto de envío, conversación o canal. Descargas incorpora búsqueda, orden y apertura o compartición.
- El chat mantiene la escritura y el envío accesibles con el teclado abierto en pantallas pequeñas y con texto ampliado. Los envíos completados conservan una confirmación visible.
- PC incorpora espacios de compartir, recibir, mensajes, actividad y ajustes, con destino visible, progreso y cancelación.
- El intercambio automático de credenciales entre Android usa un canal Noise autenticado y aprobación por huella. El mecanismo heredado en texto plano se rechaza. El PC utiliza código y PIN manuales.
- Los mensajes de grupos Wi-Fi Direct se restringen al grupo activo y a participantes observados en su interfaz; la confianza histórica de la LAN no acredita pertenencia al grupo.
- Los receptores limitan conexiones simultáneas, validan tamaños y nombres, verifican contenido antes de publicar y conservan archivos anteriores al repetir nombres.
- Se añaden licencia MIT, avisos de terceros accesibles sin conexión, guías de uso y contribución, scripts de verificación y empaquetado, y configuración de CI.
- Android dispone de configuración de firma de distribución mediante variables de entorno. Windows incluye un runtime Java actualizado, con sus avisos y fuentes correspondientes en la entrega.

El detalle de comprobaciones y sus límites se registra en `docs/VALIDATION.md`. La configuración para otros sistemas operativos no equivale a haber ejecutado sus instaladores. El repositorio remoto permanece con su visibilidad original.
