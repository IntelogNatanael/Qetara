# Flash en Android y PC

Flash permite compartir texto y archivos puntuales por la red local sin preparar credenciales. Es una función que activas cuando la necesitas y está apagada al iniciar Qetara. No requiere cuenta ni internet. Ambos dispositivos deben usar una versión de Qetara compatible con la función que vas a utilizar.

## Flash en la versión en desarrollo

Antes de activar Flash en Android, puedes usar **Cambiar nombre** y **Guardar nombre**. Elige un alias que puedas compartir en esa red. El nombre se conserva en el dispositivo. Cada activación tiene una identidad temporal distinta.

En Android puedes elegir uno de los primeros equipos cercanos o abrir **Elegir receptor** para ver la lista completa. **Detalles** muestra el tiempo restante y las direcciones locales. En el escritorio, la conversación aparece junto al editor. Si la ventana es estrecha, pulsa **Chat** para pasar de un panel al otro. **Volver** permite seguir trabajando en otra pantalla sin apagar Flash.

El mensaje más reciente queda junto al editor en Android y al final de la conversación en el escritorio. **Ver todos** reúne la actividad de los demás equipos. **Responder** selecciona el equipo del mensaje si esa misma sesión sigue disponible. Si ya tenías algo preparado para otro destino, puedes cancelar el cambio o trasladar el borrador y sus adjuntos. Elegir un equipo nunca inicia el envío.

Si el otro equipo reinicia Flash en la misma dirección, verás **Nueva sesión de Flash** antes de trasladar un borrador. Comprueba el nombre y la dirección. **Usar nueva sesión** deja el texto y los adjuntos preparados. **Cancelar** los mantiene para el destino anterior. También puedes apagar y volver a activar Flash sin cerrar Qetara. Se conserva el contenido pendiente y debes elegir de nuevo el destinatario.

La vista conserva hasta 20 resultados en total durante el uso de Flash. La lupa filtra por texto, nombre de archivo, equipo o dirección en la conversación visible. También puedes usar **Ctrl + F** en el escritorio. Para incluir otras conversaciones sin cambiar de destinatario, pulsa **Ver todos**. Mientras escribes una consulta, la acción se llama **Buscar en todos los chats** en Android y **Buscar en todos** en Windows. El número que ves antes de buscar cuenta los resultados de otros chats. Puedes leer los textos largos completos y copiar el contenido exacto. Si llega un mensaje mientras lees, la vista conserva tu posición y te ofrece ir al final. En Android, **Guardar una copia** permite elegir un destino para el archivo recibido.

Si Qetara no consigue guardar el contenido, revisa el espacio libre en el receptor. En Windows comprueba también los permisos de la carpeta y si otra aplicación tiene abierto el archivo. En un lote, comprueba primero qué elementos ya se guardaron para evitar duplicados.

### Si el móvil deja de responder con la pantalla apagada

Prueba con Flash abierto y las pantallas encendidas. En la versión de Android en desarrollo, **Flash → Detalles → Mantener la pantalla encendida** evita que se apague por inactividad mientras ves esa sesión. Empieza desactivada. Consume más batería y deja el chat a la vista, así que úsala solo cuando lo necesites. Puedes bloquear el teléfono manualmente. Al cerrar la pantalla de Flash o acabar la sesión, Qetara deja de pedir que la pantalla permanezca encendida.

