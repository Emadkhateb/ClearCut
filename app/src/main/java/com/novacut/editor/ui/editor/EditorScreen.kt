@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.novacut.editor.ui.editor

import com.novacut.editor.ui.theme.ClearCutAccents
import com.novacut.editor.ui.theme.LocalClearCutColors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import android.net.Uri
import com.novacut.editor.engine.AppLog
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.novacut.editor.engine.ExportState
import com.novacut.editor.model.*
import com.novacut.editor.ui.ClearCutTestTags
import com.novacut.editor.ui.theme.ClearCutDialogIcon
import com.novacut.editor.ui.theme.ClearCutChromeIconButton
import com.novacut.editor.ui.theme.ClearCutPrimaryButton
import com.novacut.editor.ui.theme.ClearCutSecondaryButton
import com.novacut.editor.ui.theme.Radius
import com.novacut.editor.ui.theme.Spacing
import com.novacut.editor.ui.theme.TouchTarget
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.novacut.editor.R
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect

private const val EXPORT_NOTIFICATION_PERMISSION_PREFS = "export_notification_permission"
private const val EXPORT_NOTIFICATION_PERMISSION_HANDLED = "handled"

private object PinnacleStudioColors {
    val BackgroundDeep = Color(0xFF181B22)
    val PanelSurface = Color(0xFF252A34)
    val ToolbarSurface = Color(0xFF303643)
    val ControlButton = Color(0xFF3B4252)
    val BorderSubtle = Color(0xFF474F60)
    val ViewportBlack = Color(0xFF0E1014)

    val AccentOrange = Color(0xFFE87718)
    val AccentOrangeSoft = Color(0x33E87718)

    val ClipVideoBlue = Color(0xFF4E82BC)
    val ClipOverlayGreen = Color(0xFF6CA445)
    val ClipAudioTeal = Color(0xFF3B7D7A)

    val PlayheadRed = Color(0xFFE03C2C)
    val WaveformGreen = Color(0xFF3AD948)

    val TextPrimary = Color(0xFFE8ECF2)
    val TextSecondary = Color(0xFF9AA3B5)
}

private enum class PinnacleMediaTab(val label: String, val icon: ImageVector) {
    MEDIA("Media", Icons.Default.VideoLibrary),
    EFFECTS("FX & Trans", Icons.Default.AutoAwesome),
    TEXT("Titles", Icons.Default.TextFields),
    AUDIO("Audio", Icons.Default.MusicNote)
}

private data class PinnacleToolTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val actionId: String,
    val requiresClip: Boolean = false,
    val disabledActionId: String? = null
)

internal fun previewClipForDisplay(
    clips: List<Clip>,
    positionMs: Long,
    totalDurationMs: Long
): Clip? {
    return clips.firstOrNull { positionMs in it.timelineStartMs until it.timelineEndMs }
        ?: clips.firstOrNull {
            totalDurationMs > 0L &&
                positionMs == totalDurationMs &&
                it.timelineEndMs == totalDurationMs
        }
}

