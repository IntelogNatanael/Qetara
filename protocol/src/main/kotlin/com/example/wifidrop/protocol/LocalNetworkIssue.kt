package com.example.wifidrop.protocol

import java.io.EOFException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException

/** A local socket error is evidence about this direction only. Do not infer a VPN or
 * misinterpret an identically worded storage failure as a network restriction. */
enum class LocalNetworkIssue(val code: String) {
    ACCESS_DENIED("network_access_denied"),
    UNREACHABLE("network_unreachable")
}

/** Normal-session reconnects can recover from a broken connection, but not from a local denial. */
fun isRetryableTransportFailure(error: Throwable): Boolean = when (error) {
    is SocketException -> localNetworkIssue(error) != LocalNetworkIssue.ACCESS_DENIED
    is SocketTimeoutException, is EOFException -> true
    else -> false
}

fun localNetworkIssue(error: Throwable): LocalNetworkIssue? {
    if (error !is SocketException) return null
    if (error is NoRouteToHostException) return LocalNetworkIssue.UNREACHABLE
    val reason = error.message.orEmpty().lowercase()
    return when {
        listOf("permission denied", "access denied", "operation not permitted", "denegado",
            "eacces", "eperm").any { it in reason } -> LocalNetworkIssue.ACCESS_DENIED
        listOf("unreachable", "no route to host", "red inaccesible", "red no accesible",
            "enetunreach", "ehostunreach").any { it in reason } -> LocalNetworkIssue.UNREACHABLE
        else -> null
    }
}
