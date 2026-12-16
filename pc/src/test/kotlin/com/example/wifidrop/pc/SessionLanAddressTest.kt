package com.example.wifidrop.pc

import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class SessionLanAddressTest {
    @Test fun requiresCanonicalPrivateIpv4Literals() {
        listOf(null, "", "localhost", "::1", "0.0.0.0", "127.0.0.1", "203.0.113.7", "10.0.0.256",
            "192.168.1.07", "192.168.1", "10.1.0.3:80", "172.32.1.1", "224.0.0.1").forEach { raw ->
            assertFailsWith<IllegalArgumentException> { sessionLanAddress(raw) }
        }
    }

    @Test fun requiresDistinctHostsInTheSelectedSubnet() {
        val local = sessionLanAddress("172.24.5.42")
        fun allowed(target: String, bits: Int = 26) = onSessionTestSubnet(local, sessionLanAddress(target), bits)
        assertTrue(allowed("172.24.5.62"))
        assertTrue(allowed("172.24.4.15", 23))
        assertFalse(allowed("172.24.5.42"))
        assertFalse(allowed("172.24.5.0"))
        assertFalse(allowed("172.24.5.63"))
        assertFalse(allowed("172.24.5.65"))
        assertFalse(allowed("192.168.5.42"))
        assertFalse(allowed("172.24.5.43", 31))
        assertFalse(allowed("172.24.5.43", 0))
    }
}
