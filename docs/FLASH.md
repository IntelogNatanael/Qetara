# Flash en Android y PC

Flash permite compartir texto y archivos puntuales por la red local sin preparar credenciales. Es una función que activas cuando la necesitas y está apagada al iniciar Qetara. No requiere cuenta ni internet. Ambos dispositivos deben usar una versión de Qetara compatible con la función que vas a utilizar.

## En la versión en desarrollo para Android

Al activar Flash, puedes elegir uno de los primeros equipos cercanos o abrir **Elegir receptor** para ver la lista completa. **Detalles** muestra el tiempo restante, tu dirección local, las opciones de avisos y **Apagar Flash**.

El mensaje más reciente queda junto al editor. La dirección del destinatario aparece bajo el nombre. **Ver todos** reúne la actividad de otros equipos e identifica cada interlocutor. **Responder** selecciona el equipo del mensaje, siempre que esa misma sesión siga disponible. Si ya tenías algo preparado para otro destino, puedes cancelar el cambio o trasladar el borrador y sus adjuntos. Cambiar de equipo nunca inicia un envío.

La vista conserva hasta 20 resultados en total durante el uso de Flash. **Buscar en Flash** filtra por texto, nombre del archivo, equipo o dirección en la conversación visible. Si buscas algo de otro equipo, abre **Ver todos**. Puedes copiar el contenido exacto de un mensaje y abrir los textos largos completos. Si llega otro mensaje mientras lees, toca **Nuevo mensaje** para ir al final. Para conservar un archivo fuera de Qetara, usa **Guardar una copia**. Cada envío mantiene su propia comparación del código en ambos equipos. Después de confirmar aquí, la pantalla indica si todavía falta la respuesta del otro equipo. Para conversaciones con historial guardado, usa **Chat**.

Si no ves el otro equipo, comprueba que ambos estén en la misma red, activa Flash en los dos y pulsa **Volver a buscar**. Si usas una VPN, revisa si permite acceder a la red local. Puedes probar **Buscar por dirección IP** con la dirección de **Detalles** del otro equipo. La búsqueda manual puede ayudar si la red bloquea los anuncios de descubrimiento. Tanto la conexión automática como la manual dependen de las reglas de la VPN y del router.

La [revisión de diciembre](FLASH_UX-2026-12-16.md) distingue estos cambios de la versión 1.4.5 publicada.

## Un envío completo

1. Conecta ambos equipos a la misma red local. Abre **Flash** en Qetara y actívalo en los dos.
2. En el equipo que envía, elige uno o varios archivos. Puedes volver a **Agregar archivos** para acumular otra selección; elegirlos todavía no comparte su contenido.
3. Al activar Flash, Qetara busca automáticamente otros equipos con Flash activo, tanto en Android como en PC. Selecciona el receptor de la lista. Puedes pulsar **Buscar** (Android) o **Buscar equipos** (PC) otra vez para actualizarla, por ejemplo si el otro equipo acaba de activar Flash. Si no aparece, usa su dirección IP local. En redes con aislamiento de clientes, ni la búsqueda ni la dirección manual pueden atravesar ese aislamiento.
4. Inicia el envío. La solicitud muestra el equipo, el número de archivos, el tamaño total y la lista completa con sus tamaños. Desplázate por la lista si es larga. Revisa la selección y compara los cuatro grupos del código en ambas pantallas: deben coincidir exactamente. Acepta una vez en cada equipo para todo ese lote, únicamente después de compararlos; si no coinciden, rechaza. Qetara procesa los archivos en orden sin volver a pedir el código entre ellos.
5. Sigue el progreso del lote. El resultado de cada operación confirma si el receptor terminó de guardar y verificar ese archivo. Puedes cancelar durante la espera o la transferencia y abrir los archivos recibidos cuando terminen.
6. Desactiva Flash para dejar de estar disponible. También termina automáticamente al cumplirse 30 minutos desde la activación.

El envío requiere una decisión expresa en ambos dispositivos. La aprobación cubre únicamente la selección mostrada en ese lote y su conexión. No autoriza archivos añadidos después, otro lote ni una nueva conexión: un nuevo intento exige comparar y aceptar otra vez. Compartir la Wi-Fi, ver un nombre familiar o haber usado Qetara anteriormente no acepta una transferencia por sí solo. No es necesario escribir la verificación: se compara visualmente.

