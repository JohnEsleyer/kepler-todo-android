@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.kepler.todo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kepler.todo.data.Project
import com.kepler.todo.data.SaveProjectInput
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.components.ColorSwatches
import com.kepler.todo.ui.getColor

@Composable
fun ProjectDialog(
    project: Project?,
    onDismiss: () -> Unit,
    onSave: (SaveProjectInput) -> Unit,
    onDelete: ((Project) -> Unit)?,
    onPickEmoji: (onSelect: (String) -> Unit) -> Unit,
) {
    var name by remember(project?.id) { mutableStateOf(project?.name.orEmpty()) }
    var description by remember(project?.id) { mutableStateOf(project?.description.orEmpty()) }
    var emoji by remember(project?.id) { mutableStateOf(project?.emoji?.ifBlank { "🚀" } ?: "🚀") }
    var color by remember(project?.id) { mutableStateOf(project?.color?.ifBlank { "indigo" } ?: "indigo") }
    var isPinned by remember(project?.id) { mutableStateOf(project?.isPinned ?: false) }
    val col = getColor(color)

    fun submit() {
        val clean = name.trim()
        if (clean.isEmpty()) return
        onSave(
            SaveProjectInput(
                id = project?.id.orEmpty(),
                name = clean,
                description = description.trim(),
                emoji = emoji,
                color = color,
                isPinned = isPinned,
            )
        )
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = SurfaceDrawer,
            border = BorderStroke(1.dp, Color(0xFF334155)),
            shadowElevation = 24.dp,
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (project == null) "New Project" else "Edit Project",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(1.dp).fillMaxWidth().background(Color(0xFF1E293B)))

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Live preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(0f to col.soft, 0.7f to SurfaceDrawer, 1f to SurfaceDrawer))
                            .border(1.dp, col.border, RoundedCornerShape(14.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xFF020617).copy(alpha = 0.6f))
                                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(13.dp))
                                    .clickable { onPickEmoji { emoji = it } },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(emoji, fontSize = 24.sp, maxLines = 1)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name.trim().ifEmpty { "Untitled Project" },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = description.trim().ifEmpty { "Tap the emoji to customize icon" },
                                    color = Color(0xFFCBD5E1).copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(4.dp)
                                .height(72.dp)
                                .background(col.hex)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Project Name", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("e.g. Kepler Android", color = Color(0xFF64748B), fontSize = 12.sp) },
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = darkFieldColors(),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Description", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("Short summary...", color = Color(0xFF64748B), fontSize = 12.sp) },
                            textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            colors = darkFieldColors(),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Color Theme", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        ColorSwatches(selected = color, onSelect = { color = it })
                    }

                    Surface(
                        onClick = { isPinned = !isPinned },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPinned) Color(0xFFF59E0B).copy(alpha = 0.15f) else SurfaceField,
                        border = BorderStroke(1.dp, if (isPinned) Color(0xFFF59E0B).copy(alpha = 0.4f) else BorderSlate),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = null,
                                tint = if (isPinned) Color(0xFFFDE68A) else Color(0xFF94A3B8),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isPinned) "Pinned to top of sidebar" else "Pin project to sidebar",
                                color = if (isPinned) Color(0xFFFDE68A) else Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Footer
                Spacer(Modifier.height(1.dp).fillMaxWidth().background(Color(0xFF1E293B)))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (project != null && onDelete != null) {
                        Surface(
                            onClick = {
                                onDelete(project)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Delete", color = Color(0xFFFB7185), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Text(
                            "Cancel",
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = { submit() },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        color = col.hex.copy(alpha = if (name.isNotBlank()) 1f else 0.4f),
                    ) {
                        Text(
                            "Save Project",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = IndigoAccent,
    unfocusedBorderColor = Color(0xFF334155),
    focusedContainerColor = SurfaceField,
    unfocusedContainerColor = SurfaceField,
    cursorColor = IndigoAccent,
)
