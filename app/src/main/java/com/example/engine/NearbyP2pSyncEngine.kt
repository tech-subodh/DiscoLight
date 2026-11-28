package com.example.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.SyncLedMode
import com.example.data.SyncPattern
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class NearbyRole {
    IDLE,
    HOST,
    JOIN
}

data class NearbyPeer(
    val endpointId: String,
    val displayName: String,
    val roomName: String? = null,
    val roomCode: String? = null,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val rttMs: Long? = null
)

data class NearbySyncBroadcast(
    val pattern: SyncPattern,
    val stepPeriodMs: Long,
    val isLive: Boolean,
    val roomCode: String,
    val roomName: String,
    val ledSyncEnabled: Boolean,
    val ledMode: SyncLedMode,
    val clockOffsetMs: Long,
    val rttMs: Long? = null
)

data class NearbyP2pState(
    val role: NearbyRole = NearbyRole.IDLE,
    val isAdvertising: Boolean = false,
    val isDiscovering: Boolean = false,
    val discoveredPeers: List<NearbyPeer> = emptyList(),
    val connectedPeers: List<NearbyPeer> = emptyList(),
    val hostEndpointId: String? = null,
    val syncedClockOffsetMs: Long = 0L,
    val lastRttMs: Long? = null,
    val statusText: String = "Create or join a Party Room over Nearby Connections"
)

/**
 * Real Peer-to-Peer Party Room Discovery & Synchronization engine built on Google Play Services
 * Nearby Connections API (Strategy.P2P_STAR).
 *
 * Uses NTP-style PING/PONG RTT estimation over monotonic SystemClock.elapsedRealtime()
 * so all phones in the Party Room synchronize their screen AND camera LED flashlight effects
 * simultaneously to the millisecond, with zero internet or Wi-Fi router required.
 */
