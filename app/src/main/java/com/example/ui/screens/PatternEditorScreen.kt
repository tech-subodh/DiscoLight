package com.example.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.auth.attemptSilentGoogleSignIn
import com.example.auth.authStateFlow
import com.example.auth.signInWithGoogle
import com.example.auth.signOutGoogle
import com.example.data.ColorPaletteTheme
import com.example.data.CustomLightPattern
import com.example.data.CustomPatternRepository
import com.example.data.LightPulseEvent
import com.example.data.PulseStyle
import com.example.data.SwatchColor
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonRed
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CustomPatternViewModel
import com.example.ui.viewmodel.PatternEditorUiState
import com.example.ui.viewmodel.PatternsUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PatternEditorScreen(
    activity: ComponentActivity,
    paletteTheme: ColorPaletteTheme,
    largePalette: Boolean,
    onBack: () -> Unit,
    onPlayPatternFullscreen: (CustomLightPattern) -> Unit,
    onPadTouchHaptic: (Float) -> Unit
) {
    BackHandler(onBack = onBack)

    val authFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (currentUser == null) {
        PatternAuthGateScreen(
            activity = activity,
            onBack = onBack
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser?.displayName ?: currentUser?.email ?: "Disco Creator"
        key(uid) {
            PatternStudioAuthenticatedHost(
                userId = uid,
                userDisplayName = displayName,
                paletteTheme = paletteTheme,
                largePalette = largePalette,
                onBack = onBack,
                onPlayPatternFullscreen = onPlayPatternFullscreen,
                onPadTouchHaptic = onPadTouchHaptic
            )
        }
    }
}

@Composable
private fun PatternAuthGateScreen(
    activity: ComponentActivity,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // Returning-user silent auto sign-in via GetGoogleIdOption
    LaunchedEffect(Unit) {
        attemptSilentGoogleSignIn(
            activity = activity,
            onSuccess = { authError = null },
            onSilentComplete = {}
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
    ) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pattern_auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.pattern_lab_title),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(NeonMint.copy(alpha = 0.35f), NeonCyan.copy(alpha = 0.12f))
                                )
                            )
                            .border(1.5.dp, NeonMint.copy(alpha = 0.7f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = NeonMint,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = stringResource(R.string.pattern_auth_title),
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.pattern_auth_desc),
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )

                    if (authError != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = NeonRed.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = authError.orEmpty(),
                                color = NeonRed,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    GoogleSignInButton(
                        isLoading = isSigningIn,
                        onClick = {
                            if (isSigningIn) return@GoogleSignInButton
                            isSigningIn = true
                            authError = null
                            scope.launch {
                                signInWithGoogle(
                                    activity = activity,
                                    onSuccess = {
                                        isSigningIn = false
                                        authError = null
                                    },
                                    onError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    }
                                )
                                isSigningIn = false
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PatternStudioAuthenticatedHost(
    userId: String,
    userDisplayName: String,
    paletteTheme: ColorPaletteTheme,
    largePalette: Boolean,
    onBack: () -> Unit,
    onPlayPatternFullscreen: (CustomLightPattern) -> Unit,
    onPadTouchHaptic: (Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val patternViewModel: CustomPatternViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                CustomPatternViewModel(
                    repository = CustomPatternRepository(context.applicationContext),
                    currentUserId = userId
                )
            }
        }
    )

    val patternsState by patternViewModel.patternsState.collectAsStateWithLifecycle()
    val editorState by patternViewModel.editorState.collectAsStateWithLifecycle()

    val swatches = remember(paletteTheme, largePalette) {
        paletteTheme.catalog(largePalette)
    }

    var patternPendingDelete by remember { mutableStateOf<CustomLightPattern?>(null) }

    // Ensure default selected color is synced with palette on initial empty state
    LaunchedEffect(paletteTheme) {
        if (editorState.recordedPulses.isEmpty() && editorState.editingPatternId == null) {
            val firstSwatch = swatches.firstOrNull()?.color?.toArgb()?.toLong()
            if (firstSwatch != null) {
                patternViewModel.selectColor(firstSwatch)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Studio Header
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pattern_editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.pattern_lab_title),
                                color = TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (editorState.editingPatternId != null) {
                                    NeonViolet.copy(alpha = 0.22f)
                                } else {
                                    NeonMint.copy(alpha = 0.18f)
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (editorState.editingPatternId != null) NeonViolet else NeonMint
                                )
                            ) {
                                Text(
                                    text = if (editorState.editingPatternId != null) "EDITING" else "STUDIO",
                                    color = if (editorState.editingPatternId != null) NeonViolet else NeonMint,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = userDisplayName,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = patternViewModel::startNewPattern,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pattern_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_pattern_new),
                            tint = NeonCyan
                        )
                    }

                    IconButton(
                        onClick = {
                            patternViewModel.stopRecording()
                            patternViewModel.stopPreview()
                            scope.launch {
                                signOutGoogle(context)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pattern_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = stringResource(R.string.cd_sign_out),
                            tint = TextSecondary
                        )
                    }
                }
            }

            // Interactive Luminous Screen Recording Pad
            item(key = "touch_pad") {
                LuminousTouchRecordingPad(
                    editorState = editorState,
                    onTouchDown = { nx, ny ->
                        patternViewModel.onPadTouchDown(nx, ny)
                        onPadTouchHaptic((1f - ny * 0.75f).coerceIn(0.25f, 1f))
                    },
                    onTouchMove = patternViewModel::onPadTouchMove,
                    onTouchUp = patternViewModel::onPadTouchUp
                )
            }

            // Live Pulse Timeline Rail
            item(key = "timeline") {
                PatternTimelineCard(editorState = editorState)
            }

            // Transport Action Buttons (Record/Stop, Preview, Undo, Clear)
            item(key = "transport") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val recBg by animateColorAsState(
                        targetValue = if (editorState.isRecording) NeonRed else NeonMagenta,
                        label = "record_btn_bg"
                    )
                    Button(
                        onClick = patternViewModel::toggleRecording,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = recBg,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(50.dp)
                            .testTag("pattern_record_button")
                    ) {
                        Icon(
                            imageVector = if (editorState.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (editorState.isRecording) "STOP REC" else "RECORD",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = patternViewModel::togglePreview,
                        enabled = editorState.recordedPulses.isNotEmpty() && !editorState.isRecording,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        border = BorderStroke(
                            1.dp,
                            if (editorState.isPreviewing) NeonCyan else HairlineBorder
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (editorState.isPreviewing) NeonCyan.copy(alpha = 0.16f) else SurfaceCard,
                            contentColor = if (editorState.isPreviewing) NeonCyan else TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1.05f)
                            .height(50.dp)
                            .testTag("pattern_preview_button")
                    ) {
                        Icon(
                            imageVector = if (editorState.isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (editorState.isPreviewing) "STOP" else "PLAY",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        color = SurfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        IconButton(
                            onClick = patternViewModel::undoLastPulse,
                            enabled = editorState.recordedPulses.isNotEmpty() && !editorState.isRecording,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("pattern_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = stringResource(R.string.cd_pattern_undo),
                                tint = if (editorState.recordedPulses.isNotEmpty() && !editorState.isRecording) {
                                    TextPrimary
                                } else {
                                    TextMuted
                                }
                            )
                        }
                    }

                    Surface(
                        color = SurfaceCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        IconButton(
                            onClick = patternViewModel::clearRecordedPulses,
                            enabled = editorState.recordedPulses.isNotEmpty() || editorState.isRecording,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("pattern_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.cd_pattern_clear),
                                tint = if (editorState.recordedPulses.isNotEmpty()) NeonRed else TextMuted
                            )
                        }
                    }
                }
            }

            // Neon Color Palette & Pulse Style Picker
            item(key = "palette_and_style") {
                Surface(
                    color = SurfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "PULSE COLOR (${paletteTheme.displayName.uppercase(Locale.US)})",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(swatches, key = { it.argb }) { swatch: SwatchColor ->
                                val swatchLong = swatch.argb.toLong()
                                val selected = editorState.selectedColorArgb == swatchLong
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) swatch.color.copy(alpha = 0.25f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) Color.White else HairlineBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { patternViewModel.selectColor(swatchLong) }
                                        .testTag("pattern_color_${swatch.argb}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(swatch.color)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "PULSATION STYLE",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(PulseStyle.entries, key = { it.name }) { style ->
                                val selected = editorState.selectedStyle == style
                                FilterChip(
                                    selected = selected,
                                    onClick = { patternViewModel.selectStyle(style) },
                                    label = {
                                        Text(
                                            text = style.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SurfaceElevated,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = NeonCyan.copy(alpha = 0.20f),
                                        selectedLabelColor = NeonCyan
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = HairlineBorder,
                                        selectedBorderColor = NeonCyan
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("pattern_style_${style.name.lowercase(Locale.US)}")
                                )
                            }
                        }
                    }
                }
            }

            // Pattern Naming, Tempo, Loop & Cloud Save Controls
            item(key = "save_controls") {
                Surface(
                    color = SurfaceCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = editorState.patternName,
                            onValueChange = patternViewModel::updatePatternName,
                            label = { Text("Pattern Name") },
                            placeholder = { Text("e.g. Festival Strobe Drop", color = TextMuted) },
                            singleLine = true,
                            supportingText = {
                                Text(
                                    text = "${editorState.patternName.length}/${CustomLightPattern.MAX_NAME_LENGTH}",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = HairlineBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = NeonCyan,
                                unfocusedLabelColor = TextSecondary,
                                cursorColor = NeonCyan
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pattern_name_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Playback Tempo",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = String.format(Locale.US, "%.2fx", editorState.tempoMultiplier),
                                color = NeonCyan,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Slider(
                            value = editorState.tempoMultiplier,
                            onValueChange = patternViewModel::setTempoMultiplier,
                            valueRange = 0.5f..2.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = NeonCyan,
                                activeTrackColor = NeonCyan,
                                inactiveTrackColor = SurfaceElevated
                            ),
                            modifier = Modifier.testTag("pattern_tempo_slider")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Loop Playback",
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Continuously repeat light sequence",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = editorState.loopPlayback,
                                onCheckedChange = patternViewModel::setLoopPlayback,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AmoledBlack,
                                    checkedTrackColor = NeonMint
                                ),
                                modifier = Modifier.testTag("pattern_loop_switch")
                            )
                        }

                        if (editorState.errorMessage != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = NeonRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = editorState.errorMessage.orEmpty(),
                                    color = NeonRed,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else if (editorState.statusMessage != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = NeonMint.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.42f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = editorState.statusMessage.orEmpty(),
                                    color = NeonMint,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { patternViewModel.savePattern() },
                                enabled = !editorState.isSaving && !editorState.isRecording,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonMint,
                                    contentColor = AmoledBlack
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(52.dp)
                                    .testTag("pattern_save_button")
                            ) {
                                if (editorState.isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = AmoledBlack,
                                        strokeWidth = 2.4.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("SAVING…", fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (editorState.editingPatternId != null) "UPDATE PATTERN" else "SAVE PATTERN",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val draft = CustomLightPattern(
                                        id = editorState.editingPatternId ?: "draft",
                                        userId = userId,
                                        name = editorState.patternName.ifBlank { "Live Draft" },
                                        durationMs = editorState.recordedDurationMs,
                                        loopPlayback = editorState.loopPlayback,
                                        tempoMultiplier = editorState.tempoMultiplier.toDouble(),
                                        pulses = editorState.recordedPulses
                                    )
                                    patternViewModel.stopPreview()
                                    onPlayPatternFullscreen(draft)
                                },
                                enabled = editorState.recordedPulses.isNotEmpty() && !editorState.isRecording,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = NeonCyan.copy(alpha = 0.10f),
                                    contentColor = NeonCyan
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("pattern_fullscreen_draft_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "FULL",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Saved Cloud Patterns Library Header
            item(key = "library_header") {
                val count = (patternsState as? PatternsUiState.Success)?.patterns?.size ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MY SAVED PATTERNS ($count)",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            // Saved Patterns Content
            when (val state = patternsState) {
                PatternsUiState.Loading -> {
                    item(key = "library_loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp)
                        ) {
                            CircularProgressIndicator(color = NeonCyan)
                        }
                    }
                }

                is PatternsUiState.Error -> {
                    item(key = "library_error") {
                        Surface(
                            color = NeonRed.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                color = NeonRed,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is PatternsUiState.Success -> {
                    if (state.patterns.isEmpty()) {
                        item(key = "library_empty") {
                            Surface(
                                color = SurfaceDark,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "No saved patterns yet",
                                        color = TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Tap RECORD, pulse the glowing screen pad to your beat, and save your custom light sequence.",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.patterns, key = { it.id.ifBlank { it.name } }) { pattern ->
                            SavedPatternCard(
                                pattern = pattern,
                                isCurrentlyEditing = editorState.editingPatternId == pattern.id,
                                onPlay = {
                                    patternViewModel.stopPreview()
                                    onPlayPatternFullscreen(pattern)
                                },
                                onEdit = { patternViewModel.loadPatternForEdit(pattern) },
                                onDelete = { patternPendingDelete = pattern }
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    if (patternPendingDelete != null) {
        val target = patternPendingDelete!!
        AlertDialog(
            onDismissRequest = { patternPendingDelete = null },
            containerColor = SurfaceCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Delete Pattern?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Remove \"${target.name}\" from your saved light patterns?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        patternViewModel.deletePattern(target)
                        patternPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_pattern_button")
                ) {
                    Text("Delete", color = NeonRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { patternPendingDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun LuminousTouchRecordingPad(
    editorState: PatternEditorUiState,
    onTouchDown: (Float, Float) -> Unit,
    onTouchMove: (Float, Float) -> Unit,
    onTouchUp: () -> Unit
) {
    var holdSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(editorState.isPadPressed) {
        if (!editorState.isPadPressed) {
            holdSeconds = 0f
            return@LaunchedEffect
        }
        var startNanos = 0L
        while (editorState.isPadPressed) {
            withFrameNanos { nanos ->
                if (startNanos == 0L) startNanos = nanos
                holdSeconds = ((nanos - startNanos) / 1_000_000_000f)
            }
        }
    }

    val borderColor = when {
        editorState.isRecording -> NeonRed
        editorState.isPreviewing -> NeonCyan
        editorState.isPadPressed -> Color(editorState.selectedColorArgb.toInt())
        else -> HairlineBorder
    }

    val latestOnTouchDown by rememberUpdatedState(onTouchDown)
    val latestOnTouchMove by rememberUpdatedState(onTouchMove)
    val latestOnTouchUp by rememberUpdatedState(onTouchUp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(AmoledBlack)
            .border(
                width = if (editorState.isRecording || editorState.isPadPressed) 2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(24.dp)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.coerceAtLeast(1).toFloat()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    latestOnTouchDown(down.position.x / w, down.position.y / h)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            latestOnTouchUp()
                            break
                        }
                        latestOnTouchMove(change.position.x / w, change.position.y / h)
                        change.consume()
                    }
                }
            }
            .testTag("pattern_recording_pad")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            when {
                editorState.isPreviewing -> {
                    drawCustomPulseFrame(
                        pulses = editorState.recordedPulses,
                        elapsedMs = editorState.previewElapsedMs,
                        dimFactor = 1f
                    )
                }

                editorState.isPadPressed -> {
                    drawRect(color = AmoledBlack)
                    drawLiveTouchPulse(
                        color = Color(editorState.selectedColorArgb.toInt()),
                        style = editorState.selectedStyle,
                        normalizedX = editorState.activeTouchX,
                        normalizedY = editorState.activeTouchY,
                        intensity = editorState.activeTouchIntensity,
                        holdSeconds = holdSeconds
                    )
                }

                else -> {
                    drawRect(color = AmoledBlack)
                    // Subtle luminous target grid when idle
                    val accent = Color(editorState.selectedColorArgb.toInt())
                    val idleRadius = (size.minDimension * 0.62f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = idleRadius
                        ),
                        radius = idleRadius,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
            }
        }

        // Top status + intensity pills in a single non-overlapping row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF0A0A14).copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        editorState.isRecording -> NeonRed.copy(alpha = 0.8f)
                        editorState.isPreviewing -> NeonCyan.copy(alpha = 0.8f)
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                ),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    editorState.isRecording -> NeonRed
                                    editorState.isPreviewing -> NeonCyan
                                    else -> NeonMint
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val label = when {
                        editorState.isRecording ->
                            "REC ${CustomPatternViewModel.formatSeconds(editorState.recordingElapsedMs)} / 60s"
                        editorState.isPreviewing ->
                            "PREVIEW ${CustomPatternViewModel.formatSeconds(editorState.previewElapsedMs)}"
                        else -> "TAP OR HOLD PAD TO TEST LIGHT"
                    }
                    Text(
                        text = label,
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Top-right intensity meter pill
            Surface(
                color = Color(0xFF0A0A14).copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Text(
                    text = "${(editorState.activeTouchIntensity * 100).toInt()}% LUM",
                    color = NeonYellow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }

        // Center prompt when not pressed and not previewing
        if (!editorState.isPadPressed && !editorState.isPreviewing) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 48.dp, bottom = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = Color(editorState.selectedColorArgb.toInt()).copy(alpha = 0.85f),
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (editorState.isRecording) {
                        "Tap & Hold Here to Record Pulses"
                    } else {
                        "Interactive Light Touch Pad"
                    },
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Slide up for 100% strobe · Slide down for soft glow",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PatternTimelineCard(editorState: PatternEditorUiState) {
    val spanMs = remember(
        editorState.isRecording,
        editorState.recordingElapsedMs,
        editorState.recordedDurationMs
    ) {
        if (editorState.isRecording) {
            maxOf(4000L, editorState.recordingElapsedMs + 600L)
        } else {
            editorState.recordedDurationMs.coerceAtLeast(CustomLightPattern.MIN_DURATION_MS)
        }
    }

    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "PULSE TIMELINE",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${editorState.recordedPulses.size} pulses · ${CustomPatternViewModel.formatSeconds(spanMs)}",
                    color = NeonCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmoledBlack)
            ) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                val w = size.width
                val h = size.height

                // Subtle vertical beat grid lines
                for (i in 1 until 8) {
                    val x = w * (i / 8f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.5f
                    )
                }

                // Recorded pulse bars
                editorState.recordedPulses.forEach { pulse ->
                    val left = (pulse.startMs.toFloat() / spanMs.toFloat()).coerceIn(0f, 1f) * w
                    val maxAvailW = (w - left).coerceAtLeast(1f)
                    val barW = ((pulse.durationMs.toFloat() / spanMs.toFloat()) * w)
                        .coerceAtLeast(6f)
                        .coerceAtMost(maxAvailW)
                    val barH = (h * 0.25f + h * 0.65f * pulse.intensity.toFloat())
                        .coerceIn(6f, (h - 6f).coerceAtLeast(6f))
                    val top = (h - barH - 3f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = pulse.resolveColor(),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }

                // Live growing bar while holding during recording
                val liveStart = editorState.activePulseStartMs
                if (editorState.isRecording && liveStart != null) {
                    val left = (liveStart.toFloat() / spanMs.toFloat()).coerceIn(0f, 1f) * w
                    val maxAvailW = (w - left).coerceAtLeast(1f)
                    val dur = (editorState.recordingElapsedMs - liveStart).coerceAtLeast(40L)
                    val barW = ((dur.toFloat() / spanMs.toFloat()) * w)
                        .coerceAtLeast(8f)
                        .coerceAtMost(maxAvailW)
                    val barH = (h * 0.25f + h * 0.65f * editorState.activeTouchIntensity)
                        .coerceIn(6f, (h - 6f).coerceAtLeast(6f))
                    drawRoundRect(
                        color = Color(editorState.selectedColorArgb.toInt()),
                        topLeft = Offset(left, (h - barH - 3f).coerceAtLeast(0f)),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }

                // Playhead / Recordhead indicator
                val headMs = when {
                    editorState.isRecording -> editorState.recordingElapsedMs
                    editorState.isPreviewing -> editorState.previewElapsedMs
                    else -> null
                }
                if (headMs != null) {
                    val hx = (headMs.toFloat() / spanMs.toFloat()).coerceIn(0f, 1f) * w
                    drawLine(
                        color = if (editorState.isRecording) NeonRed else NeonCyan,
                        start = Offset(hx, 0f),
                        end = Offset(hx, h),
                        strokeWidth = 4f
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPatternCard(
    pattern: CustomLightPattern,
    isCurrentlyEditing: Boolean,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isCurrentlyEditing) 1.6.dp else 1.dp,
            color = if (isCurrentlyEditing) NeonViolet else HairlineBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_pattern_card_${pattern.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pattern.name.ifBlank { "Untitled Pattern" },
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${pattern.pulses.size} pulses · ${CustomPatternViewModel.formatSeconds(pattern.durationMs)} · " +
                            "${String.format(Locale.US, "%.1fx", pattern.tempoMultiplier)}" +
                            if (pattern.loopPlayback) " · Loop" else " · One-Shot",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("edit_pattern_${pattern.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_pattern_edit),
                        tint = NeonCyan
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_pattern_${pattern.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.cd_pattern_delete),
                        tint = NeonRed.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mini visual timeline strip of the saved pattern's pulses
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AmoledBlack)
            ) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                val span = pattern.durationMs.coerceAtLeast(CustomLightPattern.MIN_DURATION_MS).toFloat()
                val maxBarH = (size.height - 2f).coerceAtLeast(6f)
                pattern.pulses.forEach { pulse ->
                    val left = (pulse.startMs / span).coerceIn(0f, 1f) * size.width
                    val maxAvailW = (size.width - left).coerceAtLeast(1f)
                    val width = ((pulse.durationMs / span) * size.width)
                        .coerceAtLeast(5f)
                        .coerceAtMost(maxAvailW)
                    val height = (size.height * (0.3f + 0.65f * pulse.intensity.toFloat()))
                        .coerceIn(6f, maxBarH)
                    drawRoundRect(
                        color = pulse.resolveColor(),
                        topLeft = Offset(left, (size.height - height - 1f).coerceAtLeast(0f)),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan.copy(alpha = 0.18f),
                    contentColor = NeonCyan
                ),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("play_pattern_${pattern.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PLAY FULLSCREEN SHOW",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