@Composable
fun EditorScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: EditorViewModel = hiltViewModel()
) {
    val semanticColors = LocalClearCutColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playheadState = viewModel.playheadMs.collectAsStateWithLifecycle()
    val playheadMs by playheadState
    val playheadMsProvider: () -> Long = { playheadState.value }
    val oneHandedMode by viewModel.oneHandedMode.collectAsStateWithLifecycle()
    val desktopOverride by viewModel.desktopOverride.collectAsStateWithLifecycle()
    val rollPreview by viewModel.rollPreview.collectAsStateWithLifecycle()
    val layoutMode = rememberLayoutMode(oneHandedMode, desktopOverride)
    val isTabletopPosture = LocalTabletopPosture.current
    val whisperState by viewModel.whisperModelState.collectAsStateWithLifecycle()
    val whisperProgress by viewModel.whisperDownloadProgress.collectAsStateWithLifecycle()
    val segmentationState by viewModel.segmentationModelState.collectAsStateWithLifecycle()
    val segmentationProgress by viewModel.segmentationDownloadProgress.collectAsStateWithLifecycle()
    val inpaintingState by viewModel.inpaintingModelState.collectAsStateWithLifecycle()
    val inpaintingProgress by viewModel.inpaintingDownloadProgress.collectAsStateWithLifecycle()
    val networkAvailable by viewModel.networkAvailable.collectAsStateWithLifecycle()
    val scopeFrame by viewModel.scopeFrame.collectAsStateWithLifecycle()
    val showLutPicker by viewModel.showLutPicker.collectAsStateWithLifecycle()
    val autoSaveTopPadding by animateDpAsState(
        targetValue = if (state.exportState == ExportState.EXPORTING) 120.dp else 48.dp,
        label = "autoSaveOverlayOffset"
    )
    val context = LocalContext.current
    val audioMicPermissionRequired = stringResource(R.string.audio_mic_permission_required)
    val exportNotificationPermissionFallback = stringResource(
        R.string.export_notification_permission_fallback
    )
    val selectClipEffects = stringResource(R.string.editor_select_clip_effects)
    val selectClipColorGrade = stringResource(R.string.editor_select_clip_color_grade)
    val selectClipKeyframes = stringResource(R.string.editor_select_clip_keyframes)
    val selectClipMasks = stringResource(R.string.editor_select_clip_masks)
    val selectClipBlendMode = stringResource(R.string.editor_select_clip_blend_mode)
    val selectClipPip = stringResource(R.string.editor_select_clip_pip)
    val selectClipChromaKey = stringResource(R.string.editor_select_clip_chroma_key)
    val selectClipCaptions = stringResource(R.string.editor_select_clip_captions)
    val selectClipNormalize = stringResource(R.string.editor_select_clip_normalize)
    val micPermission = rememberMicPermissionFlow(
        onGranted = viewModel::startVoiceover,
        onSettingsUnavailable = { viewModel.showToast(audioMicPermissionRequired) },
    )

    val lutPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onLutFileSelected(uri)
        } else {
            viewModel.onLutPickerDismissed()
        }
    }
    var pendingRelinkUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBulkRelinkQueue by remember { mutableStateOf(emptyList<Uri>()) }
    val mediaRelinkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val oldUri = pendingRelinkUri
        pendingRelinkUri = null
        if (uri != null && oldUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: SecurityException) {
                AppLog.w("EditorScreen", "Could not persist relink media permission", e)
            }
            viewModel.relinkMedia(oldUri, uri)
        }
        if (uri == null) {
            pendingBulkRelinkQueue = emptyList()
        }
    }

    LaunchedEffect(pendingRelinkUri, pendingBulkRelinkQueue) {
        if (pendingRelinkUri == null && pendingBulkRelinkQueue.isNotEmpty()) {
            val next = pendingBulkRelinkQueue.first()
            pendingBulkRelinkQueue = pendingBulkRelinkQueue.drop(1)
            pendingRelinkUri = next
            mediaRelinkLauncher.launch(arrayOf("video/*", "audio/*", "image/*"))
        }
    }

    val stickerImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addImageOverlay(uri, com.novacut.editor.model.ImageOverlayType.STICKER)
        }
    }
    val exportNotificationPrefs = remember(context) {
        context.getSharedPreferences(EXPORT_NOTIFICATION_PERMISSION_PREFS, Context.MODE_PRIVATE)
    }
    var pendingNotificationExportDir by remember { mutableStateOf<File?>(null) }
    var showExportNotificationPermissionDialog by remember { mutableStateOf(false) }

    fun markExportNotificationPromptHandled() {
        exportNotificationPrefs.edit()
            .putBoolean(EXPORT_NOTIFICATION_PERMISSION_HANDLED, true)
            .apply()
    }

    fun startPendingNotificationExport(showFallbackMessage: Boolean) {
        val outputDir = pendingNotificationExportDir ?: return
        pendingNotificationExportDir = null
        if (showFallbackMessage) {
            viewModel.showToast(exportNotificationPermissionFallback)
        }
        viewModel.startExport(outputDir)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        markExportNotificationPromptHandled()
        startPendingNotificationExport(showFallbackMessage = !granted)
    }

    fun startExportWithNotificationPermission(outputDir: File) {
        val notificationPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        val decision = decideExportNotificationPermission(
            sdkInt = Build.VERSION.SDK_INT,
            notificationPermissionGranted = notificationPermissionGranted,
            promptAlreadyHandled = exportNotificationPrefs.getBoolean(
                EXPORT_NOTIFICATION_PERMISSION_HANDLED,
                false
            )
        )

        if (decision.shouldPrompt) {
            pendingNotificationExportDir = outputDir
            showExportNotificationPermissionDialog = true
        } else {
            viewModel.startExport(outputDir)
        }
    }

    LaunchedEffect(showLutPicker) {
        if (showLutPicker) {
            lutPickerLauncher.launch(arrayOf("*/*"))
        }
    }

    var showClipLabelPicker by remember(state.selectedClipId) { mutableStateOf(false) }

    var showRadialMenu by remember { mutableStateOf(false) }
    var radialMenuPosition by remember { mutableStateOf(Offset.Zero) }
    var isToolPanelExpanded by remember { mutableStateOf(false) }
    var showCompositionGuides by remember { mutableStateOf(false) }
    var isTimelineEditGestureActive by remember { mutableStateOf(false) }
    var isImmersivePreview by rememberSaveable { mutableStateOf(false) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveBackSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    var pinnacleSelectedTab by rememberSaveable { mutableStateOf(PinnacleMediaTab.MEDIA) }
    var showLandscapeBottomTools by rememberSaveable { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    val hasOpenPanel = state.panels.hasOpenPanel || state.selectedEffectId != null || state.editingTextOverlayId != null || state.ai.cutAssistantReview != null
    val isTutorialOpen = state.panels.isOpen(PanelId.TUTORIAL)
    val hasClipSelection = state.selectedClipIds.isNotEmpty()
    val isClipMode = state.selectedClipId != null
    val configuration = LocalConfiguration.current
    val isPinnacleLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val adaptiveLayoutDecision = remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        layoutMode,
        isTabletopPosture
    ) {
        AdaptiveEditorLayoutPolicy.decide(
            widthDp = configuration.screenWidthDp,
            heightDp = configuration.screenHeightDp,
            isTabletop = isTabletopPosture,
            desktopLike = layoutMode == LayoutMode.DESKTOP
        )
    }
    val screenHeightDp = configuration.screenHeightDp
    val isCompactEditorHeight = adaptiveLayoutDecision.compactTimeline || screenHeightDp < 820
    val isTrimToolActive = state.currentTool == EditorTool.TRIM
    val previewFirstLayout = remember(
        adaptiveLayoutDecision.paneMode,
        screenHeightDp,
        isCompactEditorHeight,
        isClipMode,
        state.currentTool,
        state.panel.panels.openPanels,
        state.selectedEffectId,
        isToolPanelExpanded,
        isTimelineEditGestureActive
    ) {
        PreviewFirstEditorLayoutPolicy.decide(
            paneMode = adaptiveLayoutDecision.paneMode,
            screenHeightDp = screenHeightDp,
            compactEditorHeight = isCompactEditorHeight,
            clipSelected = isClipMode,
            currentTool = state.currentTool,
            openPanels = state.panel.panels.openPanels,
            selectedEffectActive = state.selectedEffectId != null,
            bottomToolPanelExpanded = isToolPanelExpanded,
            timelineEditGestureActive = isTimelineEditGestureActive
        )
    }
    val isTrimInteractionActive = isTrimToolActive || isTimelineEditGestureActive
    val previewMinHeight = previewFirstLayout.previewMinHeightDp.dp
    val timelineMinHeight = previewFirstLayout.timelineMinHeightDp.dp
    val timelineMaxHeight = previewFirstLayout.timelineMaxHeightDp.dp
    val useEmbeddedExportPane = state.panels.isOpen(PanelId.EXPORT_SHEET) &&
        adaptiveLayoutDecision.preferEmbeddedExportPane
    val embeddedExportPaneWidth = when {
        configuration.screenWidthDp >= 1280 -> 500.dp
        configuration.screenWidthDp >= 1120 -> 460.dp
        else -> 420.dp
    }

    val allClips by remember(state.tracks) {
        derivedStateOf { state.tracks.flatMap { it.clips } }
    }
    val selectedClip by remember(allClips, state.selectedClipId) {
        derivedStateOf {
            state.selectedClipId?.let { id -> allClips.find { it.id == id } }
        }
    }
    val allCaptions by remember(state.tracks) {
        derivedStateOf { com.novacut.editor.engine.captionsOnTimeline(state.tracks) }
    }
    val previewVisualClips by remember(state.tracks) {
        derivedStateOf {
            orderedTimelineTracks(state.tracks)
                .filter {
                    (it.type == TrackType.VIDEO || it.type == TrackType.OVERLAY) &&
                        it.isVisible &&
                        it.clips.isNotEmpty()
                }
                .flatMap { track -> track.clips.sortedBy { it.timelineStartMs } }
        }
    }
    val hasHdrPreviewContent = previewVisualClips.any { clip ->
        clip.sourceColorMetadata.hasHdr
    }
    val previewClipAtPlayhead by remember(previewVisualClips, state.totalDurationMs) {
        derivedStateOf {
            previewClipForDisplay(previewVisualClips, playheadMs, state.totalDurationMs)
        }
    }
    val nextPreviewClip by remember(previewVisualClips) {
        derivedStateOf { previewVisualClips.filter { it.timelineStartMs > playheadMs }.minByOrNull { it.timelineStartMs } }
    }
    val previewRecoveryTargetMs by remember(previewClipAtPlayhead, nextPreviewClip, previewVisualClips) {
        derivedStateOf {
            when {
                nextPreviewClip != null -> nextPreviewClip?.timelineStartMs
                previewClipAtPlayhead != null -> previewClipAtPlayhead?.timelineStartMs
                previewVisualClips.isNotEmpty() -> previewVisualClips.maxOf { it.timelineStartMs }
                else -> null
            }
        }
    }

    val canConsumeEditorBack = isImmersivePreview ||
        hasOpenPanel ||
        state.currentTool != EditorTool.NONE ||
        hasClipSelection ||
        isClipMode ||
        state.compoundNavDepth > 0

    fun consumeEditorBack() {
        when {
            isImmersivePreview -> {
                isImmersivePreview = false
                showRadialMenu = false
            }
            hasOpenPanel -> viewModel.dismissAllPanels()
            state.currentTool != EditorTool.NONE -> viewModel.setTool(EditorTool.NONE)
            state.selectedClipIds.size > 1 -> viewModel.clearMultiSelect()
            state.selectedClipId != null -> viewModel.selectClip(null)
            state.compoundNavDepth > 0 -> viewModel.exitCompoundLevel()
        }
    }

    PredictiveBackHandler(enabled = canConsumeEditorBack) { progress ->
        try {
            progress.collect { event ->
                predictiveBackProgress = event.progress.coerceIn(0f, 1f)
                predictiveBackSwipeEdge = event.swipeEdge
            }
            consumeEditorBack()
        } catch (_: CancellationException) {
        } finally {
            predictiveBackProgress = 0f
        }
    }

    ImmersivePreviewSystemUi(isImmersive = isImmersivePreview)
    Android15HdrHeadroomWindow(hasHdrContent = hasHdrPreviewContent)
    OnEditorStopped(viewModel::onEditorStopped)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(state.selectedClipId) {
        if (state.selectedClipId == null) showClipLabelPicker = false
    }

    if (state.projectNotFound) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.editor_project_not_found_title)) },
            text = { Text(stringResource(R.string.editor_project_not_found)) },
            confirmButton = {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.editor_project_not_found_back))
                }
            }
        )
    }

    state.partialRestore?.let { report ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.partial_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.partial_restore_message,
                        partialRestoreBulletList(LocalContext.current.resources, report)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.restorePartialFromBackup() }) {
                    Text(stringResource(R.string.partial_restore_use_backup))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.keepPartialRestore() }) {
                    Text(stringResource(R.string.partial_restore_keep))
                }
            }
        )
    }

    if (showExportNotificationPermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showExportNotificationPermissionDialog = false
                markExportNotificationPromptHandled()
                startPendingNotificationExport(showFallbackMessage = true)
            },
            title = { Text(stringResource(R.string.export_notification_permission_title)) },
            text = { Text(stringResource(R.string.export_notification_permission_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportNotificationPermissionDialog = false
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                ) {
                    Text(stringResource(R.string.export_notification_permission_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExportNotificationPermissionDialog = false
                        markExportNotificationPromptHandled()
                        startPendingNotificationExport(showFallbackMessage = true)
                    }
                ) {
                    Text(stringResource(R.string.export_notification_permission_not_now))
                }
            }
        )
    }

    fun nudgeSelectedClip(deltaMs: Long): Boolean {
        val selectedClipId = state.selectedClipId ?: return false
        viewModel.beginSlideEdit()
        viewModel.slideClip(selectedClipId, deltaMs)
        viewModel.endSlideEdit()
        return true
    }

    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        LocalLayoutMode provides layoutMode,
        com.novacut.editor.ui.theme.LocalHapticsEnabled provides hapticsEnabled,
    ) {
    Box(modifier = modifier
        .fillMaxSize()
        .testTag(ClearCutTestTags.EDITOR_SCREEN)
        .background(if (isPinnacleLandscape) PinnacleStudioColors.BackgroundDeep else semanticColors.surfaceBase)
        .graphicsLayer {
            val direction = if (predictiveBackSwipeEdge == BackEventCompat.EDGE_RIGHT) {
                1f
            } else {
                -1f
            }
            translationX = direction * size.width * 0.06f * predictiveBackProgress
            scaleX = 1f - predictiveBackProgress * 0.025f
            scaleY = 1f - predictiveBackProgress * 0.025f
            alpha = 1f - predictiveBackProgress * 0.04f
        }
        .focusRequester(focusRequester)
        .focusable()
        .onKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown) {
                when {
                    event.key == Key.Spacebar -> { viewModel.togglePlayPause(); true }
                    (event.key == Key.Delete || event.key == Key.Backspace) && event.isShiftPressed -> {
                        if (state.selectedClipId != null) {
                            viewModel.liftSelectedClip()
                            true
                        } else false
                    }
                    event.key == Key.Delete || event.key == Key.Backspace -> {
                        if (state.selectedClipId != null) {
                            viewModel.deleteSelectedClip()
                            true
                        } else false
                    }
                    event.key == Key.M && !event.isCtrlPressed -> { viewModel.addTimelineMarker(); true }
                    event.key == Key.Z && event.isCtrlPressed && !event.isShiftPressed -> { viewModel.undo(); true }
                    (event.key == Key.Z && event.isCtrlPressed && event.isShiftPressed) ||
                    (event.key == Key.Y && event.isCtrlPressed) -> { viewModel.redo(); true }
                    event.key == Key.DirectionLeft && event.isShiftPressed && state.selectedClipId != null -> {
                        nudgeSelectedClip(if (event.isCtrlPressed) -1000L else -100L)
                    }
                    event.key == Key.DirectionRight && event.isShiftPressed && state.selectedClipId != null -> {
                        nudgeSelectedClip(if (event.isCtrlPressed) 1000L else 100L)
                    }
                    event.key == Key.DirectionLeft && !event.isCtrlPressed -> {
                        viewModel.seekTo((playheadMs - 1000).coerceAtLeast(0))
                        true
                    }
                    event.key == Key.DirectionRight && !event.isCtrlPressed -> {
                        viewModel.seekTo(playheadMs + 1000)
                        true
                    }
                    event.key == Key.DirectionLeft && event.isCtrlPressed -> {
                        viewModel.seekTo((playheadMs - 5000).coerceAtLeast(0))
                        true
                    }
                    event.key == Key.DirectionRight && event.isCtrlPressed -> {
                        viewModel.seekTo(playheadMs + 5000)
                        true
                    }
                    event.key == Key.Equals || event.key == Key.NumPadAdd -> {
                        viewModel.setZoomLevel((state.zoomLevel * 1.33f).coerceAtMost(10f))
                        true
                    }
                    event.key == Key.Minus || event.key == Key.NumPadSubtract -> {
                        viewModel.setZoomLevel((state.zoomLevel * 0.75f).coerceAtLeast(0.1f))
                        true
                    }
                    event.key == Key.S && !event.isCtrlPressed -> {
                        viewModel.splitAtPlayhead()
                        true
                    }
                    event.key == Key.S && event.isCtrlPressed -> {
                        viewModel.saveProject()
                        true
                    }
                    event.key == Key.C && event.isCtrlPressed -> {
                        viewModel.copyClipEffects()
                        true
                    }
                    event.key == Key.V && event.isCtrlPressed -> {
                        viewModel.pasteClipEffects()
                        true
                    }
                    else -> false
                }
            } else false
        }
    ) {
        val compactDesktop = layoutMode == LayoutMode.DESKTOP &&
            !isImmersivePreview &&
            configuration.screenWidthDp < 600
        val desktopSidebarWidth = when {
            layoutMode != LayoutMode.DESKTOP || isImmersivePreview -> 0.dp
            compactDesktop -> 84.dp
            else -> 260.dp
        }
        if (layoutMode == LayoutMode.DESKTOP && !isImmersivePreview) {
            DesktopSidebar(
                viewModel = viewModel,
                compact = compactDesktop,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }
        val editorOnAction: (String) -> Unit = { actionId ->
            when (actionId) {
                "edit" -> viewModel.showMediaPicker()
                "audio_add" -> viewModel.showMediaPicker()
                "audio_tool" -> viewModel.showAudioPanel()
                "speed" -> viewModel.showSpeedCurveEditor()
                "transform" -> viewModel.showTransformPanel()
                "effects" -> viewModel.showEffectsPanel()
                "effects_disabled" -> viewModel.showToast(selectClipEffects)
                "transition" -> viewModel.showTransitionPicker()
                "aspect" -> viewModel.showCropPanel()
                "back" -> {
                    viewModel.dismissAllPanels()
                    viewModel.selectClip(null)
                    viewModel.setTool(EditorTool.NONE)
                }
                "add_text" -> viewModel.showTextEditor()
                "split" -> { viewModel.splitClipAtPlayhead(); viewModel.setTool(EditorTool.NONE) }
                "trim" -> { viewModel.setTool(EditorTool.TRIM); viewModel.dismissAllPanels() }
                "merge" -> viewModel.mergeWithNextClip()
                "duplicate" -> viewModel.duplicateSelectedClip()
                "freeze" -> { viewModel.insertFreezeFrame(); viewModel.setTool(EditorTool.NONE) }
                "copy_fx" -> viewModel.copyEffects()
                "paste_fx" -> viewModel.pasteEffects()
                "color_grade" -> viewModel.showColorGrading()
                "color_grade_disabled" -> viewModel.showToast(selectClipColorGrade)
                "keyframes" -> viewModel.showKeyframeEditor()
                "keyframes_disabled" -> viewModel.showToast(selectClipKeyframes)
                "masks" -> viewModel.showMaskEditor()
                "masks_disabled" -> viewModel.showToast(selectClipMasks)
                "blend_mode" -> viewModel.showBlendModeSelector()
                "blend_mode_disabled" -> viewModel.showToast(selectClipBlendMode)
                "pip" -> viewModel.showPipPresets()
                "pip_disabled" -> viewModel.showToast(selectClipPip)
                "chroma_key" -> viewModel.showChromaKey()
                "chroma_key_disabled" -> viewModel.showToast(selectClipChromaKey)
                "auto_duck" -> viewModel.autoDuck()
                "scopes" -> viewModel.toggleScopes()
                "audio_mixer" -> viewModel.showAudioMixer()
                "beat_detect" -> viewModel.detectBeats()
                "adjustment_layer" -> viewModel.addAdjustmentLayer()
                "snapshot" -> viewModel.createSnapshot()
                "captions" -> {
                    if (state.selectedClipId != null) viewModel.showCaptionEditor()
                    else viewModel.showToast(selectClipCaptions)
                }
                "captions_disabled" -> viewModel.showToast(selectClipCaptions)
                "chapters" -> viewModel.showChapterMarkers()
                "history" -> viewModel.showSnapshotHistory()
                "export_srt" -> viewModel.exportSubtitles(SubtitleFormat.SRT)
                "export_vtt" -> viewModel.exportSubtitles(SubtitleFormat.VTT)
                "text_templates" -> viewModel.showTextTemplates()
                "media_manager" -> viewModel.showMediaManager()
                "audio_norm" -> viewModel.showAudioNorm()
                "audio_norm_disabled" -> viewModel.showToast(selectClipNormalize)
                "compound" -> viewModel.createCompoundClip()
                "render_preview" -> viewModel.showRenderPreview()
                "cloud_backup" -> viewModel.showCloudBackup()
                "archive" -> viewModel.exportProjectArchive()
                "group" -> viewModel.groupSelectedClips()
                "ungroup" -> viewModel.ungroupSelectedClips()
                "unlink_av" -> viewModel.unlinkAudioVideo()
                "multi_delete" -> viewModel.deleteMultiSelectedClips()
                "multi_paste_fx" -> viewModel.copyEffectsToSelectedClips()
                "batch_export" -> viewModel.showBatchExport()
                "proxy_toggle" -> viewModel.setProxyEnabled(!state.proxySettings.enabled)
                "beat_sync" -> viewModel.showBeatSync()
                "auto_edit" -> viewModel.showAutoEdit()
                "storyboard" -> viewModel.showStoryboard()
                "smart_reframe" -> viewModel.showSmartReframe()
                "caption_styles" -> viewModel.showCaptionStyleGallery()
                "speed_presets" -> viewModel.showSpeedPresets()
                "filler_removal" -> viewModel.proposeCutsForReview()
                "tts" -> viewModel.showTts()
                "stickers" -> viewModel.showStickerPicker()
                "noise_reduction" -> viewModel.showNoiseReduction()
                "effect_library" -> viewModel.showEffectLibrary()
                "undo_history" -> viewModel.showUndoHistory()
                "draw" -> viewModel.showDrawingMode()
                "label" -> showClipLabelPicker = true
                "transcript_edit" -> viewModel.showPanel(PanelId.TEXT_BASED_EDIT)
                "multi_cam" -> viewModel.showMultiCam()
                "marker_list" -> viewModel.showMarkerList()
                "project_inspector" -> viewModel.showProjectInspector()
                "ai_hub" -> viewModel.showAiToolsPanel()
                "cut_assistant" -> viewModel.proposeCutsForReview()
                "auto_captions" -> viewModel.runAiTool("auto_captions")
                "scene_detect" -> viewModel.runAiTool("scene_detect")
                "smart_crop" -> viewModel.runAiTool("smart_crop")
                "auto_color" -> viewModel.runAiTool("auto_color")
                "stabilize" -> viewModel.runAiTool("stabilize")
                "denoise" -> viewModel.runAiTool("denoise")
                "remove_bg" -> viewModel.runAiTool("remove_bg")
                "track_motion" -> viewModel.runAiTool("track_motion")
                "style_transfer" -> viewModel.runAiTool("style_transfer")
                "face_track" -> viewModel.runAiTool("face_track")
                "upscale" -> viewModel.runAiTool("upscale")
                "frame_interp" -> viewModel.runAiTool("frame_interp")
                "object_remove" -> viewModel.runAiTool("object_remove")
                "video_upscale" -> viewModel.runAiTool("video_upscale")
                "ai_background" -> viewModel.runAiTool("ai_background")
                "ai_stabilize" -> viewModel.runAiTool("ai_stabilize")
                "ai_style_transfer" -> viewModel.runAiTool("ai_style_transfer")
                "bg_replace" -> viewModel.runAiTool("bg_replace")
                "command_palette", "search" -> viewModel.showCommandPalette()
                "add_media" -> viewModel.showMediaPicker()
                "export" -> viewModel.showExportSheet()
                "undo" -> viewModel.undo()
                "redo" -> viewModel.redo()
                else -> AppLog.w("EditorScreen", "Unknown action: $actionId")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = desktopSidebarWidth,
                    end = if (!isImmersivePreview && useEmbeddedExportPane) {
                        embeddedExportPaneWidth
                    } else {
                        0.dp
                    }
                )
                .then(if (isTutorialOpen) Modifier.clearAndSetSemantics { } else Modifier)
        ) {
            val editConfidenceStatus = remember(
                state.undoStack.size,
                state.redoStack.size,
                state.projectSnapshots.size,
                state.saveIndicator,
                state.isProjectDirty,
            ) {
                editConfidenceStatusFor(
                    undoableEdits = state.undoStack.size,
                    redoableEdits = state.redoStack.size,
                    restorePoints = state.projectSnapshots.size,
                    saveIndicator = state.saveIndicator,
                    isDirty = state.isProjectDirty,
                )
            }

            val hasClips = state.tracks.any { it.clips.isNotEmpty() }
            if (!isImmersivePreview) {
                EditorTopBar(
                    projectName = state.project.name,
                    onRename = viewModel::renameProject,
                    onBack = onBack,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    canUndo = state.undoStack.isNotEmpty(),
                    canRedo = state.redoStack.isNotEmpty(),
                    selectedClipId = state.selectedClipId,
                    onDelete = viewModel::deleteSelectedClip,
                    onDuplicateClip = viewModel::duplicateSelectedClip,
                    onSplitClip = viewModel::splitClipAtPlayhead,
                    onAddMedia = viewModel::showMediaPicker,
                    onAddTrack = viewModel::addTrack,
                    onExport = viewModel::showExportSheet,
                    onSaveTemplate = viewModel::saveAsTemplate,
                    editorMode = state.editorMode,
                    onToggleEditorMode = viewModel::toggleEditorMode,
                    onOpenScratchpad = viewModel::showScratchpad,
                    onOpenV369Features = viewModel::showV369Features,
                    onSearch = viewModel::showCommandPalette,
                    editConfidenceStatus = editConfidenceStatus,
                    onOpenHistory = viewModel::showUndoHistory,
                    onOpenSnapshots = viewModel::showSnapshotHistory,
                    onApplyCutList = { viewModel.applyCutList(it) },
                    pinnacleStyle = isPinnacleLandscape,
                )
            }

            if (isPinnacleLandscape && !isImmersivePreview) {
                Row(
                    modifier = editorPinnacleTopWorkspaceModifier()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PinnacleMediaLibraryPanel(
                        selectedTab = pinnacleSelectedTab,
                        isClipSelected = isClipMode,
                        onTabSelected = { pinnacleSelectedTab = it },
                        onAction = editorOnAction,
                        onVoiceover = viewModel::showVoiceoverPanel,
                        modifier = editorPinnacleMediaPanelModifier()
                    )

                    Column(
                        modifier = editorPinnaclePreviewPanelModifier()
                            .background(PinnacleStudioColors.PanelSurface)
                            .border(1.dp, PinnacleStudioColors.BackgroundDeep)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(PinnacleStudioColors.ToolbarSurface)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Source", color = PinnacleStudioColors.TextSecondary, fontSize = 10.sp)
                                Text(
                                    "Timeline",
                                    color = PinnacleStudioColors.AccentOrange,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "TC ${formatPinnacleTimecode(playheadMs, state.project.frameRate.toFloat())}",
                                color = PinnacleStudioColors.TextPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Box(
                            modifier = editorPreviewModifier(
                                immersivePreview = false,
                                previewMinHeight = 0.dp
                            )
                                .background(PinnacleStudioColors.ViewportBlack)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onLongPress = { offset ->
                                            radialMenuPosition = offset
                                            showRadialMenu = true
                                        }
                                    )
                                }
                        ) {
                            if (!hasClips && !hasOpenPanel) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.VideoLibrary,
                                        contentDescription = null,
                                        tint = PinnacleStudioColors.AccentOrange,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        stringResource(R.string.editor_empty_title),
                                        color = PinnacleStudioColors.TextPrimary,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    val emptyAddMediaLabel = stringResource(R.string.editor_add_media)
                                    Row(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(PinnacleStudioColors.AccentOrange)
                                            .clickable(onClick = viewModel::showMediaPicker)
                                            .padding(horizontal = 14.dp)
                                            .testTag(ClearCutTestTags.EDITOR_EMPTY_ADD_MEDIA)
                                            .semantics { contentDescription = emptyAddMediaLabel },
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = emptyAddMediaLabel,
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                PreviewPanel(
                                    engine = viewModel.engine,
                                    playheadMs = playheadMs,
                                    totalDurationMs = state.totalDurationMs,
                                    isPlaying = state.isPlaying,
                                    isPlaybackRequested = state.isPlaybackRequested,
                                    isLooping = state.isLooping,
                                    aspectRatio = state.project.aspectRatio,
                                    frameRate = state.project.frameRate,
                                    onTogglePlayback = viewModel::togglePlayback,
                                    onToggleLoop = viewModel::toggleLoop,
                                    onSeek = viewModel::seekTo,
                                    selectedClipId = state.selectedClipId,
                                    currentTimelineClip = previewClipAtPlayhead,
                                    nextTimelineClip = nextPreviewClip,
                                    imageOverlays = state.imageOverlays,
                                    textOverlays = state.textOverlays,
                                    captions = allCaptions,
                                    onOpenMediaManager = viewModel::showMediaManager,
                                    jumpToContentMs = previewRecoveryTargetMs,
                                    onJumpToContent = viewModel::seekTo,
                                    onPreviewTransformStarted = { viewModel.beginTransformChange() },
                                    onPreviewTransformEnded = { viewModel.endTransformChange() },
                                    onPreviewTransformChanged = { dx, dy, scaleChange, rotationChange ->
                                        val clip = selectedClip ?: return@PreviewPanel
                                        viewModel.setClipTransform(
                                            clipId = clip.id,
                                            positionX = clip.positionX + dx / 500f,
                                            positionY = clip.positionY + dy / 500f,
                                            scaleX = (clip.scaleX * scaleChange),
                                            scaleY = (clip.scaleY * scaleChange),
                                            rotation = clip.rotation + rotationChange
                                        )
                                    },
                                    showScopesButton = true,
                                    onToggleScopes = viewModel::toggleScopes,
                                    showCompositionGuides = showCompositionGuides,
                                    onToggleCompositionGuides = { showCompositionGuides = !showCompositionGuides },
                                    isFullscreenPreview = isImmersivePreview,
                                    onToggleFullscreenPreview = {
                                        isImmersivePreview = !isImmersivePreview
                                        showRadialMenu = false
                                    },
                                    isSplitPreviewEnabled = state.isSplitPreviewEnabled,
                                    onToggleSplitPreview = viewModel::toggleSplitPreview,
                                    hasActiveEffects = selectedClip?.effects?.any { it.enabled } == true ||
                                        selectedClip?.colorGrade != null ||
                                        selectedClip?.flipHorizontal == true || selectedClip?.flipVertical == true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            rollPreview?.let { roll ->
                                RollTwoUpInset(
                                    preview = roll,
                                    loadFrame = viewModel::rollFrame,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            }

                            if (showRadialMenu) {
                                RadialActionMenu(
                                    position = radialMenuPosition,
                                    hasClipSelected = isClipMode,
                                    hasOpenableCompoundClipSelected = selectedClip?.isCompound == true,
                                    onAction = { actionId ->
                                        showRadialMenu = false
                                        when (actionId) {
                                            "open_compound" -> selectedClip?.id?.let { viewModel.openCompoundClip(it) }
                                            "add_media" -> viewModel.showMediaPicker()
                                            "add_text" -> viewModel.showTextEditor()
                                            "add_audio" -> viewModel.showMediaPicker()
                                            "record" -> viewModel.showVoiceoverPanel()
                                            "snapshot" -> viewModel.createSnapshot()
                                            "split" -> viewModel.splitClipAtPlayhead()
                                            "duplicate" -> viewModel.duplicateSelectedClip()
                                            "effects" -> viewModel.showEffectsPanel()
                                            "speed" -> viewModel.showSpeedCurveEditor()
                                            "transform" -> viewModel.showTransformPanel()
                                            "delete" -> viewModel.deleteSelectedClip()
                                        }
                                    },
                                    onDismiss = { showRadialMenu = false }
                                )
                            }
                        }

                        val frameStepMs = state.project.timelineTimebase.timeMsAt(1L).coerceAtLeast(33L)
                        PinnaclePreviewTransportBar(
                            playheadMs = playheadMs,
                            frameRate = state.project.frameRate.toFloat(),
                            isPlaying = state.isPlaying,
                            isFullscreen = isImmersivePreview,
                            onTogglePlayback = viewModel::togglePlayback,
                            onStepBackward = {
                                viewModel.seekTo((playheadMs - frameStepMs).coerceAtLeast(0L))
                            },
                            onStepForward = {
                                val target = (playheadMs + frameStepMs).let {
                                    if (state.totalDurationMs > 0L) it.coerceAtMost(state.totalDurationMs) else it
                                }
                                viewModel.seekTo(target)
                            },
                            onToggleFullscreen = {
                                isImmersivePreview = !isImmersivePreview
                                showRadialMenu = false
                            }
                        )
                    }
                }

                Column(
                    modifier = editorPinnacleBottomTimelineModifier()
                        .background(PinnacleStudioColors.PanelSurface)
                ) {
                    if (state.selectedClipIds.size > 1) {
                        MultiSelectActionBar(
                            selectedCount = state.selectedClipIds.size,
                            hasCopiedEffects = state.copiedEffects.isNotEmpty(),
                            onDeleteSelected = viewModel::deleteMultiSelectedClips,
                            onPasteEffects = viewModel::copyEffectsToSelectedClips,
                            onCancel = viewModel::clearMultiSelect
                        )
                    }

                    if (state.compoundNavDepth > 0) {
                        CompoundNavBreadcrumb(
                            breadcrumbText = state.compoundBreadcrumbText,
                            onExit = viewModel::exitCompoundLevel,
                        )
                    }

                    PinnacleTimelineToolbar(
                        canUndo = state.undoStack.isNotEmpty(),
                        canRedo = state.redoStack.isNotEmpty(),
                        hasSelectedClip = isClipMode,
                        isTrimActive = isTrimToolActive,
                        showBottomTools = showLandscapeBottomTools,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onSplit = viewModel::splitClipAtPlayhead,
                        onToggleTrim = {
                            viewModel.setTool(if (isTrimToolActive) EditorTool.NONE else EditorTool.TRIM)
                            viewModel.dismissAllPanels()
                        },
                        onDelete = viewModel::deleteSelectedClip,
                        onAddMarker = { viewModel.addTimelineMarker() },
                        onZoomOut = {
                            viewModel.setZoomLevel((state.zoomLevel * 0.75f).coerceAtLeast(0.1f))
                        },
                        onZoomIn = {
                            viewModel.setZoomLevel((state.zoomLevel * 1.33f).coerceAtMost(10f))
                        },
                        onToggleBottomTools = {
                            showLandscapeBottomTools = !showLandscapeBottomTools
                        }
                    )

                    val shouldShowTimeline = !state.isTimelineCollapsed ||
                        isClipMode ||
                        isTrimInteractionActive ||
                        state.currentTool == EditorTool.MUTE_RANGE

                    if (shouldShowTimeline) {
                        Timeline(
                            tracks = orderedTimelineTracks(state.tracks),
                            textOverlays = state.textOverlays,
                            playheadMs = playheadMs,
                            totalDurationMs = state.totalDurationMs,
                            playheadMsProvider = playheadMsProvider,
                            zoomLevel = state.zoomLevel,
                            scrollOffsetMs = state.scrollOffsetMs,
                            selectedClipId = state.selectedClipId,
                            isTrimMode = state.currentTool == EditorTool.TRIM,
                            selectedTimelineRange = state.selectedTimelineRange,
                            isRangeSelectionMode = state.currentTool == EditorTool.MUTE_RANGE,
                            onBeginRangeSelection = viewModel::beginTimelineRangeSelection,
                            onRangeSelectionStarted = viewModel::clearTimelineRangeSelection,
                            onRangeSelectionChanged = viewModel::updateTimelineRange,
                            onCancelRangeSelection = { viewModel.setTool(EditorTool.NONE) },
                            onMuteTimelineRange = viewModel::muteSelectedTimelineRange,
                            waveforms = if (viewModel.showWaveforms) state.waveforms else emptyMap(),
                            onClipSelected = viewModel::selectClip,
                            onTextOverlaySelected = viewModel::editTextOverlay,
                            onPlayheadMoved = viewModel::seekTo,
                            onZoomChanged = viewModel::setZoomLevel,
                            onScrollChanged = viewModel::setScrollOffset,
                            onTrimChanged = viewModel::trimClip,
                            onTrimDragStarted = {
                                isTimelineEditGestureActive = true
                                viewModel.beginTrim()
                            },
                            onTrimDragEnded = {
                                viewModel.endTrim()
                                isTimelineEditGestureActive = false
                            },
                            onTrimDragCanceled = {
                                viewModel.cancelTrim()
                                isTimelineEditGestureActive = false
                            },
                            onJumpToSyncFrame = viewModel::jumpToSyncFrame,
                            onTimelineWidthChanged = viewModel::setTimelineWidth,
                            onToggleTrackMute = viewModel::toggleTrackMute,
                            onToggleTrackVisible = viewModel::toggleTrackVisibility,
                            onToggleTrackLock = viewModel::toggleTrackLock,
                            onMoveTrack = viewModel::moveTrack,
                            beatMarkers = state.beatMarkers,
                            selectedClipIds = state.selectedClipIds,
                            snapToBeat = viewModel.snapToBeat,
                            snapToMarker = viewModel.snapToMarker,
                            markers = state.timelineMarkers,
                            onAddMarker = { viewModel.addTimelineMarker() },
                            onMarkerTapped = { marker -> viewModel.seekTo(marker.timeMs) },
                            onClipLongPress = viewModel::toggleClipMultiSelect,
                            onOpenCompoundClip = viewModel::openCompoundClip,
                            onSlideClip = viewModel::slideClip,
                            onSlipClip = viewModel::slipClip,
                            onSlideEditStarted = {
                                isTimelineEditGestureActive = true
                                viewModel.beginSlideEdit()
                            },
                            onSlideEditEnded = {
                                viewModel.endSlideEdit()
                                isTimelineEditGestureActive = false
                            },
                            onSlideEditCanceled = {
                                viewModel.cancelSlideEdit()
                                isTimelineEditGestureActive = false
                            },
                            onSlipEditStarted = {
                                isTimelineEditGestureActive = true
                                viewModel.beginSlipEdit()
                            },
                            onSlipEditEnded = {
                                viewModel.endSlipEdit()
                                isTimelineEditGestureActive = false
                            },
                            onSlipEditCanceled = {
                                viewModel.cancelSlipEdit()
                                isTimelineEditGestureActive = false
                            },
                            onToggleTrackCollapsed = viewModel::toggleTrackCollapsed,
                            onToggleTrackWaveform = viewModel::toggleTrackWaveform,
                            onCollapseAllTracks = viewModel::collapseAllTracks,
                            onExpandAllTracks = viewModel::expandAllTracks,
                            onSetTrackHeight = viewModel::setTrackHeight,
                            frameDurationMs = state.project.timelineTimebase.timeMsAt(1L).coerceAtLeast(1L),
                            onSetTrackTimelineOffset = viewModel::setTrackTimelineOffset,
                            onSetClipAudioSyncOffset = viewModel::setClipAudioSyncOffset,
                            onScrubStart = viewModel::beginScrub,
                            onScrubEnd = viewModel::endScrub,
                            onSplitAtPlayhead = viewModel::splitClipAtPlayhead,
                            onDeleteSelectedClip = viewModel::deleteSelectedClip,
                            missingClipIds = remember(state.media.relinkReports) {
                                state.media.relinkReports
                                    .filter { it.value.isMissing }
                                    .keys
                            },
                            engine = viewModel.engine,
                            modifier = editorPinnacleTimelineCanvasModifier(
                                timelineMinHeight = 84.dp
                            )
                        )
                    }

                    if (showLandscapeBottomTools) {
                        BottomToolArea(
                            selectedClipId = state.selectedClipId,
                            hasCopiedEffects = state.copiedEffects.isNotEmpty(),
                            textOverlays = state.textOverlays,
                            onEditTextOverlay = { id -> viewModel.editTextOverlay(id) },
                            editorMode = state.editorMode,
                            compactLocked = previewFirstLayout.lockBottomToolArea,
                            onExpandedChange = { expanded ->
                                isToolPanelExpanded = expanded
                            },
                            onDeleteTextOverlay = { id ->
                                viewModel.removeTextOverlay(id)
                            },
                            onAction = editorOnAction
                        )
                    }
                }
            } else {
                if (!isImmersivePreview && !hasClips && !hasOpenPanel) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = Spacing.xl, vertical = Spacing.lg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = ClearCutAccents.Sky,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(Spacing.sm))
                            Text(
                                stringResource(R.string.editor_empty_title),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(Spacing.xs))
                            Text(
                                stringResource(R.string.editor_empty_body),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(Spacing.lg))
                            val emptyAddMediaLabel = stringResource(R.string.editor_add_media)
                            Row(
                                modifier = Modifier
                                    .widthIn(min = 180.dp)
                                    .height(TouchTarget.minimum)
                                    .clip(RoundedCornerShape(Radius.md))
                                    .background(ClearCutAccents.Sky)
                                    .clickable(onClick = viewModel::showMediaPicker)
                                    .testTag(ClearCutTestTags.EDITOR_EMPTY_ADD_MEDIA)
                                    .semantics { contentDescription = emptyAddMediaLabel },
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = semanticColors.background,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(Spacing.sm))
                                Text(
                                    text = emptyAddMediaLabel,
                                    color = semanticColors.background,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (hasClips || hasOpenPanel || isImmersivePreview) Box(
                    modifier = editorPreviewModifier(
                        immersivePreview = isImmersivePreview,
                        previewMinHeight = previewMinHeight,
                    )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { offset ->
                                    if (!isImmersivePreview) {
                                        radialMenuPosition = offset
                                        showRadialMenu = true
                                    }
                                }
                            )
                        }
                ) {
                    PreviewPanel(
                        engine = viewModel.engine,
                        playheadMs = playheadMs,
                        totalDurationMs = state.totalDurationMs,
                        isPlaying = state.isPlaying,
                        isPlaybackRequested = state.isPlaybackRequested,
                        isLooping = state.isLooping,
                        aspectRatio = state.project.aspectRatio,
                        frameRate = state.project.frameRate,
                        onTogglePlayback = viewModel::togglePlayback,
                        onToggleLoop = viewModel::toggleLoop,
                        onSeek = viewModel::seekTo,
                        selectedClipId = state.selectedClipId,
                        currentTimelineClip = previewClipAtPlayhead,
                        nextTimelineClip = nextPreviewClip,
                        imageOverlays = state.imageOverlays,
                        textOverlays = state.textOverlays,
                        captions = allCaptions,
                        onOpenMediaManager = viewModel::showMediaManager,
                        jumpToContentMs = previewRecoveryTargetMs,
                        onJumpToContent = viewModel::seekTo,
                        onPreviewTransformStarted = { viewModel.beginTransformChange() },
                        onPreviewTransformEnded = { viewModel.endTransformChange() },
                        onPreviewTransformChanged = { dx, dy, scaleChange, rotationChange ->
                            val clip = selectedClip ?: return@PreviewPanel
                            viewModel.setClipTransform(
                                clipId = clip.id,
                                positionX = clip.positionX + dx / 500f,
                                positionY = clip.positionY + dy / 500f,
                                scaleX = (clip.scaleX * scaleChange),
                                scaleY = (clip.scaleY * scaleChange),
                                rotation = clip.rotation + rotationChange
                            )
                        },
                        showScopesButton = true,
                        onToggleScopes = viewModel::toggleScopes,
                        showCompositionGuides = showCompositionGuides,
                        onToggleCompositionGuides = { showCompositionGuides = !showCompositionGuides },
                        isFullscreenPreview = isImmersivePreview,
                        onToggleFullscreenPreview = {
                            isImmersivePreview = !isImmersivePreview
                            showRadialMenu = false
                        },
                        isSplitPreviewEnabled = state.isSplitPreviewEnabled,
                        onToggleSplitPreview = viewModel::toggleSplitPreview,
                        hasActiveEffects = selectedClip?.effects?.any { it.enabled } == true ||
                            selectedClip?.colorGrade != null ||
                            selectedClip?.flipHorizontal == true || selectedClip?.flipVertical == true,
                        modifier = Modifier.fillMaxSize()
                    )

                    rollPreview?.let { roll ->
                        RollTwoUpInset(
                            preview = roll,
                            loadFrame = viewModel::rollFrame,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }

                    if (!isImmersivePreview && showRadialMenu) {
                        RadialActionMenu(
                            position = radialMenuPosition,
                            hasClipSelected = isClipMode,
                            hasOpenableCompoundClipSelected = selectedClip?.isCompound == true,
                            onAction = { actionId ->
                                showRadialMenu = false
                                when (actionId) {
                                    "open_compound" -> selectedClip?.id?.let { viewModel.openCompoundClip(it) }
                                    "add_media" -> viewModel.showMediaPicker()
                                    "add_text" -> viewModel.showTextEditor()
                                    "add_audio" -> viewModel.showMediaPicker()
                                    "record" -> viewModel.showVoiceoverPanel()
                                    "snapshot" -> viewModel.createSnapshot()
                                    "split" -> viewModel.splitClipAtPlayhead()
                                    "duplicate" -> viewModel.duplicateSelectedClip()
                                    "effects" -> viewModel.showEffectsPanel()
                                    "speed" -> viewModel.showSpeedCurveEditor()
                                    "transform" -> viewModel.showTransformPanel()
                                    "delete" -> viewModel.deleteSelectedClip()
                                }
                            },
                            onDismiss = { showRadialMenu = false }
                        )
                    }
                }

                if (!isImmersivePreview) {
                    if (state.selectedClipIds.size > 1) {
                        MultiSelectActionBar(
                            selectedCount = state.selectedClipIds.size,
                            hasCopiedEffects = state.copiedEffects.isNotEmpty(),
                            onDeleteSelected = viewModel::deleteMultiSelectedClips,
                            onPasteEffects = viewModel::copyEffectsToSelectedClips,
                            onCancel = viewModel::clearMultiSelect
                        )
                    }

                    if (state.compoundNavDepth > 0) {
                        CompoundNavBreadcrumb(
                            breadcrumbText = state.compoundBreadcrumbText,
                            onExit = viewModel::exitCompoundLevel,
                        )
                    }

                    val shouldShowTimeline = !state.isTimelineCollapsed ||
                        isClipMode ||
                        isTrimInteractionActive ||
                        state.currentTool == EditorTool.MUTE_RANGE

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (shouldShowTimeline) {
                            Timeline(
                                tracks = orderedTimelineTracks(state.tracks),
                                textOverlays = state.textOverlays,
                                playheadMs = playheadMs,
                                totalDurationMs = state.totalDurationMs,
                                playheadMsProvider = playheadMsProvider,
                                zoomLevel = state.zoomLevel,
                                scrollOffsetMs = state.scrollOffsetMs,
                                selectedClipId = state.selectedClipId,
                                isTrimMode = state.currentTool == EditorTool.TRIM,
                                selectedTimelineRange = state.selectedTimelineRange,
                                isRangeSelectionMode = state.currentTool == EditorTool.MUTE_RANGE,
                                onBeginRangeSelection = viewModel::beginTimelineRangeSelection,
                                onRangeSelectionStarted = viewModel::clearTimelineRangeSelection,
                                onRangeSelectionChanged = viewModel::updateTimelineRange,
                                onCancelRangeSelection = { viewModel.setTool(EditorTool.NONE) },
                                onMuteTimelineRange = viewModel::muteSelectedTimelineRange,
                                waveforms = if (viewModel.showWaveforms) state.waveforms else emptyMap(),
                                onClipSelected = viewModel::selectClip,
                                onTextOverlaySelected = viewModel::editTextOverlay,
                                onPlayheadMoved = viewModel::seekTo,
                                onZoomChanged = viewModel::setZoomLevel,
                                onScrollChanged = viewModel::setScrollOffset,
                                onTrimChanged = viewModel::trimClip,
                                onTrimDragStarted = {
                                    isTimelineEditGestureActive = true
                                    viewModel.beginTrim()
                                },
                                onTrimDragEnded = {
                                    viewModel.endTrim()
                                    isTimelineEditGestureActive = false
                                },
                                onTrimDragCanceled = {
                                    viewModel.cancelTrim()
                                    isTimelineEditGestureActive = false
                                },
                                onJumpToSyncFrame = viewModel::jumpToSyncFrame,
                                onTimelineWidthChanged = viewModel::setTimelineWidth,
                                onToggleTrackMute = viewModel::toggleTrackMute,
                                onToggleTrackVisible = viewModel::toggleTrackVisibility,
                                onToggleTrackLock = viewModel::toggleTrackLock,
                                onMoveTrack = viewModel::moveTrack,
                                beatMarkers = state.beatMarkers,
                                selectedClipIds = state.selectedClipIds,
                                snapToBeat = viewModel.snapToBeat,
                                snapToMarker = viewModel.snapToMarker,
                                markers = state.timelineMarkers,
                                onAddMarker = { viewModel.addTimelineMarker() },
                                onMarkerTapped = { marker -> viewModel.seekTo(marker.timeMs) },
                                onClipLongPress = viewModel::toggleClipMultiSelect,
                                onOpenCompoundClip = viewModel::openCompoundClip,
                                onSlideClip = viewModel::slideClip,
                                onSlipClip = viewModel::slipClip,
                                onSlideEditStarted = {
                                    isTimelineEditGestureActive = true
                                    viewModel.beginSlideEdit()
                                },
                                onSlideEditEnded = {
                                    viewModel.endSlideEdit()
                                    isTimelineEditGestureActive = false
                                },
                                onSlideEditCanceled = {
                                    viewModel.cancelSlideEdit()
                                    isTimelineEditGestureActive = false
                                },
                                onSlipEditStarted = {
                                    isTimelineEditGestureActive = true
                                    viewModel.beginSlipEdit()
                                },
                                onSlipEditEnded = {
                                    viewModel.endSlipEdit()
                                    isTimelineEditGestureActive = false
                                },
                                onSlipEditCanceled = {
                                    viewModel.cancelSlipEdit()
                                    isTimelineEditGestureActive = false
                                },
                                onToggleTrackCollapsed = viewModel::toggleTrackCollapsed,
                                onToggleTrackWaveform = viewModel::toggleTrackWaveform,
                                onCollapseAllTracks = viewModel::collapseAllTracks,
                                onExpandAllTracks = viewModel::expandAllTracks,
                                onSetTrackHeight = viewModel::setTrackHeight,
                                frameDurationMs = state.project.timelineTimebase.timeMsAt(1L).coerceAtLeast(1L),
                                onSetTrackTimelineOffset = viewModel::setTrackTimelineOffset,
                                onSetClipAudioSyncOffset = viewModel::setClipAudioSyncOffset,
                                onScrubStart = viewModel::beginScrub,
                                onScrubEnd = viewModel::endScrub,
                                onSplitAtPlayhead = viewModel::splitClipAtPlayhead,
                                onDeleteSelectedClip = viewModel::deleteSelectedClip,
                                missingClipIds = remember(state.media.relinkReports) {
                                    state.media.relinkReports
                                        .filter { it.value.isMissing }
                                        .keys
                                },
                                engine = viewModel.engine,
                                modifier = Modifier.editorTimelineModifier(
                                    timelineMinHeight = timelineMinHeight,
                                    timelineMaxHeight = timelineMaxHeight,
                                )
                            )
                        }

                        BottomToolArea(
                            selectedClipId = state.selectedClipId,
                            hasCopiedEffects = state.copiedEffects.isNotEmpty(),
                            textOverlays = state.textOverlays,
                            onEditTextOverlay = { id -> viewModel.editTextOverlay(id) },
                            editorMode = state.editorMode,
                            compactLocked = previewFirstLayout.lockBottomToolArea,
                            onExpandedChange = { expanded ->
                                isToolPanelExpanded = expanded
                            },
                            onDeleteTextOverlay = { id ->
                                viewModel.removeTextOverlay(id)
                            },
                            onAction = editorOnAction
                        )
                    }
                }
            }
        }

        if (!isImmersivePreview) EditorPrimaryPanelHost(
            state = state,
            viewModel = viewModel,
            selectedClip = selectedClip,
            playheadMs = playheadMs,
            useEmbeddedExportPane = useEmbeddedExportPane,
            embeddedExportPaneWidth = embeddedExportPaneWidth,
            context = context,
            onStartExportRequested = ::startExportWithNotificationPermission,
            onStartVoiceoverRecording = micPermission.onRecordTapped,
            micPermissionNotice = micPermission.notice,
            onMicPermissionNoticeAction = micPermission.onNoticeAction
        )

        if (!isImmersivePreview) EditorAiPanelHost(
            state = state,
            viewModel = viewModel,
            whisperModelState = whisperState,
            whisperDownloadProgress = whisperProgress,
            segmentationModelState = segmentationState,
            segmentationDownloadProgress = segmentationProgress,
            inpaintingModelState = inpaintingState,
            inpaintingDownloadProgress = inpaintingProgress,
            networkAvailable = networkAvailable,
        )

        if (!isImmersivePreview) EditorClipAdjustmentPanelHost(
            state = state,
            viewModel = viewModel,
            selectedClip = selectedClip,
            playheadMs = playheadMs,
            context = context,
            networkAvailable = networkAvailable,
        )

        if (!isImmersivePreview) EditorUtilityPanelHost(
            state = state,
            viewModel = viewModel,
            selectedClip = selectedClip,
            playheadMs = playheadMs,
            context = context,
            onRelinkMedia = { uri ->
                pendingRelinkUri = uri
                mediaRelinkLauncher.launch(arrayOf("video/*", "audio/*", "image/*"))
            },
            onBulkRelinkMissing = {
                val missingSources = viewModel.getMissingSources()
                if (missingSources.isNotEmpty()) {
                    pendingRelinkUri = missingSources.first()
                    pendingBulkRelinkQueue = missingSources.drop(1)
                    mediaRelinkLauncher.launch(arrayOf("video/*", "audio/*", "image/*"))
                }
            },
            onImportStickerFromGallery = {
                stickerImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onAction = editorOnAction
        )

        if (!isImmersivePreview) EditorOverlayHost(
            state = state,
            viewModel = viewModel,
            selectedClip = selectedClip,
            playheadMs = playheadMs,
            scopeFrame = scopeFrame,
            showClipLabelPicker = showClipLabelPicker,
            onClipLabelPickerDismiss = { showClipLabelPicker = false },
            useEmbeddedExportPane = useEmbeddedExportPane,
            embeddedExportPaneWidth = embeddedExportPaneWidth,
            autoSaveTopPadding = autoSaveTopPadding,
            isTutorialOpen = isTutorialOpen
        )
    }
    }
}

