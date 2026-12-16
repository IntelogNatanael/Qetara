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
    files.size != 1 -> "Adjunta un solo archivo en Mensajes. Para enviar un lote usa Compartir o Flash."
    attachmentPath.isNotBlank() && File(attachmentPath) != files.single() ->
        "Hay un adjunto en el borrador. Usa Cambiar para sustituirlo o Quitar para retirarlo."
    inspectDesktopSelectedFile(files.single()).problem != null -> "Suelta un archivo que se pueda leer."
    else -> null
}

/** Keep the complete draft editable. In particular, never slice a surrogate pair on paste. */
internal fun desktopMessageIssue(draft: String): String? {
    val excess = draft.trim().length - MAX_MESSAGE_CHARS
    if (excess <= 0) return null
    return if (excess == 1) "El mensaje supera el límite por 1 carácter. Acórtalo para enviar."
        else "El mensaje supera el límite por $excess caracteres. Acórtalo para enviar."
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
    !credentialsReady -> "Completa el código de sesión y el PIN en ambos equipos."
    connectionIssue != null -> connectionIssue
    scope == DesktopChatScope.GLOBAL_LAN && !channelJoined -> "Únete al canal para publicar."
    scope == DesktopChatScope.DIRECT && selectedPeer == null -> "Elige con quién quieres conversar."
    scope == DesktopChatScope.DIRECT && selectedPeer?.let(::desktopConversationPeerId) == null ->
        "Busca equipos para identificar al destinatario."
    scope == DesktopChatScope.DIRECT && !hasTarget -> "Equipo sin conexión. Puedes seguir escribiendo o volver a buscarlo."
    scope == DesktopChatScope.GLOBAL_LAN && attachment.files.isNotEmpty() && !receiverActive ->
        desktopChannelPublicationIssue(scope, true, false)
    !hasTarget -> "Busca equipos que se hayan unido al Canal Wi-Fi."
    else -> null
}
