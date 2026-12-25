package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Rectangle
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.DrawingToolDef
import com.example.data.model.DrawingToolLibrary
import com.example.ui.theme.LocalApexPalette
import kotlin.math.roundToInt

@Composable
fun FloatingFavoritesBar(
    favoriteNames: Set<String>,
    activeTool: DrawingToolDef,
    onSelectTool: (DrawingToolDef) -> Unit,
    onOpenAllTools: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalApexPalette.current
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val starredTools = remember(favoriteNames) {
        DrawingToolLibrary.ALL_TOOLS.filter { it.name in favoriteNames }.take(8)
    }

    if (starredTools.isEmpty()) return

    Surface(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .testTag("floating_favorites_bar"),
        shape = RoundedCornerShape(24.dp),
        color = palette.panelSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, palette.borderColor),
        tonalElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Icon(
                Icons.Rounded.DragIndicator,
                contentDescription = "Drag favorites bar",
                tint = palette.textMuted,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(18.dp)
            )
            starredTools.forEach { tool ->
                val isSelected = tool.id == activeTool.id
                IconButton(
                    onClick = { onSelectTool(tool) },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (isSelected) palette.accentCyan else palette.textPrimary
                    ),
                    modifier = Modifier.testTag("fav_tool_${tool.id}")
                ) {
                    Icon(
                        imageVector = iconForTool(tool.name),
                        contentDescription = tool.name,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(
                onClick = onOpenAllTools,
                colors = IconButtonDefaults.iconButtonColors(contentColor = palette.accentAmber),
                modifier = Modifier.testTag("open_all_drawing_tools_btn")
            ) {
                Icon(Icons.Rounded.Brush, contentDescription = "Open 150+ Drawing Tools", modifier = Modifier.size(20.dp))
            }
        }
    }
}

private fun iconForTool(name: String) = when {
    name.contains("Crosshair") -> Icons.Rounded.MyLocation
    name.contains("Horizontal") -> Icons.Rounded.HorizontalRule
    name.contains("Fib") -> Icons.Rounded.Timeline
    name.contains("Rectangle") || name.contains("Order Block") -> Icons.Rounded.Rectangle
    name.contains("Measure") || name.contains("Position") -> Icons.Rounded.Straighten
    else -> Icons.Rounded.ShowChart
}