class NearbyP2pSyncEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val hostStateProvider: () -> HostSnapshot,
    private val onRemoteSyncUpdate: (NearbySyncBroadcast) -> Unit,
    private val onRemoteDropBurst: (targetClockMs: Long) -> Unit = {}
) {
    data class HostSnapshot(
        val pattern: SyncPattern,
        val stepPeriodMs: Long,
        val isLive: Boolean,
        val roomCode: String,
        val roomName: String,
        val ledSyncEnabled: Boolean,
        val ledMode: SyncLedMode,
        val hostEpochOffsetMs: Long
    )

    private val connectionsClient: ConnectionsClient by lazy {
        Nearby.getConnectionsClient(context.applicationContext)
    }

    private val _state = MutableStateFlow(NearbyP2pState())
    val state: StateFlow<NearbyP2pState> = _state.asStateFlow()

    private val pendingPeerNames = ConcurrentHashMap<String, String>()
    private var heartbeatJob: Job? = null

    private val localDeviceName: String
        get() = Build.MODEL?.takeIf { it.isNotBlank() }?.take(18) ?: "Android"

    private fun sanitizeField(raw: String, fallback: String): String {
        return raw.replace("|", " ").trim().take(20).ifBlank { fallback }
    }

    private fun parseEndpointIdentity(rawName: String): Triple<String, String?, String?> {
        // Format: "ROOM|<roomName>|<roomCode>|<deviceName>"
        val parts = rawName.split("|")
        return if (parts.size >= 4 && parts[0] == "ROOM") {
            val rName = parts[1].ifBlank { "Party Room" }
            val rCode = parts[2].ifBlank { null }
            val dev = parts[3].ifBlank { "Android" }
            Triple("$rName ($dev)", rName, rCode)
        } else {
            Triple(rawName, null, null)
        }
    }

    fun startHosting(roomName: String, roomCode: String) {
        stopAll(resetStatus = false)
        val cleanName = sanitizeField(roomName, "Main Floor")
        val cleanRoom = sanitizeField(roomCode, "4829")
        val endpointLabel = "ROOM|$cleanName|$cleanRoom|$localDeviceName"
        val options = AdvertisingOptions.Builder()
            .setStrategy(STRATEGY)
            .build()

        _state.update {
            it.copy(
                role = NearbyRole.HOST,
                isAdvertising = false,
                isDiscovering = false,
                discoveredPeers = emptyList(),
                connectedPeers = emptyList(),
                hostEndpointId = null,
                syncedClockOffsetMs = 0L,
                lastRttMs = null,
                statusText = "Creating Party Room \"$cleanName\" (#$cleanRoom)…"
            )
        }

        try {
            connectionsClient
                .startAdvertising(endpointLabel, SERVICE_ID, connectionLifecycleCallback, options)
                .addOnSuccessListener {
                    _state.update {
                        it.copy(
                            role = NearbyRole.HOST,
                            isAdvertising = true,
                            statusText = "Party Room \"$cleanName\" (#$cleanRoom) open · Waiting for devices…"
                        )
                    }
                    startHostHeartbeat()
                }
                .addOnFailureListener { err ->
                    _state.update {
                        it.copy(
                            role = NearbyRole.IDLE,
                            isAdvertising = false,
                            statusText = "Unable to open Party Room: ${err.localizedMessage ?: "Check Bluetooth & Wi-Fi"}"
                        )
                    }
                }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    role = NearbyRole.IDLE,
                    isAdvertising = false,
                    statusText = "Party Room Host error: ${e.localizedMessage ?: "Unavailable"}"
                )
            }
        }
    }

    fun startDiscovering(roomCode: String) {
        stopAll(resetStatus = false)
        val cleanRoom = sanitizeField(roomCode, "4829")
        val options = DiscoveryOptions.Builder()
            .setStrategy(STRATEGY)
            .build()

        _state.update {
            it.copy(
                role = NearbyRole.JOIN,
                isAdvertising = false,
                isDiscovering = false,
                discoveredPeers = emptyList(),
                connectedPeers = emptyList(),
                hostEndpointId = null,
                syncedClockOffsetMs = 0L,
                lastRttMs = null,
                statusText = "Scanning for nearby Party Rooms…"
            )
        }

        try {
            connectionsClient
                .startDiscovery(SERVICE_ID, endpointDiscoveryCallback, options)
                .addOnSuccessListener {
                    _state.update {
                        it.copy(
                            role = NearbyRole.JOIN,
                            isDiscovering = true,
                            statusText = "Scanning nearby Party Rooms (Code #$cleanRoom)…"
                        )
                    }
                }
                .addOnFailureListener { err ->
                    _state.update {
                        it.copy(
                            role = NearbyRole.IDLE,
                            isDiscovering = false,
                            statusText = "Unable to scan Party Rooms: ${err.localizedMessage ?: "Check Bluetooth & Wi-Fi"}"
                        )
                    }
                }
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    role = NearbyRole.IDLE,
                    isDiscovering = false,
                    statusText = "Nearby Discovery error: ${e.localizedMessage ?: "Unavailable"}"
                )
            }
        }
    }

    fun connectToPeer(endpointId: String, roomCode: String) {
        val cleanRoom = sanitizeField(roomCode, "4829")
        val endpointLabel = "$localDeviceName · #$cleanRoom"

        _state.update { s ->
            s.copy(
                discoveredPeers = s.discoveredPeers.map { peer ->
                    if (peer.endpointId == endpointId) peer.copy(isConnecting = true) else peer
                },
                statusText = "Joining Party Room…"
            )
        }

        try {
            connectionsClient
                .requestConnection(endpointLabel, endpointId, connectionLifecycleCallback)
                .addOnFailureListener { err ->
                    _state.update { s ->
                        s.copy(
                            discoveredPeers = s.discoveredPeers.map { peer ->
                                if (peer.endpointId == endpointId) peer.copy(isConnecting = false) else peer
                            },
                            statusText = "Could not join room: ${err.localizedMessage ?: "Try again"}"
                        )
                    }
                }
        } catch (e: Exception) {
            _state.update {
                it.copy(statusText = "Join error: ${e.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun broadcastHostStateNow() {
        val current = _state.value
        if (current.role != NearbyRole.HOST || current.connectedPeers.isEmpty()) return
        val snapshot = hostStateProvider()
        val hostClockMs = SystemClock.elapsedRealtime() + snapshot.hostEpochOffsetMs
        val cleanName = sanitizeField(snapshot.roomName, "Main Floor")
        val cleanCode = sanitizeField(snapshot.roomCode, "4829")
        val msg = "$MSG_STATE|$hostClockMs|${snapshot.pattern.name}|${snapshot.stepPeriodMs}|" +
            "${if (snapshot.isLive) 1 else 0}|$cleanCode|$cleanName|" +
            "${if (snapshot.ledSyncEnabled) 1 else 0}|${snapshot.ledMode.name}"
        val payload = Payload.fromBytes(msg.toByteArray(Charsets.UTF_8))
        val targets = current.connectedPeers.map { it.endpointId }
        try {
            connectionsClient.sendPayload(targets, payload)
        } catch (_: Exception) {
        }
    }

    fun triggerSyncedDropBurst(targetHostClockMs: Long) {
        val current = _state.value
        if (current.role != NearbyRole.HOST || current.connectedPeers.isEmpty()) return
        val msg = "$MSG_DROP|$targetHostClockMs"
        val payload = Payload.fromBytes(msg.toByteArray(Charsets.UTF_8))
        val targets = current.connectedPeers.map { it.endpointId }
        try {
            connectionsClient.sendPayload(targets, payload)
        } catch (_: Exception) {
        }
    }

    fun stopAll(resetStatus: Boolean = true) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        pendingPeerNames.clear()
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        } catch (_: Exception) {
        }
        _state.update {
            NearbyP2pState(
                statusText = if (resetStatus) "Create or join a Party Room over Nearby Connections" else it.statusText
            )
        }
    }

    private fun startHostHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _state.value.role == NearbyRole.HOST) {
                if (_state.value.connectedPeers.isNotEmpty()) {
                    broadcastHostStateNow()
                }
                delay(2000L)
            }
        }
    }

    private fun startGuestClockSyncLoop(hostEndpointId: String) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && _state.value.role == NearbyRole.JOIN && _state.value.hostEndpointId == hostEndpointId) {
                sendPingToHost(hostEndpointId)
                delay(2200L)
            }
        }
    }

    private fun sendPingToHost(hostEndpointId: String) {
        val t0 = SystemClock.elapsedRealtime()
        val payload = Payload.fromBytes("$MSG_PING|$t0".toByteArray(Charsets.UTF_8))
        try {
            connectionsClient.sendPayload(hostEndpointId, payload)
        } catch (_: Exception) {
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            pendingPeerNames[endpointId] = info.endpointName
            val (label, roomName, roomCode) = parseEndpointIdentity(info.endpointName)
            _state.update { s ->
                val exists = s.discoveredPeers.any { it.endpointId == endpointId }
                val updated = if (exists) {
                    s.discoveredPeers.map {
                        if (it.endpointId == endpointId) {
                            it.copy(displayName = label, roomName = roomName, roomCode = roomCode)
                        } else it
                    }
                } else {
                    s.discoveredPeers + NearbyPeer(
                        endpointId = endpointId,
                        displayName = label,
                        roomName = roomName,
                        roomCode = roomCode
                    )
                }
                s.copy(
                    discoveredPeers = updated,
                    statusText = "Found ${updated.size} Party Room(s) nearby · Tap Join"
                )
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _state.update { s ->
                val remaining = s.discoveredPeers.filterNot { it.endpointId == endpointId }
                s.copy(
                    discoveredPeers = remaining,
                    statusText = if (s.connectedPeers.isNotEmpty()) {
                        s.statusText
                    } else if (remaining.isEmpty()) {
                        "Scanning for nearby Party Rooms…"
                    } else {
                        "Found ${remaining.size} Party Room(s) nearby · Tap Join"
                    }
                )
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            pendingPeerNames[endpointId] = info.endpointName
            try {
                connectionsClient.acceptConnection(endpointId, payloadCallback)
            } catch (_: Exception) {
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val rawName = pendingPeerNames[endpointId] ?: "Nearby Phone"
            val (peerLabel, roomName, roomCode) = parseEndpointIdentity(rawName)
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                val role = _state.value.role
                _state.update { s ->
                    val peer = NearbyPeer(
                        endpointId = endpointId,
                        displayName = peerLabel,
                        roomName = roomName,
                        roomCode = roomCode,
                        isConnected = true,
                        isConnecting = false
                    )
                    val updatedConnected = s.connectedPeers.filterNot { it.endpointId == endpointId } + peer
                    val updatedDiscovered = s.discoveredPeers.filterNot { it.endpointId == endpointId }
                    s.copy(
                        discoveredPeers = updatedDiscovered,
                        connectedPeers = updatedConnected,
                        hostEndpointId = if (role == NearbyRole.JOIN) endpointId else s.hostEndpointId,
                        isDiscovering = if (role == NearbyRole.JOIN) false else s.isDiscovering,
                        statusText = if (role == NearbyRole.HOST) {
                            "Party Room Active · ${updatedConnected.size + 1} Devices Synced"
                        } else {
                            "Joined ${roomName ?: peerLabel} · Screen & LED Synced"
                        }
                    )
                }

                if (role == NearbyRole.HOST) {
                    broadcastHostStateNow()
                } else if (role == NearbyRole.JOIN) {
                    try {
                        connectionsClient.stopDiscovery()
                    } catch (_: Exception) {
                    }
                    startGuestClockSyncLoop(endpointId)
                }
            } else {
                _state.update { s ->
                    s.copy(
                        discoveredPeers = s.discoveredPeers.map {
                            if (it.endpointId == endpointId) it.copy(isConnecting = false) else it
                        },
                        statusText = "Connection rejected or timed out"
                    )
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            pendingPeerNames.remove(endpointId)
            val role = _state.value.role
            _state.update { s ->
                val remaining = s.connectedPeers.filterNot { it.endpointId == endpointId }
                val lostHost = s.hostEndpointId == endpointId
                s.copy(
                    connectedPeers = remaining,
                    hostEndpointId = if (lostHost) null else s.hostEndpointId,
                    syncedClockOffsetMs = if (lostHost) 0L else s.syncedClockOffsetMs,
                    lastRttMs = if (lostHost) null else s.lastRttMs,
                    statusText = when {
                        role == NearbyRole.HOST && remaining.isNotEmpty() ->
                            "Hosting · ${remaining.size + 1} Devices Connected"
                        role == NearbyRole.HOST ->
                            "Hosting · Waiting for nearby phones…"
                        lostHost ->
                            "Disconnected from Host · Tap Join Room to reconnect"
                        else -> s.statusText
                    }
                )
            }
            if (role == NearbyRole.JOIN && _state.value.hostEndpointId == null) {
                heartbeatJob?.cancel()
                heartbeatJob = null
            }
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            val msg = String(bytes, Charsets.UTF_8)
            val parts = msg.split("|")
            if (parts.isEmpty()) return

            when (parts[0]) {
                MSG_PING -> {
                    // Host responds immediately with authoritative show clock + Party Room screen/LED state
                    if (_state.value.role != NearbyRole.HOST || parts.size < 2) return
                    val clientT0 = parts[1].toLongOrNull() ?: return
                    val snapshot = hostStateProvider()
                    val hostClockMs = SystemClock.elapsedRealtime() + snapshot.hostEpochOffsetMs
                    val cleanName = sanitizeField(snapshot.roomName, "Main Floor")
                    val cleanCode = sanitizeField(snapshot.roomCode, "4829")
                    val reply = "$MSG_PONG|$clientT0|$hostClockMs|${snapshot.pattern.name}|${snapshot.stepPeriodMs}|" +
                        "${if (snapshot.isLive) 1 else 0}|$cleanCode|$cleanName|" +
                        "${if (snapshot.ledSyncEnabled) 1 else 0}|${snapshot.ledMode.name}"
                    try {
                        connectionsClient.sendPayload(
                            endpointId,
                            Payload.fromBytes(reply.toByteArray(Charsets.UTF_8))
                        )
                    } catch (_: Exception) {
                    }
                }

                MSG_PONG -> {
                    // Guest computes NTP-style RTT & monotonic clock offset
                    if (_state.value.role != NearbyRole.JOIN || parts.size < 7) return
                    val clientT0 = parts[1].toLongOrNull() ?: return
                    val hostClockMs = parts[2].toLongOrNull() ?: return
                    val pattern = SyncPattern.entries.firstOrNull { it.name == parts[3] }
                        ?: SyncPattern.RAINBOW_BLOCKS
                    val stepPeriodMs = parts[4].toLongOrNull()?.coerceIn(120L, 800L) ?: 420L
                    val isLive = parts[5] == "1"
                    val roomCode = parts[6]
                    val roomName = parts.getOrNull(7)?.ifBlank { "Party Room" } ?: "Party Room"
                    val ledSyncEnabled = parts.getOrNull(8)?.let { it == "1" } ?: true
                    val ledMode = parts.getOrNull(9)?.let { name ->
                        SyncLedMode.entries.firstOrNull { it.name == name }
                    } ?: SyncLedMode.BEAT_PULSE

                    val nowElapsed = SystemClock.elapsedRealtime()
                    val rttMs = (nowElapsed - clientT0).coerceIn(0L, 1200L)
                    val estimatedHostAtNow = hostClockMs + (rttMs / 2L)
                    val measuredOffset = estimatedHostAtNow - nowElapsed

                    // Smooth offset slightly after initial lock to avoid jitter
                    val prev = _state.value
                    val smoothedOffset = if (prev.lastRttMs == null) {
                        measuredOffset
                    } else {
                        ((prev.syncedClockOffsetMs * 0.65) + (measuredOffset * 0.35)).toLong()
                    }

                    _state.update { s ->
                        s.copy(
                            syncedClockOffsetMs = smoothedOffset,
                            lastRttMs = rttMs,
                            connectedPeers = s.connectedPeers.map { peer ->
                                if (peer.endpointId == endpointId) peer.copy(rttMs = rttMs) else peer
                            },
                            statusText = "$roomName (#$roomCode) · ${rttMs}ms · Screen & LED Synced"
                        )
                    }

                    onRemoteSyncUpdate(
                        NearbySyncBroadcast(
                            pattern = pattern,
                            stepPeriodMs = stepPeriodMs,
                            isLive = isLive,
                            roomCode = roomCode,
                            roomName = roomName,
                            ledSyncEnabled = ledSyncEnabled,
                            ledMode = ledMode,
                            clockOffsetMs = smoothedOffset,
                            rttMs = rttMs
                        )
                    )
                }

                MSG_STATE -> {
                    // Guest receives immediate Party Room state update (pattern, LED mode, start/stop, phase nudge)
                    if (_state.value.role != NearbyRole.JOIN || parts.size < 6) return
                    val hostClockMs = parts[1].toLongOrNull() ?: return
                    val pattern = SyncPattern.entries.firstOrNull { it.name == parts[2] }
                        ?: SyncPattern.RAINBOW_BLOCKS
                    val stepPeriodMs = parts[3].toLongOrNull()?.coerceIn(120L, 800L) ?: 420L
                    val isLive = parts[4] == "1"
                    val roomCode = parts[5]
                    val roomName = parts.getOrNull(6)?.ifBlank { "Party Room" } ?: "Party Room"
                    val ledSyncEnabled = parts.getOrNull(7)?.let { it == "1" } ?: true
                    val ledMode = parts.getOrNull(8)?.let { name ->
                        SyncLedMode.entries.firstOrNull { it.name == name }
                    } ?: SyncLedMode.BEAT_PULSE

                    val prev = _state.value
                    val halfRtt = (prev.lastRttMs ?: 16L) / 2L
                    val measuredOffset = (hostClockMs + halfRtt) - SystemClock.elapsedRealtime()
                    val smoothedOffset = if (prev.lastRttMs == null) {
                        measuredOffset
                    } else {
                        ((prev.syncedClockOffsetMs * 0.65) + (measuredOffset * 0.35)).toLong()
                    }
                    _state.update { it.copy(syncedClockOffsetMs = smoothedOffset) }

                    onRemoteSyncUpdate(
                        NearbySyncBroadcast(
                            pattern = pattern,
                            stepPeriodMs = stepPeriodMs,
                            isLive = isLive,
                            roomCode = roomCode,
                            roomName = roomName,
                            ledSyncEnabled = ledSyncEnabled,
                            ledMode = ledMode,
                            clockOffsetMs = smoothedOffset,
                            rttMs = prev.lastRttMs
                        )
                    )
                }

                MSG_DROP -> {
                    // Instant simultaneous Screen + LED FLASH ALL drop burst at exact synchronized timestamp
                    if (_state.value.role != NearbyRole.JOIN || parts.size < 2) return
                    val targetClockMs = parts[1].toLongOrNull() ?: return
                    onRemoteDropBurst(targetClockMs)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    companion object {
        private const val SERVICE_ID = "com.aistudio.discolights.nearby.sync"
        private val STRATEGY = Strategy.P2P_STAR
        private const val MSG_PING = "PING"
        private const val MSG_PONG = "PONG"
        private const val MSG_STATE = "STATE"
        private const val MSG_DROP = "DROP"

        fun requiredPermissions(): Array<String> {
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.NEARBY_WIFI_DEVICES
                )

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION
                )

                else -> arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            }
        }

        fun hasRequiredPermissions(context: Context): Boolean {
            return requiredPermissions().all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        }
    }
}
