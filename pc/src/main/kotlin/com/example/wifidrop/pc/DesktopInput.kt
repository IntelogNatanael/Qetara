package com.example.wifidrop.pc

import com.example.wifidrop.protocol.MAX_MESSAGE_CHARS
import java.io.File

/** UI validation must happen before protocol normalization, which can strip characters. */
internal fun desktopTokenInput(raw: String): String = raw.trim().map { char ->
    if (char in 'a'..'z') char.uppercaseChar() else char
}.joinToString("")

internal fun desktopValidToken(token: String) =
    token.length in 4..32 && token.all { it in 'A'..'Z' || it in '0'..'9' }

internal fun desktopValidPin(pin: String) = pin.length == 6 && pin.all { it in '0'..'9' }

internal fun desktopNumber(text: String, range: IntRange): Int? {
    val digits = text.trim()
    if (digits.isEmpty() || digits.length > range.last.toString().length || digits.any { it !in '0'..'9' }) return null
    return digits.toIntOrNull()?.takeIf { it in range }
}

internal fun desktopChatDropIssue(files: List<File>, attachmentPath: String): String? = when {
    files.size != 1 -> desktopCopy("Adjunta un solo archivo en Mensajes. Para enviar un lote usa Compartir o Flash.", "Attach one file in Messages. Use Share or Flash to send a batch.")
    attachmentPath.isNotBlank() && File(attachmentPath) != files.single() ->
        desktopCopy("Hay un adjunto en el borrador. Usa Cambiar para sustituirlo o Quitar para retirarlo.", "This draft already has an attachment. Select Change to replace it or Remove to take it out.")
    inspectDesktopSelectedFile(files.single()).problem != null -> desktopCopy("Suelta un archivo que se pueda leer.", "Drop a readable file here.")
    else -> null
}

/** Keep the complete draft editable. In particular, never slice a surrogate pair on paste. */
internal fun desktopMessageIssue(draft: String): String? {
    val excess = draft.trim().length - MAX_MESSAGE_CHARS
    if (excess <= 0) return null
    return if (excess == 1) desktopCopy("El mensaje supera el límite por 1 carácter. Acórtalo para enviar.", "This message is 1 character over the limit. Shorten it to send.")
        else desktopCopy("El mensaje supera el límite por $excess caracteres. Acórtalo para enviar.", "This message is $excess characters over the limit. Shorten it to send.")
}

internal fun desktopMessageBlocker(
    draft: String,
    attachment: DesktopFilesInspection,
    credentialsReady: Boolean,
    scope: DesktopChatScope,
    selectedPeer: DesktopLanPeer?,
    hasTarget: Boolean,
    receiverActive: Boolean,
    channelJoined: Boolean,
    connectionIssue: String? = null
): String? = when {
    desktopMessageIssue(draft) != null -> desktopMessageIssue(draft)
    attachment.files.isNotEmpty() && attachment.sendIssue != null -> attachment.sendIssue
    !credentialsReady -> desktopCopy("Completa el código de sesión y el PIN en ambos equipos.", "Enter the session code and PIN on both devices.")
    connectionIssue != null -> connectionIssue
    scope == DesktopChatScope.GLOBAL_LAN && !channelJoined -> desktopCopy("Únete al canal para publicar.", "Join the channel to post.")
    scope == DesktopChatScope.DIRECT && selectedPeer == null -> desktopCopy("Elige con quién quieres conversar.", "Choose a device to chat with.")
    scope == DesktopChatScope.DIRECT && selectedPeer?.let(::desktopConversationPeerId) == null ->
        desktopCopy("Busca equipos para identificar al destinatario.", "Find devices to identify your recipient.")
    scope == DesktopChatScope.DIRECT && !hasTarget -> desktopCopy("Equipo sin conexión. Puedes seguir escribiendo o volver a buscarlo.", "This device is offline. Keep writing or search again.")
    scope == DesktopChatScope.GLOBAL_LAN && attachment.files.isNotEmpty() && !receiverActive ->
        desktopChannelPublicationIssue(scope, true, false)
    !hasTarget -> desktopCopy("Busca equipos que se hayan unido al Canal Wi-Fi.", "Find devices that have joined the Wi-Fi channel.")
    else -> null
}