## Texto y portapapeles

Para intercambiar mensajes de Flash, usa Qetara 1.4.5 o posterior en ambos equipos. Elige el receptor, escribe o usa **Pegar** y pulsa **Enviar texto** o **Enviar mensaje**, según la versión. Compara la verificación y acepta en ambos equipos, igual que con los archivos. **Copiar** permite recuperar el contenido exacto de un resultado de texto enviado o recibido.

El mensaje y los archivos adjuntos se envían por separado: enviar un lote no envía el borrador. Si el texto se rechaza o falla, permanece en el editor. La confirmación de entrega limpia el borrador enviado, pero conserva los cambios que hayas escrito después. El límite es de 16 KiB de texto UTF-8; los saltos de línea y los espacios forman parte del mensaje.

El texto recibido aparece en la actividad de Flash con la acción **Copiar**. Los nuevos mensajes recibidos por Flash no se ofrecen como documentos en Descargas. Usa Chat para mantener una conversación con historial guardado.

## Qué permanece y qué termina

La activación y su identidad son temporales y no se restauran después de cerrar el proceso. Una nueva activación genera otra identidad. Desactivar o agotar el tiempo detiene las conexiones y las solicitudes pendientes; una aceptación tardía no reabre Flash. Los archivos ya recibidos permanecen guardados.

En Android, la notificación permite reconocer y detener la sesión activa mientras consultas otras pantallas. En PC, la sesión permanece activa al volver a otro espacio de Qetara. La recepción habitual y Flash se controlan por separado: cerrar uno no debe confundirse con cerrar el otro.

Flash muestra el resultado de la operación dentro de su pantalla. En Android se pueden abrir desde allí; en PC, **Ver en carpeta** abre su ubicación para que elijas qué hacer con el archivo. En Android se publican en Descargas cuando el sistema lo permite; en PC se guardan en la carpeta indicada en Flash.

## Privacidad y límites

La búsqueda local expone el nombre del equipo, una identidad temporal, su dirección y disponibilidad a otros equipos de la red. Los nombres son informativos y no demuestran identidad. Los metadatos del archivo y su contenido viajan por un canal cifrado Noise XX; la comparación en ambas pantallas es necesaria para verificar el canal sin credenciales previas. Consulta [Privacidad](PRIVACY.md) y [Protocolo](PROTOCOL.md).

La interfaz permite seleccionar varios archivos a la vez o agregarlos en selecciones sucesivas. Cada solicitud fija una selección de hasta 128 archivos y requiere una confirmación por equipo. Cada archivo conserva su progreso, verificación de integridad y resultado. Si rechazas, cancelas o falla una operación, el lote se detiene y conserva los archivos no enviados para que puedas revisarlos o volver a intentarlo. Los archivos ya guardados permanecen: el lote no se deshace como una unidad. No reanuda automáticamente una transferencia interrumpida: elimina el parcial cuando detecta el corte o la cancelación y permite volver a enviarlo. Un cierre abrupto del proceso puede dejar temporales o una reserva vacía; no ofrece recuperación automática después de un fallo del proceso. Un archivo completo puede haber llegado aunque se pierda la confirmación final; comprueba el receptor antes de repetirlo. Los archivos con el mismo nombre no sustituyen los anteriores. La conexión habitual mantiene sus funciones de mensajes, lotes y recuperación.

Para enviar varios archivos con una sola confirmación, ambos equipos necesitan una versión compatible con lotes Flash. Si el otro equipo usa una versión anterior, actualízalo o envía un archivo cada vez; Qetara no convierte silenciosamente un lote en solicitudes individuales. El envío de un único archivo mantiene la compatibilidad con Flash v1.

Flash utiliza TCP y UDP 8989. Las redes invitadas, algunos routers y el firewall pueden impedir el acceso. Una dirección manual solo sustituye la búsqueda; no cambia las restricciones de la red. Esta implementación admite direcciones IPv4 locales, privadas o de enlace local; no es una función para publicar archivos en internet.
