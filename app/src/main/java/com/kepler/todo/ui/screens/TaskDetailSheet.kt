@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kepler.todo.ui.screens

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.sp
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.COLOR_PRESETS
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.PRIORITY_META
import com.kepler.todo.ui.STATUS_META
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.components.ColorSwatches
import com.kepler.todo.ui.components.DropdownOption
import com.kepler.todo.ui.components.KeplerDropdown
import com.kepler.todo.ui.components.SectionLabel
import com.kepler.todo.ui.components.TaskCheckbox
import com.kepler.todo.ui.formatDueLabel
import com.kepler.todo.ui.formatTimeLabel
import com.kepler.todo.ui.getColor
import com.kepler.todo.ui.parseHourMinute

@Composable
fun TaskDetailSheet(
    task: Task,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onUpdate: (Task) -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (String, Boolean) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onPickEmoji: (onSelect: (String) -> Unit, onClear: (() -> Unit)?) -> Unit,
    onRequestDate: (initialDate: String, initialTime: String, onPicked: (String, String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val project = projects.firstOrNull { it.id == task.projectId }
    val col = getColor(task.color.ifBlank { project?.color ?: "indigo" })
    val due = formatDueLabel(task.dueDate, task.dueTime)
    val stDone = task.subtasks.count { it.done }
    val stPct = if (task.subtasks.isEmpty()) 0 else stDone * 100 / task.subtasks.size

    var title by remember(task.id) { mutableStateOf(task.title) }
    var notes by remember(task.id) { mutableStateOf(task.notes) }
    var newSubtask by remember(task.id) { mutableStateOf("") }
    var newTag by remember(task.id) { mutableStateOf("") }
    var tagFieldFocused by remember(task.id) { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val dismissThresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
    var overscrollY by remember { mutableFloatStateOf(0f) }
    val sheetScrollGuard = remember(scrollState, dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (scrollState.value > 0) {
                    overscrollY = 0f
                    return Offset.Zero
                }
                if (available.y > 0f) {
                    val next = overscrollY + available.y
                    return if (next <= dismissThresholdPx) {
                        overscrollY = next
                        Offset(0f, available.y)
                    } else {
                        val absorbed = (dismissThresholdPx - overscrollY).coerceAtLeast(0f)
                        overscrollY = dismissThresholdPx
                        Offset(0f, absorbed)
                    }
                }
                if (available.y < 0f && overscrollY > 0f) overscrollY = (overscrollY + available.y).coerceAtLeast(0f)
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val shouldBlock = available.y > 0f && overscrollY < dismissThresholdPx
                overscrollY = 0f
                return if (shouldBlock) Velocity(0f, available.y) else Velocity.Zero
            }
        }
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
                .fillMaxHeight(0.94f)
                .nestedScroll(sheetScrollGuard)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Header layer 1: actions. Layer 2: task icon and title.
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onUpdate(task.copy(starred = !task.starred)) }) {
                        Icon(
                            imageVector = if (task.starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = if (task.starred) "Unstar task" else "Star task",
                            tint = if (task.starred) Color(0xFFFBBF24) else Color(0xFF64748B),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Surface(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF43F5E).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = Color(0xFFFECDD3), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = Color(0xFFFECDD3), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close details", tint = Color(0xFF94A3B8), modifier = Modifier.size(21.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceField)
                            .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                            .clickable {
                                onPickEmoji(
                                    { emoji -> onUpdate(task.copy(emoji = emoji)) },
                                    { onUpdate(task.copy(emoji = "")) },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (task.emoji.isBlank()) Icon(Icons.Filled.Add, contentDescription = "Set task emoji", tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                        else Text(task.emoji, fontSize = 21.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { value ->
                            title = value
                            if (value.isNotBlank()) onUpdate(task.copy(title = value))
                        },
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IndigoAccent,
                            unfocusedBorderColor = BorderSlate,
                            focusedContainerColor = SurfaceField,
                            unfocusedContainerColor = SurfaceField,
                            cursorColor = IndigoAccent,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Notes (directly below title)
            SectionLabel("Notes")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { value ->
                    notes = value
                    onUpdate(task.copy(notes = value))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                placeholder = { Text("Write details, context, or links...", fontSize = 12.sp, color = Color(0xFF64748B)) },
                textStyle = TextStyle(color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 18.sp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IndigoAccent,
                    unfocusedBorderColor = BorderSlate,
                    focusedContainerColor = SurfaceField,
                    unfocusedContainerColor = SurfaceField,
                    cursorColor = IndigoAccent,
                ),
            )

            Spacer(Modifier.height(14.dp))

            // Core fields
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceField.copy(alpha = 0.6f))
                    .border(1.dp, BorderSlate.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FieldRow("Project") {
                    KeplerDropdown(
                        value = task.projectId ?: "",
                        onSelect = { next -> onUpdate(task.copy(projectId = next.ifBlank { null })) },
                        options = listOf(
                            DropdownOption("", "Inbox", { Icon(Icons.Filled.CalendarMonth, null, tint = Color(0xFF94A3B8), modifier = Modifier.size(13.dp)) })
                        ) + projects.map { p ->
                            DropdownOption(p.id, p.name, { Text(p.emoji, fontSize = 14.sp) })
                        },
                    )
                }
                FieldRow("Status") {
                    KeplerDropdown(
                        value = task.status,
                        onSelect = { next -> onUpdate(task.copy(status = next)) },
                        options = STATUS_META.map { s ->
                            DropdownOption(s.id, s.label, {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(getColor(s.colorId).hex)
                                )
                            })
                        },
                    )
                }
                FieldRow("Priority") {
                    KeplerDropdown(
                        value = task.priority,
                        onSelect = { next -> onUpdate(task.copy(priority = next)) },
                        options = PRIORITY_META.map { p ->
                            DropdownOption(p.id, p.label, {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(getColor(p.colorId).hex)
                                )
                            })
                        },
                    )
                }
                FieldRow("Due Date") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = {
                                onRequestDate(
                                    task.dueDate.ifBlank { com.kepler.todo.ui.todayIso() },
                                    task.dueTime,
                                ) { pickedDate, pickedTime ->
                                    onUpdate(task.copy(dueDate = pickedDate, dueTime = if (pickedDate.isBlank()) "" else pickedTime))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceField,
                            border = BorderStroke(1.dp, BorderSlate),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        due != null -> "${due.dateText} · ${task.dueDate}"
                                        else -> "Pick date..."
                                    },
                                    color = if (due != null) Color(0xFFE2E8F0) else Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (task.dueDate.isNotBlank()) {
                            IconButton(
                                onClick = { onUpdate(task.copy(dueDate = "", dueTime = "")) },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear due date", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                if (task.dueDate.isNotBlank()) {
                    FieldRow("Time") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { onUpdate(task.copy(dueTime = "")) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (task.dueTime.isBlank()) IndigoAccent.copy(alpha = 0.22f) else SurfaceField,
                                border = BorderStroke(1.dp, if (task.dueTime.isBlank()) IndigoAccent.copy(alpha = 0.6f) else BorderSlate),
                            ) {
                                Text(
                                    text = "Whole day",
                                    color = if (task.dueTime.isBlank()) Color(0xFFE0E7FF) else Color(0xFF94A3B8),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                            Surface(
                                onClick = {
                                    val (h, m) = parseHourMinute(task.dueTime.ifBlank { "09:00" })
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            onUpdate(task.copy(dueTime = "%02d:%02d".format(hour, minute)))
                                        },
                                        h,
                                        m,
                                        DateFormat.is24HourFormat(context),
                                    ).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (task.dueTime.isNotBlank()) IndigoAccent.copy(alpha = 0.16f) else SurfaceField,
                                border = BorderStroke(1.dp, if (task.dueTime.isNotBlank()) IndigoAccent.copy(alpha = 0.55f) else BorderSlate),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = formatTimeLabel(task.dueTime).ifBlank { "Set time..." },
                                        color = if (task.dueTime.isNotBlank()) Color(0xFFE0E7FF) else Color(0xFF94A3B8),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Color override
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Color Override")
                Text(
                    text = if (task.color.isBlank()) "Project default" else getColor(task.color).name,
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { onUpdate(task.copy(color = "")) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (task.color.isBlank()) IndigoAccent.copy(alpha = 0.24f) else SurfaceField,
                    border = BorderStroke(1.dp, if (task.color.isBlank()) IndigoAccent else BorderSlate),
                ) {
                    Text(
                        "Default",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            ColorSwatches(selected = task.color, onSelect = { id -> onUpdate(task.copy(color = id)) })

            Spacer(Modifier.height(18.dp))

            // Tags
            SectionLabel("Tags")
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                task.tags.forEach { tag ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(IndigoAccent.copy(alpha = 0.16f))
                            .border(1.dp, IndigoAccent.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("#$tag", color = Color(0xFFC7D2FE), fontSize = 11.sp)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove tag $tag",
                            tint = Color(0xFFA5B4FC),
                            modifier = Modifier
                                .size(13.dp)
                                .clickable { onUpdate(task.copy(tags = task.tags.filterNot { it == tag })) },
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceField,
                    border = BorderStroke(1.dp, BorderSlate),
                ) {
                    BasicTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        modifier = Modifier.onFocusChanged { tagFieldFocused = it.isFocused },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 11.sp),
                        cursorBrush = SolidColor(IndigoAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val clean = newTag.trim().lowercase().trimStart('#').replace(Regex("\\s+"), "-")
                            if (clean.isNotEmpty() && !task.tags.contains(clean)) {
                                onUpdate(task.copy(tags = task.tags + clean))
                            }
                            newTag = ""
                        }),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.widthIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 7.dp)) {
                                if (newTag.isEmpty() && !tagFieldFocused) Text("+ tag", color = Color(0xFF64748B), fontSize = 11.sp)
                                inner()
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Subtasks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Subtasks")
                Text("$stDone/${task.subtasks.size}", color = Color(0xFF94A3B8), fontSize = 11.sp)
            }
            Spacer(Modifier.height(8.dp))
            if (task.subtasks.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(stPct / 100f)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(col.hex),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                task.subtasks.forEach { st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceField)
                            .border(1.dp, BorderSlate.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .padding(start = 4.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TaskCheckbox(
                            checked = st.done,
                            color = if (st.done) getColor("emerald").hex else col.hex,
                            onCheckedChange = { checked -> onToggleSubtask(st.id, checked) },
                            size = 19.dp,
                        )
                        Text(
                            text = st.title,
                            color = if (st.done) Color(0xFF64748B) else Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            textDecoration = if (st.done) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Delete subtask",
                            tint = Color(0xFF64748B),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onDeleteSubtask(st.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceField,
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.weight(1f),
                ) {
                    BasicTextField(
                        value = newSubtask,
                        onValueChange = { newSubtask = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                        cursorBrush = SolidColor(IndigoAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val clean = newSubtask.trim()
                            if (clean.isNotEmpty()) {
                                onAddSubtask(clean)
                                newSubtask = ""
                            }
                        }),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                if (newSubtask.isEmpty()) Text("Add subtask...", color = Color(0xFF64748B), fontSize = 12.sp)
                                inner()
                            }
                        },
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = {
                        val clean = newSubtask.trim()
                        if (clean.isNotEmpty()) {
                            onAddSubtask(clean)
                            newSubtask = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add subtask",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(9.dp).size(18.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Delete / Duplicate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF43F5E).copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFFECDD3), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Task", color = Color(0xFFFECDD3), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    onClick = {
                        onDuplicate()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = Color(0xFFE2E8F0), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Duplicate", color = Color(0xFFE2E8F0), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FieldRow(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(72.dp),
        )
        Box(modifier = Modifier.weight(1f)) { content() }
    }
}
