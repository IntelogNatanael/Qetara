# Qetara para Windows

Qetara permite compartir archivos y conversar entre equipos de una misma red local. Puedes conectar una PC con Android o con otra PC, sin crear una cuenta ni subir los archivos a un servicio de almacenamiento.

Esta guía describe la [versión en desarrollo](EXPERIENCE-2026-12-16.md). Si usas 1.4.5, algunas acciones y nombres pueden variar.

## Flash opcional

Usa **Flash** para intercambiar un mensaje o archivos sin configurar código de sesión ni PIN. Antes de activarlo revisa tu nombre visible y la carpeta de recepción. Si cambias el nombre en Ajustes durante una activación, el nombre nuevo se anunciará al volver a activar Flash.

1. Activa **Flash** en ambos equipos. Si la lista está vacía, elige **Buscar equipos** o **Buscar por IP**. Para buscar por IP, escribe la dirección local del otro equipo y pulsa **Intro**. Revisa el equipo encontrado y selecciónalo.
2. Escribe o pega el mensaje. **Intro** añade una línea y **Ctrl + Intro** envía el texto. Para enviar archivos, pulsa **Adjuntar** o arrástralos a la ventana. Los adjuntos tienen su propio botón de envío.
3. Comprueba el nombre y la dirección del equipo. Si envías archivos, revisa también sus nombres y tamaños. Compara los cuatro grupos del código en las dos pantallas y acepta solo si coinciden. La aprobación cubre ese mensaje o ese lote. Con muchos archivos, desplaza la lista para revisar los nombres. El código y las acciones siguen a la vista.
4. Consulta la conversación para ver qué llegó. En ventanas compactas, **Chat** abre la conversación y **Volver al mensaje** recupera el editor. **Responder** prepara el destino de la respuesta. **Ctrl + F** busca dentro de la vista actual. **Buscar en todos** amplía la consulta al resto de los chats de Flash sin cambiar el destinatario.

Si se rechazó la solicitud, respeta la decisión del otro equipo. Si caducó, compara el nuevo código en ambos equipos al volver a intentarlo. Si aparece **Entrega sin confirmar**, consulta al receptor antes de repetir el envío. El contenido podría haber llegado. En una ventana compacta, pulsa el aviso junto a **Chat** para leer los detalles. Puedes cerrarlos con **Esc** y volver al borrador. Abrir el aviso no repite el envío.

**Volver** deja Flash activo mientras usas otra pantalla. Cada activación dura 30 minutos y **Desactivar** termina únicamente Flash. La [guía de Flash](FLASH.md) incluye el recorrido completo y las alternativas si no aparece el equipo.

## Abrir Qetara

Extrae la carpeta completa de la distribución para Windows y abre **Qetara.exe**. Conserva las carpetas que acompañan al ejecutable: forman parte de la aplicación.

La ventana se adapta al área disponible del monitor. Si una vista tiene más contenido del que cabe, usa la rueda del ratón o la barra de desplazamiento del lateral derecho.

| Vista | Para qué sirve |
| --- | --- |
| **Compartir** | Revisar uno o varios archivos y elegir el equipo que los recibirá. |
| **Recibir** | Activar la recepción, elegir dónde guardar y revisar archivos recibidos. |
| **Mensajes** | Conversar directamente o participar en el Canal Wi-Fi. |
| **Actividad** | Revisar operaciones y errores de esta apertura de Qetara. |
| **Ajustes** | Cambiar el nombre del equipo, puerto, duración de sesión y reintentos. |

## Conectar dos equipos

Ambos equipos deben usar **el mismo código de sesión y el mismo PIN**.

