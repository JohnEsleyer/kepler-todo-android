package com.kepler.todo.ui

import androidx.compose.ui.graphics.Color
import com.kepler.todo.data.EmojiGroup
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

fun LocalDate.toIso(): String = format(DateTimeFormatter.ISO_LOCAL_DATE)

fun todayIso(): String = LocalDate.now().toIso()

fun isoOffset(days: Long): String = LocalDate.now().plusDays(days).toIso()

fun parseIso(iso: String): LocalDate? = try {
    if (iso.isBlank()) null else LocalDate.parse(iso)
} catch (_: Exception) {
    null
}

data class DueLabel(
    val text: String,
    val tone: String,
    val dateText: String = text,
    val timeText: String = "",
)

fun parseHourMinute(hhmm: String): Pair<Int, Int> {
    if (!Regex("^\\d{2}:\\d{2}$").matches(hhmm)) return 9 to 0
    val h = hhmm.substring(0, 2).toIntOrNull()?.coerceIn(0, 23) ?: 9
    val m = hhmm.substring(3, 5).toIntOrNull()?.coerceIn(0, 59) ?: 0
    return h to m
}

fun formatTimeLabel(hhmm: String): String {
    if (!Regex("^\\d{2}:\\d{2}$").matches(hhmm)) return ""
    return try {
        val t = LocalTime.parse(hhmm, DateTimeFormatter.ofPattern("HH:mm"))
        t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))
    } catch (_: Exception) {
        ""
    }
}

fun formatDueLabel(iso: String, today: LocalDate = LocalDate.now()): DueLabel? =
    formatDueLabel(iso, "", today)

fun formatDueLabel(iso: String, time: String, today: LocalDate = LocalDate.now()): DueLabel? {
    if (iso.isBlank()) return null
    val date = parseIso(iso) ?: return null
    val diff = ChronoUnit.DAYS.between(today, date)
    val dateText = when (diff) {
        0L -> "Today"
        1L -> "Tomorrow"
        -1L -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    }
    val tone = when {
        diff == 0L -> "today"
        diff < 0L -> "overdue"
        else -> "normal"
    }
    val timeText = formatTimeLabel(time)
    val full = if (timeText.isNotEmpty()) "$dateText · $timeText" else dateText
    return DueLabel(text = full, tone = tone, dateText = dateText, timeText = timeText)
}

fun compareByDueSchedule(a: Task, b: Task): Int {
    val dateCmp = a.dueDate.compareTo(b.dueDate)
    if (dateCmp != 0) return dateCmp
    return compareByDueTime(a, b)
}

fun compareByDueTime(a: Task, b: Task): Int {
    val at = a.dueTime
    val bt = b.dueTime
    if (at.isBlank() && bt.isNotBlank()) return -1
    if (at.isNotBlank() && bt.isBlank()) return 1
    return at.compareTo(bt)
}

// ------------------------------------------------------------ Quick-add parser

data class ParsedQuickAdd(
    val title: String,
    val matchedProject: Project? = null,
    val explicitInbox: Boolean = false,
    val unknownProject: String? = null,
    val tags: List<String> = emptyList(),
    val hasTokens: Boolean = false,
)

private fun normalizeProjectKey(value: String): String =
    value.lowercase().replace(Regex("[\\s_-]+"), "")

fun findMatchingProject(rawName: String, projects: List<Project>): Project? {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    projects.firstOrNull { it.name.trim().lowercase() == lower }?.let { return it }

    val key = normalizeProjectKey(trimmed)
    if (key.isNotEmpty()) {
        val matches = projects.filter { normalizeProjectKey(it.name) == key }
        if (matches.size == 1) return matches.first()
    }
    return null
}

/**
 * Parses leading colon-delimited directives from quick-add input:
 *  - `$Project: Title` -> assigns task to matching project (or `$Inbox:`)
 *  - `#Tag: Title`     -> attaches normalized lowercase tag
 *  - `$ProjectA: #Authentication: Title` -> combines project + tags in any order
 *
 * Parsing stops at the first non-directive segment so colons inside the title
 * (URLs, timestamps, descriptions) are preserved verbatim. Currency prefixes
 * like `$100: coffee budget` are left untouched.
 */
