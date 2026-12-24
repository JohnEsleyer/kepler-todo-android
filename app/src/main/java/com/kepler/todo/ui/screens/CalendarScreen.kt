package com.kepler.todo.ui.screens

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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
import com.kepler.todo.ui.SpaceBlack
import com.kepler.todo.ui.SurfaceField
import com.kepler.todo.ui.compareByDueTime
import com.kepler.todo.ui.formatDueLabel
import com.kepler.todo.ui.formatTimeLabel
import com.kepler.todo.ui.getColor
import com.kepler.todo.ui.getPriorityMeta
import com.kepler.todo.ui.getStatusMeta
import com.kepler.todo.ui.monthGrid
import com.kepler.todo.ui.monthTitle
import com.kepler.todo.ui.parseHourMinute
import com.kepler.todo.ui.parseIso
import com.kepler.todo.ui.toIso
import com.kepler.todo.ui.todayIso
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val AgendaSheetSurface = Color(0xFF070C18)

private val TIME_PRESETS = listOf(
    "9 AM" to "09:00",
    "12 PM" to "12:00",
    "3 PM" to "15:00",
    "6 PM" to "18:00",
    "9 PM" to "21:00",
)

@Composable
fun CalendarScreen(
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    tasks: List<Task>,
    projects: List<Project>,
    onOpenTask: (String) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleStar: (Task) -> Unit,
    onDeleteTask: (String) -> Unit = {},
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
        onDeleteTask = onDeleteTask,
        interactive = true,
        modifier = modifier,
    )
}

