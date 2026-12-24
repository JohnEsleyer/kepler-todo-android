package com.kepler.todo.ui

import com.kepler.todo.data.EmojiEntry
import com.kepler.todo.data.EmojiGroup
import com.kepler.todo.data.Project
import com.kepler.todo.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FormattersTest {
    private val today: LocalDate = LocalDate.of(2026, 3, 18)

    private fun task(
        id: String,
        title: String = "Task $id",
        projectId: String? = null,
        status: String = "todo",
        priority: String = "medium",
        due: String = "",
        dueTime: String = "",
        starred: Boolean = false,
        tags: List<String> = emptyList(),
        emoji: String = "",
    ) = Task(
        id = id,
        projectId = projectId,
        title = title,
        notes = "",
        emoji = emoji,
        color = "",
        status = status,
        priority = priority,
        dueDate = due,
        dueTime = dueTime,
        starred = starred,
        tags = tags,
        position = 0,
        createdAt = 0L,
        updatedAt = 0L,
        subtasks = emptyList(),
    )

    private fun project(
        id: String,
        name: String = "Project $id",
        emoji: String = "🚀",
        pinned: Boolean = false,
    ) = Project(
        id = id,
        name = name,
        description = "",
        emoji = emoji,
        color = "indigo",
        isPinned = pinned,
        position = 0,
        createdAt = 0L,
        updatedAt = 0L,
    )

    // ------------------------------------------------------------ Due labels

    @Test
    fun formatDueLabel_blankAndInvalidReturnNull() {
        assertNull(formatDueLabel("", today))
        assertNull(formatDueLabel("not-a-date", today))
    }

    @Test
    fun formatDueLabel_relativeDays() {
        assertEquals(DueLabel("Today", "today"), formatDueLabel("2026-03-18", today))
        assertEquals(DueLabel("Tomorrow", "normal"), formatDueLabel("2026-03-19", today))
        assertEquals(DueLabel("Yesterday", "overdue"), formatDueLabel("2026-03-17", today))
    }

    @Test
    fun formatDueLabel_absoluteDatesAndOverdueTone() {
        val overdue = formatDueLabel("2026-03-10", today)
        assertNotNull(overdue)
        assertEquals("overdue", overdue!!.tone)
        assertTrue(overdue.text.contains("10"))

        val upcoming = formatDueLabel("2026-03-25", today)
        assertNotNull(upcoming)
        assertEquals("normal", upcoming!!.tone)
        assertTrue(upcoming.text.contains("25"))
    }

    // ------------------------------------------------------------- Smart views

    @Test
    fun tasksForView_todayIncludesOverdueAndDueTodayButNotDoneOrFuture() {
        val tasks = listOf(
            task("overdue", due = "2026-03-10"),
            task("today", due = "2026-03-18"),
            task("future", due = "2026-03-19"),
            task("done", due = "2026-03-18", status = "done"),
            task("nodate"),
        )
        val ids = tasksForView(tasks, SmartView.TODAY.id, today).map { it.id }
        assertEquals(listOf("overdue", "today"), ids)
    }

    @Test
    fun tasksForView_inboxOnlyUnassignedOpenTasks() {
        val tasks = listOf(
            task("inbox", projectId = null),
            task("assigned", projectId = "p1"),
            task("doneInbox", projectId = null, status = "done"),
        )
        assertEquals(listOf("inbox"), tasksForView(tasks, SmartView.INBOX.id, today).map { it.id })
    }

    @Test
    fun tasksForView_starredCompletedAll() {
        val tasks = listOf(
            task("a", starred = true),
            task("b", status = "done"),
            task("c", status = "in_progress", starred = true),
            task("d"),
        )
        assertEquals(listOf("a", "c"), tasksForView(tasks, SmartView.STARRED.id, today).map { it.id })
        assertEquals(listOf("b"), tasksForView(tasks, SmartView.COMPLETED.id, today).map { it.id })
        assertEquals(listOf("a", "b", "c", "d"), tasksForView(tasks, SmartView.ALL.id, today).map { it.id })
    }

    @Test
    fun tasksForView_projectAndTagFilters() {
        val tasks = listOf(
            task("p1a", projectId = "p1"),
            task("p2a", projectId = "p2"),
            task("tagged", projectId = "p1", tags = listOf("sync", "ux")),
        )
        assertEquals(listOf("p1a", "tagged"), tasksForView(tasks, "proj:p1", today).map { it.id })
        assertEquals(listOf("tagged"), tasksForView(tasks, "tag:sync", today).map { it.id })
        assertTrue(tasksForView(tasks, "tag:missing", today).isEmpty())
    }

    @Test
    fun filterTasks_matchesProjectNamesAndIsCaseInsensitive() {
        val projects = listOf(project("p1", name = "Kepler Notes"))
        val tasks = listOf(task("a", projectId = "p1"), task("b", tags = listOf("lan")))
        assertEquals(listOf("a"), filterTasks(tasks, "kepler", projects).map { it.id })
        assertEquals(listOf("b"), filterTasks(tasks, "LAN", projects).map { it.id })
        assertEquals(2, filterTasks(tasks, "  ", projects).size)
    }

    @Test
    fun tasksForView_completedSortedByUpdatedAtDescending() {
        val tasks = listOf(
            task("old", status = "done").copy(updatedAt = 100L),
            task("new", status = "done").copy(updatedAt = 500L),
            task("mid", status = "done").copy(updatedAt = 300L),
        )
        assertEquals(listOf("new", "mid", "old"), tasksForView(tasks, SmartView.COMPLETED.id, today).map { it.id })
    }

    // -------------------------------------------------------------- View title

    @Test
    fun viewTitle_smartProjectAndTagViews() {
        val projects = listOf(project("p1", name = "Kepler Notes"), project("p2"))
        assertEquals("Projects", viewTitle(SmartView.PROJECTS.id, projects))
        assertEquals("Today", viewTitle(SmartView.TODAY.id, projects))
        assertEquals("Inbox", viewTitle(SmartView.INBOX.id, projects))
        assertEquals("Kepler Notes", viewTitle("proj:p1", projects))
        assertEquals("Project", viewTitle("proj:unknown", projects))
        assertEquals("#sync", viewTitle("tag:sync", projects))
        assertEquals("Kepler Notes", viewProject("proj:p1", projects)?.name)
        assertNull(viewProject(SmartView.ALL.id, projects))
    }

    // -------------------------------------------------------------- Emoji data

    private val emojiGroups = listOf(
        EmojiGroup(
            name = "Smileys & Emotion", slug = "smileys_emotion",
            emojis = listOf(
                EmojiEntry("😀", "grinning face"),
                EmojiEntry("😂", "face with tears of joy"),
            ),
        ),
        EmojiGroup(
            name = "Food & Drink", slug = "food_drink",
            emojis = listOf(
                EmojiEntry("☕", "hot beverage"),
                EmojiEntry("🍕", "pizza"),
            ),
        ),
    )

    @Test
    fun filterEmojiGroups_blankQueryReturnsEverything() {
        assertEquals(emojiGroups, filterEmojiGroups(emojiGroups, "   "))
    }

    @Test
    fun filterEmojiGroups_matchesNamesCaseInsensitivelyAndDropsEmptyGroups() {
        val result = filterEmojiGroups(emojiGroups, "PIZZA")
        assertEquals(1, result.size)
        assertEquals("food_drink", result[0].slug)
        assertEquals(listOf("🍕"), result[0].emojis.map { it.emoji })

        val face = filterEmojiGroups(emojiGroups, "face")
        assertEquals(1, face.size)
        assertEquals(2, face[0].emojis.size)
    }

    @Test
    fun filterEmojiGroups_normalizesSpacesUnderscoresAndColons() {
        val result = filterEmojiGroups(emojiGroups, " :hot_beverage: ")
        assertEquals(1, result.size)
        assertEquals(listOf("☕"), result[0].emojis.map { it.emoji })
    }

    // ------------------------------------------------------------- Calendar grid

    @Test
    fun monthGrid_startsOnMondayAndPadsToFullWeeks() {
        // 1 March 2026 is a Sunday -> six leading blanks (Mon..Sat).
        val march = monthGrid(YearMonth.of(2026, 3))
        assertEquals(0, march.size % 7)
        assertEquals(6, march.takeWhile { it == null }.size)
        assertEquals(LocalDate.of(2026, 3, 1), march[6])
        assertEquals(31, march.count { it != null })
        assertEquals(LocalDate.of(2026, 3, 31), march.last { it != null })

        // February 2024 (leap year) starts on a Thursday -> three leading blanks.
        val feb = monthGrid(YearMonth.of(2024, 2))
        assertEquals(0, feb.size % 7)
        assertEquals(3, feb.takeWhile { it == null }.size)
        assertEquals(29, feb.count { it != null })

        // A month starting on Monday has no leading blanks.
        val june = monthGrid(YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 6, 1), june.first())
        assertEquals(0, june.size % 7)
    }

    @Test
    fun monthTitle_containsMonthAndYear() {
        val title = monthTitle(YearMonth.of(2026, 3))
        assertTrue(title.contains("2026"))
        assertTrue(title.isNotBlank())
    }

    // ------------------------------------------------------------------ Grouping

    @Test
    fun groupTasks_byStatus_keepsCanonicalOrderAndSkipsEmptyGroups() {
        val tasks = listOf(
            task("1", status = "done"),
            task("2", status = "todo"),
            task("3", status = "in_progress"),
            task("4", status = "todo"),
        )
        val groups = groupTasks(tasks, "status", emptyList(), today)
        assertEquals(listOf("status:todo", "status:in_progress", "status:done"), groups.map { it.key })
        assertEquals(listOf("2", "4"), groups[0].tasks.map { it.id })
    }

    @Test
    fun groupTasks_byPriority_keepsCanonicalOrder() {
        val tasks = listOf(
            task("low", priority = "low"),
            task("urgent", priority = "urgent"),
            task("medium", priority = "medium"),
        )
        val groups = groupTasks(tasks, "priority", emptyList(), today)
        assertEquals(listOf("priority:urgent", "priority:medium", "priority:low"), groups.map { it.key })
    }

    @Test
    fun groupTasks_byProject_ordersProjectsThenInbox() {
        val projects = listOf(project("p1", name = "One", emoji = "🪐"), project("p2", name = "Two"))
        val tasks = listOf(
            task("inbox"),
            task("b", projectId = "p2"),
            task("a", projectId = "p1"),
        )
        val groups = groupTasks(tasks, "project", projects, today)
        assertEquals(listOf("project:p1", "project:p2", "project:inbox"), groups.map { it.key })
        assertEquals("🪐 One", groups[0].title)
        assertEquals(listOf("inbox"), groups.last().tasks.map { it.id })
    }

    @Test
    fun groupTasks_byDue_bucketsRelativeToToday() {
        val tasks = listOf(
            task("overdue", due = "2026-03-10"),
            task("today", due = "2026-03-18"),
            task("tomorrow", due = "2026-03-19"),
            task("upcoming", due = "2026-03-25"),
            task("none"),
        )
        val groups = groupTasks(tasks, "due", emptyList(), today)
        assertEquals(
            listOf("due:overdue", "due:today", "due:tomorrow", "due:upcoming", "due:none"),
            groups.map { it.key },
        )
        assertEquals(listOf("none"), groups.last().tasks.map { it.id })
    }

    @Test
    fun groupTasks_noneAndEmptyInput() {
        assertTrue(groupTasks(emptyList(), "status", emptyList(), today).isEmpty())
        val tasks = listOf(task("a"), task("b"))
        val groups = groupTasks(tasks, "none", emptyList(), today)
        assertEquals(1, groups.size)
        assertEquals("none", groups[0].key)
        assertEquals(2, groups[0].tasks.size)
    }

    // ------------------------------------------------------------- Time & sort

    @Test
    fun formatTimeLabel_andDueLabelWithTime() {
        assertEquals("", formatTimeLabel(""))
        assertEquals("", formatTimeLabel("invalid"))
        val t = formatTimeLabel("14:30")
        assertTrue(t.isNotBlank())

        val timed = formatDueLabel("2026-03-18", "14:30", today)
        assertNotNull(timed)
        assertEquals("Today", timed!!.dateText)
        assertEquals("today", timed.tone)
        assertEquals(t, timed.timeText)
        assertEquals("Today · $t", timed.text)

        val wholeDay = formatDueLabel("2026-03-18", "", today)
        assertEquals(DueLabel("Today", "today"), wholeDay)
    }

    @Test
    fun groupTasks_byDue_sortsWholeDayFirstThenChronologically() {
        val tasks = listOf(
            task("late", due = "2026-03-18", dueTime = "18:00"),
            task("early", due = "2026-03-18", dueTime = "09:00"),
            task("allDay", due = "2026-03-18", dueTime = ""),
        )
        val groups = groupTasks(tasks, "due", emptyList(), today)
        assertEquals(listOf("allDay", "early", "late"), groups.first().tasks.map { it.id })
    }

    // ------------------------------------------------------- Quick-add parsing

    @Test
    fun parseQuickAddInput_projectTagsCombinedAndNormalized() {
        val projects = listOf(
            project("p1", name = "Project A"),
            project("p2", name = "Kepler Notes"),
        )

        val simple = parseQuickAddInput("\$ProjectA: Ship release", projects)
        assertEquals("p1", simple.matchedProject?.id)
        assertEquals("Ship release", simple.title)
        assertTrue(simple.tags.isEmpty())

        val combined = parseQuickAddInput("\$ProjectA: #Authentication: Fix login: https://example.com", projects)
        assertEquals("p1", combined.matchedProject?.id)
        assertEquals(listOf("authentication"), combined.tags)
        assertEquals("Fix login: https://example.com", combined.title)

        val reversed = parseQuickAddInput("#Auth: #Security: \$kepler-notes: Audit sync", projects)
        assertEquals("p2", reversed.matchedProject?.id)
        assertEquals(listOf("auth", "security"), reversed.tags)
        assertEquals("Audit sync", reversed.title)

        val inbox = parseQuickAddInput("\$Inbox: Quick note", projects)
        assertTrue(inbox.explicitInbox)
        assertNull(inbox.matchedProject)
        assertEquals("Quick note", inbox.title)

        val currency = parseQuickAddInput("\$100: Coffee budget", projects)
        assertNull(currency.matchedProject)
        assertNull(currency.unknownProject)
        assertEquals("\$100: Coffee budget", currency.title)

        val unknown = parseQuickAddInput("\$Missing: Buy milk", projects)
        assertNull(unknown.matchedProject)
        assertEquals("Missing", unknown.unknownProject)
        assertEquals("\$Missing: Buy milk", unknown.title)

        val emptyTitle = parseQuickAddInput("\$ProjectA:   ", projects)
        assertEquals("p1", emptyTitle.matchedProject?.id)
        assertEquals("", emptyTitle.title)
    }

    // ---------------------------------------------------------------- ISO utils

    @Test
    fun isoHelpers_roundTripAndOffsets() {
        val now = LocalDate.now()
        assertEquals(now.toIso(), isoOffset(0))
        assertEquals(now.plusDays(1).toIso(), isoOffset(1))
        assertEquals(now.minusDays(1).toIso(), isoOffset(-1))
        assertEquals(now, parseIso(now.toIso()))
        assertNull(parseIso(""))
        assertNull(parseIso("18/03/2026"))
    }
}