fun parseQuickAddInput(input: String, projects: List<Project>): ParsedQuickAdd {
    var rest = input.trimStart()
    var matchedProject: Project? = null
    var explicitInbox = false
    var unknownProject: String? = null
    val tags = ArrayList<String>()
    val seenTags = HashSet<String>()
    var hasTokens = false

    while (rest.startsWith('$') || rest.startsWith('#')) {
        val colonIdx = rest.indexOf(':')
        if (colonIdx == -1) break

        val marker = rest[0]
        val rawValue = rest.substring(1, colonIdx).trim()
        val after = rest.substring(colonIdx + 1).trimStart()
        if (rawValue.isEmpty()) break

        if (marker == '$') {
            if (matchedProject != null || explicitInbox) break
            val project = findMatchingProject(rawValue, projects)
            if (project != null) {
                matchedProject = project
                hasTokens = true
                rest = after
                continue
            }
            if (rawValue.equals("inbox", ignoreCase = true)) {
                explicitInbox = true
                hasTokens = true
                rest = after
                continue
            }
            if (Regex("[a-zA-Z]").containsMatchIn(rawValue)) {
                unknownProject = rawValue
            }
            break
        }

        val tag = rawValue.lowercase().trimStart('#').replace(Regex("\\s+"), "-")
        if (tag.isEmpty()) break
        if (seenTags.add(tag)) tags.add(tag)
        hasTokens = true
        rest = after
    }

    return ParsedQuickAdd(
        title = rest.trim(),
        matchedProject = matchedProject,
        explicitInbox = explicitInbox,
        unknownProject = unknownProject,
        tags = tags,
        hasTokens = hasTokens,
    )
}

enum class SmartView(val id: String, val label: String) {
    PROJECTS("projects", "Projects"),
    TODAY("today", "Today"),
    CALENDAR("upcoming", "Calendar"),
    INBOX("inbox", "Inbox"),
    STARRED("starred", "Starred"),
    ALL("all", "All Tasks"),
    COMPLETED("completed", "Completed"),
}

fun tasksForView(tasks: List<Task>, activeView: String, today: LocalDate = LocalDate.now()): List<Task> {
    val todayStr = today.toIso()
    return when {
        activeView == SmartView.TODAY.id -> tasks.filter { it.dueDate.isNotBlank() && it.dueDate <= todayStr && it.status != "done" }
        activeView == SmartView.INBOX.id -> tasks.filter { it.projectId == null && it.status != "done" }
        activeView == SmartView.STARRED.id -> tasks.filter { it.starred }
        activeView == SmartView.COMPLETED.id -> tasks.filter { it.status == "done" }.sortedByDescending { it.updatedAt }
        activeView == SmartView.ALL.id -> tasks
        activeView.startsWith("proj:") -> tasks.filter { it.projectId == activeView.removePrefix("proj:") }
        activeView.startsWith("tag:") -> tasks.filter { it.tags.contains(activeView.removePrefix("tag:")) }
        else -> tasks
    }
}

fun completedTasksForView(tasks: List<Task>, activeView: String, today: LocalDate = LocalDate.now()): List<Task> {
    val todayStr = today.toIso()
    return when {
        activeView == SmartView.TODAY.id -> tasks.filter { it.dueDate.isNotBlank() && it.dueDate <= todayStr && it.status == "done" }
        activeView == SmartView.INBOX.id -> tasks.filter { it.projectId == null && it.status == "done" }
        activeView == SmartView.STARRED.id -> tasks.filter { it.starred && it.status == "done" }
        activeView == SmartView.ALL.id -> tasks.filter { it.status == "done" }
        activeView.startsWith("proj:") -> tasks.filter { it.projectId == activeView.removePrefix("proj:") && it.status == "done" }
        activeView.startsWith("tag:") -> tasks.filter { it.tags.contains(activeView.removePrefix("tag:")) && it.status == "done" }
        else -> emptyList()
    }.sortedByDescending { it.updatedAt }
}

fun filterTasks(tasks: List<Task>, query: String, projects: List<Project> = emptyList()): List<Task> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return tasks
    val projectNames = projects.associate { it.id to it.name.lowercase() }
    return tasks.filter { task ->
        task.title.lowercase().contains(q) || task.notes.lowercase().contains(q) ||
            task.tags.any { it.lowercase().contains(q) } ||
            (task.projectId?.let { projectNames[it] }?.contains(q) == true)
    }
}

