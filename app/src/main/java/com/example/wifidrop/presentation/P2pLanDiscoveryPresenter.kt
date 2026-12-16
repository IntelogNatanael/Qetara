package com.example.wifidrop.presentation

import com.example.wifidrop.R
import com.example.wifidrop.appString
import com.example.wifidrop.appQuantityString

import android.content.Context
import com.example.wifidrop.FileTransfer
import com.example.wifidrop.NetworkUtils
import com.example.wifidrop.TransferSecurity
import com.example.wifidrop.WifiHotspotMonitor
import com.example.wifidrop.WifiLanSnapshot
import com.example.wifidrop.backend.P2pBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

data class P2pLanDiscoveryState(
    val connected: Boolean,
    val localIp: String?,
    val scanStatus: String = "",
    val scanning: Boolean = false,
    val localIpv4Addresses: Set<String> = emptySet(),
    val vpnActive: Boolean = false,
    val lastScan: LanScanResult? = null
)

class P2pLanDiscoveryPresenter(
    context: Context,
    private val backend: P2pBackend,
    private val localDeviceId: String
) {
    private val appContext = context.applicationContext
    private val hotspotMonitor = WifiHotspotMonitor.create(appContext)
    private val initialSnapshot = readSnapshot()
    private val _state = MutableStateFlow(initialSnapshot.toDiscoveryState())
    val state: StateFlow<P2pLanDiscoveryState> = _state.asStateFlow()

    private val scanCoordinator = P2pLanScanCoordinator()
    private var lastScannedNetwork: WifiLanSnapshot? = null
    // Effect restarts can overlap while the previous coroutine finishes cancellation.
    // Unregister its callback before starting the replacement, without locking manual scans.
    private val refreshLoopMutex = Mutex()

    suspend fun runAutoRefreshLoop(
        autoScanEnabled: Boolean,
        sessionToken: String,
        sessionPin: String,
        sessionExpired: Boolean,
        deviceLabelProvider: () -> String,
        onSuggestedTarget: (String) -> Unit
    ) = refreshLoopMutex.withLock {
        hotspotMonitor.start()
        try {
            while (currentCoroutineContext().isActive) {
                val snapshot = refreshSnapshot()

                if (!snapshot.connected) {
                    lastScannedNetwork = null
                }

                val shouldAutoScan = snapshot.connected &&
                    autoScanEnabled &&
                    !snapshot.ipv4.isNullOrBlank() &&
                    snapshot != lastScannedNetwork &&
                    FileTransfer.isValidToken(sessionToken) &&
                    TransferSecurity.isValidPin(sessionPin) &&
                    !sessionExpired

                if (shouldAutoScan) {
                    lastScannedNetwork = snapshot
                    launchScan(
                        scope = CoroutineScope(currentCoroutineContext()),
                        manual = false,
                        deviceLabel = deviceLabelProvider(),
                        onSuggestedTarget = onSuggestedTarget
                    )?.join()
                }

                delay(2_500)
            }
        } finally {
            hotspotMonitor.stop()
        }
    }

    fun startScan(
        scope: CoroutineScope,
        manual: Boolean,
        deviceLabel: String,
        onSuggestedTarget: (String) -> Unit
    ) {
        launchScan(scope, manual, deviceLabel, onSuggestedTarget)
    }

    fun cancelScan() {
        scanCoordinator.cancel {
            _state.update {
                it.copy(
                    scanStatus = appString(R.string.pr_scan_canceled),
                    scanning = false
                )
            }
        }
    }

    private fun launchScan(
        scope: CoroutineScope,
        manual: Boolean,
        deviceLabel: String,
        onSuggestedTarget: (String) -> Unit
    ): Job? = scanCoordinator.start(
        scope = scope,
        onFinished = { cancelled ->
            _state.update {
                it.copy(
                    scanning = false,
                    scanStatus = if (cancelled) appString(R.string.pr_scan_canceled) else it.scanStatus
                )
            }
        }
    ) { attempt ->
        startScanInternal(attempt, manual, deviceLabel, onSuggestedTarget)
    }

    private suspend fun startScanInternal(
        attempt: P2pLanScanCoordinator.Attempt,
        manual: Boolean,
        deviceLabel: String,
        onSuggestedTarget: (String) -> Unit
    ): Int {
        val snapshot = refreshSnapshot(attempt)
        val localIp = snapshot.ipv4
        if (!snapshot.connected || localIp.isNullOrBlank()) {
            scanCoordinator.publish(attempt) {
                _state.update { it.copy(scanStatus = appString(R.string.pr_scan_wifi_required)) }
            }
            return 0
        }

        if (!scanCoordinator.publish(attempt) {
            _state.update {
                it.copy(
                    scanning = true,
                    scanStatus = if (manual) {
                        appString(R.string.pr_scanning)
                    } else {
                        appString(R.string.pr_scanning_auto)
                    }
                )
            }
        }) return 0

        val candidates = NetworkUtils.subnetCandidates(localIp).filter {
            isAutomaticConnectionAddress(it, localIp) && it !in _state.value.localIpv4Addresses
        }
        if (candidates.isEmpty()) {
            scanCoordinator.publish(attempt) {
                _state.update { it.copy(scanStatus = appString(R.string.pr_scan_range_missing)) }
            }
            return 0
        }

        val semaphore = Semaphore(24)
        val sanitizedLabel = deviceLabel.ifBlank { appString(R.string.pr_client) }
        val foundIps = mutableListOf<String>()
        val foundLock = Any()
        val startedAt = System.currentTimeMillis()
        val found = coroutineScope {
            candidates.map { ip ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val result = backend.probePeer(
                            hostAddress = ip,
                            clientId = localDeviceId,
                            deviceLabel = sanitizedLabel
                        )
                        // Keep incremental discovery, but don't register a reply from a previous
                    // Wi-Fi or VPN configuration while the remaining probes are still running.
                    result.getOrNull()?.takeIf { it.peerId != localDeviceId && readSnapshot().matchesScan(snapshot) }?.let { payload ->
                            val published = scanCoordinator.publish(attempt) {
                                backend.reportDiscoveredPeer(
                                    peerId = payload.peerId,
                                    peerLabel = payload.peerLabel,
                                    peerIp = ip,
                                    trusted = payload.trustedByHost,
                                    globalLanJoined = payload.globalLanJoined
                                )
                                synchronized(foundLock) { foundIps.add(ip) }
                            }
                            if (published) 1 else 0
                        } ?: 0
                    }
                }
            }.awaitAll().sum()
        }

        val finished = refreshSnapshot(attempt)
        val result = completedLanScan(startedAt, snapshot, finished, candidates, foundIps) ?: return 0
        scanCoordinator.publish(attempt) {
            _state.update {
                it.copy(
                    lastScan = result,
                    scanStatus = if (found > 0) {
                        appQuantityString(R.plurals.pr_devices_found, found, found)
                    } else {
                        appString(R.string.pr_scan_empty)
                    }
                )
            }
        }
        scanCoordinator.publish(attempt) { foundIps.firstOrNull()?.let(onSuggestedTarget) }
        return found
    }

    private suspend fun refreshSnapshot(attempt: P2pLanScanCoordinator.Attempt? = null): WifiLanSnapshot {
        val snapshot = withContext(Dispatchers.IO) { readSnapshot() }
        val localAddresses = withContext(Dispatchers.IO) {
            runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                    .flatMap { it.inetAddresses.toList() }
                    .filterIsInstance<Inet4Address>()
                    .mapNotNull { it.hostAddress }
                    .toSet()
            }.getOrDefault(emptySet())
        }
        val publishSnapshot = {
            _state.update { current ->
                val changed = current.connected != snapshot.connected || current.localIp != snapshot.ipv4 ||
                    current.vpnActive != snapshot.vpnActive
                current.copy(
                    lastScan = current.lastScan.takeUnless { changed },
                    scanStatus = if (changed) "" else current.scanStatus,
                    connected = snapshot.connected,
                    localIp = snapshot.ipv4,
                    vpnActive = snapshot.vpnActive,
                    localIpv4Addresses = localAddresses + listOfNotNull(snapshot.ipv4)
                )
            }
        }
        if (attempt == null) publishSnapshot() else scanCoordinator.publish(attempt, publishSnapshot)
        return snapshot
    }

    private fun readSnapshot(): WifiLanSnapshot = NetworkUtils.currentWifiLanSnapshot(
        context = appContext,
        wifiHotspotInterfaceNames = hotspotMonitor.interfaceNames,
        excludedInterfaceNames = setOfNotNull(backend.transferState.value.directGroup?.interfaceName)
    )
}

private fun WifiLanSnapshot.toDiscoveryState(): P2pLanDiscoveryState {
    return P2pLanDiscoveryState(
        connected = connected,
        localIp = ipv4,
        vpnActive = vpnActive
    )
}