@Composable
fun CalendarPickerDialog(
    title: String,
    initialDate: String,
    initialTime: String = "",
    tasks: List<Task>,
    projects: List<Project>,
    onPicked: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var draftDate by remember(initialDate) { mutableStateOf(initialDate) }
    var draftTime by remember(initialDate, initialTime) { mutableStateOf(initialTime) }
    val draftSummary = formatDueLabel(draftDate, draftTime)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = SpaceBlack,
        ) {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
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
                    selectedDate = draftDate,
                    onSelectDate = { iso -> draftDate = iso },
                    tasks = tasks,
                    projects = projects,
                    onOpenTask = {},
                    onToggleTaskDone = {},
                    onToggleStar = {},
                    onDeleteTask = {},
                    interactive = false,
                    modifier = Modifier.weight(1f),
                )

                // Time-of-day selector + save bar
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E293B)))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AgendaSheetSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFF818CF8), modifier = Modifier.size(16.dp))
                        Text("TIME", color = Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Surface(
                            onClick = { draftTime = "" },
                            shape = RoundedCornerShape(999.dp),
                            color = if (draftTime.isBlank()) IndigoAccent.copy(alpha = 0.24f) else SurfaceField,
                            border = BorderStroke(1.dp, if (draftTime.isBlank()) IndigoAccent.copy(alpha = 0.65f) else BorderSlate),
                        ) {
                            Text(
                                text = "Whole day",
                                color = if (draftTime.isBlank()) Color(0xFFE0E7FF) else Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                        Surface(
                            onClick = {
                                val (h, m) = parseHourMinute(draftTime.ifBlank { "09:00" })
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        draftTime = "%02d:%02d".format(hour, minute)
                                        if (draftDate.isBlank()) draftDate = todayIso()
                                    },
                                    h,
                                    m,
                                    DateFormat.is24HourFormat(context),
                                ).show()
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = if (draftTime.isNotBlank()) IndigoAccent.copy(alpha = 0.20f) else SurfaceField,
                            border = BorderStroke(1.dp, if (draftTime.isNotBlank()) IndigoAccent.copy(alpha = 0.65f) else BorderSlate),
                        ) {
                            Text(
                                text = formatTimeLabel(draftTime).ifBlank { "Pick time..." },
                                color = if (draftTime.isNotBlank()) Color(0xFFE0E7FF) else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TIME_PRESETS.forEach { (label, value) ->
                            val active = draftTime == value
                            Surface(
                                onClick = {
                                    draftTime = value
                                    if (draftDate.isBlank()) draftDate = todayIso()
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) IndigoAccent.copy(alpha = 0.22f) else SurfaceField,
                                border = BorderStroke(1.dp, if (active) IndigoAccent.copy(alpha = 0.55f) else BorderSlate),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color(0xFFC7D2FE) else Color(0xFF94A3B8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (draftSummary != null) {
                                "${draftSummary.dateText} · ${draftSummary.timeText.ifBlank { "Whole day" }}"
                            } else "No due date",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = { onPicked("", "") },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1E293B),
                            border = BorderStroke(1.dp, BorderSlate),
                        ) {
                            Text(
                                text = "Clear",
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                val cleanTime = if (draftDate.isBlank()) "" else draftTime
                                onPicked(draftDate, cleanTime)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = IndigoAccent,
                        ) {
                            Text(
                                text = "Save Schedule",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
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
    onDeleteTask: (String) -> Unit = {},
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val selectedLocal = parseIso(selectedDate) ?: today
    var displayMonth by remember { mutableStateOf(YearMonth.from(selectedLocal)) }
    val listState = rememberLazyListState()

    // Follow externally selected dates (today button, picker result) to their month
    // and reset the agenda scroll position to the top.
    LaunchedEffect(selectedDate) {
        parseIso(selectedDate)?.let { picked ->
            val month = YearMonth.from(picked)
            if (month != displayMonth) displayMonth = month
        }
        listState.scrollToItem(0)
    }

    val isListScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val scrollShadowAlpha by animateFloatAsState(
        targetValue = if (isListScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "calendar-scroll-shadow",
    )

    val grid = remember(displayMonth) { monthGrid(displayMonth) }
    val tasksByDay = remember(tasks) {
        tasks.filter { it.dueDate.isNotBlank() }
            .groupBy { it.dueDate }
            .mapValues { (_, list) -> list.sortedWith(::compareByDueTime) }
    }
    val selectedTasks = tasksByDay[selectedDate].orEmpty()
    val activeSelectedTasks = selectedTasks.filter { it.status != "done" }
    val completedSelectedTasks = selectedTasks.filter { it.status == "done" }
    var completedExpanded by rememberSaveable(selectedDate) { mutableStateOf(false) }
    var listExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SpaceBlack),
    ) {
        // --------------------------------------------- Pinned Calendar Section
        AnimatedVisibility(
            visible = !listExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SpaceBlack)
                .padding(bottom = 10.dp),
        ) {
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
                                    .aspectRatio(0.95f)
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
        }
        }

        // ------------------------------ Elevated Scrollable Agenda Panel (below)
        val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        val dueLabel = formatDueLabel(selectedDate, today)
        val primaryDayTitle = when (dueLabel?.text) {
            "Today", "Tomorrow", "Yesterday" -> dueLabel.text
            else -> selectedLocal.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        }
        val formattedFullDate = remember(selectedLocal) {
            selectedLocal.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()))
        }
        val countSummary = buildString {
            if (interactive && completedSelectedTasks.isNotEmpty()) {
                append("${activeSelectedTasks.size} active")
                append(" · ")
                append("${completedSelectedTasks.size} done")
            } else {
                append("${selectedTasks.size} task${if (selectedTasks.size == 1) "" else "s"}")
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(sheetShape)
                .background(AgendaSheetSurface)
                .drawBehind {
                    // Crisp top-only rounded seam separating the pinned calendar from the scrollable list.
                    val r = 24.dp.toPx()
                    val stroke = 1.2.dp.toPx()
                    val half = stroke / 2f
                    val path = Path().apply {
                        moveTo(0f, r)
                        quadraticBezierTo(0f, half, r, half)
                        lineTo(size.width - r, half)
                        quadraticBezierTo(size.width, half, size.width, r)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(
                            0f to Color(0xFF1E293B),
                            0.5f to IndigoAccent.copy(alpha = 0.65f),
                            1f to Color(0xFF1E293B),
                        ),
                        style = Stroke(width = stroke),
                    )
                },
        ) {
            // Subtle handle bar indicating the independent scrollable agenda region.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = interactive) { listExpanded = !listExpanded }
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (listExpanded) IndigoAccent.copy(alpha = 0.8f) else Color(0xFF334155))
                )
            }

            // Pinned agenda header row.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val badgeAccent = when (dueLabel?.tone) {
                    "today" -> getColor("solar")
                    "overdue" -> getColor("crimson")
                    else -> getColor("indigo")
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeAccent.soft)
                        .border(1.dp, badgeAccent.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = selectedLocal.dayOfMonth.toString(),
                        color = badgeAccent.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryDayTitle,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formattedFullDate,
                        color = Color(0xFF64748B),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceField,
                    border = BorderStroke(1.dp, BorderSlate),
                ) {
                    Text(
                        text = countSummary,
                        color = Color(0xFF94A3B8),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (interactive) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { listExpanded = !listExpanded },
                        shape = RoundedCornerShape(999.dp),
                        color = if (listExpanded) IndigoAccent.copy(alpha = 0.22f) else SurfaceField,
                        border = BorderStroke(1.dp, if (listExpanded) IndigoAccent.copy(alpha = 0.6f) else BorderSlate),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (listExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                contentDescription = if (listExpanded) "Show calendar" else "Expand list",
                                tint = if (listExpanded) Color(0xFFC7D2FE) else Color(0xFF94A3B8),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = if (listExpanded) "Calendar" else "Expand",
                                color = if (listExpanded) Color(0xFFC7D2FE) else Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Hairline divider that sharpens once the agenda list starts scrolling.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Color(0xFF1E293B).copy(alpha = 0.55f + 0.45f * scrollShadowAlpha)
                    )
            )

            // Independently scrollable agenda list with top scroll-depth shadow.
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (selectedTasks.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceField)
                                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Text(
                            text = "No tasks due on this day",
                            color = Color(0xFFCBD5E1),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        Text(
                            text = "Tap another date above to check its schedule.",
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                } else if (interactive) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(activeSelectedTasks, key = { it.id }) { task ->
                            TaskRow(
                                task = task,
                                project = projects.firstOrNull { it.id == task.projectId },
                                onOpen = { onOpenTask(task.id) },
                                onToggleDone = { onToggleTaskDone(task.id) },
                                onToggleStar = { onToggleStar(task) },
                                onDelete = { onDeleteTask(task.id) },
                                modifier = Modifier.animateItem(),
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
                                        onDelete = { onDeleteTask(task.id) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(selectedTasks, key = { it.id }) { task ->
                            val col = getColor(task.color.ifBlank { projects.firstOrNull { it.id == task.projectId }?.color ?: "indigo" })
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SurfaceField,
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
                                            text = buildString {
                                                val timeText = formatTimeLabel(task.dueTime)
                                                if (timeText.isNotEmpty()) {
                                                    append(timeText)
                                                    append(" · ")
                                                }
                                                append(getStatusMeta(task.status).label)
                                                append(" · ")
                                                append(getPriorityMeta(task.priority).label)
                                                append(" priority")
                                            },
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

                // Soft top scroll shadow reinforcing that content scrolls underneath the pinned header.
                if (scrollShadowAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.45f * scrollShadowAlpha),
                                    1f to Color.Transparent,
                                )
                            )
                    )
                }
            }
        }
    }
}
