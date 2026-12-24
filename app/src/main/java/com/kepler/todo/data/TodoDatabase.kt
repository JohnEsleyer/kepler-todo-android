package com.kepler.todo.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Direct SQLite storage that is byte-for-byte schema compatible with the
 * desktop Kepler Todo app (kepler_todo.db). Using SQLiteDatabase directly
 * (rather than an ORM) keeps the on-disk contract reviewable and makes LAN
 * snapshot replacement straightforward.
 */
class TodoDatabase(private val context: Context) {
    private val lock = Any()
    private val dbFile = File(context.filesDir, DB_FILE_NAME)
    private var db: SQLiteDatabase? = null
    private val random = SecureRandom()

    val path: String get() = dbFile.absolutePath

    init {
        synchronized(lock) { openLocked() }
    }

    private fun openLocked() {
        if (db != null) return
        dbFile.parentFile?.mkdirs()
        val opened = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.OPEN_READWRITE
        )
        db = opened
        try {
            opened.setForeignKeyConstraintsEnabled(true)
            opened.enableWriteAheadLogging()
            opened.rawQuery("PRAGMA busy_timeout = 5000;", null).use { it.moveToFirst() }
            migrateLocked(opened)
            seedIfEmptyLocked(opened)
        } catch (e: Exception) {
            opened.close()
            db = null
            throw e
        }
    }

    private fun migrateLocked(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings (
                key   TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS projects (
                id          TEXT PRIMARY KEY,
                name        TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                emoji       TEXT NOT NULL DEFAULT '🚀',
                color       TEXT NOT NULL DEFAULT 'indigo',
                is_pinned   INTEGER NOT NULL DEFAULT 0,
                position    INTEGER NOT NULL DEFAULT 0,
                created_at  INTEGER NOT NULL,
                updated_at  INTEGER NOT NULL
            );
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tasks (
                id          TEXT PRIMARY KEY,
                project_id  TEXT REFERENCES projects(id) ON DELETE SET NULL,
                title       TEXT NOT NULL,
                notes       TEXT NOT NULL DEFAULT '',
                emoji       TEXT NOT NULL DEFAULT '',
                color       TEXT NOT NULL DEFAULT '',
                status      TEXT NOT NULL DEFAULT 'todo',
                priority    TEXT NOT NULL DEFAULT 'medium',
                due_date    TEXT NOT NULL DEFAULT '',
                due_time    TEXT NOT NULL DEFAULT '',
                starred     INTEGER NOT NULL DEFAULT 0,
                tags_json   TEXT NOT NULL DEFAULT '[]',
                position    INTEGER NOT NULL DEFAULT 0,
                created_at  INTEGER NOT NULL,
                updated_at  INTEGER NOT NULL
            );
            """.trimIndent()
        )
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS subtasks (
                id        TEXT PRIMARY KEY,
                task_id   TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
                title     TEXT NOT NULL,
                done      INTEGER NOT NULL DEFAULT 0,
                position  INTEGER NOT NULL DEFAULT 0
            );
            """.trimIndent()
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_project ON tasks(project_id);")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status);")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_due ON tasks(due_date);")
        database.execSQL("CREATE INDEX IF NOT EXISTS idx_subtasks_task ON subtasks(task_id);")
        ensureColumn(database, "tasks", "due_time", "TEXT NOT NULL DEFAULT ''")
        database.execSQL(
            "INSERT OR IGNORE INTO settings(key, value) VALUES ('workspace_name', 'Kepler-Main')"
        )
    }

    private fun ensureColumn(database: SQLiteDatabase, table: String, column: String, definition: String) {
        val found = database.rawQuery("PRAGMA table_info($table);", null).use { c ->
            var hit = false
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0 && c.getString(nameIdx).equals(column, ignoreCase = true)) {
                    hit = true
                    break
                }
            }
            hit
        }
        if (!found) {
            database.execSQL("ALTER TABLE $table ADD COLUMN $column $definition;")
        }
    }

    private fun seedIfEmptyLocked(database: SQLiteDatabase) {
        val count = database.rawQuery("SELECT COUNT(*) FROM projects", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        if (count > 0) return

        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val todayStr = today.format(fmt)
        val tomorrowStr = today.plusDays(1).format(fmt)
        val yesterdayStr = today.minusDays(1).format(fmt)
        val in3DaysStr = today.plusDays(3).format(fmt)

        data class SeedProject(val id: String, val name: String, val desc: String, val emoji: String, val color: String, val pinned: Int)
        data class SeedTask(
            val id: String,
            val projectId: String?,
            val title: String,
            val notes: String,
            val emoji: String,
            val color: String,
            val status: String,
            val priority: String,
            val due: String,
            val dueTime: String,
            val starred: Int,
            val tags: String,
            val subtasks: List<Pair<String, Int>>,
        )

        val projects = listOf(
            SeedProject("proj-kepler", "Kepler Notes", "Markdown editor plugins, visuals, and LAN sync.", "🪐", "indigo", 1),
            SeedProject("proj-android", "Kepler Android", "Native Kotlin companion app with live block editor.", "📱", "emerald", 1),
            SeedProject("proj-todo", "Kepler Todo", "Simple, colorful multi-project tasks with SQLite.", "✨", "nebula", 0),
            SeedProject("proj-study", "Quantum Study", "Derivations, problem sets, and interactive plots.", "⚛️", "quantum", 0),
            SeedProject("proj-life", "Personal", "Habits, errands, workouts, and weekend plans.", "🌿", "solar", 0),
        )

        val tasks = listOf(
            SeedTask(
                "t-1", "proj-kepler", "Optimize Lexical table paste performance",
                "Benchmark large markdown tables containing inline KaTeX formulas.", "", "", "in_progress", "urgent", todayStr, "10:00", 1,
                """["editor","perf"]""",
                listOf("Profile parseMarkdownToLexicalNodes" to 1, "Avoid redundant TextNode transforms" to 0, "Verify 25-row matrix table" to 0)
            ),
            SeedTask(
                "t-2", "proj-kepler", "Add retry state on LAN transfer cancel",
                "Give clear feedback when the peer refuses a transfer.", "", "celestial", "todo", "high", tomorrowStr, "", 0,
                """["sync","ux"]""", emptyList()
            ),
            SeedTask(
                "t-3", "proj-kepler", "Clean up unused greetservice.go file", "", "", "", "done", "low", yesterdayStr, "", 0,
                """["cleanup"]""", emptyList()
            ),
            SeedTask(
                "t-4", "proj-android", "Wire double-tap block editing in Compose",
                "Follow markdown-blocks-spec section 6 strictly.", "", "", "in_progress", "high", todayStr, "14:30", 1,
                """["kotlin","ui"]""",
                listOf("Split markdown on blank lines" to 1, "Focus full block on double tap" to 1, "Test slash command sheet" to 0)
            ),
            SeedTask(
                "t-5", "proj-android", "Verify MediaScanner ignores book.cover", "", "", "", "review", "medium", in3DaysStr, "", 0,
                """["qa"]""", emptyList()
            ),
            SeedTask(
                "t-6", "proj-todo", "Polish circular checkbox spring animations",
                "Keep the click feel snappy with zero auto-scroll.", "🎨", "", "in_progress", "high", todayStr, "", 1,
                """["design"]""",
                listOf("SVG stroke draw animation" to 1, "Preserve scroll position" to 1)
            ),
            SeedTask(
                "t-7", "proj-todo", "Test desktop-to-desktop SQLite LAN transfer",
                "Verify atomic replacement and backup rollback.", "", "", "todo", "medium", tomorrowStr, "", 0,
                """["sqlite","sync"]""", emptyList()
            ),
            SeedTask(
                "t-8", "proj-study", "Derive infinite square well eigenstates",
                "Use \\braket macros inside chapter notes.", "📐", "", "todo", "medium", todayStr, "18:00", 0,
                """["physics","math"]""", emptyList()
            ),
            SeedTask(
                "t-9", "proj-life", "Buy fresh coffee beans", "", "☕", "crimson", "todo", "medium", yesterdayStr, "", 0,
                """["errand"]""", emptyList()
            ),
            SeedTask(
                "t-10", "proj-life", "Evening 5km run around the park", "", "🏃", "", "todo", "low", tomorrowStr, "17:30", 0,
                """["health"]""", emptyList()
            ),
            SeedTask(
                "t-11", null, "Sketch recurring task schema for v1.1",
                "Quick capture waiting in Inbox.", "💡", "indigo", "todo", "low", "", "", 0,
                """["idea"]""", emptyList()
            ),
        )

        database.beginTransaction()
        try {
            projects.forEachIndexed { i, p ->
                database.execSQL(
                    "INSERT INTO projects(id,name,description,emoji,color,is_pinned,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",
                    arrayOf(p.id, p.name, p.desc, p.emoji, p.color, p.pinned, i, now, now)
                )
            }
            tasks.forEachIndexed { i, t ->
                database.execSQL(
                    "INSERT INTO tasks(id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    arrayOf(
                        t.id, t.projectId, t.title, t.notes, t.emoji, t.color, t.status, t.priority,
                        t.due, t.dueTime, t.starred, t.tags, i, now - i * 60_000L, now
                    )
                )
                t.subtasks.forEachIndexed { j, st ->
                    database.execSQL(
                        "INSERT INTO subtasks(id,task_id,title,done,position) VALUES(?,?,?,?,?)",
                        arrayOf("st-${t.id}-$j", t.id, st.first, st.second, j)
                    )
                }
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    private fun randomId(prefix: String): String {
        val bytes = ByteArray(5)
        random.nextBytes(bytes)
        return "$prefix-" + bytes.joinToString("") { "%02x".format(it) }
    }

    private fun requireDb(): SQLiteDatabase = db ?: error("Database is closed")

    // ------------------------------------------------------------------ Reads

    fun getWorkspaceName(): String = synchronized(lock) {
        val database = requireDb()
        database.rawQuery("SELECT value FROM settings WHERE key = 'workspace_name'", null).use { c ->
            if (c.moveToFirst()) {
                val v = c.getString(0)
                if (v.isNotBlank()) v else DEFAULT_WORKSPACE
            } else DEFAULT_WORKSPACE
        }
    }

    fun setWorkspaceName(name: String): String = synchronized(lock) {
        val clean = name.trim()
        if (clean.isEmpty()) throw IllegalArgumentException("Workspace name cannot be empty")
        requireDb().execSQL(
            "INSERT OR REPLACE INTO settings(key, value) VALUES('workspace_name', ?)",
            arrayOf(clean)
        )
        clean
    }

    fun getSnapshot(): WorkspaceSnapshot = synchronized(lock) {
        val database = requireDb()
        val projects = database.rawQuery(
            "SELECT id,name,description,emoji,color,is_pinned,position,created_at,updated_at FROM projects ORDER BY is_pinned DESC, position ASC, created_at ASC",
            null
        ).use { c ->
            val list = ArrayList<Project>()
            while (c.moveToNext()) {
                list.add(
                    Project(
                        id = c.getString(0),
                        name = c.getString(1),
                        description = c.getString(2),
                        emoji = c.getString(3),
                        color = c.getString(4),
                        isPinned = c.getInt(5) != 0,
                        position = c.getInt(6),
                        createdAt = c.getLong(7),
                        updatedAt = c.getLong(8),
                    )
                )
            }
            list
        }

        val subtasksByTask = HashMap<String, MutableList<Subtask>>()
        database.rawQuery(
            "SELECT id,task_id,title,done,position FROM subtasks ORDER BY position ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val taskId = c.getString(1)
                subtasksByTask.getOrPut(taskId) { ArrayList() }.add(
                    Subtask(
                        id = c.getString(0),
                        taskId = taskId,
                        title = c.getString(2),
                        done = c.getInt(3) != 0,
                        position = c.getInt(4),
                    )
                )
            }
        }

        val tasks = database.rawQuery(
            "SELECT id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at FROM tasks ORDER BY position ASC, created_at DESC",
            null
        ).use { c ->
            val list = ArrayList<Task>()
            while (c.moveToNext()) {
                val id = c.getString(0)
                val tags = try {
                    JSONArray(c.getString(11)).toStringList()
                } catch (_: Exception) {
                    emptyList()
                }
                list.add(
                    Task(
                        id = id,
                        projectId = if (c.isNull(1)) null else c.getString(1),
                        title = c.getString(2),
                        notes = c.getString(3),
                        emoji = c.getString(4),
                        color = c.getString(5),
                        status = c.getString(6),
                        priority = c.getString(7),
                        dueDate = c.getString(8),
                        dueTime = c.getString(9).orEmpty(),
                        starred = c.getInt(10) != 0,
                        tags = tags,
                        position = c.getInt(12),
                        createdAt = c.getLong(13),
                        updatedAt = c.getLong(14),
                        subtasks = subtasksByTask[id] ?: emptyList(),
                    )
                )
            }
            list
        }

        WorkspaceSnapshot(
            workspaceName = getWorkspaceName(),
            dbPath = dbFile.absolutePath,
            projects = projects,
            tasks = tasks,
        )
    }

    // ----------------------------------------------------------------- Writes

    fun saveProject(input: SaveProjectInput): Project = synchronized(lock) {
        val database = requireDb()
        val cleanName = input.name.trim()
        if (cleanName.isEmpty()) throw IllegalArgumentException("Project name cannot be empty")
        val now = System.currentTimeMillis()
        val existing = if (input.id.isNotBlank()) {
            database.rawQuery("SELECT id,created_at,position FROM projects WHERE id=?", arrayOf(input.id)).use { c ->
                if (c.moveToFirst()) Triple(c.getString(0), c.getLong(1), c.getInt(2)) else null
            }
        } else null

        val id = existing?.first ?: randomId("proj")
        val emoji = input.emoji.ifBlank { "🚀" }
        val color = input.color.ifBlank { "indigo" }
        val position = existing?.third ?: database.rawQuery("SELECT COALESCE(MAX(position), -1) + 1 FROM projects", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

        if (existing != null) {
            database.execSQL(
                "UPDATE projects SET name=?,description=?,emoji=?,color=?,is_pinned=?,updated_at=? WHERE id=?",
                arrayOf(cleanName, input.description.trim(), emoji, color, if (input.isPinned) 1 else 0, now, id)
            )
        } else {
            database.execSQL(
                "INSERT INTO projects(id,name,description,emoji,color,is_pinned,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",
                arrayOf(id, cleanName, input.description.trim(), emoji, color, if (input.isPinned) 1 else 0, position, now, now)
            )
        }
        Project(
            id = id, name = cleanName, description = input.description.trim(), emoji = emoji, color = color,
            isPinned = input.isPinned, position = position,
            createdAt = existing?.second ?: now, updatedAt = now
        )
    }

    fun deleteProject(projectId: String) = synchronized(lock) {
        requireDb().execSQL("DELETE FROM projects WHERE id=?", arrayOf(projectId))
    }

    fun saveTask(input: SaveTaskInput): Task = synchronized(lock) {
        val database = requireDb()
        val cleanTitle = input.title.trim()
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("Task title cannot be empty")
        val dueDate = input.dueDate.trim()
        val dueTime = if (dueDate.isBlank()) "" else input.dueTime.trim()
        val now = System.currentTimeMillis()
        val exists = input.id.isNotBlank() && database.rawQuery("SELECT 1 FROM tasks WHERE id=?", arrayOf(input.id)).use { it.moveToFirst() }
        if (exists) {
            database.execSQL(
                """
                UPDATE tasks SET project_id=?,title=?,notes=?,emoji=?,color=?,status=?,priority=?,due_date=?,due_time=?,starred=?,tags_json=?,updated_at=?
                WHERE id=?
                """.trimIndent(),
                arrayOf(
                    input.projectId, cleanTitle, input.notes, input.emoji, input.color, input.status,
                    input.priority, dueDate, dueTime, if (input.starred) 1 else 0,
                    JSONArray(input.tags).toString(), now, input.id
                )
            )
            return getTaskLocked(input.id) ?: throw IllegalStateException("Task not found")
        }

        val id = input.id.ifBlank { randomId("task") }
        val position = database.rawQuery("SELECT COALESCE(MIN(position), 0) - 1 FROM tasks", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else -1
        }
        database.execSQL(
            "INSERT INTO tasks(id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            arrayOf(
                id, input.projectId, cleanTitle, input.notes, input.emoji, input.color, input.status,
                input.priority, dueDate, dueTime, if (input.starred) 1 else 0,
                JSONArray(input.tags).toString(), position, now, now
            )
        )
        getTaskLocked(id) ?: throw IllegalStateException("Task not found")
    }

    private fun getTaskLocked(id: String): Task? {
        val database = requireDb()
        val subtasks = database.rawQuery(
            "SELECT id,task_id,title,done,position FROM subtasks WHERE task_id=? ORDER BY position ASC",
            arrayOf(id)
        ).use { c ->
            val list = ArrayList<Subtask>()
            while (c.moveToNext()) {
                list.add(
                    Subtask(
                        id = c.getString(0), taskId = c.getString(1), title = c.getString(2),
                        done = c.getInt(3) != 0, position = c.getInt(4)
                    )
                )
            }
            list
        }
        return database.rawQuery(
            "SELECT id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at FROM tasks WHERE id=?",
            arrayOf(id)
        ).use { c ->
            if (!c.moveToFirst()) return null
            val tags = try {
                JSONArray(c.getString(11)).toStringList()
            } catch (_: Exception) {
                emptyList()
            }
            Task(
                id = c.getString(0),
                projectId = if (c.isNull(1)) null else c.getString(1),
                title = c.getString(2),
                notes = c.getString(3),
                emoji = c.getString(4),
                color = c.getString(5),
                status = c.getString(6),
                priority = c.getString(7),
                dueDate = c.getString(8),
                dueTime = c.getString(9).orEmpty(),
                starred = c.getInt(10) != 0,
                tags = tags,
                position = c.getInt(12),
                createdAt = c.getLong(13),
                updatedAt = c.getLong(14),
                subtasks = subtasks,
            )
        }
    }

    fun deleteTask(taskId: String) = synchronized(lock) {
        requireDb().execSQL("DELETE FROM tasks WHERE id=?", arrayOf(taskId))
    }

    /** Restores a deleted task and its subtasks atomically for the Undo action. */
    fun restoreTask(task: Task) = synchronized(lock) {
        val database = requireDb()
        database.beginTransaction()
        try {
            database.execSQL(
                "INSERT OR REPLACE INTO tasks(id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(task.id, task.projectId, task.title, task.notes, task.emoji, task.color, task.status,
                    task.priority, task.dueDate, if (task.dueDate.isBlank()) "" else task.dueTime,
                    if (task.starred) 1 else 0, JSONArray(task.tags).toString(),
                    task.position, task.createdAt, task.updatedAt)
            )
            database.execSQL("DELETE FROM subtasks WHERE task_id=?", arrayOf(task.id))
            task.subtasks.forEach { st ->
                database.execSQL("INSERT INTO subtasks(id,task_id,title,done,position) VALUES(?,?,?,?,?)",
                    arrayOf(st.id, task.id, st.title, if (st.done) 1 else 0, st.position))
            }
            database.setTransactionSuccessful()
        } finally { database.endTransaction() }
    }

    fun duplicateTask(taskId: String): Task = synchronized(lock) {
        val database = requireDb()
        val orig = getTaskLocked(taskId) ?: throw IllegalArgumentException("Task not found")
        val newId = randomId("task")
        val now = System.currentTimeMillis()
        database.execSQL(
            "INSERT INTO tasks(id,project_id,title,notes,emoji,color,status,priority,due_date,due_time,starred,tags_json,position,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            arrayOf(
                newId, orig.projectId, orig.title + " (copy)", orig.notes, orig.emoji, orig.color,
                orig.status, orig.priority, orig.dueDate, orig.dueTime, if (orig.starred) 1 else 0,
                JSONArray(orig.tags).toString(), orig.position - 1, now, now
            )
        )
        orig.subtasks.forEachIndexed { i, st ->
            database.execSQL(
                "INSERT INTO subtasks(id,task_id,title,done,position) VALUES(?,?,?,?,?)",
                arrayOf(randomId("st"), newId, st.title, if (st.done) 1 else 0, i)
            )
        }
        getTaskLocked(newId) ?: throw IllegalStateException("Task not found")
    }

    fun addSubtask(taskId: String, title: String): Subtask = synchronized(lock) {
        val database = requireDb()
        val clean = title.trim()
        if (clean.isEmpty()) throw IllegalArgumentException("Subtask title required")
        val pos = database.rawQuery(
            "SELECT COALESCE(MAX(position), -1) + 1 FROM subtasks WHERE task_id=?", arrayOf(taskId)
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        val id = randomId("st")
        database.execSQL(
            "INSERT INTO subtasks(id,task_id,title,done,position) VALUES(?,?,?,0,?)",
            arrayOf(id, taskId, clean, pos)
        )
        database.execSQL("UPDATE tasks SET updated_at=? WHERE id=?", arrayOf(System.currentTimeMillis(), taskId))
        Subtask(id = id, taskId = taskId, title = clean, done = false, position = pos)
    }

    fun toggleSubtask(subtaskId: String, done: Boolean) = synchronized(lock) {
        requireDb().execSQL("UPDATE subtasks SET done=? WHERE id=?", arrayOf(if (done) 1 else 0, subtaskId))
    }

    fun deleteSubtask(subtaskId: String) = synchronized(lock) {
        requireDb().execSQL("DELETE FROM subtasks WHERE id=?", arrayOf(subtaskId))
    }

    fun resetDemoData(): WorkspaceSnapshot = synchronized(lock) {
        val database = requireDb()
        database.execSQL("DELETE FROM subtasks;")
        database.execSQL("DELETE FROM tasks;")
        database.execSQL("DELETE FROM projects;")
        seedIfEmptyLocked(database)
        getSnapshot()
    }

    fun exportJson(): String = synchronized(lock) {
        val snap = getSnapshot()
        val root = JSONObject()
        root.put("workspaceName", snap.workspaceName)
        root.put("dbPath", snap.dbPath)
        root.put("projects", JSONArray().apply {
            snap.projects.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("name", p.name); put("description", p.description)
                    put("emoji", p.emoji); put("color", p.color); put("isPinned", p.isPinned)
                    put("position", p.position); put("createdAt", p.createdAt); put("updatedAt", p.updatedAt)
                })
            }
        })
        root.put("tasks", JSONArray().apply {
            snap.tasks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("projectId", t.projectId ?: JSONObject.NULL)
                    put("title", t.title); put("notes", t.notes); put("emoji", t.emoji)
                    put("color", t.color); put("status", t.status); put("priority", t.priority)
                    put("dueDate", t.dueDate); put("dueTime", t.dueTime); put("starred", t.starred); put("tags", JSONArray(t.tags))
                    put("position", t.position); put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                    put("subtasks", JSONArray().apply {
                        t.subtasks.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id); put("taskId", s.taskId); put("title", s.title)
                                put("done", s.done); put("position", s.position)
                            })
                        }
                    })
                })
            }
        })
        root.toString(2)
    }

    // ---------------------------------------------------- Snapshots & replace

    /** Writes a self-contained SQLite snapshot to [outFile] (used for LAN send). */
    fun writeSnapshotTo(outFile: File) = synchronized(lock) {
        val database = requireDb()
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) outFile.delete()
        try {
            // VACUUM INTO (SQLite 3.27+) gives a clean single-file snapshot.
            val escaped = outFile.absolutePath.replace("'", "''")
            database.execSQL("VACUUM INTO '$escaped';")
        } catch (_: Exception) {
            // Fallback for older Android SQLite versions: checkpoint WAL, then copy.
            if (outFile.exists()) outFile.delete()
            database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE);", null).use { it.moveToFirst() }
            dbFile.inputStream().use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    fun newIncomingTempFile(): File {
        val file = File.createTempFile(".kepler-todo-in-", ".db", context.filesDir)
        return file
    }

    /**
     * Validates an incoming SQLite file and swaps it in atomically, keeping the
     * previous database as a backup until the replacement opens cleanly.
     */
    fun replaceDatabaseAtomically(incoming: File) = synchronized(lock) {
        validateIncoming(incoming)

        db?.close()
        db = null

        val backup = File(dbFile.absolutePath + ".bak-" + System.nanoTime())
        var hadOld = false
        if (dbFile.exists()) {
            if (!dbFile.renameTo(backup)) {
                openLocked()
                throw IllegalStateException("Could not back up the current database")
            }
            hadOld = true
        }
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()

        try {
            if (!incoming.renameTo(dbFile)) {
                incoming.copyTo(dbFile, overwrite = true)
                incoming.delete()
            }
        } catch (e: Exception) {
            if (hadOld) backup.renameTo(dbFile)
            openLocked()
            throw IllegalStateException("Could not install the incoming database: ${e.message}")
        }

        try {
            openLocked()
        } catch (e: Exception) {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
            if (hadOld) backup.renameTo(dbFile)
            openLocked()
            throw IllegalStateException("Incoming database failed to open: ${e.message}")
        }
        if (hadOld) backup.delete()
    }

    private fun validateIncoming(file: File) {
        if (!file.exists() || file.length() == 0L) {
            throw IllegalArgumentException("Incoming database is empty")
        }
        var check: SQLiteDatabase? = null
        try {
            check = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val count = check.rawQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('projects','tasks','subtasks')",
                null
            ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            if (count < 3) throw IllegalArgumentException("Incoming database schema is incompatible")
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid SQLite archive: ${e.message}")
        } finally {
            check?.close()
        }
    }

    fun close() = synchronized(lock) {
        db?.close()
        db = null
    }

    companion object {
        const val DB_FILE_NAME = "kepler_todo.db"
        const val DEFAULT_WORKSPACE = "Kepler-Main"
    }
}
