@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.kepler.todo.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kepler.todo.data.Project
import com.kepler.todo.data.SaveTaskInput
import com.kepler.todo.data.Task
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.DueLabel
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.PRIORITY_META
import com.kepler.todo.ui.PRIORITY_IDS
import com.kepler.todo.ui.STATUS_META
import com.kepler.todo.ui.STATUS_IDS
import com.kepler.todo.ui.SmartView
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.components.DropdownOption
import com.kepler.todo.ui.components.KeplerDropdown
import com.kepler.todo.ui.components.TaskCheckbox
import com.kepler.todo.ui.formatDueLabel
import com.kepler.todo.ui.filterTasks
import com.kepler.todo.ui.completedTasksForView
import com.kepler.todo.ui.groupTasks
import com.kepler.todo.ui.getColor
import com.kepler.todo.ui.getPriorityMeta
import com.kepler.todo.ui.getStatusMeta
import com.kepler.todo.ui.isoOffset
import com.kepler.todo.ui.parseIso
import com.kepler.todo.ui.todayIso
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun TaskListScreen(
    activeView: String,
    tasks: List<Task>,
    projects: List<Project>,
    allTasks: List<Task>,
    search: String,
    groupBy: String,
    onGroupByChange: (String) -> Unit,
    onCreateTask: (SaveTaskInput) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleStar: (Task) -> Unit,
    onRequestDate: (initialDate: String, onPicked: (String) -> Unit) -> Unit,
) {
    val project = projects.firstOrNull { activeView == "proj:${it.id}" }
    val defaultDue = if (activeView == "today") todayIso() else ""
    var quickAddText by rememberSaveable(activeView) { mutableStateOf("") }
    var quickAddNotes by rememberSaveable(activeView) { mutableStateOf("") }
    var quickAddDetailsOpen by rememberSaveable(activeView) { mutableStateOf(false) }
    var quickAddDue by rememberSaveable(activeView) { mutableStateOf(defaultDue) }
    var collapsed by remember { mutableStateOf(setOf<String>()) }
    var completedExpanded by rememberSaveable(activeView) { mutableStateOf(false) }

    val isCompletedView = activeView == SmartView.COMPLETED.id
    val activeTasks = remember(tasks, isCompletedView) {
        if (isCompletedView) tasks else tasks.filter { it.status != "done" }
    }
    val completedForView = remember(allTasks, activeView, isCompletedView) {
        if (isCompletedView) emptyList() else completedTasksForView(allTasks, activeView)
    }
    val filtered = remember(activeTasks, search, projects) { filterTasks(activeTasks, search, projects) }
    val filteredCompleted = remember(completedForView, search, projects) { filterTasks(completedForView, search, projects) }
    val groups = remember(filtered, groupBy, projects) { groupTasks(filtered, groupBy, projects) }

    fun submitQuickAdd() {
        val title = quickAddText.trim()
        if (title.isEmpty()) return
        onCreateTask(
            SaveTaskInput(
                id = "",
                projectId = project?.id,
                title = title,
                notes = quickAddNotes.trim(),
                emoji = "",
                color = "",
                status = "todo",
                priority = "medium",
                dueDate = quickAddDue,
                starred = false,
                tags = emptyList(),
            )
        )
        quickAddText = ""
        quickAddNotes = ""
        quickAddDetailsOpen = false
        quickAddDue = defaultDue
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
        ) {
            QuickAddBar(
                text = quickAddText,
                onTextChange = { quickAddText = it },
                notes = quickAddNotes,
                onNotesChange = { quickAddNotes = it },
                detailsOpen = quickAddDetailsOpen,
                onToggleDetails = { quickAddDetailsOpen = !quickAddDetailsOpen },
                dueDate = quickAddDue,
                onSubmit = { submitQuickAdd() },
                onPickDue = {
                    onRequestDate(quickAddDue.ifBlank { todayIso() }) { picked -> quickAddDue = picked }
                },
                onClearDue = { quickAddDue = "" },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "group-header-$activeView") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = buildString {
                        append("${filtered.size} task${if (filtered.size == 1) "" else "s"}")
                        if (!isCompletedView && filteredCompleted.isNotEmpty()) append(" · ${filteredCompleted.size} done")
                    },
                    color = Color(0xFF64748B),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
                KeplerDropdown(
                    value = groupBy,
                    onSelect = onGroupByChange,
                    modifier = Modifier.width(150.dp),
                    options = listOf(
                        DropdownOption("status", "Group: Status"),
                        DropdownOption("priority", "Group: Priority"),
                        DropdownOption("project", "Group: Project"),
                        DropdownOption("due", "Group: Due Date"),
                        DropdownOption("none", "Group: None"),
                    ),
                )
            }
        }

        if (groups.isEmpty() && filteredCompleted.isEmpty()) {
            item(key = "empty-$activeView") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (search.isNotBlank()) "No tasks match \"${search.trim()}\"." else "No tasks here yet. Add one above.",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        groups.forEach { group ->
            val isCollapsed = collapsed.contains(group.key)
            item(key = "header-${group.key}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            collapsed = if (isCollapsed) collapsed - group.key else collapsed + group.key
                        }
                        .padding(start = 4.dp, top = 8.dp, bottom = 2.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isCollapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = if (isCollapsed) "Expand group" else "Collapse group",
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = group.color.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, group.color.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = group.title,
                            color = group.color,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("${group.tasks.size}", color = Color(0xFF64748B), fontSize = 11.sp)
                }
            }
            if (!isCollapsed) {
                items(group.tasks, key = { it.id }) { task ->
                    val proj = projects.firstOrNull { it.id == task.projectId }
                    TaskRow(
                        task = task,
                        project = proj,
                        onOpen = { onOpenTask(task.id) },
                        onToggleDone = { onToggleTaskDone(task.id) },
                        onToggleStar = { onToggleStar(task) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        if (!isCompletedView && filteredCompleted.isNotEmpty()) {
            item(key = "completed-accordion-$activeView") {
                CompletedTasksAccordionHeader(
                    count = filteredCompleted.size,
                    expanded = completedExpanded,
                    onToggle = { completedExpanded = !completedExpanded },
                )
            }
            if (completedExpanded) {
                items(filteredCompleted, key = { "done-${it.id}" }) { task ->
                    TaskRow(
                        task = task,
                        project = projects.firstOrNull { it.id == task.projectId },
                        onOpen = { onOpenTask(task.id) },
                        onToggleDone = { onToggleTaskDone(task.id) },
                        onToggleStar = { onToggleStar(task) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun QuickAddBar(
    text: String,
    onTextChange: (String) -> Unit,
    notes: String,
    onNotesChange: (String) -> Unit,
    detailsOpen: Boolean,
    onToggleDetails: () -> Unit,
    dueDate: String,
    onSubmit: () -> Unit,
    onPickDue: () -> Unit,
    onClearDue: () -> Unit,
) {
    val due = formatDueLabel(dueDate)
    var titleFocused by remember { mutableStateOf(false) }
    var notesFocused by remember { mutableStateOf(false) }
    val notesFocusRequester = remember { FocusRequester() }
    val showDetailsAction = titleFocused || notesFocused || text.isNotEmpty() || notes.isNotEmpty() || detailsOpen

    LaunchedEffect(detailsOpen) {
        if (detailsOpen) {
            notesFocusRequester.requestFocus()
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDrawer,
        border = BorderStroke(1.dp, if (titleFocused || notesFocused) IndigoAccent.copy(alpha = 0.7f) else BorderSlate),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text("Add a task...", color = Color(0xFF64748B), fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = onTextChange,
                        singleLine = false,
                        maxLines = 4,
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp, lineHeight = 18.sp),
                        cursorBrush = SolidColor(IndigoAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { titleFocused = it.isFocused },
                    )
                }
                if (dueDate.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                            .clickable(onClick = onClearDue)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Color(0xFFFCD34D), modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(due?.text ?: dueDate, color = Color(0xFFFDE68A), fontSize = 10.sp, maxLines = 1)
                        Spacer(Modifier.width(3.dp))
                        Icon(Icons.Filled.Close, contentDescription = "Remove due date", tint = Color(0xFFFDE68A), modifier = Modifier.size(11.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onPickDue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Due date", tint = Color(0xFF64748B), modifier = Modifier.size(17.dp))
                }
                Surface(
                    onClick = onSubmit,
                    shape = RoundedCornerShape(10.dp),
                    color = IndigoAccent,
                ) {
                    Text(
                        text = "Add",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = showDetailsAction,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                        .then(
                            if (!detailsOpen) {
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onToggleDetails)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = if (detailsOpen) Alignment.Top else Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notes,
                        contentDescription = null,
                        tint = if (detailsOpen) Color(0xFFA5B4FC) else Color(0xFF64748B),
                        modifier = Modifier
                            .padding(top = if (detailsOpen) 2.dp else 0.dp)
                            .size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    if (!detailsOpen) {
                        Text(
                            text = "Details",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f)) {
                            if (notes.isEmpty()) {
                                Text("Add notes or details...", color = Color(0xFF64748B), fontSize = 12.sp)
                            }
                            BasicTextField(
                                value = notes,
                                onValueChange = onNotesChange,
                                singleLine = false,
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color(0xFFCBD5E1), fontSize = 12.sp, lineHeight = 17.sp),
                                cursorBrush = SolidColor(IndigoAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(notesFocusRequester)
                                    .onFocusChanged { notesFocused = it.isFocused },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskRow(
    task: Task,
    project: Project?,
    onOpen: () -> Unit,
    onToggleDone: () -> Unit,
    onToggleStar: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val col = getColor(task.color.ifBlank { project?.color ?: "indigo" })
    val done = task.status == "done"
    val priority = getPriorityMeta(task.priority)
    val due = formatDueLabel(task.dueDate)
    val subDone = task.subtasks.count { it.done }
    val rowAlpha by animateFloatAsState(
        targetValue = if (done) 0.72f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "task-row-alpha",
    )
    val titleColor by animateColorAsState(
        targetValue = if (done) Color(0xFF64748B) else Color(0xFFF1F5F9),
        animationSpec = tween(durationMillis = 220),
        label = "task-title-color",
    )

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDrawer,
        border = BorderStroke(1.dp, col.border.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth().alpha(rowAlpha),
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(col.hex)
            )
            TaskCheckbox(
                checked = done,
                color = if (done) getColor("emerald").hex else col.hex,
                onCheckedChange = { onToggleDone() },
                size = 24.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 10.dp, bottom = 10.dp, end = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.emoji.isNotBlank()) {
                        Text(task.emoji, fontSize = 15.sp)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = task.title,
                        color = titleColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!compact) {
                    if (task.notes.isNotBlank()) {
                        val notePreview = remember(task.notes) {
                            val normalized = task.notes.trim().replace(Regex("\\s+"), " ")
                            if (normalized.length > NOTE_PREVIEW_MAX_CHARS) {
                                normalized.take(NOTE_PREVIEW_MAX_CHARS).trimEnd() + "..."
                            } else normalized
                        }
                        Text(
                            text = notePreview,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    FlowRow(
                        modifier = Modifier.padding(top = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (project != null) {
                            MiniChip(
                                text = "${project.emoji} ${project.name}",
                                background = getColor(project.color).soft,
                                foreground = getColor(project.color).text,
                                borderColor = getColor(project.color).border.copy(alpha = 0.6f),
                            )
                        }
                        MiniChip(
                            text = priority.label,
                            background = getColor(priority.colorId).soft,
                            foreground = getColor(priority.colorId).text,
                            borderColor = getColor(priority.colorId).border.copy(alpha = 0.55f),
                            dotColor = getColor(priority.colorId).hex,
                        )
                        if (due != null) {
                            val dueColor = getColor(
                                when (due.tone) {
                                    "overdue" -> "crimson"
                                    "today" -> "solar"
                                    else -> "slate"
                                }
                            )
                            MiniChip(
                                text = due.text,
                                background = dueColor.soft.copy(alpha = if (due.tone == "normal") 0.6f else 0.9f),
                                foreground = dueColor.text,
                                borderColor = dueColor.border.copy(alpha = 0.55f),
                                dotColor = dueColor.hex,
                            )
                        }
                        if (task.subtasks.isNotEmpty()) {
                            MiniChip(
                                text = "$subDone/${task.subtasks.size}",
                                background = Color(0xFF0B0F19),
                                foreground = Color(0xFF94A3B8),
                                borderColor = BorderSlate,
                            )
                        }
                        task.tags.take(3).forEach { tag ->
                            MiniChip(
                                text = "#$tag",
                                background = Color(0xFF0B0F19),
                                foreground = Color(0xFF94A3B8),
                                borderColor = BorderSlate,
                            )
                        }
                        if (task.tags.size > 3) {
                            MiniChip(
                                text = "+${task.tags.size - 3}",
                                background = Color(0xFF0B0F19),
                                foreground = Color(0xFF64748B),
                                borderColor = BorderSlate,
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onToggleStar, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (task.starred) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (task.starred) "Unstar" else "Star",
                    tint = if (task.starred) Color(0xFFFBBF24) else Color(0xFF475569),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun MiniChip(
    text: String,
    background: Color,
    foreground: Color,
    borderColor: Color,
    dotColor: Color? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(text = text, color = foreground, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private const val NOTE_PREVIEW_MAX_CHARS = 90

@Composable
fun CompletedTasksAccordionHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val completedColor = getColor("emerald").hex
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(start = 4.dp, top = 12.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Hide completed tasks" else "Show completed tasks",
            tint = Color(0xFF64748B),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = completedColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, completedColor.copy(alpha = 0.35f)),
        ) {
            Text(
                text = "Completed",
                color = completedColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(text = "$count", color = Color(0xFF64748B), fontSize = 11.sp)
    }
}
