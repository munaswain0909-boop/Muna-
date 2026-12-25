package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DrawingCategory
import com.example.data.model.DrawingObject
import com.example.data.model.DrawingToolDef
import com.example.data.model.DrawingToolLibrary
import com.example.data.model.MagnetMode
import com.example.ui.theme.LocalApexPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingToolsSheet(
    activeTool: DrawingToolDef,
    favorites: Set<String>,
    drawings: List<DrawingObject>,
    magnetMode: MagnetMode,
    stayInDrawing: Boolean,
    lockAll: Boolean,
    hideAll: Boolean,
    onDismiss: () -> Unit,
    onSelectTool: (DrawingToolDef) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCycleMagnet: () -> Unit,
    onToggleStay: () -> Unit,
    onToggleLockAll: () -> Unit,
    onToggleHideAll: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleDrawingVisible: (String) -> Unit,
    onToggleDrawingLock: (String) -> Unit,
    onDeleteDrawing: (String) -> Unit
) {
    val palette = LocalApexPalette.current
    var tabIdx by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<DrawingCategory?>(null) }

    val filteredTools = remember(search, selectedCategory) {
        DrawingToolLibrary.ALL_TOOLS.filter { t ->
            (selectedCategory == null || t.category == selectedCategory) &&
                (search.isBlank() || t.name.contains(search, ignoreCase = true) || t.category.title.contains(search, ignoreCase = true))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.panelSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Drawing Tools (${DrawingToolLibrary.ALL_TOOLS.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Row {
                    IconButton(onClick = onUndo, modifier = Modifier.testTag("undo_drawing_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = palette.textPrimary)
                    }
                    IconButton(onClick = onRedo, modifier = Modifier.testTag("redo_drawing_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = palette.textPrimary)
                    }
                }
            }

            // Quick utility bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = magnetMode != MagnetMode.OFF,
                    onClick = onCycleMagnet,
                    label = { Text("Magnet: ${magnetMode.label}") }
                )
                FilterChip(
                    selected = stayInDrawing,
                    onClick = onToggleStay,
                    label = { Text("Stay") },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = lockAll,
                    onClick = onToggleLockAll,
                    label = { Text("Lock All") },
                    leadingIcon = { Icon(if (lockAll) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = hideAll,
                    onClick = onToggleHideAll,
                    label = { Text("Hide All") },
                    leadingIcon = { Icon(if (hideAll) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null, Modifier.size(16.dp)) }
                )
            }

            Spacer(Modifier.height(8.dp))
            TabRow(selectedTabIndex = tabIdx, containerColor = palette.panelSurface) {
                Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text("Tools (${filteredTools.size})") })
                Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text("Object Tree (${drawings.size})") })
            }
            Spacer(Modifier.height(10.dp))

            if (tabIdx == 0) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search 150+ tools, Fib, Gann, ICT...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") }
                    )
                    DrawingCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.title.substringBefore(" ")) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredTools, key = { it.id }) { tool ->
                        val isStarred = tool.name in favorites
                        val isSelected = tool.id == activeTool.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) palette.accentCyan.copy(alpha = 0.14f) else palette.cardSurface,
                            border = BorderStroke(1.dp, if (isSelected) palette.accentCyan else palette.borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTool(tool) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tool.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text(tool.category.title, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                }
                                IconButton(onClick = { onToggleFavorite(tool.name) }) {
                                    Icon(
                                        if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "Favorite ${tool.name}",
                                        tint = if (isStarred) palette.accentAmber else palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (drawings.isEmpty()) {
                    Text(
                        "No drawings on this chart yet. Select a tool or run AI Co-Pilot to auto-draw levels.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(drawings, key = { it.id }) { d ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.cardSurface,
                                border = BorderStroke(1.dp, palette.borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(d.label, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text("${d.symbol} • ${d.toolType}", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(onClick = { onToggleDrawingVisible(d.id) }) {
                                        Icon(if (d.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "Toggle visibility", tint = palette.textPrimary)
                                    }
                                    IconButton(onClick = { onToggleDrawingLock(d.id) }) {
                                        Icon(if (d.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, "Toggle lock", tint = palette.textPrimary)
                                    }
                                    IconButton(onClick = { onDeleteDrawing(d.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete drawing", tint = palette.bearColor)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