@Composable
private fun PinnacleMediaLibraryPanel(
    selectedTab: PinnacleMediaTab,
    isClipSelected: Boolean,
    onTabSelected: (PinnacleMediaTab) -> Unit,
    onAction: (String) -> Unit,
    onVoiceover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val toolTiles = remember(selectedTab) {
        when (selectedTab) {
            PinnacleMediaTab.MEDIA -> listOf(
                PinnacleToolTile("Add Media", "Import", Icons.Default.Add, PinnacleStudioColors.AccentOrange, "add_media"),
                PinnacleToolTile("Media Manager", "Project", Icons.Default.Folder, PinnacleStudioColors.ClipVideoBlue, "media_manager"),
                PinnacleToolTile("PIP Layout", "Overlay", Icons.Default.Layers, PinnacleStudioColors.ClipVideoBlue, "pip", requiresClip = true, disabledActionId = "pip_disabled"),
                PinnacleToolTile("Transform", "Scale / Pos", Icons.Default.Crop, PinnacleStudioColors.ClipVideoBlue, "transform"),
                PinnacleToolTile("Speed Curve", "Time", Icons.Default.Speed, PinnacleStudioColors.ClipVideoBlue, "speed"),
                PinnacleToolTile("Freeze Frame", "Snapshot", Icons.Default.FilterFrames, PinnacleStudioColors.ClipVideoBlue, "freeze")
            )
            PinnacleMediaTab.EFFECTS -> listOf(
                PinnacleToolTile("Transitions", "Mix", Icons.Default.Compare, PinnacleStudioColors.AccentOrange, "transition"),
                PinnacleToolTile("Effects FX", "Filters", Icons.Default.AutoAwesome, PinnacleStudioColors.AccentOrange, "effects", requiresClip = true, disabledActionId = "effects_disabled"),
                PinnacleToolTile("Color Grade", "LUTs", Icons.Default.Palette, PinnacleStudioColors.ClipVideoBlue, "color_grade", requiresClip = true, disabledActionId = "color_grade_disabled"),
                PinnacleToolTile("Masks", "Shape", Icons.Default.AutoFixHigh, PinnacleStudioColors.AccentOrange, "masks", requiresClip = true, disabledActionId = "masks_disabled"),
                PinnacleToolTile("Chroma Key", "Green Screen", Icons.Default.Tune, PinnacleStudioColors.ClipOverlayGreen, "chroma_key", requiresClip = true, disabledActionId = "chroma_key_disabled"),
                PinnacleToolTile("AI Studio", "Smart Tools", Icons.Default.AutoAwesome, PinnacleStudioColors.AccentOrange, "ai_hub")
            )
            PinnacleMediaTab.TEXT -> listOf(
                PinnacleToolTile("Add Title", "Text", Icons.Default.Title, PinnacleStudioColors.ClipOverlayGreen, "add_text"),
                PinnacleToolTile("Templates", "Presets", Icons.Default.TextFields, PinnacleStudioColors.ClipOverlayGreen, "text_templates"),
                PinnacleToolTile("Captions", "Subtitles", Icons.Default.ClosedCaption, PinnacleStudioColors.ClipOverlayGreen, "captions", requiresClip = true, disabledActionId = "captions_disabled"),
                PinnacleToolTile("Caption Style", "Gallery", Icons.Default.Palette, PinnacleStudioColors.ClipOverlayGreen, "caption_styles"),
                PinnacleToolTile("Stickers", "Graphics", Icons.Default.Layers, PinnacleStudioColors.AccentOrange, "stickers"),
                PinnacleToolTile("Draw", "Sketch", Icons.Default.Brush, PinnacleStudioColors.ClipOverlayGreen, "draw")
            )
            PinnacleMediaTab.AUDIO -> listOf(
                PinnacleToolTile("Add Audio", "Music", Icons.Default.MusicNote, PinnacleStudioColors.ClipAudioTeal, "audio_add"),
                PinnacleToolTile("Audio Tool", "Volume", Icons.Default.VolumeUp, PinnacleStudioColors.ClipAudioTeal, "audio_tool"),
                PinnacleToolTile("Audio Mixer", "Channels", Icons.Default.GraphicEq, PinnacleStudioColors.ClipAudioTeal, "audio_mixer"),
                PinnacleToolTile("Voiceover", "Record", Icons.Default.Mic, PinnacleStudioColors.PlayheadRed, "voiceover_direct"),
                PinnacleToolTile("Auto Duck", "Balance", Icons.Default.Tune, PinnacleStudioColors.ClipAudioTeal, "auto_duck"),
                PinnacleToolTile("Denoise", "Clean", Icons.Default.AutoFixHigh, PinnacleStudioColors.ClipAudioTeal, "noise_reduction")
            )
        }
    }

    Column(
        modifier = modifier
            .background(PinnacleStudioColors.PanelSurface)
            .border(1.dp, PinnacleStudioColors.BackgroundDeep)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(PinnacleStudioColors.ToolbarSurface),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PinnacleMediaTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onTabSelected(tab) }
                        .background(if (isSelected) PinnacleStudioColors.PanelSurface else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (isSelected) PinnacleStudioColors.AccentOrange else PinnacleStudioColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(PinnacleStudioColors.AccentOrange)
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(toolTiles, key = { "${selectedTab.name}_${it.title}" }) { tile ->
                val resolvedAction = if (tile.requiresClip && !isClipSelected && tile.disabledActionId != null) {
                    tile.disabledActionId
                } else {
                    tile.actionId
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(PinnacleStudioColors.ControlButton)
                        .border(1.dp, PinnacleStudioColors.BorderSubtle.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .clickable {
                            if (resolvedAction == "voiceover_direct") {
                                onVoiceover()
                            } else {
                                onAction(resolvedAction)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(tile.accent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = null,
                                tint = tile.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tile.title,
                                color = PinnacleStudioColors.TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                color = PinnacleStudioColors.TextSecondary,
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnaclePreviewTransportBar(
    playheadMs: Long,
    frameRate: Float,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    onTogglePlayback: () -> Unit,
    onStepBackward: () -> Unit,
    onStepForward: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(PinnacleStudioColors.ToolbarSurface)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatPinnacleTimecode(playheadMs, frameRate),
            color = PinnacleStudioColors.TextPrimary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .background(PinnacleStudioColors.BackgroundDeep, RoundedCornerShape(3.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PinnacleSquareIconButton(
                icon = Icons.Default.SkipPrevious,
                contentDescription = "Previous Frame",
                onClick = onStepBackward
            )

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(PinnacleStudioColors.AccentOrange)
                    .clickable(onClick = onTogglePlayback),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            PinnacleSquareIconButton(
                icon = Icons.Default.SkipNext,
                contentDescription = "Next Frame",
                onClick = onStepForward
            )
        }

        PinnacleSquareIconButton(
            icon = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
            contentDescription = "Fullscreen",
            onClick = onToggleFullscreen
        )
    }
}

@Composable
private fun PinnacleTimelineToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    hasSelectedClip: Boolean,
    isTrimActive: Boolean,
    showBottomTools: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSplit: () -> Unit,
    onToggleTrim: () -> Unit,
    onDelete: () -> Unit,
    onAddMarker: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onToggleBottomTools: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(PinnacleStudioColors.ToolbarSurface)
            .border(1.dp, PinnacleStudioColors.BackgroundDeep)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PinnacleSquareIconButton(
                icon = Icons.AutoMirrored.Filled.Undo,
                contentDescription = stringResource(R.string.editor_undo),
                enabled = canUndo,
                onClick = onUndo
            )
            PinnacleSquareIconButton(
                icon = Icons.AutoMirrored.Filled.Redo,
                contentDescription = stringResource(R.string.editor_redo),
                enabled = canRedo,
                onClick = onRedo
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(PinnacleStudioColors.BorderSubtle)
            )

            PinnacleSquareIconButton(
                icon = Icons.Default.ContentCut,
                contentDescription = stringResource(R.string.tool_split),
                highlight = hasSelectedClip,
                onClick = onSplit
            )
            PinnacleSquareIconButton(
                icon = Icons.Default.ContentCopy,
                contentDescription = "Trim",
                highlight = isTrimActive,
                onClick = onToggleTrim
            )
            PinnacleSquareIconButton(
                icon = Icons.Default.Delete,
                contentDescription = stringResource(R.string.editor_delete),
                enabled = hasSelectedClip,
                onClick = onDelete
            )
            PinnacleSquareIconButton(
                icon = Icons.Default.Flag,
                contentDescription = "Marker",
                onClick = onAddMarker
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(PinnacleStudioColors.BackgroundDeep, RoundedCornerShape(3.dp))
                    .padding(horizontal = 5.dp, vertical = 4.dp)
            ) {
                repeat(7) { idx ->
                    val barColor = when {
                        idx < 4 -> PinnacleStudioColors.WaveformGreen
                        idx < 6 -> PinnacleStudioColors.AccentOrange
                        else -> PinnacleStudioColors.PlayheadRed
                    }
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(6.dp)
                            .background(if (idx <= 4) barColor else barColor.copy(alpha = 0.25f))
                    )
                }
            }

            PinnacleSquareIconButton(
                icon = Icons.Default.ZoomOut,
                contentDescription = "Zoom Out",
                onClick = onZoomOut
            )
            PinnacleSquareIconButton(
                icon = Icons.Default.ZoomIn,
                contentDescription = "Zoom In",
                onClick = onZoomIn
            )
            PinnacleSquareIconButton(
                icon = Icons.Default.Tune,
                contentDescription = "All Tools",
                highlight = showBottomTools,
                onClick = onToggleBottomTools
            )
        }
    }
}

@Composable
private fun PinnacleSquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = if (highlight) PinnacleStudioColors.AccentOrangeSoft else PinnacleStudioColors.ControlButton
    val tint = when {
        !enabled -> PinnacleStudioColors.TextSecondary.copy(alpha = 0.35f)
        highlight -> PinnacleStudioColors.AccentOrange
        else -> PinnacleStudioColors.TextPrimary
    }

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun MultiSelectActionBar(
    selectedCount: Int,
    hasCopiedEffects: Boolean,
    onDeleteSelected: () -> Unit,
    onPasteEffects: () -> Unit,
    onCancel: () -> Unit
) {
    val semanticColors = LocalClearCutColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = Color.Transparent,
        shape = RoundedCornerShape(Radius.xl),
        border = BorderStroke(1.dp, ClearCutAccents.Peach.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ClearCutAccents.Peach.copy(alpha = 0.18f),
                            semanticColors.panelHighest.copy(alpha = 0.96f),
                            semanticColors.panel.copy(alpha = 0.98f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.editor_selection),
                    color = ClearCutAccents.Peach,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = stringResource(R.string.editor_selected_count, selectedCount),
                    color = semanticColors.text,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ClearCutAccents.Red.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ClearCutAccents.Red.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onDeleteSelected)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.editor_delete_selected),
                        tint = ClearCutAccents.Red,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.editor_delete),
                        color = ClearCutAccents.Red,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            if (hasCopiedEffects) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ClearCutAccents.Mauve.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ClearCutAccents.Mauve.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .clickable(onClick = onPasteEffects)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.ContentPaste,
                            contentDescription = stringResource(R.string.tool_paste_effects),
                            tint = ClearCutAccents.Mauve,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.editor_paste_fx),
                            color = ClearCutAccents.Mauve,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = semanticColors.surfaceLow.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, semanticColors.cardStroke)
            ) {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.editor_cancel),
                        color = semanticColors.subtext,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun formatPinnacleTimecode(positionMs: Long, frameRate: Float): String {
    val safeMs = positionMs.coerceAtLeast(0L)
    val totalSec = safeMs / 1000L
    val mins = (totalSec / 60L) % 60L
    val secs = totalSec % 60L
    val fps = if (frameRate > 1f) frameRate else 30f
    val frames = (((safeMs % 1000L) / 1000f) * fps).toInt().coerceIn(0, fps.toInt().coerceAtLeast(1) - 1)
    return String.format(Locale.US, "00:%02d:%02d.%02d", mins, secs, frames)
}