1. En la PC que recibirá, abre **Compartir** o **Recibir** y pulsa **Crear sesión**.
2. Qetara genera un código de ocho caracteres y un PIN de seis dígitos. Usa **Ver** para mostrar el PIN si necesitas leerlo.
3. Pulsa **Activar recepción aquí**, o ve a **Recibir → Activar recepción**.
4. En el otro equipo, introduce ese código y PIN. En Android, utiliza la conexión manual de su vista de conexión.
5. Indica la dirección de la PC receptora si no aparece al buscar equipos. Se muestra en **Recibir** cuando está activa y en **Ajustes → Red local**.

Puedes consultar el código y el PIN con la recepción en marcha. Para modificarlos, detén la recepción y espera a que terminen los envíos. Si cambias de ventana o creas otra sesión, el PIN vuelve a ocultarse.

**Copiar sesión** coloca el puerto, el código y el PIN en el portapapeles del PC. Si solo hay una dirección de Wi-Fi o Ethernet disponible, la incluye. Cuando se ofrecen varias direcciones o solo hay una VPN, elige la IP que el otro equipo ve para este PC o pulsa **Copiar sin IP**. Comparte estos datos únicamente con la persona que va a conectarse.

Para conectar con Android, usa el puerto **8988**. Si los datos de la sesión ya están en el portapapeles de [Android](ANDROID_GUIDE.md#primer-uso-con-un-pc), selecciona el PC en el teléfono y pulsa **Pegar código o sesión**. Revisa el destino antes de pulsar **Usar esta sesión**. En Android 1.4.5, introduce el código y el PIN por separado.

Si la sesión ya se creó en Android o en otra PC, escribe sus datos en la tarjeta **Sesión compartida**. **Crear otra sesión** generaría datos distintos. Que el código y PIN sean válidos no confirma que coincidan con los del receptor; la comprobación ocurre al conectar.

Qetara PC usa emparejamiento manual. No entrega el código ni el PIN a quien los solicite por red.

Al conectar una PC nueva a un receptor Android, el teléfono puede pedir que apruebes ese equipo antes de recibir contenido. Compara la huella que muestra la solicitud con **Ajustes → Este equipo** en la PC. Si coincide, aprueba el equipo en el teléfono y vuelve a enviar desde la PC. La huella identifica la clave pública del dispositivo; no es el código ni el PIN de sesión.

## Enviar archivos desde la PC

1. Abre **Compartir**.
2. Arrastra uno o varios archivos sobre la ventana o pulsa el área de selección. Puedes volver a agregar archivos sin perder los ya elegidos.
3. Pulsa **Buscar equipos** y selecciona el receptor. También puedes escribir su IP o nombre de equipo.
4. Comprueba que el receptor esté activo y que ambos equipos tengan la misma sesión.
5. Pulsa **Enviar archivos**.

El estado distingue la preparación, el envío y la verificación por el receptor. Qetara confirma el envío después de que el otro equipo haya aceptado y verificado el archivo.

- La PC procesa los archivos seleccionados en orden. Los completados desaparecen de la selección; si cancelas o falla uno, conserva los que todavía no se enviaron.
- Para compartir una carpeta, comprímela primero en un archivo.
- **Quitar todos** retira la selección; no elimina los originales.
- **Cancelar envío** detiene el envío en curso. Si vuelves a enviar el mismo archivo al mismo destino, Qetara puede aprovechar los datos parciales que conserve el receptor.
- Los reintentos automáticos mantienen la identidad de la operación. Un intento ya registrado por el receptor puede confirmarse sin guardar otra copia.

## Recibir y encontrar lo recibido

En **Recibir**, elige la carpeta de destino antes de activar la recepción. La carpeta inicial es **Downloads/Qetara**, normalmente mostrada dentro de **Descargas** por el Explorador de Windows.

Cuando el receptor esté disponible, la cabecera indica **Disponible para recibir**. Durante una transferencia se muestra el progreso y, al terminar, aparece un aviso y una entrada en **Archivos recientes**.

- **Abrir carpeta** abre la carpeta de destino.
- **Ver en carpeta** abre la ubicación del archivo recibido.
- Si ya existe un archivo con el mismo nombre, Qetara guarda la nueva copia con otro nombre; conserva el anterior.
- Los archivos sólo se publican en la carpeta de destino después de verificar su integridad. Los datos de una recepción incompleta permanecen en una subcarpeta de trabajo para permitir la reanudación.
- **Detener recepción** cierra la recepción. Los archivos que ya se guardaron permanecen en su carpeta.

Los datos de sesión y la carpeta quedan fijos mientras el receptor está activo. Detén la recepción para cambiarlos.

## Mensajes, archivos adjuntos y conversaciones

### Chat directo

Abre **Mensajes → Chat directo**, elige un equipo y escribe el mensaje. Puedes adjuntar un archivo, enviar texto o enviar ambos.

Pulsa **Enviar** o utiliza **Ctrl + Enter**. **Enter** sin Ctrl añade un salto de línea. Cada mensaje admite hasta 2000 caracteres.

Para recibir respuestas en tu PC, activa también la recepción. Los dos equipos necesitan el mismo código y PIN.

Los borradores y adjuntos se mantienen separados por destinatario. Cambiar de conversación no coloca el borrador anterior en el nuevo chat. Si editas un texto mientras se está enviando, la confirmación del envío no elimina el nuevo contenido.

Durante el envío puedes preparar el siguiente texto o adjunto. La operación en curso conserva su propio contenido y puedes cancelarla; no empieza otra hasta que termine o se detenga. Si cambias de conversación, el resultado identifica al destinatario original.

Si un equipo deja de estar disponible, su conversación puede seguir leyéndose. Qetara no cambia silenciosamente el envío a otro destinatario.

### Canal Wi-Fi

Al abrir **Canal Wi-Fi**, participas en el canal de esta PC. Los mensajes se envían a los equipos detectados que también se hayan unido y utilicen la misma sesión. Usa **Salir del canal** para dejar de participar.

Un archivo compartido en el canal aparece como una oferta que los demás pueden descargar. Para descargarlo en tu PC, activa **Recibir**. La opción de descarga automática está desactivada inicialmente; puedes activarla en la vista del canal.

La oferta necesita que el equipo que conserva el archivo siga disponible. El archivo no se sube a un servidor central. Al salir del canal, detener la recepción, cambiar de sesión o cerrar Qetara se retiran las ofertas de esta PC y se cancelan sus envíos del canal. Se atiende una descarga del canal a la vez; si está ocupada, el otro equipo puede volver a solicitarla al terminar.

Si sólo parte del canal confirma la entrega, Qetara muestra los recuentos y conserva lo pendiente en el borrador. Un nuevo envío manual vuelve a dirigirse a todos los equipos del canal que estén disponibles; algunos pueden recibirlo otra vez. Revisa el resultado antes de repetir.

### Avisos y borradores

Cuando llega un mensaje fuera de la conversación visible, aparece un aviso y aumenta el contador de mensajes nuevos. Abre **Mensajes** o selecciona la conversación que tenga mensajes pendientes.

Los mensajes, avisos, borradores y adjuntos pendientes de la interfaz se mantienen durante esta apertura de Qetara. **Los borradores no se guardan al cerrar la aplicación.** Los archivos ya recibidos sí permanecen en su carpeta.

## Sesión y preferencias

En **Ajustes** puedes elegir:

| Ajuste | Comportamiento |
| --- | --- |
| **Nombre visible** | Identifica el PC en el otro equipo. Al acercarte al límite verás un contador. Si lo superas, Qetara conserva el texto anterior. Selecciona una parte del nombre o pulsa **Ctrl + A** para reemplazarlo entero. |
| **Puerto** | Debe coincidir en ambos equipos. El valor inicial es 8988. |
| **Reintentos** | Entre 1 y 10. El valor inicial es 3. |
| **Sesión (minutos)** | Entre 1 y 1440. El valor inicial es 120 minutos. |

Pulsa **Guardar preferencias** para conservar los ajustes. La carpeta elegida también se recuerda.

La recepción termina al cumplirse la duración de la sesión. Actívala de nuevo cuando necesites seguir recibiendo. Puedes conservar el código y PIN o crear otra sesión para usar datos nuevos.

Las preferencias guardan el nombre, carpeta y opciones de conexión. **No guardan el código ni el PIN.** Qetara conserva por separado una identidad local de dispositivo para su funcionamiento.

## Si algo no funciona

### No aparece el otro equipo

Comprueba que Qetara esté abierto, la recepción esté activa y ambos equipos estén en la misma red. Pulsa **Buscar equipos** de nuevo o introduce la IP manualmente. Una red de invitados puede impedir que sus equipos se comuniquen entre sí.

Si cambiaste de Wi-Fi o conectaste un cable de red, utiliza **Ajustes → Red local → Actualizar red**. La búsqueda automática omite los adaptadores que Qetara reconoce como túneles o redes virtuales. Puedes introducir la IP del receptor. Con una VPN, comprueba si permite el acceso a la red local. Si la conexión directa al receptor también está bloqueada, introducir su IP no bastará. Consulta los [pasos para Proton VPN](USER_GUIDE.md#si-usas-proton-vpn).

Si el móvil dejó de responder, enciende su pantalla, abre Flash en ambos equipos y vuelve a buscar. En la [versión de Android en desarrollo](FLASH.md#si-el-móvil-deja-de-responder-con-la-pantalla-apagada) puedes mantener la pantalla encendida durante ese intercambio.

En **Flash**, si no aparece ningún equipo o falla la búsqueda por IP, pulsa **Mostrar mi IP para recibir**. Esta opción aparece cuando Qetara identifica una dirección local de Wi-Fi o Ethernet. En el otro equipo, abre Flash, busca esa IP y elige el PC. Algunas redes admiten el envío desde un solo lado. Si buscas de nuevo, Qetara conserva el mensaje y espera a que elijas un receptor.

### Windows pregunta por el acceso a la red

Si el Firewall de Windows pregunta por Qetara o Java, permite el acceso **sólo en la red privada que reconoces**. No hace falta habilitar redes públicas para compartir dentro de tu red privada. Qetara no cambia las reglas del firewall automáticamente.

En un equipo administrado por una organización, sigue la configuración de red de esa organización.

### El código o PIN no coincide

Comprueba los datos en el receptor. Si generaste una nueva sesión en uno de los equipos, actualiza también el otro. Detén la recepción antes de editar sus datos en la PC.

### El puerto está ocupado

Cierra otra instancia de Qetara que esté usando el mismo puerto, o elige otro puerto en **Ajustes** y utiliza ese mismo valor en el otro equipo.

### Falta espacio o no se puede guardar

Libera espacio en el receptor o elige una carpeta donde puedas guardar archivos. Después vuelve a enviar el archivo. Los mensajes de estado y **Actividad** indican el motivo del fallo.

### Se interrumpió la transferencia

Comprueba que el receptor siga activo y que la sesión no haya terminado. Vuelve a intentar el envío. Qetara puede reanudar un archivo parcial compatible; conserva siempre el archivo original hasta verificar la recepción.

## Alcance de esta versión de PC

- La conexión de PC funciona por la red local. Las modalidades de retransmisión y canales Wi-Fi Direct propias de Android no se implementan en PC; utiliza **Chat directo** o **Canal Wi-Fi**.
- El código y PIN permiten acceder a la sesión. La PC no identifica por sí sola a la persona que los está usando.
- Las conversaciones y la actividad de la interfaz no son un archivo permanente de mensajes.

En **Ajustes → Hecho para compartir → Licencias de código abierto** puedes leer y seleccionar los avisos y textos de licencia incluidos en la instalación. El diálogo se consulta sin conexión y dispone de barra de desplazamiento.
