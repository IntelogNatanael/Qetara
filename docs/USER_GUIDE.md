# Usar Qetara

Qetara comparte archivos y mensajes directamente entre tus equipos, sin crear una cuenta. Mantén abiertas las aplicaciones durante el primer intercambio.

1. [Guía para Android](ANDROID_GUIDE.md): conectar, enviar, conversar y encontrar descargas.
2. [Guía para PC](DESKTOP_GUIDE.md): preparar una sesión, elegir destino y recibir archivos.
3. [Flash opcional](FLASH.md): texto y archivos por la red local sin escribir credenciales.
4. [Privacidad](PRIVACY.md): qué información permanece en cada equipo y qué se anuncia en la red.

## Compartir puntualmente con Flash

Abre **Flash** en ambos equipos y actívalo. Elige uno o varios archivos y el destinatario y solicita el envío. Revisa la lista y el tamaño total, compara los cuatro grupos de verificación y acepta una vez en cada dispositivo para ese lote. Qetara transfiere los archivos de uno en uno y confirma sus resultados por separado. La aprobación termina con ese lote; el siguiente requiere otra confirmación. Flash está apagado al iniciar el proceso y termina a los 30 minutos o al desactivarlo. La sesión habitual se controla por separado. Consulta [Flash](FLASH.md) para recibir, cancelar y abrir lo recibido.

Desde 1.4.5, también puedes escribir o pegar un mensaje y pulsar **Enviar texto**. Cada mensaje requiere aprobación en ambos equipos. Los mensajes y los archivos adjuntos se envían por separado; enviar archivos conserva el borrador. **Copiar** recupera el texto de un resultado enviado o recibido.

## Primer intercambio habitual Android ↔ PC

Conecta ambos a la misma Wi-Fi. En PC crea una sesión y activa la recepción. En Android elige **Misma Wi-Fi**, selecciona el PC o introduce su IP y copia su código de sesión y PIN. Confirma esos datos, elige uno o varios archivos y envíalos. Espera la confirmación antes de cerrar Qetara.

El código generado tiene ocho caracteres y el PIN seis cifras. Usa los que aparecen en la sesión activa. El intercambio automático de credenciales con aprobación de identidad está disponible entre Android compatibles; el PC utiliza código y PIN manuales.

En la versión en desarrollo puedes usar **Copiar sesión** en Windows y, si tienes esos datos en el portapapeles de Android, **Pegar código o sesión**. Ambos equipos conservan sus propios portapapeles. Revisa el nombre y la IP en Android antes de pulsar **Usar esta sesión**. En Android 1.4.5 de F-Droid introduce el código y el PIN por separado.

## Si no conecta

- Comprueba que el receptor sigue activo y que la sesión no caducó.
- Usa la dirección local del receptor si el descubrimiento no lo muestra. Si usas una VPN, comprueba si permite el acceso a la red local. La conexión por IP también necesita que el receptor sea accesible.
- Una red de invitados puede impedir la comunicación entre equipos incluso si comparten Wi-Fi.
- Si Windows solicita acceso de red, revisa el aviso y limita el permiso a una red privada de confianza. No hace falta desactivar el firewall.
- Entre dos Android compatibles puedes usar Wi-Fi Direct. Sigue los permisos y las indicaciones del sistema.

## Instalar una actualización

Android exige que una actualización conserve el identificador de aplicación y la firma del paquete anterior. Usa las actualizaciones de F-Droid o el APK de distribución firmado de la entrega oficial. Un APK de depuración puede tener otra firma y no sustituir directamente tu instalación. Consulta las notas de la entrega antes de cambiar el origen de una instalación.

La validación de esta entrega distingue las pruebas realizadas en el emulador y en Windows de los recorridos que necesitan dos equipos físicos. Consulta el informe de validación incluido con la distribución.