@Composable
private fun EditorTopBar(
    projectName: String,
    onRename: (String) -> Unit,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    selectedClipId: String?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onDuplicateClip: () -> Unit,
    onSplitClip: () -> Unit,
    onAddMedia: () -> Unit,
    onAddTrack: (TrackType) -> Unit,
    onExport: () -> Unit,
    onSaveTemplate: (String) -> Unit = {},
    editorMode: EditorMode = EditorMode.PRO,
    onToggleEditorMode: () -> Unit = {},
    onOpenScratchpad: () -> Unit = {},
    onOpenV369Features: () -> Unit = {},
    onSearch: () -> Unit = {},
    editConfidenceStatus: EditConfidenceStatus,
    onOpenHistory: () -> Unit,
    onOpenSnapshots: () -> Unit,
    onApplyCutList: (String) -> Unit = {},
    pinnacleStyle: Boolean = false,
) {
    val semanticColors = LocalClearCutColors.current
    var showOverflow by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showCutListDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showAddTrackMenu by remember { mutableStateOf(false) }
    if (showSaveTemplateDialog) {
        var templateName by remember(projectName) { mutableStateOf("$projectName Template") }
        val trimmedTemplateName = templateName.trim()
        val canSaveTemplate = trimmedTemplateName.isNotBlank()
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            icon = {
                ClearCutDialogIcon(
                    icon = Icons.Default.Save,
                    accent = ClearCutAccents.Mauve
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.editor_save_as_template),
                    color = semanticColors.text,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Radius.lg),
                    label = { Text(stringResource(R.string.editor_template_name)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = semanticColors.text,
                        unfocusedTextColor = semanticColors.text,
                        cursorColor = ClearCutAccents.Mauve,
                        focusedBorderColor = ClearCutAccents.Mauve,
                        unfocusedBorderColor = semanticColors.cardStroke,
                        focusedLabelColor = ClearCutAccents.Mauve,
                        unfocusedLabelColor = semanticColors.subtext,
                        focusedContainerColor = semanticColors.panelRaised,
                        unfocusedContainerColor = semanticColors.panelRaised
                    )
                )
            },
            confirmButton = {
                ClearCutPrimaryButton(
                    text = stringResource(R.string.editor_save),
                    onClick = {
                        onSaveTemplate(trimmedTemplateName)
                        showSaveTemplateDialog = false
                    },
                    enabled = canSaveTemplate,
                    icon = Icons.Default.Check
                )
            },
            dismissButton = {
                ClearCutSecondaryButton(
                    text = stringResource(R.string.editor_cancel),
                    onClick = { showSaveTemplateDialog = false }
                )
            },
            containerColor = semanticColors.panelHighest,
            titleContentColor = semanticColors.text,
            textContentColor = semanticColors.subtext,
            shape = RoundedCornerShape(Radius.xxl)
        )
    }

    if (showRenameDialog) {
        var nameText by remember(projectName) { mutableStateOf(projectName) }
        val trimmedNameText = nameText.trim()
        val canSubmitRename = trimmedNameText.isNotBlank() && trimmedNameText != projectName
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            icon = {
                ClearCutDialogIcon(
                    icon = Icons.Default.Edit,
                    accent = ClearCutAccents.Rosewater
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.editor_rename_project),
                    color = semanticColors.text,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Radius.lg),
                    label = { Text(stringResource(R.string.projects_rename_hint)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = semanticColors.text,
                        unfocusedTextColor = semanticColors.text,
                        cursorColor = ClearCutAccents.Mauve,
                        focusedBorderColor = ClearCutAccents.Mauve,
                        unfocusedBorderColor = semanticColors.cardStroke,
                        focusedLabelColor = ClearCutAccents.Mauve,
                        unfocusedLabelColor = semanticColors.subtext,
                        focusedContainerColor = semanticColors.panelRaised,
                        unfocusedContainerColor = semanticColors.panelRaised
                    )
                )
            },
            confirmButton = {
                ClearCutPrimaryButton(
                    text = stringResource(R.string.editor_save),
                    onClick = {
                        onRename(trimmedNameText)
                        showRenameDialog = false
                    },
                    enabled = canSubmitRename,
                    icon = Icons.Default.Check
                )
            },
            dismissButton = {
                ClearCutSecondaryButton(
                    text = stringResource(R.string.editor_cancel),
                    onClick = { showRenameDialog = false }
                )
            },
            containerColor = semanticColors.panelHighest,
            titleContentColor = semanticColors.text,
            textContentColor = semanticColors.subtext,
            shape = RoundedCornerShape(Radius.xxl)
        )
    }

    if (showCutListDialog) {
        var cutListText by remember { mutableStateOf("") }
        val canImport = cutListText.isNotBlank()
        AlertDialog(
            onDismissRequest = { showCutListDialog = false },
            icon = {
                ClearCutDialogIcon(
                    icon = Icons.Default.ContentPaste,
                    accent = ClearCutAccents.Peach
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.cut_list_paste_title),
                    color = semanticColors.text,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = cutListText,
                    onValueChange = { cutListText = it },
                    singleLine = false,
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Radius.lg),
                    label = { Text(stringResource(R.string.cut_list_paste_hint)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = semanticColors.text,
                        unfocusedTextColor = semanticColors.text,
                        cursorColor = ClearCutAccents.Peach,
                        focusedBorderColor = ClearCutAccents.Peach,
                        unfocusedBorderColor = semanticColors.cardStroke,
                        focusedLabelColor = ClearCutAccents.Peach,
                        unfocusedLabelColor = semanticColors.subtext,
                        focusedContainerColor = semanticColors.panelRaised,
                        unfocusedContainerColor = semanticColors.panelRaised
                    )
                )
            },
            confirmButton = {
                ClearCutPrimaryButton(
                    text = stringResource(R.string.cut_list_paste_apply),
                    onClick = {
                        onApplyCutList(cutListText)
                        showCutListDialog = false
                    },
                    enabled = canImport,
                    icon = Icons.Default.Check
                )
            },
            dismissButton = {
                ClearCutSecondaryButton(
                    text = stringResource(R.string.editor_cancel),
                    onClick = { showCutListDialog = false }
                )
            },
            containerColor = semanticColors.panelHighest,
            titleContentColor = semanticColors.text,
            textContentColor = semanticColors.subtext,
            shape = RoundedCornerShape(Radius.xxl)
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val layoutMode = LocalLayoutMode.current
        val isCompactBar = when (layoutMode) {
            LayoutMode.ONE_HANDED -> true
            LayoutMode.DESKTOP -> maxWidth < 600.dp
            LayoutMode.PHONE -> maxWidth < 430.dp
        }
        val toolbarTouchTarget = if (pinnacleStyle) 36.dp else if (layoutMode == LayoutMode.DESKTOP) 68.dp else {
            TouchTarget.minimum
        }
        val toolbarHeight = when {
            pinnacleStyle -> 40.dp
            layoutMode == LayoutMode.DESKTOP -> 68.dp
            isCompactBar -> 64.dp
            else -> 68.dp
        }
        val barBackground = if (pinnacleStyle) PinnacleStudioColors.BackgroundDeep else semanticColors.background

        Surface(
            color = barBackground,
            modifier = Modifier
                .fillMaxWidth()
                .height(toolbarHeight)
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(barBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (pinnacleStyle || isCompactBar) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(Radius.md)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(
                                when {
                                    pinnacleStyle -> 36.dp
                                    layoutMode == LayoutMode.DESKTOP -> 68.dp
                                    isCompactBar -> 60.dp
                                    else -> 68.dp
                                }
                            )
                            .testTag(ClearCutTestTags.EDITOR_BACK)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = if (pinnacleStyle) PinnacleStudioColors.TextPrimary else semanticColors.text,
                            modifier = Modifier.size(if (pinnacleStyle || isCompactBar) 18.dp else 20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (pinnacleStyle || isCompactBar) 8.dp else 10.dp))

                val modeLabel = if (editorMode == EditorMode.PRO) {
                    stringResource(R.string.settings_mode_pro)
                } else {
                    stringResource(R.string.settings_mode_easy)
                }
                val modeChipDescription = stringResource(R.string.editor_mode_chip_cd, modeLabel)
                val saveLabel = when {
                    editConfidenceStatus.saveIndicator == SaveIndicatorState.ERROR ->
                        stringResource(R.string.autosave_failed)
                    editConfidenceStatus.saveIndicator == SaveIndicatorState.SAVING ->
                        stringResource(R.string.autosave_saving)
                    editConfidenceStatus.isDirty -> stringResource(R.string.autosave_unsaved)
                    editConfidenceStatus.saveIndicator == SaveIndicatorState.SAVED ->
                        stringResource(R.string.autosave_saved)
                    else -> stringResource(R.string.edit_confidence_autosave_ready)
                }
                val saveAccent = when {
                    editConfidenceStatus.saveIndicator == SaveIndicatorState.ERROR -> ClearCutAccents.Red
                    editConfidenceStatus.saveIndicator == SaveIndicatorState.SAVING -> ClearCutAccents.Sapphire
                    editConfidenceStatus.isDirty -> if (pinnacleStyle) PinnacleStudioColors.AccentOrange else ClearCutAccents.Peach
                    else -> if (pinnacleStyle) PinnacleStudioColors.WaveformGreen else ClearCutAccents.Green
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (layoutMode == LayoutMode.DESKTOP && isCompactBar) {
                                Modifier
                            } else {
                                Modifier
                                    .clickable(onClick = onToggleEditorMode)
                                    .semantics { contentDescription = modeChipDescription }
                            }
                        ),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = projectName,
                        color = if (pinnacleStyle) PinnacleStudioColors.TextPrimary else semanticColors.text,
                        style = if (pinnacleStyle) {
                            MaterialTheme.typography.titleSmall.copy(lineHeight = 16.sp)
                        } else {
                            MaterialTheme.typography.titleMedium.copy(lineHeight = 18.sp)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = when {
                                editConfidenceStatus.saveNeedsAttention -> Icons.Default.Warning
                                editConfidenceStatus.isDirty -> Icons.Default.Edit
                                else -> Icons.Default.CheckCircle
                            },
                            contentDescription = null,
                            tint = saveAccent,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "$saveLabel  •  $modeLabel",
                            color = saveAccent,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!isCompactBar) {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(Radius.md)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onUndo,
                                enabled = canUndo,
                                modifier = Modifier
                                    .size(toolbarTouchTarget)
                                    .testTag(ClearCutTestTags.EDITOR_UNDO)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = stringResource(R.string.editor_undo),
                                    tint = if (canUndo) semanticColors.text else semanticColors.surfaceHigh,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onRedo,
                                enabled = canRedo,
                                modifier = Modifier
                                    .size(toolbarTouchTarget)
                                    .testTag(ClearCutTestTags.EDITOR_REDO)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = stringResource(R.string.editor_redo),
                                    tint = if (canRedo) semanticColors.text else semanticColors.surfaceHigh,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(Radius.md)
                    ) {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier
                                .size(toolbarTouchTarget)
                                .testTag(ClearCutTestTags.EDITOR_OVERFLOW)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.editor_more),
                                tint = if (pinnacleStyle) PinnacleStudioColors.TextPrimary else semanticColors.text,
                                modifier = Modifier.size(if (pinnacleStyle || isCompactBar) 18.dp else 20.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false },
                        containerColor = semanticColors.panelHighest
                    ) {
                        if (isCompactBar) {
                            DropdownMenuItem(
                                text = { Text(modeChipDescription) },
                                onClick = {
                                    showOverflow = false
                                    onToggleEditorMode()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Tune, contentDescription = null)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_undo)) },
                                onClick = {
                                    showOverflow = false
                                    onUndo()
                                },
                                modifier = Modifier.testTag(ClearCutTestTags.EDITOR_OVERFLOW_UNDO),
                                enabled = canUndo,
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = null,
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_redo)) },
                                onClick = {
                                    showOverflow = false
                                    onRedo()
                                },
                                modifier = Modifier.testTag(ClearCutTestTags.EDITOR_OVERFLOW_REDO),
                                enabled = canRedo,
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = null,
                                    )
                                },
                            )
                        }
                        if (selectedClipId != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_delete), color = ClearCutAccents.Red) },
                                onClick = {
                                    showOverflow = false
                                    onDelete()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = ClearCutAccents.Red)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.tool_duplicate)) },
                                onClick = {
                                    showOverflow = false
                                    onDuplicateClip()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.tool_duplicate))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.tool_split)) },
                                onClick = {
                                    showOverflow = false
                                    onSplitClip()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.ContentCut, contentDescription = stringResource(R.string.tool_split))
                                }
                            )
                        } else {
                            if (isCompactBar) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tool_search)) },
                                    onClick = {
                                        showOverflow = false
                                        onSearch()
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = stringResource(R.string.tool_search))
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_add_media)) },
                                onClick = {
                                    showOverflow = false
                                    onAddMedia()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.editor_add_media_cd))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_add_track)) },
                                onClick = {
                                    showOverflow = false
                                    showAddTrackMenu = true
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = stringResource(R.string.editor_add_track_cd))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_rename_project)) },
                                onClick = {
                                    showOverflow = false
                                    showRenameDialog = true
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.editor_rename_project_cd))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_save_as_template)) },
                                onClick = {
                                    showOverflow = false
                                    showSaveTemplateDialog = true
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.SaveAs, contentDescription = stringResource(R.string.editor_save_as_template_cd))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.scratchpad_menu_label)) },
                                onClick = {
                                    showOverflow = false
                                    onOpenScratchpad()
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Notes,
                                        contentDescription = stringResource(R.string.scratchpad_menu_label)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.v369_features_label)) },
                                onClick = {
                                    showOverflow = false
                                    onOpenV369Features()
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = stringResource(R.string.v369_features_label),
                                        tint = ClearCutAccents.Mauve
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cut_list_paste_title)) },
                                onClick = {
                                    showOverflow = false
                                    showCutListDialog = true
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.ContentPaste,
                                        contentDescription = stringResource(R.string.cut_list_paste_title)
                                    )
                                }
                            )
                        }
                        if (editConfidenceStatus.hasUndoHistory) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.tool_version_history)) },
                                onClick = {
                                    showOverflow = false
                                    onOpenHistory()
                                },
                                modifier = Modifier.testTag(ClearCutTestTags.EDITOR_VERSION_HISTORY),
                                leadingIcon = {
                                    Icon(Icons.Default.History, contentDescription = null, tint = ClearCutAccents.Mauve)
                                },
                            )
                        }
                        if (editConfidenceStatus.hasRestorePoints) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.panel_snapshot_history_title)) },
                                onClick = {
                                    showOverflow = false
                                    onOpenSnapshots()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Restore, contentDescription = null, tint = ClearCutAccents.Green)
                                },
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showAddTrackMenu,
                        onDismissRequest = { showAddTrackMenu = false },
                        containerColor = semanticColors.panelHighest
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_video_track)) },
                            onClick = { showAddTrackMenu = false; onAddTrack(TrackType.VIDEO) },
                            leadingIcon = { Icon(Icons.Default.Videocam, contentDescription = stringResource(R.string.editor_video_track_cd)) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_audio_track)) },
                            onClick = { showAddTrackMenu = false; onAddTrack(TrackType.AUDIO) },
                            leadingIcon = { Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.editor_audio_track_cd)) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_overlay_track)) },
                            onClick = { showAddTrackMenu = false; onAddTrack(TrackType.OVERLAY) },
                            leadingIcon = { Icon(Icons.Default.Layers, contentDescription = stringResource(R.string.editor_overlay_track_cd)) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_text_track)) },
                            onClick = { showAddTrackMenu = false; onAddTrack(TrackType.TEXT) },
                            leadingIcon = { Icon(Icons.Default.TextFields, contentDescription = stringResource(R.string.editor_text_track_cd)) }
                        )
                    }
                }

                if (!isCompactBar) {
                    IconButton(
                        onClick = onSearch,
                        modifier = Modifier.size(if (pinnacleStyle) 34.dp else TouchTarget.minimum)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.tool_search),
                            modifier = Modifier.size(18.dp),
                            tint = if (pinnacleStyle) PinnacleStudioColors.TextSecondary else semanticColors.subtextStrong
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                }

                Button(
                    onClick = onExport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pinnacleStyle) PinnacleStudioColors.AccentOrange else ClearCutAccents.Sky,
                        contentColor = if (pinnacleStyle) Color.White else semanticColors.background
                    ),
                    shape = RoundedCornerShape(if (pinnacleStyle) 4.dp else Radius.md),
                    contentPadding = PaddingValues(horizontal = if (pinnacleStyle || isCompactBar) 12.dp else 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(
                            when {
                                pinnacleStyle -> 32.dp
                                layoutMode == LayoutMode.DESKTOP -> 68.dp
                                isCompactBar -> 60.dp
                                else -> TouchTarget.minimum
                            }
                        )
                        .testTag(ClearCutTestTags.EDITOR_EXPORT)
                ) {
                    Icon(
                        Icons.Default.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(if (pinnacleStyle || isCompactBar) 15.dp else 17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.editor_export), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
}
