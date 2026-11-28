package com.example.ui.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioAnalysisFrame
import com.example.data.SyncLedMode
import com.example.data.SyncMethodTab
import com.example.data.SyncPattern
import com.example.engine.NearbyPeer
import com.example.engine.NearbyRole
import com.example.engine.SyncSessionState
import com.example.engine.VoiceRecognitionState
import com.example.ui.components.FloatingToastPill
import com.example.ui.components.UniversalBottomControlBar
import com.example.ui.components.VisualizerTopOverlay
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.components.liquidGlass
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DiscoUiState
import kotlin.math.abs

@Composable
fun SyncSetupScreen(
    syncState: SyncSessionState,
    onBack: () -> Unit,
    onSelectPattern: (SyncPattern) -> Unit,
    onSetPlayMusic: (Boolean) -> Unit,
    onSelectTab: (SyncMethodTab) -> Unit,
    onRoomNameChange: (String) -> Unit = {},
    onRoomCodeChange: (String) -> Unit,
    onRandomizeRoomCode: () -> Unit,
    onSetLedSyncEnabled: (Boolean) -> Unit = {},
    onSelectLedMode: (SyncLedMode) -> Unit = {},
    onStartNearbyHost: () -> Unit,
    onStartNearbyDiscover: () -> Unit,
    onConnectNearbyPeer: (String) -> Unit,
    onStopNearbyP2p: () -> Unit,
    onStartSync: () -> Unit
) {
    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .testTag("sync_setup_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("sync_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sync_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = syncState.syncStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (syncState.connectedPeers > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonLime.copy(alpha = 0.16f))
                            .border(1.dp, NeonLime.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = NeonLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${syncState.connectedPeers}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonLime,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Synchronization Tabs: Nearby / Wi-Fi / Manual / Signal
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SyncMethodTab.entries.forEach { tab ->
                    val selected = tab == syncState.methodTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) NeonCyan else Color.Transparent)
                            .clickable { onSelectTab(tab) }
                            .testTag("sync_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) AmoledBlack else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Prominent Nearby Party Room Discovery & Pairing Card
            if (syncState.methodTab == SyncMethodTab.NEARBY) {
                NearbyP2pDiscoveryCard(
                    syncState = syncState,
                    onStartHost = onStartNearbyHost,
                    onStartDiscover = onStartNearbyDiscover,
                    onConnectPeer = onConnectNearbyPeer,
                    onStopP2p = onStopNearbyP2p
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Party Room Identity Card (Name + Code)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (syncState.methodTab) {
                                SyncMethodTab.NEARBY -> Icons.Rounded.Groups
                                SyncMethodTab.WIFI -> Icons.Rounded.Wifi
                                else -> Icons.Rounded.Sync
                            },
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sync_room_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onRandomizeRoomCode,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sync_randomize_code_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Generate New Room Code",
                            tint = NeonMagenta
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackFields = maxWidth < 340.dp
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = HairlineBorder,
                        focusedLabelColor = NeonCyan,
                        unfocusedLabelColor = TextSecondary,
                        focusedContainerColor = SurfaceDark,
                        unfocusedContainerColor = SurfaceDark
                    )
                    if (stackFields) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = syncState.roomName,
                                onValueChange = onRoomNameChange,
                                singleLine = true,
                                label = { Text(stringResource(R.string.sync_room_name)) },
                                placeholder = { Text("Main Floor") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_room_name_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )
                            OutlinedTextField(
                                value = syncState.roomCode,
                                onValueChange = onRoomCodeChange,
                                singleLine = true,
                                label = { Text(stringResource(R.string.sync_room_code)) },
                                placeholder = { Text("4829") },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_room_code_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = syncState.roomName,
                                onValueChange = onRoomNameChange,
                                singleLine = true,
                                label = { Text(stringResource(R.string.sync_room_name)) },
                                placeholder = { Text("Main Floor") },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier
                                    .weight(1.45f)
                                    .testTag("sync_room_name_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )

                            OutlinedTextField(
                                value = syncState.roomCode,
                                onValueChange = onRoomCodeChange,
                                singleLine = true,
                                label = { Text(stringResource(R.string.sync_room_code)) },
                                placeholder = { Text("4829") },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_room_code_input"),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when (syncState.methodTab) {
                        SyncMethodTab.NEARBY -> "Broadcasts your Party Room over Bluetooth & Wi-Fi Direct Nearby Connections (no internet or router required)."
                        SyncMethodTab.MANUAL -> "Enter the same Room Code on every phone to lock screen and LED patterns to the shared clock."
                        SyncMethodTab.WIFI -> "Devices on the same Wi-Fi with matching Room Code automatically sync phase over local UDP."
                        SyncMethodTab.SIGNAL -> "Emits a crisp 3-2-1 audio countdown beacon to lock nearby phones to beat 1."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Synced Camera LED Flashlight Card
            SyncedLedFlashlightCard(
                ledSyncEnabled = syncState.ledSyncEnabled,
                selectedLedMode = syncState.syncLedMode,
                onSetLedSyncEnabled = onSetLedSyncEnabled,
                onSelectLedMode = onSelectLedMode
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Selectable Synced Screen Light Effect Strips
            Text(
                text = stringResource(R.string.sync_pattern_label),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SyncPattern.entries.forEach { pattern ->
                    val isSelected = pattern == syncState.selectedPattern
                    SyncPatternStripCard(
                        pattern = pattern,
                        selected = isSelected,
                        onClick = { onSelectPattern(pattern) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Toggle: Play music when Party Room starts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    .clickable { onSetPlayMusic(!syncState.playMusicOnStart) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.sync_play_music),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = syncState.playMusicOnStart,
                    onCheckedChange = onSetPlayMusic,
                    modifier = Modifier.testTag("sync_play_music_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AmoledBlack,
                        checkedTrackColor = NeonCyan
                    )
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            val startButtonText = when {
                syncState.signalCountdown > 0 -> "STARTING IN ${syncState.signalCountdown}…"
                syncState.methodTab == SyncMethodTab.NEARBY &&
                    syncState.nearbyRole == NearbyRole.HOST &&
                    syncState.connectedNearbyPeers.isNotEmpty() ->
                    "LAUNCH PARTY ROOM (${syncState.connectedPeers} DEVICES)"

                syncState.methodTab == SyncMethodTab.NEARBY &&
                    syncState.nearbyRole == NearbyRole.JOIN &&
                    syncState.connectedNearbyPeers.isNotEmpty() ->
                    "JOIN PARTY ROOM LIVE (${syncState.connectedPeers} SYNCED)"

                else -> stringResource(R.string.sync_start)
            }

            // Glowing Start Party Room Button
            Button(
                onClick = onStartSync,
                enabled = syncState.signalCountdown == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("sync_start_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = AmoledBlack
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = startButtonText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SyncedLedFlashlightCard(
    ledSyncEnabled: Boolean,
    selectedLedMode: SyncLedMode,
    onSetLedSyncEnabled: (Boolean) -> Unit,
    onSelectLedMode: (SyncLedMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(
                width = 1.dp,
                color = if (ledSyncEnabled) NeonAmber.copy(alpha = 0.55f) else HairlineBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .padding(16.dp)
            .testTag("sync_led_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FlashlightOn,
                    contentDescription = null,
                    tint = if (ledSyncEnabled) NeonAmber else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.sync_led_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.sync_led_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = ledSyncEnabled,
                onCheckedChange = onSetLedSyncEnabled,
                modifier = Modifier.testTag("sync_led_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AmoledBlack,
                    checkedTrackColor = NeonAmber
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SyncLedMode.entries.forEach { mode ->
                val isSelected = mode == selectedLedMode
                val isAccent = isSelected && (ledSyncEnabled || mode == SyncLedMode.OFF)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isAccent && mode == SyncLedMode.OFF -> TextSecondary.copy(alpha = 0.25f)
                                isAccent -> NeonAmber
                                else -> SurfaceDark
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) NeonAmber.copy(alpha = 0.7f) else HairlineBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectLedMode(mode) }
                        .padding(horizontal = 4.dp)
                        .testTag("sync_led_mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isAccent && mode != SyncLedMode.OFF -> AmoledBlack
                            isSelected -> TextPrimary
                            else -> TextSecondary
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = selectedLedMode.description,
            style = MaterialTheme.typography.bodySmall,
            color = if (ledSyncEnabled && selectedLedMode != SyncLedMode.OFF) NeonAmber else TextSecondary
        )
    }
}

@Composable
private fun NearbyP2pDiscoveryCard(
    syncState: SyncSessionState,
    onStartHost: () -> Unit,
    onStartDiscover: () -> Unit,
    onConnectPeer: (String) -> Unit,
    onStopP2p: () -> Unit
) {
    val isHost = syncState.nearbyRole == NearbyRole.HOST
    val isJoin = syncState.nearbyRole == NearbyRole.JOIN
    val hasConnectedPeers = syncState.connectedNearbyPeers.isNotEmpty()
    val statusDotColor = when {
        hasConnectedPeers -> NeonLime
        syncState.isNearbyAdvertising || syncState.isNearbyDiscovering -> NeonCyan
        else -> TextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceCard)
            .border(
                width = 1.dp,
                color = if (hasConnectedPeers) NeonLime.copy(alpha = 0.55f) else NeonMagenta.copy(alpha = 0.42f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(16.dp)
            .testTag("nearby_p2p_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CellTower,
                    contentDescription = null,
                    tint = if (hasConnectedPeers) NeonLime else NeonMagenta,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.sync_tab_nearby),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            if (syncState.nearbyRole != NearbyRole.IDLE) {
                OutlinedButton(
                    onClick = onStopP2p,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                        brush = SolidColor(HairlineBorder)
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("nearby_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.sync_nearby_stop),
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.sync_nearby_stop),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live P2P status line
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceDark)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = syncState.syncStatusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasConnectedPeers) NeonLime else TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Create Room & Join Room action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onStartHost,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("nearby_host_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isHost) NeonMagenta else SurfaceDark,
                    contentColor = if (isHost) AmoledBlack else TextPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CellTower,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sync_nearby_host),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onStartDiscover,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("nearby_discover_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isJoin) NeonCyan else SurfaceDark,
                    contentColor = if (isJoin) AmoledBlack else TextPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.BluetoothSearching,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.sync_nearby_join),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Discovered Nearby Party Rooms list
        if (syncState.discoveredNearbyPeers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "NEARBY PARTY ROOMS FOUND",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                syncState.discoveredNearbyPeers.forEach { peer ->
                    NearbyDiscoveredPeerRow(
                        peer = peer,
                        matchesRoomCode = !peer.roomCode.isNullOrBlank() &&
                            peer.roomCode.equals(syncState.roomCode.trim(), ignoreCase = true),
                        onConnect = { onConnectPeer(peer.endpointId) }
                    )
                }
            }
        }

        // Connected Nearby Peers list
        if (syncState.connectedNearbyPeers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (isHost) "DEVICES IN PARTY ROOM (${syncState.connectedNearbyPeers.size})"
                else "CONNECTED TO PARTY ROOM HOST",
                style = MaterialTheme.typography.labelSmall,
                color = NeonLime,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                syncState.connectedNearbyPeers.forEach { peer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceDark)
                            .border(1.dp, NeonLime.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("nearby_connected_${peer.endpointId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = NeonLime,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.roomName?.takeIf { it.isNotBlank() } ?: peer.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!peer.roomCode.isNullOrBlank()) {
                                    Text(
                                        text = "Room #${peer.roomCode} · ${peer.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        val latencyMs = peer.rttMs ?: syncState.nearbyRttMs
                        Text(
                            text = if (latencyMs != null) "${latencyMs} ms" else "SYNCED",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonLime,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NearbyDiscoveredPeerRow(
    peer: NearbyPeer,
    matchesRoomCode: Boolean,
    onConnect: () -> Unit
) {
    val primaryTitle = peer.roomName?.takeIf { it.isNotBlank() } ?: peer.displayName
    val subtitle = buildString {
        if (!peer.roomCode.isNullOrBlank()) {
            append("Room #${peer.roomCode}")
        }
        if (peer.displayName.isNotBlank() && peer.displayName != primaryTitle) {
            if (isNotEmpty()) append(" · ")
            append(peer.displayName)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(
                width = 1.dp,
                color = if (matchesRoomCode) NeonLime.copy(alpha = 0.65f) else NeonCyan.copy(alpha = 0.3f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (matchesRoomCode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(NeonLime.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "MATCH",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonLime,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Button(
            onClick = onConnect,
            enabled = !peer.isConnecting,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag("nearby_connect_${peer.endpointId}"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (matchesRoomCode) NeonLime else NeonCyan,
                contentColor = AmoledBlack
            )
        ) {
            Text(
                text = if (peer.isConnecting) "Joining…" else stringResource(R.string.sync_nearby_connect),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SyncPatternStripCard(
    pattern: SyncPattern,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) NeonCyan else HairlineBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("sync_pattern_${pattern.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = pattern.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) NeonCyan else TextPrimary
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(NeonCyan)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            when (pattern) {
                SyncPattern.RAINBOW_BLOCKS, SyncPattern.WHITE_STROBE -> {
                    val cols = pattern.previewColors
                    val w = size.width / cols.size
                    cols.forEachIndexed { idx, col ->
                        drawRect(
                            color = col,
                            topLeft = Offset(idx * w, 0f),
                            size = Size(w + 1f, size.height)
                        )
                    }
                }

                SyncPattern.SMOOTH_GRADIENT, SyncPattern.WARM_TO_COOL -> {
                    drawRect(
                        brush = Brush.horizontalGradient(pattern.previewColors),
                        size = size
                    )
                }

                SyncPattern.NEON_PARTY -> {
                    drawRect(
                        brush = Brush.horizontalGradient(pattern.previewColors),
                        size = size
                    )
                    val cols = pattern.previewColors
                    val segW = size.width / (cols.size * 2)
                    for (i in 0 until cols.size * 2 step 2) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.24f),
                            topLeft = Offset(i * segW, 0f),
                            size = Size(segW * 0.45f, size.height)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyncLiveScreen(
    uiState: DiscoUiState,
    syncState: SyncSessionState,
    audioFrame: AudioAnalysisFrame,
    isPlayingMusic: Boolean,
    isMicActive: Boolean,
    voiceState: VoiceRecognitionState,
    currentTrackTitle: String,
    onStopToSetup: () -> Unit,
    onOpenOptions: () -> Unit,
    onToggleMic: () -> Unit,
    onUpdateMicInputSensitivity: (Int) -> Unit = {},
    onToggleVoiceCommand: () -> Unit,
    onToggleVibration: () -> Unit,
    onCycleHapticPattern: () -> Unit,
    onToggleTorch: () -> Unit,
    onAdjustSensitivity: (Int) -> Unit,
    onPrevTrack: () -> Unit,
    onPlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPickLocalAudio: () -> Unit,
    onToggleLock: () -> Unit,
    onNudgePhase: (Long) -> Unit,
    onCycleSyncPattern: () -> Unit,
    onCycleSyncLedMode: () -> Unit = {},
    onTriggerFlashAll: () -> Unit = {},
    onSyncStepHardwarePulse: (step: Long, ledMode: SyncLedMode, ledEnabled: Boolean) -> Unit = { _, _, _ -> },
    onSyncDropBurstHit: () -> Unit = {},
    onActivateSos: () -> Unit = {}
) {
    BackHandler {
        if (!uiState.isScreenLocked) onStopToSetup()
    }

    val roomSeed = remember(syncState.roomCode) { abs(syncState.roomCode.hashCode()) }
    val stepPeriodMs = syncState.remoteStepPeriodMs
        ?: (650L - (uiState.sensitivity * 4.5).toLong()).coerceIn(140L, 650L)

    var syncedTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val latestEpochOffsetMs by rememberUpdatedState(syncState.epochOffsetMs)
    val latestUseMonotonic by rememberUpdatedState(syncState.usingMonotonicSyncClock)
    val latestMonotonicOffsetMs by rememberUpdatedState(syncState.syncedClockOffsetMs)
    val latestStepPeriodMs by rememberUpdatedState(stepPeriodMs)
    val latestRoomSeed by rememberUpdatedState(roomSeed)
    val latestLedMode by rememberUpdatedState(syncState.syncLedMode)
    val latestLedEnabled by rememberUpdatedState(syncState.ledSyncEnabled)
    val latestDropAtMs by rememberUpdatedState(syncState.dropBurstAtClockMs)
    val latestOnSyncStepHardwarePulse by rememberUpdatedState(onSyncStepHardwarePulse)
    val latestOnSyncDropBurstHit by rememberUpdatedState(onSyncDropBurstHit)

    LaunchedEffect(Unit) {
        var lastTriggeredStep = Long.MIN_VALUE
        var lastTriggeredDropMs = 0L
        while (true) {
            withFrameNanos {
                val nowSynced = if (latestUseMonotonic) {
                    SystemClock.elapsedRealtime() + latestMonotonicOffsetMs
                } else {
                    System.currentTimeMillis() + latestEpochOffsetMs
                }
                syncedTimeMs = nowSynced

                val safePeriod = latestStepPeriodMs.coerceAtLeast(100L)
                val currentStep = Math.floorDiv(nowSynced + latestRoomSeed * 17L, safePeriod)
                if (currentStep != lastTriggeredStep) {
                    lastTriggeredStep = currentStep
                    latestOnSyncStepHardwarePulse(currentStep, latestLedMode, latestLedEnabled)
                }

                val targetDropMs = latestDropAtMs
                if (targetDropMs > 0L && targetDropMs != lastTriggeredDropMs && nowSynced >= targetDropMs) {
                    lastTriggeredDropMs = targetDropMs
                    latestOnSyncDropBurstHit()
                }
            }
        }
    }

    val roomDisplayTitle = syncState.roomName.ifBlank { "Party Room" }
    val flashAllCd = stringResource(R.string.cd_sync_flash_all)
    val cycleLedCd = stringResource(R.string.cd_sync_cycle_led)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("sync_live_screen")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val safePeriod = stepPeriodMs.coerceAtLeast(100L)
            val shifted = syncedTimeMs + roomSeed * 17L
            val step = Math.floorDiv(shifted, safePeriod)
            val frac = (Math.floorMod(shifted, safePeriod).toFloat() / safePeriod).coerceIn(0f, 1f)
            val cols = syncState.selectedPattern.previewColors

            when (syncState.selectedPattern) {
                SyncPattern.RAINBOW_BLOCKS -> {
                    val col = cols[(step % cols.size).toInt().let { if (it < 0) it + cols.size else it }]
                    drawRect(color = lerp(col, Color.White, if (frac < 0.18f) 0.35f else 0f))
                }

                SyncPattern.SMOOTH_GRADIENT -> {
                    val i0 = (step % cols.size).toInt().let { if (it < 0) it + cols.size else it }
                    val i1 = (i0 + 1) % cols.size
                    val i2 = (i0 + 2) % cols.size
                    val cA = lerp(cols[i0], cols[i1], frac)
                    val cB = lerp(cols[i1], cols[i2], frac)
                    drawRect(brush = Brush.verticalGradient(listOf(cA, cB)))
                }

                SyncPattern.WARM_TO_COOL -> {
                    val i0 = (step % cols.size).toInt().let { if (it < 0) it + cols.size else it }
                    val i1 = (i0 + 1) % cols.size
                    val blended = lerp(cols[i0], cols[i1], frac)
                    val warmRadius = (size.maxDimension * (0.55f + audioFrame.bass * 0.3f)).coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.55f), blended, cols[i1]),
                            center = center,
                            radius = warmRadius
                        )
                    )
                }

                SyncPattern.WHITE_STROBE -> {
                    val flashOn = (step % 2L == 0L)
                    drawRect(color = if (flashOn) Color.White else Color.Black)
                }

                SyncPattern.NEON_PARTY -> {
                    val i0 = (step % cols.size).toInt().let { if (it < 0) it + cols.size else it }
                    val i1 = (i0 + 1) % cols.size
                    val primary = cols[i0]
                    val secondary = cols[i1]
                    val burstRadius = size.maxDimension * (0.28f + frac * 0.72f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                lerp(primary, Color.White, (1f - frac) * 0.55f),
                                primary.copy(alpha = 0.85f),
                                secondary.copy(alpha = 0.5f),
                                Color.Black
                            ),
                            center = center,
                            radius = burstRadius.coerceAtLeast(1f)
                        )
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - frac) * 0.8f),
                        radius = size.minDimension * (0.14f + frac * 0.56f),
                        center = center,
                        style = Stroke(width = (18f * (1f - frac)).coerceAtLeast(3f))
                    )
                    if (frac < 0.14f) {
                        drawRect(color = primary.copy(alpha = 0.25f * (1f - frac / 0.14f)))
                    }
                }
            }

            // Synchronized Party Room FLASH ALL drop-burst overlay
            val dropAge = syncedTimeMs - syncState.dropBurstAtClockMs
            if (syncState.dropBurstAtClockMs > 0L && dropAge in 0L..180L) {
                val flashAlpha = (1f - (dropAge.toFloat() / 180f)).coerceIn(0f, 1f)
                drawRect(color = Color.White.copy(alpha = flashAlpha))
            }
        }

        if (uiState.options.lowBrightness) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
            )
        }

        VisualizerTopOverlay(
            modeLabel = "$roomDisplayTitle #${syncState.roomCode}",
            sourceBadge = audioFrame.source,
            showControls = uiState.areControlsVisible,
            showLockButton = uiState.options.screenLockButton,
            isLocked = uiState.isScreenLocked,
            onBack = onStopToSetup,
            onToggleLock = onToggleLock,
            isVoiceListening = voiceState.isListening,
            onToggleVoiceCommand = onToggleVoiceCommand,
            onActivateSos = onActivateSos,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        VoiceListeningBanner(
            voiceState = voiceState,
            onStop = onToggleVoiceCommand,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 156.dp, start = 16.dp, end = 16.dp)
        )

        // Floating Liquid-Glass Party Room Live Control Pill (Screen + LED Sync + FLASH ALL)
        if (uiState.areControlsVisible && !uiState.isScreenLocked) {
            val statusLabel = when {
                syncState.nearbyRole == NearbyRole.HOST ->
                    "PARTY ROOM · ${syncState.connectedPeers} DEVICE(S)"
                syncState.nearbyRole == NearbyRole.JOIN -> {
                    val rttText = syncState.nearbyRttMs?.let { " · ${it}ms" } ?: ""
                    "PARTY ROOM · ${syncState.connectedPeers} DEVICE(S)$rttText"
                }
                else -> "${syncState.methodTab.displayName.uppercase()} · ${syncState.connectedPeers} DEVICE(S)"
            }
            val ledStatusLabel = if (syncState.ledSyncEnabled) {
                "LED: ${syncState.syncLedMode.shortLabel.uppercase()}"
            } else {
                "LED: OFF"
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 64.dp, start = 12.dp, end = 12.dp)
                    .widthIn(max = 560.dp)
                    .liquidGlass(shape = RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NeonLime)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = ledStatusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (syncState.ledSyncEnabled && syncState.syncLedMode != SyncLedMode.OFF) {
                            NeonAmber
                        } else {
                            TextSecondary
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (syncState.nearbyRole != NearbyRole.JOIN) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onCycleSyncPattern)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("sync_cycle_pattern_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "PATTERN",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonMagenta,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonAmber.copy(alpha = 0.18f))
                                .border(1.dp, NeonAmber.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onCycleSyncLedMode)
                                .semantics { contentDescription = cycleLedCd }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("sync_cycle_led_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "LED",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonAmber,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonAmber)
                                .clickable(onClick = onTriggerFlashAll)
                                .semantics { contentDescription = flashAllCd }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("sync_flash_all_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = AmoledBlack,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.sync_flash_all),
                                style = MaterialTheme.typography.labelSmall,
                                color = AmoledBlack,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonLime.copy(alpha = 0.14f))
                                .border(1.dp, NeonLime.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SYNCED TO HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonLime,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable { onNudgePhase(45L) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("sync_nudge_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "NUDGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        FloatingToastPill(
            message = uiState.toastMessage,
            modifier = Modifier
                .align(Alignment.Center)
                .displayCutoutPadding()
                .padding(horizontal = 16.dp)
        )

        UniversalBottomControlBar(
            isVisible = uiState.areControlsVisible && !uiState.isScreenLocked,
            isSpecialFxMode = false,
            showMicButton = uiState.options.enableMicButtonInAllModes,
            isMicActive = isMicActive,
            micInputSensitivity = uiState.options.micInputSensitivity,
            micInputLevel = audioFrame.micInputLevel,
            isVibrationOn = uiState.vibrationEnabled || uiState.options.vibrationEverywhere,
            isTorchOn = syncState.ledSyncEnabled,
            sensitivity = uiState.sensitivity,
            showPlayerControls = uiState.options.playerControlButtons,
            isPlayingMusic = isPlayingMusic,
            currentTrackTitle = currentTrackTitle,
            onLeftAction = onOpenOptions,
            onToggleMic = onToggleMic,
            onUpdateMicInputSensitivity = onUpdateMicInputSensitivity,
            onToggleVibration = onToggleVibration,
            onCycleHapticPattern = onCycleHapticPattern,
            onToggleTorch = onToggleTorch,
            onActivateSos = onActivateSos,
            onDecreaseSensitivity = { onAdjustSensitivity(-5) },
            onIncreaseSensitivity = { onAdjustSensitivity(+5) },
            onPrevTrack = onPrevTrack,
            onPlayPause = onPlayPause,
            onNextTrack = onNextTrack,
            onPickLocalAudio = onPickLocalAudio,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
