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

### Si el móvil deja de responder al bloquearlo

Abre Flash en los dos equipos y vuelve a buscar con las pantallas encendidas. Si así funciona, en la versión de Android en desarrollo puedes activar **Flash → Detalles → Mantener la pantalla encendida** durante el intercambio. Desactívala al terminar para ahorrar batería. Bloquear el teléfono manualmente siempre es posible.

Si ya habías enviado algo, comprueba primero si llegó. **Volver a buscar** solo busca equipos. Repetir el envío puede crear una copia.

### Si usas Proton VPN

En la red en la que quieras compartir, revisa el equipo que usa Proton VPN. Si lo tienes en ambos, comprueba los dos. La [guía de Proton](https://protonvpn.com/es-es/support/lan-connections) describe el ajuste para los planes de pago. El [código de Proton para Android](https://github.com/ProtonVPN/android-app/blob/c27fe28ca9218b251dd3940a3cafaf58bc9b0ab8/app/src/main/java/com/protonvpn/android/settings/data/EffectiveCurrentUserSettings.kt#L99-L105) también condiciona su disponibilidad al plan. Al permitir la LAN, las conexiones locales salen del túnel de la VPN. Tenlo en cuenta antes de cambiar la configuración en una red compartida.

| Equipo | Qué puedes comprobar en Proton VPN |
| --- | --- |
| Android | **Ajustes → Conexión → Opciones avanzadas → Conexiones LAN**. Si cambias la opción con la VPN activa, sigue el aviso de reconexión. La opción adicional de conexión directa corresponde a enlaces sin router, como Wi-Fi Direct. |
| Windows | **Ajustes → Conexión → Opciones avanzadas → Permitir conexiones LAN**. Si cambias la opción, pulsa **Aplicar**. Para introducir una IP numérica en Qetara puedes dejar sin cambios la resolución de [nombres de dispositivos](https://protonvpn.com/es-es/support/local-dns-devices-by-name). |

1. Vuelve a buscar el equipo. Para Flash usa **Detalles** en el otro equipo y comprueba que siga activo. Para una sesión habitual comprueba que **Recibir** esté activo.
2. Si no aparece, usa la IP de Wi-Fi o Ethernet que muestre el otro equipo. Si responde, la conexión directa funciona aunque no haya llegado el anuncio. En Flash comprueba los cuatro grupos del código antes de aceptar el envío.
3. Si la conexión falla desde el PC, pulsa **Mostrar mi IP para recibir** en Flash cuando esté disponible. En el móvil usa **Buscar por dirección IP** y elige el PC. En la prueba con Proton Free en Windows funcionó el envío desde el teléfono al PC. La respuesta desde el PC quedó bloqueada. El resultado puede ser distinto en otra red o versión de Proton.
4. Si no aparece la opción de acceso a la LAN en tu plan, puedes mantener la VPN conectada y probar la dirección inversa. Si ambas direcciones están bloqueadas, deja el envío pendiente hasta disponer de una red que permita comunicar los equipos. Qetara respeta las restricciones y no cambia los ajustes de la VPN. Si decides desconectarla por tu cuenta en una red de confianza, vuelve a buscar antes de enviar.

## Instalar una actualización

Android exige que una actualización conserve el identificador de aplicación y la firma del paquete anterior. Usa las actualizaciones de F-Droid o el APK de distribución firmado de la entrega oficial. Un APK de depuración puede tener otra firma y no sustituir directamente tu instalación. Consulta las notas de la entrega antes de cambiar el origen de una instalación.

El [informe de validación](EXPERIENCE-2026-12-16.md) distingue las pruebas en emulador de los intercambios comprobados entre un teléfono Android y Windows por Wi-Fi.
