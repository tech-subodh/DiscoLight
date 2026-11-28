package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.wifi.WifiManager
import android.os.SystemClock
import com.example.data.SyncLedMode
import com.example.data.SyncMethodTab
import com.example.data.SyncPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.math.PI
import kotlin.math.sin

data class SyncSessionState(
    val selectedPattern: SyncPattern = SyncPattern.RAINBOW_BLOCKS,
    val ledSyncEnabled: Boolean = true,
    val syncLedMode: SyncLedMode = SyncLedMode.BEAT_PULSE,
    val playMusicOnStart: Boolean = true,
    val methodTab: SyncMethodTab = SyncMethodTab.NEARBY,
    val roomName: String = "Main Floor",
    val roomCode: String = "4829",
    val isLive: Boolean = false,
    val connectedPeers: Int = 1,
    val syncStatusText: String = "Create or join a Party Room over Nearby Connections",
    val epochOffsetMs: Long = 0L,
    val signalCountdown: Int = 0,
    val nearbyRole: NearbyRole = NearbyRole.IDLE,
    val isNearbyAdvertising: Boolean = false,
    val isNearbyDiscovering: Boolean = false,
    val discoveredNearbyPeers: List<NearbyPeer> = emptyList(),
    val connectedNearbyPeers: List<NearbyPeer> = emptyList(),
    val syncedClockOffsetMs: Long = 0L,
    val usingMonotonicSyncClock: Boolean = false,
    val remoteStepPeriodMs: Long? = null,
    val nearbyRttMs: Long? = null,
    val dropBurstAtClockMs: Long = 0L
)

class SyncNetworkEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onRemoteLiveStateChanged: (shouldBeLive: Boolean) -> Unit = {}
) {
    private val _state = MutableStateFlow(SyncSessionState())
    val state: StateFlow<SyncSessionState> = _state.asStateFlow()

    @Volatile
    private var currentStepPeriodMs: Long = 425L

    private var broadcastJob: Job? = null
    private var listenJob: Job? = null
    private var signalCountdownJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private val syncPort = 45454

    private val nearbyEngine = NearbyP2pSyncEngine(
        context = context,
        scope = scope,
        hostStateProvider = {
            val s = _state.value
            NearbyP2pSyncEngine.HostSnapshot(
                pattern = s.selectedPattern,
                stepPeriodMs = currentStepPeriodMs,
                isLive = s.isLive,
                roomCode = s.roomCode.ifBlank { "4829" },
                roomName = s.roomName.ifBlank { "Main Floor" },
                ledSyncEnabled = s.ledSyncEnabled,
                ledMode = s.syncLedMode,
                hostEpochOffsetMs = s.epochOffsetMs
            )
        },
        onRemoteSyncUpdate = { update ->
            val wasLive = _state.value.isLive
            _state.update { s ->
                s.copy(
                    selectedPattern = update.pattern,
                    roomCode = update.roomCode.ifBlank { s.roomCode },
                    roomName = update.roomName.ifBlank { s.roomName },
                    ledSyncEnabled = update.ledSyncEnabled,
                    syncLedMode = update.ledMode,
                    syncedClockOffsetMs = update.clockOffsetMs,
                    usingMonotonicSyncClock = true,
                    remoteStepPeriodMs = update.stepPeriodMs,
                    nearbyRttMs = update.rttMs,
                    isLive = update.isLive
                )
            }
            if (update.isLive != wasLive) {
                onRemoteLiveStateChanged(update.isLive)
            }
        },
        onRemoteDropBurst = { targetClockMs ->
            _state.update { it.copy(dropBurstAtClockMs = targetClockMs) }
        }
    )

    init {
        scope.launch {
            nearbyEngine.state.collect { p2p ->
                _state.update { s ->
                    val isNearby = s.methodTab == SyncMethodTab.NEARBY
                    s.copy(
                        nearbyRole = p2p.role,
                        isNearbyAdvertising = p2p.isAdvertising,
                        isNearbyDiscovering = p2p.isDiscovering,
                        discoveredNearbyPeers = p2p.discoveredPeers,
                        connectedNearbyPeers = p2p.connectedPeers,
                        connectedPeers = if (p2p.role != NearbyRole.IDLE) {
                            p2p.connectedPeers.size + 1
                        } else {
                            s.connectedPeers
                        },
                        syncedClockOffsetMs = if (p2p.role == NearbyRole.JOIN) {
                            p2p.syncedClockOffsetMs
                        } else {
                            s.epochOffsetMs
                        },
                        usingMonotonicSyncClock = p2p.role != NearbyRole.IDLE,
                        remoteStepPeriodMs = if (p2p.role == NearbyRole.JOIN) s.remoteStepPeriodMs else null,
                        nearbyRttMs = p2p.lastRttMs,
                        syncStatusText = if (isNearby) p2p.statusText else s.syncStatusText
                    )
                }
            }
        }
    }

    fun hasNearbyPermissions(): Boolean = NearbyP2pSyncEngine.hasRequiredPermissions(context)

    fun updateSensitivityTempo(sensitivity: Int) {
        currentStepPeriodMs = (650L - (sensitivity * 4.5).toLong()).coerceIn(140L, 650L)
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun selectPattern(pattern: SyncPattern) {
        _state.update { it.copy(selectedPattern = pattern) }
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun cyclePatternLive() {
        val entries = SyncPattern.entries
        val next = entries[(_state.value.selectedPattern.ordinal + 1) % entries.size]
        selectPattern(next)
    }

    fun setPlayMusicOnStart(enabled: Boolean) {
        _state.update { it.copy(playMusicOnStart = enabled) }
    }

    fun selectMethodTab(tab: SyncMethodTab) {
        signalCountdownJob?.cancel()
        signalCountdownJob = null
        if (tab != SyncMethodTab.NEARBY && _state.value.nearbyRole != NearbyRole.IDLE) {
            nearbyEngine.stopAll()
        }
        _state.update {
            it.copy(
                methodTab = tab,
                signalCountdown = 0,
                usingMonotonicSyncClock = tab == SyncMethodTab.NEARBY && it.nearbyRole != NearbyRole.IDLE,
                syncStatusText = when (tab) {
                    SyncMethodTab.NEARBY -> nearbyEngine.state.value.statusText
                    SyncMethodTab.WIFI -> "Local Wi-Fi UDP broadcast ready"
                    SyncMethodTab.MANUAL -> "Manual wall-clock room lock ready"
                    SyncMethodTab.SIGNAL -> "Acoustic 3-2-1 countdown beacon ready"
                }
            )
        }
    }

    fun setRoomName(name: String) {
        val cleaned = name.replace("|", " ").take(20)
        _state.update { it.copy(roomName = cleaned) }
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun setLedSyncEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                ledSyncEnabled = enabled,
                syncLedMode = if (enabled && it.syncLedMode == SyncLedMode.OFF) {
                    SyncLedMode.BEAT_PULSE
                } else if (!enabled) {
                    SyncLedMode.OFF
                } else {
                    it.syncLedMode
                }
            )
        }
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun selectLedMode(mode: SyncLedMode) {
        _state.update {
            it.copy(
                syncLedMode = mode,
                ledSyncEnabled = mode != SyncLedMode.OFF
            )
        }
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun cycleLedModeLive(): SyncLedMode {
        val next = _state.value.syncLedMode.next()
        selectLedMode(next)
        return next
    }

    fun triggerPartyRoomFlashAll() {
        val state = _state.value
        val nowClock = if (state.usingMonotonicSyncClock) {
            SystemClock.elapsedRealtime() + state.syncedClockOffsetMs
        } else {
            System.currentTimeMillis() + state.epochOffsetMs
        }
        // Schedule 110ms ahead when peers are connected so wireless delivery lands before ignition
        val leadMs = if (state.connectedNearbyPeers.isNotEmpty()) 110L else 15L
        val targetClockMs = nowClock + leadMs
        _state.update { it.copy(dropBurstAtClockMs = targetClockMs) }
        if (state.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.triggerSyncedDropBurst(targetClockMs)
        }
    }

    fun setRoomCode(code: String) {
        val cleaned = code.filter { it.isDigit() || it.isLetter() }.uppercase().take(6)
        _state.update { it.copy(roomCode = cleaned) }
    }

    fun randomizeRoomCode() {
        val code = (1000..9999).random().toString()
        _state.update { it.copy(roomCode = code) }
    }

    fun nudgePhase(deltaMs: Long) {
        _state.update {
            it.copy(
                epochOffsetMs = it.epochOffsetMs + deltaMs,
                syncedClockOffsetMs = it.syncedClockOffsetMs + deltaMs
            )
        }
        if (_state.value.nearbyRole == NearbyRole.HOST) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    // --- Nearby P2P Party Room Discovery & Pairing ---
    fun startNearbyHosting() {
        val code = _state.value.roomCode.ifBlank { "4829" }
        val name = _state.value.roomName.ifBlank { "Main Floor" }
        _state.update { it.copy(methodTab = SyncMethodTab.NEARBY, roomCode = code, roomName = name) }
        nearbyEngine.startHosting(roomName = name, roomCode = code)
    }

    fun startNearbyDiscovery() {
        val code = _state.value.roomCode.ifBlank { "4829" }
        _state.update { it.copy(methodTab = SyncMethodTab.NEARBY, roomCode = code) }
        nearbyEngine.startDiscovering(code)
    }

    fun connectToNearbyPeer(endpointId: String) {
        val code = _state.value.roomCode.ifBlank { "4829" }
        nearbyEngine.connectToPeer(endpointId, code)
    }

    fun stopNearbyP2p() {
        nearbyEngine.stopAll()
        _state.update {
            it.copy(
                connectedPeers = 1,
                usingMonotonicSyncClock = false,
                remoteStepPeriodMs = null
            )
        }
    }

    fun startSyncSession(onReadyLive: () -> Unit) {
        val current = _state.value
        val activeCode = current.roomCode.ifBlank { "4829" }
        val activeName = current.roomName.ifBlank { "Main Floor" }
        _state.update { it.copy(roomCode = activeCode, roomName = activeName, isLive = true) }

        when (current.methodTab) {
            SyncMethodTab.NEARBY -> {
                if (current.nearbyRole == NearbyRole.IDLE && hasNearbyPermissions()) {
                    nearbyEngine.startHosting(roomName = activeName, roomCode = activeCode)
                }
                _state.update {
                    it.copy(
                        usingMonotonicSyncClock = true,
                        syncedClockOffsetMs = if (it.nearbyRole == NearbyRole.JOIN) {
                            it.syncedClockOffsetMs
                        } else {
                            it.epochOffsetMs
                        }
                    )
                }
                if (_state.value.nearbyRole == NearbyRole.HOST) {
                    nearbyEngine.broadcastHostStateNow()
                }
                onReadyLive()
            }

            SyncMethodTab.MANUAL -> {
                _state.update {
                    it.copy(
                        syncStatusText = "Room #$activeCode · Locked to Shared Clock",
                        connectedPeers = 1,
                        usingMonotonicSyncClock = false
                    )
                }
                onReadyLive()
            }

            SyncMethodTab.WIFI -> {
                _state.update {
                    it.copy(
                        syncStatusText = "Room #$activeCode · Broadcasting Wi-Fi UDP Sync",
                        connectedPeers = 1,
                        usingMonotonicSyncClock = false
                    )
                }
                startWifiUdpSync(activeCode)
                onReadyLive()
            }

            SyncMethodTab.SIGNAL -> {
                signalCountdownJob?.cancel()
                signalCountdownJob = scope.launch {
                    for (count in 3 downTo 1) {
                        _state.update {
                            it.copy(
                                signalCountdown = count,
                                syncStatusText = "Signal Pulse in $count…"
                            )
                        }
                        playSyncChirp(if (count == 1) 1320.0 else 880.0, 95)
                        delay(520L)
                    }
                    if (!isActive) return@launch
                    _state.update {
                        it.copy(
                            signalCountdown = 0,
                            syncStatusText = "Room #$activeCode · Signal Locked",
                            usingMonotonicSyncClock = false
                        )
                    }
                    onReadyLive()
                }
            }
        }
    }

    fun stopLiveShowKeepNearby() {
        signalCountdownJob?.cancel()
        signalCountdownJob = null
        val wasHost = _state.value.nearbyRole == NearbyRole.HOST
        stopWifiSockets()
        _state.update {
            it.copy(
                isLive = false,
                signalCountdown = 0
            )
        }
        if (wasHost) {
            nearbyEngine.broadcastHostStateNow()
        }
    }

    fun stopSyncSession() {
        signalCountdownJob?.cancel()
        signalCountdownJob = null
        stopWifiSockets()
        nearbyEngine.stopAll()
        _state.update {
            it.copy(
                isLive = false,
                signalCountdown = 0,
                connectedPeers = 1,
                usingMonotonicSyncClock = false,
                remoteStepPeriodMs = null,
                syncStatusText = "Ready to sync"
            )
        }
    }

    private fun stopWifiSockets() {
        broadcastJob?.cancel()
        broadcastJob = null
        listenJob?.cancel()
        listenJob = null
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
        multicastLock = null
    }

    private fun startWifiUdpSync(roomCode: String) {
        stopWifiSockets()

        try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("disco_sync_lock")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        } catch (_: Exception) {
        }

        val deviceId = (10000..99999).random().toString()
        val seenPeers = mutableSetOf<String>()

        broadcastJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply { broadcast = true }
                val target = InetAddress.getByName("255.255.255.255")
                while (isActive && _state.value.isLive) {
                    val now = System.currentTimeMillis() + _state.value.epochOffsetMs
                    val payload = "DISCO_SYNC|$roomCode|$deviceId|${_state.value.selectedPattern.name}|$now"
                    val bytes = payload.toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(bytes, bytes.size, target, syncPort)
                    try {
                        socket.send(packet)
                    } catch (_: Exception) {
                    }
                    delay(1200L)
                }
            } catch (_: Exception) {
            } finally {
                socket?.close()
            }
        }

        listenJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(syncPort))
                    soTimeout = 1000
                }
                val buf = ByteArray(512)
                while (isActive && _state.value.isLive) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        socket.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val parts = msg.split("|")
                        if (parts.size >= 5 && parts[0] == "DISCO_SYNC" && parts[1] == roomCode && parts[2] != deviceId) {
                            seenPeers.add(parts[2])
                            val peerTime = parts[4].toLongOrNull()
                            val pattern = SyncPattern.entries.firstOrNull { it.name == parts[3] }
                            if (peerTime != null) {
                                val delta = peerTime - System.currentTimeMillis()
                                _state.update {
                                    it.copy(
                                        connectedPeers = seenPeers.size + 1,
                                        epochOffsetMs = delta,
                                        selectedPattern = pattern ?: it.selectedPattern,
                                        syncStatusText = "Room #$roomCode · ${seenPeers.size + 1} Devices Synced"
                                    )
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Receive timeout normal
                    }
                }
            } catch (_: Exception) {
            } finally {
                socket?.close()
            }
        }
    }

    private fun playSyncChirp(freqHz: Double, durationMs: Int) {
        scope.launch(Dispatchers.IO) {
            val sampleRate = 22050
            val count = (sampleRate * durationMs) / 1000
            val buf = ShortArray(count)
            for (i in 0 until count) {
                val env = sin(PI * i / count.toDouble())
                val s = sin(2.0 * PI * freqHz * i / sampleRate.toDouble()) * env * 0.55
                buf[i] = (s * Short.MAX_VALUE).toInt().toShort()
            }
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buf.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } catch (_: Exception) {
                null
            } ?: return@launch
            try {
                track.write(buf, 0, buf.size)
                track.play()
                delay(durationMs.toLong() + 40L)
            } catch (_: Exception) {
            } finally {
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }
}
