package com.novacut.editor.ui.editor

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * The phone editor gives the preview the flexible column slot. The timeline is
 * deliberately bounded so a large track stack cannot push the tool rail away.
 * Keeping these modifiers in the production layout seam lets Compose tests
 * exercise the actual sizing contract without reading EditorScreen.kt.
 */
internal fun ColumnScope.editorPreviewModifier(
    immersivePreview: Boolean,
    previewMinHeight: Dp,
): Modifier = if (immersivePreview) {
    Modifier.fillMaxSize()
} else {
    Modifier
        .fillMaxWidth()
        .weight(1f)
        .heightIn(min = previewMinHeight)
}

internal fun Modifier.editorTimelineModifier(
    timelineMinHeight: Dp,
    timelineMaxHeight: Dp,
): Modifier = fillMaxWidth().heightIn(
    min = timelineMinHeight,
    max = timelineMaxHeight,
)

/**
 * Pinnacle Studio Landscape Layout Modifiers:
 * - Top Workspace: 50% of available height (40% Media & Tools Left / 60% Preview Right)
 * - Bottom Workspace: 50% of available height (Timeline Toolbar + Multi-Track Timeline)
 */
internal fun ColumnScope.editorPinnacleTopWorkspaceModifier(): Modifier =
    Modifier
        .fillMaxWidth()
        .weight(0.50f)

internal fun RowScope.editorPinnacleMediaPanelModifier(): Modifier =
    Modifier
        .weight(0.40f)
        .fillMaxHeight()

internal fun RowScope.editorPinnaclePreviewPanelModifier(): Modifier =
    Modifier
        .weight(0.60f)
        .fillMaxHeight()

internal fun ColumnScope.editorPinnacleBottomTimelineModifier(): Modifier =
    Modifier
        .fillMaxWidth()
        .weight(0.50f)

internal fun ColumnScope.editorPinnacleTimelineCanvasModifier(
    timelineMinHeight: Dp,
): Modifier = Modifier
    .fillMaxWidth()
    .weight(1f)
    .heightIn(min = timelineMinHeight)