Si hubo una entrega sin confirmar, comprueba en el otro equipo si el contenido llegó antes de enviarlo de nuevo. La [prueba con el teléfono bloqueado](EXPERIENCE-2026-12-16.md#el-oppo-con-la-pantalla-bloqueada) se hizo sin VPN.

### Si el otro equipo no aparece

1. Abre **Detalles** en el otro equipo y comprueba que Flash siga activo. Los dos deben compartir una red local que permita la comunicación entre dispositivos.
2. Pulsa **Volver a buscar** en Android o **Buscar** en el selector del escritorio. Si la búsqueda termina sin respuesta, prueba **Buscar por dirección IP** en Android o **Buscar por IP** en el escritorio. Escribe la dirección del otro equipo. En escritorio puedes indicar también el puerto que muestra. Pulsa **Intro** o **Buscar esta dirección**. En Android también puedes usar la lupa del teclado.
3. Espera la respuesta y elige el equipo que corresponda. Al reiniciar Flash cambia su identidad, aunque la dirección sea la misma. Los borradores preparados para la sesión anterior requieren confirmación antes de enviarse a la nueva.
4. Un aviso de que el sistema impidió la conexión indica una restricción local. Una búsqueda sin respuesta también puede deberse a que el otro equipo apagó Flash, cambió de red o tiene otra dirección. Comprueba esos datos y, si usas una VPN, revisa si permite el acceso a la red local.
5. Si la búsqueda falla, pulsa **Mostrar mi IP para recibir** cuando esté disponible. En el otro equipo busca esa IP, elige el receptor y compara los cuatro grupos del código antes de aceptar el envío en ambos equipos. Es posible que solo funcione en esa dirección. Buscar nunca reenvía el borrador.

Cada búsqueda automática espera hasta diez segundos. Si el primer anuncio salió y ningún equipo contestó, Flash repite la consulta una vez al cabo de un segundo y medio. Solo utiliza direcciones de difusión que siguen disponibles. Al buscar una IP, recibir una respuesta válida o desactivar Flash se cancela el reintento. La consulta no incluye el mensaje ni los adjuntos.

En la versión de escritorio en desarrollo, Flash evita enviar búsquedas automáticas por los adaptadores que reconoce como VPN o virtuales. Si esa es la única conexión compartida, prueba con la IP privada del otro equipo. Si la red no permite el tráfico entre ambos, la conexión directa también puede fallar. Consulta los [pasos para Proton VPN](USER_GUIDE.md#si-usas-proton-vpn).

La [revisión de diciembre](EXPERIENCE-2026-12-16.md) explica los cambios locales respecto a [la versión 1.4.5 publicada](FLASH_UX-2026-12-16.md).

## Un envío completo

1. Conecta ambos equipos a la misma red local. Abre **Flash** en Qetara y actívalo en los dos.
2. En el equipo que envía, pulsa **Adjuntar** o **Agregar archivos**. Puedes añadir más archivos y revisar la selección antes de enviarla.
3. Elige el equipo receptor. Puedes cambiarlo antes del envío. Si no aparece, sigue los pasos de [búsqueda por dirección](#si-el-otro-equipo-no-aparece).
4. Inicia el envío. La solicitud muestra el equipo, el número de archivos, el tamaño total y la lista completa con sus tamaños. Desplázate por la lista si es larga. Revisa la selección y compara los cuatro grupos del código en ambas pantallas: deben coincidir exactamente. Acepta una vez en cada equipo para todo ese lote, únicamente después de compararlos; si no coinciden, rechaza. Qetara procesa los archivos en orden sin volver a pedir el código entre ellos.
5. Sigue el progreso del lote. El resultado de cada operación confirma si el receptor terminó de guardar y verificar ese archivo. Puedes cancelar durante la espera o la transferencia y abrir los archivos recibidos cuando terminen.
6. Desactiva Flash para dejar de estar disponible. También termina automáticamente al cumplirse 30 minutos desde la activación.

El envío requiere una decisión expresa en ambos dispositivos. La aprobación cubre únicamente la selección mostrada en ese lote y su conexión. No autoriza archivos añadidos después, otro lote ni una nueva conexión: un nuevo intento exige comparar y aceptar otra vez. Compartir la Wi-Fi, ver un nombre familiar o haber usado Qetara anteriormente no acepta una transferencia por sí solo. No es necesario escribir la verificación: se compara visualmente.

## Texto y portapapeles

Para intercambiar mensajes de Flash, usa Qetara 1.4.5 o posterior en ambos equipos. Elige el receptor, escribe o usa **Pegar** y pulsa **Enviar texto** o **Enviar mensaje**, según la versión. Compara la verificación y acepta en ambos equipos, igual que con los archivos. **Copiar** permite recuperar el contenido exacto de un resultado de texto enviado o recibido.

El mensaje y los archivos se envían por separado. En Android, al preparar adjuntos se reserva una copia privada de cada archivo. Si falta espacio, quita los adjuntos que ya no necesites o elige menos archivos. Al desactivar y reactivar Flash durante el mismo proceso puedes volver a usar la selección pendiente. [Cómo se retiran las copias](PRIVACY.md#flash-activación-y-consentimiento). Si el texto se rechaza o falla, permanece en el editor. La confirmación de entrega limpia el borrador enviado y conserva los cambios que hayas escrito después. El límite es de 16 KiB de texto UTF-8. Los saltos de línea y los espacios forman parte del mensaje. En escritorio usa **Intro** para añadir una línea y **Ctrl + Intro** para enviar el mensaje.

Si la versión en desarrollo muestra **Entrega sin confirmar**, pregunta al otro equipo si le llegó el texto antes de repetir el envío. El mensaje puede haber llegado aunque la respuesta se haya perdido. Qetara no lo vuelve a enviar por su cuenta.

El texto recibido aparece en la conversación de Flash con la acción **Copiar**. Los mensajes de texto nuevos de Flash no aparecen como documentos en Descargas. Para conservar el historial en Android, usa **Chat**.

## Qué permanece y qué termina

La activación y su identidad son temporales y no se restauran después de cerrar el proceso. Una nueva activación genera otra identidad. Desactivar o agotar el tiempo detiene las conexiones y las solicitudes pendientes; una aceptación tardía no reabre Flash. Los archivos ya recibidos permanecen guardados.

En Android, la notificación permite reconocer y detener la sesión activa mientras consultas otras pantallas. En PC, la sesión permanece activa al volver a otro espacio de Qetara. La recepción habitual y Flash se controlan por separado: cerrar uno no debe confundirse con cerrar el otro.

En Android, los archivos recibidos se guardan en Qetara y se publican en Descargas cuando el sistema lo permite. Puedes abrirlos o guardar otra copia. En el escritorio, **Carpeta** abre la ubicación indicada en Flash.

## Privacidad y límites

La búsqueda local expone el nombre del equipo, una identidad temporal, su dirección y disponibilidad a otros equipos de la red. Los nombres son informativos y no demuestran identidad. Los metadatos del archivo y su contenido viajan por un canal cifrado Noise XX; la comparación en ambas pantallas es necesaria para verificar el canal sin credenciales previas. Consulta [Privacidad](PRIVACY.md) y [Protocolo](PROTOCOL.md).

La interfaz permite seleccionar varios archivos a la vez o agregarlos en selecciones sucesivas. Cada solicitud fija una selección de hasta 128 archivos y requiere una confirmación por equipo. Cada archivo conserva su progreso, verificación de integridad y resultado. Si rechazas, cancelas o falla una operación, el lote se detiene y conserva los archivos no enviados para que puedas revisarlos o volver a intentarlo. Los archivos ya guardados permanecen: el lote no se deshace como una unidad. No reanuda automáticamente una transferencia interrumpida: elimina el parcial cuando detecta el corte o la cancelación y permite volver a enviarlo. Un cierre abrupto del proceso puede dejar temporales o una reserva vacía; no ofrece recuperación automática después de un fallo del proceso. Un archivo completo puede haber llegado aunque se pierda la confirmación final; comprueba el receptor antes de repetirlo. Los archivos con el mismo nombre no sustituyen los anteriores. La conexión habitual mantiene sus funciones de mensajes, lotes y recuperación.

Para enviar varios archivos con una sola confirmación, ambos equipos necesitan una versión compatible con lotes Flash. Si el otro equipo usa una versión anterior, actualízalo o envía un archivo cada vez; Qetara no convierte silenciosamente un lote en solicitudes individuales. El envío de un único archivo mantiene la compatibilidad con Flash v1.

Flash utiliza TCP y UDP 8989. Las redes invitadas, algunos routers y el firewall pueden impedir el acceso. Una dirección manual solo sustituye la búsqueda; no cambia las restricciones de la red. Esta implementación admite direcciones IPv4 locales, privadas o de enlace local; no es una función para publicar archivos en internet.
