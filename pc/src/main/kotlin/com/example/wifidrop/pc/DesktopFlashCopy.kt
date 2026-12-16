package com.example.wifidrop.pc

internal fun flashText(es: String, en: String) = DesktopText(es, en)
internal fun flashCopy(es: String, en: String): String = desktopCopy(es, en)

internal fun flashFileCount(count: Int): String =
    if (count == 1) flashCopy("1 archivo", "1 file") else flashCopy("$count archivos", "$count files")

internal fun flashScopeText(allDevices: Boolean, query: String, otherCount: Int): DesktopText = when {
    allDevices -> flashText("Solo receptor", "Receiver only")
    query.isNotBlank() -> flashText("Buscar en todos", "Search all chats")
    else -> flashText("Ver todos (+$otherCount)", "All (+$otherCount)")
}

internal fun flashValidationText(code: String): DesktopText = when (code) {
    "text_too_large" -> flashText("El texto no puede superar 16 KiB (16 384 bytes).", "Text cannot exceed 16 KiB (16,384 bytes).")
    else -> flashText("El texto contiene caracteres Unicode no válidos.", "The text contains invalid Unicode characters.")
}

internal fun flashTransferStatus(entry: DesktopFlashTransfer): String = when {
    entry.receiptUnconfirmed -> flashCopy("Recibido · sin aviso al emisor", "Received · sender not notified")
    entry.phase == DesktopFlashPhase.CANCELLED -> flashCopy("Cancelado", "Cancelled")
    entry.phase == DesktopFlashPhase.REJECTED -> flashCopy("Solicitud rechazada", "Request declined")
    entry.phase == DesktopFlashPhase.APPROVAL_EXPIRED -> flashCopy("Solicitud caducada", "Request expired")
    entry.phase == DesktopFlashPhase.UNCONFIRMED -> flashCopy("Entrega sin confirmar", "Delivery unconfirmed")
    entry.phase == DesktopFlashPhase.FAILED -> if (entry.outgoing) flashCopy("Error de envío", "Send failed")
        else flashCopy("Error de recepción", "Receive failed")
    entry.outgoing -> flashCopy("Entrega confirmada", "Delivery confirmed")
    else -> flashCopy("Recibido", "Received")
}

internal val localNetworkDeniedText = DesktopText(
    "El sistema impidió la conexión. Revisa si la VPN o el firewall permiten el acceso a la red local.",
    "The system blocked the connection. Check whether your VPN or firewall allows local network access."
)
internal val localNetworkUnreachableText = DesktopText(
    "No hay una ruta disponible al otro equipo. Comprueba que ambos sigan en la misma red local.",
    "No route to the other device. Make sure both devices are still on the same local network."
)

/** Transport codes are stable; never expose the protocol's Spanish diagnostic or remote text as UI. */
internal fun flashFailureText(code: String, message: Boolean = false, incoming: Boolean = false): DesktopText = when (code) {
    "network_access_denied" -> localNetworkDeniedText
    "network_unreachable" -> localNetworkUnreachableText
    "discovery_failed" -> flashText("No se pudo completar la búsqueda. Comprueba la red local, la IP y que Flash esté activo en el otro equipo.", "Search failed. Check the local network, the IP address and that Flash is on at the other device.")
    "cancelled" -> flashText("Transferencia cancelada.", "Transfer cancelled.")
    "rejected" -> flashText("La transferencia no fue aprobada en ambos equipos.", "The transfer was not approved on both devices.")
    "expired" -> flashText("Flash terminó. Actívalo de nuevo para compartir.", "Flash expired. Turn it on again to share.")
    "approval_expired" -> if (incoming)
        flashText("La solicitud caducó. Pide otro envío y compara el nuevo código.", "The request expired. Ask the sender to try again and compare the new code.")
        else flashText("La solicitud caducó. Vuelve a enviar y compara el nuevo código.", "The request expired. Send again and compare the new code.")
    "busy" -> flashText("Flash está ocupado. Termina o cancela la operación actual.", "Flash is busy. Finish or cancel the current operation.")
    "invalid_file" -> flashText("El archivo no está disponible o supera el tamaño permitido.", "The file is unavailable or exceeds the size limit.")
    "invalid_batch" -> flashText("El lote supera el límite de 128 archivos o el tamaño permitido para sus nombres y datos. Reduce la selección.", "The batch exceeds 128 files or the allowed size for names and data. Select fewer files.")
    "batch_incompatible" -> flashText("El otro equipo no admite una confirmación por lote. Actualiza Qetara en ambos equipos.", "The other device does not support batch approval. Update Qetara on both devices.")
    "invalid_address" -> flashText("Usa una dirección IPv4 de tu red local.", "Use an IPv4 address on your local network.")
    "peer_changed" -> flashText("La activación del otro equipo cambió. Vuelve a buscarlo.", "The other device's session changed. Search for it again.")
    "integrity_failed", "invalid_frame" -> if (message) flashText("El mensaje no superó la verificación.", "Message verification failed.") else flashText("El archivo no superó la verificación y no se guardó.", "The file failed verification and was not saved.")
    "storage_unavailable" -> if (message) flashText("No se pudo guardar el mensaje. Revisa el espacio y la carpeta de recepción.", "Could not save the message. Check the free space and receiving folder.")
        else flashText("No se pudo guardar el archivo. Revisa el espacio libre y los permisos de la carpeta de recepción.", "Could not save the file. Check free space and permission to write to the receiving folder.")
    "incompatible" -> flashText("El otro equipo no usa una versión compatible de Flash.", "The other device is using an incompatible Flash version.")
    "unconfirmed" -> if (message) flashText("Entrega sin confirmar. Pregunta si llegó el mensaje antes de repetirlo.", "Delivery unconfirmed. Check whether the message arrived before sending again.")
        else flashText("Entrega sin confirmar. Comprueba si llegó el archivo antes de volver a enviarlo.", "Delivery unconfirmed. Check whether the file arrived before sending again.")
    else -> if (incoming) flashText("La recepción se interrumpió. Comprueba la conexión con el otro equipo.", "Reception was interrupted. Check the connection to the other device.")
        else flashText("No se pudo completar el envío. Comprueba la conexión y que Flash siga activo en el otro equipo.", "Could not finish sending. Check the connection and make sure Flash is still active on the other device.")
}

internal enum class DesktopFlashSendActions { NONE, MESSAGE, FILES, BOTH }

/** Presentation only: the two operations still have separate approval and transport paths. */
internal fun desktopFlashSendActions(draft: String, fileCount: Int): DesktopFlashSendActions = when {
    draft.isNotBlank() && fileCount > 0 -> DesktopFlashSendActions.BOTH
    draft.isNotBlank() -> DesktopFlashSendActions.MESSAGE
    fileCount > 0 -> DesktopFlashSendActions.FILES
    else -> DesktopFlashSendActions.NONE
}
