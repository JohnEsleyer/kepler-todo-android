package com.kepler.todo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import com.kepler.todo.ui.BorderSlate
import com.kepler.todo.ui.IndigoAccent
import com.kepler.todo.ui.SurfaceDrawer
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.formatDueLabel
import com.kepler.todo.ui.getColor
import com.kepler.todo.ui.getPriorityMeta
import com.kepler.todo.ui.getStatusMeta
import com.kepler.todo.ui.monthGrid
import com.kepler.todo.ui.monthTitle
import com.kepler.todo.ui.parseIso
import com.kepler.todo.ui.toIso
import com.kepler.todo.ui.todayIso
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    tasks: List<Task>,
    projects: List<Project>,
    onOpenTask: (String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleStar: (Task) -> Unit,
    modifier: Modifier = Modifier,
) {
    CalendarContent(
        selectedDate = selectedDate,
        onSelectDate = onSelectDate,
        tasks = tasks,
        projects = projects,
        onOpenTask = onOpenTask,
        onToggleTaskDone = onToggleTaskDone,
        onToggleStar = onToggleStar,
        interactive = true,
        modifier = modifier,
    )
}

@Composable
fun CalendarPickerDialog(
    title: String,
    initialDate: String,
    tasks: List<Task>,
    projects: List<Project>,
    onPicked: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF030712),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close calendar", tint = Color(0xFF94A3B8))
                    }
                }
                CalendarContent(
                    selectedDate = initialDate,
                    onSelectDate = { iso -> onPicked(iso) },
                    tasks = tasks,
                    projects = projects,
                    onOpenTask = {},
                    onToggleTaskDone = {},
                    onToggleStar = {},
                    interactive = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun CalendarContent(
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    tasks: List<Task>,
    projects: List<Project>,
    onOpenTask: (String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleStar: (Task) -> Unit,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val selectedLocal = parseIso(selectedDate) ?: today
    var displayMonth by remember { mutableStateOf(YearMonth.from(selectedLocal)) }
    // Follow externally selected dates (today button, picker result) to their month.
    LaunchedEffect(selectedDate) {
        parseIso(selectedDate)?.let { picked ->
            val month = YearMonth.from(picked)
            if (month != displayMonth) displayMonth = month
        }
    }
    val grid = remember(displayMonth) { monthGrid(displayMonth) }
    val tasksByDay = remember(tasks) {
        tasks.filter { it.dueDate.isNotBlank() }.groupBy { it.dueDate }
    }
    val selectedTasks = tasksByDay[selectedDate].orEmpty()
    val activeSelectedTasks = selectedTasks.filter { it.status != "done" }
    val completedSelectedTasks = selectedTasks.filter { it.status == "done" }
    var completedExpanded by rememberSaveable(selectedDate) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Month header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { displayMonth = displayMonth.minusMonths(1) }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month", tint = Color(0xFFCBD5E1))
            }
            Text(
                text = monthTitle(displayMonth),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = {
                    displayMonth = YearMonth.from(today)
                    onSelectDate(today.toIso())
                },
                shape = RoundedCornerShape(9.dp),
                color = IndigoAccent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, IndigoAccent.copy(alpha = 0.4f)),
            ) {
                Text(
                    "Today",
                    color = Color(0xFFC7D2FE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
            IconButton(onClick = { displayMonth = displayMonth.plusMonths(1) }) {
                Icon(Icons.Filled.ChevronRight, contentDescription = "Next month", tint = Color(0xFFCBD5E1))
            }
        }

        // Weekday headers (Monday first)
        val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            weekdays.forEach { day ->
                Text(
                    text = day,
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                )
            }
        }

        // Month grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        ) {
            grid.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.92f)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (date != null) {
                                val iso = date.toIso()
                                val isSelected = iso == selectedDate
                                val isToday = date == today
                                val dayTasks = tasksByDay[iso].orEmpty()
                                val shape = RoundedCornerShape(11.dp)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(shape)
                                        .background(
                                            when {
                                                isSelected -> IndigoAccent.copy(alpha = 0.28f)
                                                isToday -> IndigoAccent.copy(alpha = 0.10f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (isSelected) Modifier.border(1.dp, IndigoAccent, shape)
                                            else if (isToday) Modifier.border(1.dp, IndigoAccent.copy(alpha = 0.35f), shape)
                                            else Modifier
                                        )
                                        .clickable { onSelectDate(iso) },
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        color = when {
                                            isSelected -> Color.White
                                            isToday -> Color(0xFFC7D2FE)
                                            else -> Color(0xFFCBD5E1)
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (dayTasks.isNotEmpty()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.padding(top = 2.dp),
                                        ) {
                                            dayTasks.take(3).forEach { t ->
                                                val p = projects.firstOrNull { it.id == t.projectId }
                                                val dotColor = getColor(t.color.ifBlank { p?.color ?: "indigo" }).hex
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(if (t.status == "done") Color(0xFF475569) else dotColor)
                                                )
                                            }
                                            if (dayTasks.size > 3) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF64748B))
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day's tasks
        val selectedLabel = formatDueLabel(selectedDate, today)?.text?.let { "$it · $selectedDate" } ?: selectedDate
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = selectedLabel,
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${selectedTasks.size} task${if (selectedTasks.size == 1) "" else "s"}",
                color = Color(0xFF64748B),
                fontSize = 11.sp,
            )
        }

        if (selectedTasks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text("No tasks due on this day.", color = Color(0xFF64748B), fontSize = 12.sp)
            }
        } else if (interactive) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(activeSelectedTasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        project = projects.firstOrNull { it.id == task.projectId },
                        onOpen = { onOpenTask(task.id) },
                        onToggleDone = { onToggleTaskDone(task.id) },
                        onToggleStar = { onToggleStar(task) },
                    )
                }
                if (completedSelectedTasks.isNotEmpty()) {
                    item(key = "cal-completed-accordion-$selectedDate") {
                        CompletedTasksAccordionHeader(
                            count = completedSelectedTasks.size,
                            expanded = completedExpanded,
                            onToggle = { completedExpanded = !completedExpanded },
                        )
                    }
                    if (completedExpanded) {
                        items(completedSelectedTasks, key = { "cal-done-${it.id}" }) { task ->
                            TaskRow(
                                task = task,
                                project = projects.firstOrNull { it.id == task.projectId },
                                onOpen = { onOpenTask(task.id) },
                                onToggleDone = { onToggleTaskDone(task.id) },
                                onToggleStar = { onToggleStar(task) },
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(selectedTasks, key = { it.id }) { task ->
                    val col = getColor(task.color.ifBlank { projects.firstOrNull { it.id == task.projectId }?.color ?: "indigo" })
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceDrawer,
                        border = BorderStroke(1.dp, col.border.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(col.hex)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (task.emoji.isNotBlank()) task.emoji + " " else "") + task.title,
                                    color = Color(0xFFF1F5F9),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${getStatusMeta(task.status).label} · ${getPriorityMeta(task.priority).label} priority",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