fun viewTitle(activeView: String, projects: List<Project>, tag: String? = null): String = when {
    activeView == SmartView.PROJECTS.id -> "Projects"
    activeView == SmartView.TODAY.id -> "Today"
    activeView == SmartView.CALENDAR.id -> "Schedule Calendar"
    activeView == SmartView.INBOX.id -> "Inbox"
    activeView == SmartView.STARRED.id -> "Starred"
    activeView == SmartView.ALL.id -> "All Tasks"
    activeView == SmartView.COMPLETED.id -> "Completed"
    activeView.startsWith("proj:") -> projects.firstOrNull { it.id == activeView.removePrefix("proj:") }?.name ?: "Project"
    activeView.startsWith("tag:") -> "#" + activeView.removePrefix("tag:")
    else -> tag ?: "Tasks"
}

fun viewProject(activeView: String, projects: List<Project>): Project? =
    if (activeView.startsWith("proj:")) projects.firstOrNull { it.id == activeView.removePrefix("proj:") } else null

fun filterEmojiGroups(groups: List<EmojiGroup>, query: String): List<EmojiGroup> {
    val q = query.trim().lowercase().trim(':')
    if (q.isEmpty()) return groups
    return groups.mapNotNull { g ->
        val filtered = g.emojis.filter { e ->
            e.name.lowercase().contains(q) || e.name.lowercase().replace(' ', '_').contains(q.replace(' ', '_'))
        }
        if (filtered.isEmpty()) null else g.copy(emojis = filtered)
    }
}

/** Builds a month grid padded with nulls to complete weeks starting on Monday. */
fun monthGrid(month: YearMonth): List<LocalDate?> {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val out = ArrayList<LocalDate?>(42)
    repeat(leading) { out.add(null) }
    for (d in 1..days) out.add(month.atDay(d))
    while (out.size % 7 != 0) out.add(null)
    return out
}

fun monthTitle(month: YearMonth): String =
    "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}"

data class TaskGroup(val key: String, val title: String, val color: Color, val tasks: List<Task>)

fun groupTasks(
    tasks: List<Task>,
    groupBy: String,
    projects: List<Project>,
    today: LocalDate = LocalDate.now(),
): List<TaskGroup> {
    val todayStr = today.toString()
    return when (groupBy) {
        "none" -> if (tasks.isEmpty()) emptyList() else listOf(TaskGroup("none", "Tasks", IndigoAccent, tasks))
        "status" -> STATUS_META.mapNotNull { meta ->
            val list = tasks.filter { it.status == meta.id }
            if (list.isEmpty()) null else TaskGroup("status:${meta.id}", meta.label, getColor(meta.colorId).hex, list)
        }
        "priority" -> PRIORITY_META.mapNotNull { meta ->
            val list = tasks.filter { it.priority == meta.id }
            if (list.isEmpty()) null else TaskGroup("priority:${meta.id}", meta.label, getColor(meta.colorId).hex, list)
        }
        "project" -> {
            val groups = ArrayList<TaskGroup>()
            projects.forEach { p ->
                val list = tasks.filter { it.projectId == p.id }
                if (list.isNotEmpty()) groups.add(TaskGroup("project:${p.id}", "${p.emoji} ${p.name}", getColor(p.color).hex, list))
            }
            val inbox = tasks.filter { it.projectId == null }
            if (inbox.isNotEmpty()) groups.add(TaskGroup("project:inbox", "Inbox", getColor("slate").hex, inbox))
            groups
        }
        "due" -> {
            val buckets = listOf(
                Triple("overdue", "Overdue", getColor("crimson").hex) to tasks.filter { it.dueDate.isNotBlank() && it.dueDate < todayStr }.sortedWith(::compareByDueSchedule),
                Triple("today", "Today", getColor("solar").hex) to tasks.filter { it.dueDate == todayStr }.sortedWith(::compareByDueSchedule),
                Triple("tomorrow", "Tomorrow", getColor("celestial").hex) to tasks.filter { it.dueDate == today.plusDays(1).toString() }.sortedWith(::compareByDueSchedule),
                Triple("upcoming", "Upcoming", getColor("indigo").hex) to tasks.filter { it.dueDate > today.plusDays(1).toString() }.sortedWith(::compareByDueSchedule),
                Triple("none", "No due date", getColor("slate").hex) to tasks.filter { it.dueDate.isBlank() },
            )
            buckets.mapNotNull { (meta, list) ->
                if (list.isEmpty()) null else TaskGroup("due:${meta.first}", meta.second, meta.third, list)
            }
        }
        else -> if (tasks.isEmpty()) emptyList() else listOf(TaskGroup("all", "Tasks", IndigoAccent, tasks))
    }
}
