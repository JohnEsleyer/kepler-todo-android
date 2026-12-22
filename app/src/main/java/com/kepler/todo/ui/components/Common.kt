@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kepler.todo.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.data.EmojiEntry
import com.kepler.todo.data.EmojiGroup
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.COLOR_PRESETS
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.filterEmojiGroups

/** Spring-animated circular checkbox; drawn with Canvas, no platform icon. */
@Composable
fun TaskCheckbox(
    checked: Boolean,
    color: Color,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "task-check",
    )
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = { onCheckedChange(!checked) }),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = 2.2.dp.toPx()
            val radius = (this.size.minDimension - stroke) / 2f
            val center = this.center

            if (progress > 0.01f) {
                drawCircle(
                    color = color.copy(alpha = 0.95f * progress.coerceIn(0f, 1f)),
                    radius = radius * (0.82f + 0.18f * progress),
                    center = center,
                )
            }
            drawCircle(
                color = if (checked) color else Color(0xFF334155),
                radius = radius,
                center = center,
                style = Stroke(width = stroke),
            )

            if (progress > 0.01f) {
                val w = this.size.width
                val h = this.size.height
                val path = Path().apply {
                    moveTo(w * 0.27f, h * 0.52f)
                    lineTo(w * 0.43f, h * 0.68f)
                    lineTo(w * 0.74f, h * 0.34f)
                }
                scale(
                    scaleX = 0.7f + 0.3f * progress,
                    scaleY = 0.7f + 0.3f * progress,
                    pivot = center,
                ) {
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = progress.coerceIn(0f, 1f)),
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}

data class DropdownOption(
    val value: String,
    val label: String,
    val leading: (@Composable () -> Unit)? = null,
)

/** Custom dropdown used everywhere instead of the platform Spinner. */
@Composable
fun KeplerDropdown(
    value: String,
    options: List<DropdownOption>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.value == value } ?: options.firstOrNull()
    Box(modifier = modifier) {
        Surface(
            onClick = { if (enabled) expanded = true },
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            color = SurfaceField,
            border = BorderStroke(1.dp, if (expanded) IndigoAccent else BorderSlate),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (selected?.leading != null) {
                    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        selected.leading.invoke()
                    }
                }
                Text(
                    text = selected?.label.orEmpty(),
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "Open menu",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(SurfaceField)
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp)),
        ) {
            options.forEach { option ->
                val isSelected = option.value == value
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = option.leading,
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color(0xFFA5B4FC),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}

@Composable
fun ColorSwatches(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        COLOR_PRESETS.forEach { preset ->
            val active = preset.id == selected
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(preset.hex)
                    .then(
                        if (active) Modifier.border(2.dp, Color.White, CircleShape) else Modifier
                    )
                    .clickable { onSelect(preset.id) },
                contentAlignment = Alignment.Center,
            ) {
                if (active) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected ${preset.name}",
                        tint = Color(0xFF030712),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        color = Color(0xFF64748B),
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = modifier,
    )
}

@Composable
fun EmojiBadge(emoji: String, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Text(
        text = emoji,
        fontSize = (size.value * 0.8f).sp,
        maxLines = 1,
        modifier = modifier,
    )
}

private val EMOJI_GROUP_ICONS: Map<String, ImageVector> = mapOf(
    "smileys_emotion" to Icons.Outlined.SentimentSatisfied,
    "people_body" to Icons.Outlined.People,
    "animals_nature" to Icons.Outlined.Pets,
    "food_drink" to Icons.Outlined.Fastfood,
    "travel_places" to Icons.Outlined.Flight,
    "activities" to Icons.Outlined.EmojiEvents,
    "objects" to Icons.Outlined.Lightbulb,
    "symbols" to Icons.Outlined.Category,
    "flags" to Icons.Outlined.Flag,
)

/** Complete Unicode emoji picker in conventional category order. */
@Composable
fun EmojiPickerSheet(
    groups: List<EmojiGroup>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var groupIndex by remember { mutableIntStateOf(0) }

    val filteredGroups = remember(groups, query) { filterEmojiGroups(groups, query) }
    val searching = query.isNotBlank()
    val shown: List<EmojiEntry> = remember(filteredGroups, searching, groupIndex) {
        if (searching) filteredGroups.flatMap { it.emojis }
        else groups.getOrNull(groupIndex.coerceIn(0, (groups.size - 1).coerceAtLeast(0)))?.emojis.orEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDrawer,
        contentColor = Color(0xFFF1F5F9),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(top = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Choose an emoji",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                if (onClear != null) {
                    Surface(
                        onClick = { onClear(); onDismiss() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF2A1218),
                    ) {
                        Text(
                            text = "Remove",
                            color = Color(0xFFFDA4AF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color(0xFF94A3B8), modifier = Modifier.size(19.dp))
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                singleLine = true,
                placeholder = { Text("Search emoji", fontSize = 13.sp, color = Color(0xFF64748B)) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, color = Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {}),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IndigoAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedContainerColor = SurfaceField,
                    unfocusedContainerColor = SurfaceField,
                    cursorColor = IndigoAccent,
                ),
            )

            if (!searching) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(groups.indices.toList()) { idx ->
                        val group = groups[idx]
                        val active = idx == groupIndex
                        val icon = EMOJI_GROUP_ICONS[group.slug] ?: Icons.Outlined.Category
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) IndigoAccent.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable { groupIndex = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = group.name,
                                tint = if (active) Color(0xFFC7D2FE) else Color(0xFF64748B),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionLabel(
                    if (searching) {
                        val count = filteredGroups.sumOf { it.emojis.size }
                        "$count result${if (count == 1) "" else "s"}"
                    } else groups.getOrNull(groupIndex)?.name.orEmpty()
                )
                Text(
                    text = if (searching) "Search results" else "${shown.size} emojis",
                    fontSize = 10.sp,
                    color = Color(0xFF475569),
                )
            }

            if (shown.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No emoji found", color = Color(0xFF64748B), fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    items(shown, key = { it.emoji }) { entry ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    onSelect(entry.emoji)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = entry.emoji, fontSize = 23.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
