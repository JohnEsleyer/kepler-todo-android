package com.kepler.todo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kepler.todo.data.DeviceInfo
import com.kepler.todo.data.IncomingPhase
import com.kepler.todo.data.IncomingTransferState
import com.kepler.todo.data.SaveProjectInput
import com.kepler.todo.data.SaveTaskInput
import com.kepler.todo.data.Task
import com.kepler.todo.data.TodoDatabase
import com.kepler.todo.data.WorkspaceSnapshot
import com.kepler.todo.data.toInput
import com.kepler.todo.sync.LanSyncService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class OutgoingState(
    val phase: String = "",
    val percent: Int = 0,
    val message: String = "",
    val running: Boolean = false,
    val success: Boolean? = null,
)

data class UiToast(val message: String, val actionLabel: String? = null, val onAction: (() -> Unit)? = null)

class KeplerViewModel(application: Application) : AndroidViewModel(application) {
    private val database = TodoDatabase(application)
    private val sync = LanSyncService(
        context = application,
        database = database,
        onIncoming = { state -> onIncomingState(state) },
        onProgress = { phase, percent, message ->
            val current = _outgoing.value
            if (current != null) {
                _outgoing.value = current.copy(phase = phase, percent = percent, message = message, running = true)
            }
        },
        onDataReplaced = { onDataReplaced() },
    )

    private val _snapshot = MutableStateFlow<WorkspaceSnapshot?>(null)
    val snapshot: StateFlow<WorkspaceSnapshot?> = _snapshot.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _syncInfo = MutableStateFlow<DeviceInfo?>(null)
    val syncInfo: StateFlow<DeviceInfo?> = _syncInfo.asStateFlow()

    private val _discovered = MutableStateFlow<List<DeviceInfo>>(emptyList())
    val discovered: StateFlow<List<DeviceInfo>> = _discovered.asStateFlow()

    private val _discovering = MutableStateFlow(false)
    val discovering: StateFlow<Boolean> = _discovering.asStateFlow()

    private val _outgoing = MutableStateFlow<OutgoingState?>(null)
    val outgoing: StateFlow<OutgoingState?> = _outgoing.asStateFlow()

    private val _incoming = MutableStateFlow<IncomingTransferState?>(null)
    val incoming: StateFlow<IncomingTransferState?> = _incoming.asStateFlow()

    private val _messages = MutableSharedFlow<UiToast>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    /** Serializes all database writes issued by the view model. */
    private val writeMutex = Mutex()

    /** Pending debounced saves keyed by task id so edits never overtake each other. */
    private val pendingSaves = ConcurrentHashMap<String, Job>()

    init {
        sync.start()
        refresh()
    }

    private fun notify(message: String) {
        _messages.tryEmit(UiToast(message))
    }

    private fun updateSyncInfo() {
        val ws = _snapshot.value?.workspaceName ?: return
        _syncInfo.value = sync.localInfo().copy(workspaceName = ws)
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                val snap = withContext(Dispatchers.IO) { writeMutex.withLock { database.getSnapshot() } }
                _snapshot.value = snap
                _error.value = null
                updateSyncInfo()
            } catch (e: Exception) {
                _error.value = e.message ?: "Could not load workspace"
            } finally {
                _loading.value = false
            }
        }
    }

    private suspend fun refreshNow() {
        val snap = withContext(Dispatchers.IO) { writeMutex.withLock { database.getSnapshot() } }
        _snapshot.value = snap
        _error.value = null
        updateSyncInfo()
    }

    private fun onDataReplaced() {
        // Drop any local edits queued before the incoming snapshot arrived;
        // they belong to the old database.
        pendingSaves.values.forEach { it.cancel() }
        pendingSaves.clear()
        viewModelScope.launch {
            runCatching { refreshNow() }
        }
    }

    // ------------------------------------------------------------------ Projects

    fun saveProject(input: SaveProjectInput) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { writeMutex.withLock { database.saveProject(input) } }
                refreshNow()
            } catch (e: Exception) {
                notify(e.message ?: "Could not save project")
            }
        }
    }

    fun setProjectEmoji(projectId: String, emoji: String) {
        val project = _snapshot.value?.projects?.firstOrNull { it.id == projectId } ?: return
        saveProject(
            SaveProjectInput(
                id = project.id,
                name = project.name,
                description = project.description,
                emoji = emoji,
                color = project.color,
                isPinned = project.isPinned,
            )
        )
    }

    fun setProjectPinned(projectId: String, pinned: Boolean) {
        val project = _snapshot.value?.projects?.firstOrNull { it.id == projectId } ?: return
        saveProject(
            SaveProjectInput(
                id = project.id,
                name = project.name,
                description = project.description,
                emoji = project.emoji,
                color = project.color,
                isPinned = pinned,
            )
        )
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { writeMutex.withLock { database.deleteProject(projectId) } }
                refreshNow()
                notify("Project deleted")
            } catch (e: Exception) {
                notify(e.message ?: "Could not delete project")
            }
        }
    }

    // --------------------------------------------------------------------- Tasks

    /**
     * Optimistically updates a task in memory, then persists it. Rapid edits
     * (title/notes typing) are debounced per task; structural edits pass
     * [immediate] so checkboxes and stars are written right away.
     */
    fun updateTask(task: Task, immediate: Boolean = false) {
        val current = _snapshot.value ?: return
        if (task.title.isBlank()) return
        _snapshot.value = current.copy(tasks = current.tasks.map { if (it.id == task.id) task else it })
        scheduleSave(task.id, immediate)
    }

    fun patchTask(taskId: String, immediate: Boolean = false, transform: (Task) -> Task) {
        val task = _snapshot.value?.tasks?.firstOrNull { it.id == taskId } ?: return
        updateTask(transform(task), immediate)
    }

    fun toggleTaskDone(taskId: String) {
        patchTask(taskId, immediate = true) { t ->
            t.copy(status = if (t.status == "done") "todo" else "done")
        }
    }

    fun toggleTaskStar(taskId: String) {
        patchTask(taskId, immediate = true) { t -> t.copy(starred = !t.starred) }
    }

    private fun scheduleSave(taskId: String, immediate: Boolean) {
        pendingSaves.remove(taskId)?.cancel()
        val job = viewModelScope.launch {
            if (!immediate) delay(SAVE_DEBOUNCE_MS)
            val latest = _snapshot.value?.tasks?.firstOrNull { it.id == taskId } ?: return@launch
            if (latest.title.isBlank()) return@launch
            try {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock { database.saveTask(latest.toInput()) }
                }
            } catch (e: Exception) {
                notify(e.message ?: "Could not save task")
                runCatching { refreshNow() }
            } finally {
                // Only clear our own entry; a newer edit may have replaced it.
                pendingSaves.remove(taskId, coroutineContext[Job])
            }
        }
        pendingSaves[taskId] = job
    }

    fun createTask(input: SaveTaskInput) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { writeMutex.withLock { database.saveTask(input) } }
                refreshNow()
            } catch (e: Exception) {
                notify(e.message ?: "Could not add task")
            }
        }
    }

    fun deleteTask(taskId: String) {
        pendingSaves.remove(taskId)?.cancel()
        val current = _snapshot.value
        val deletedTask = current?.tasks?.firstOrNull { it.id == taskId }
        if (current != null) {
            _snapshot.value = current.copy(tasks = current.tasks.filterNot { it.id == taskId })
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { writeMutex.withLock { database.deleteTask(taskId) } }
                _messages.tryEmit(UiToast("Task deleted", "Undo") {
                    if (deletedTask != null) {
                        viewModelScope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) { writeMutex.withLock { database.restoreTask(deletedTask) } }
                                refreshNow()
                            }.onFailure { notify(it.message ?: "Could not restore task") }
                        }
                    }
                })
            } catch (e: Exception) {
                notify(e.message ?: "Could not delete task")
                runCatching { refreshNow() }
            }
        }
    }

    fun duplicateTask(taskId: String) {
        // Flush any pending edits for the source task first so the copy is current.
        pendingSaves.remove(taskId)?.cancel()
        val source = _snapshot.value?.tasks?.firstOrNull { it.id == taskId } ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock {
                        database.saveTask(source.toInput())
                        database.duplicateTask(taskId)
                    }
                }
                refreshNow()
                notify("Task duplicated")
            } catch (e: Exception) {
                notify(e.message ?: "Could not duplicate task")
            }
        }
    }

    // ------------------------------------------------------------------ Subtasks

    fun addSubtask(taskId: String, title: String) {
        viewModelScope.launch {
            try {
                val subtask = withContext(Dispatchers.IO) {
                    writeMutex.withLock { database.addSubtask(taskId, title) }
                }
                _snapshot.value?.let { snap ->
                    _snapshot.value = snap.copy(tasks = snap.tasks.map { t ->
                        if (t.id == taskId) t.copy(subtasks = t.subtasks + subtask) else t
                    })
                }
            } catch (e: Exception) {
                notify(e.message ?: "Could not add subtask")
            }
        }
    }

    fun toggleSubtask(taskId: String, subtaskId: String, done: Boolean) {
        patchTask(taskId) { t ->
            t.copy(subtasks = t.subtasks.map { if (it.id == subtaskId) it.copy(done = done) else it })
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock { database.toggleSubtask(subtaskId, done) }
                }
            }
        }
    }

    fun deleteSubtask(taskId: String, subtaskId: String) {
        // Flush any pending task edits first so they are not lost, then remove
        // the subtask. The UI updates optimistically.
        val latest = _snapshot.value?.tasks?.firstOrNull { it.id == taskId }
        pendingSaves.remove(taskId)?.cancel()
        _snapshot.value?.let { snap ->
            _snapshot.value = snap.copy(tasks = snap.tasks.map { t ->
                if (t.id == taskId) t.copy(subtasks = t.subtasks.filterNot { it.id == subtaskId }) else t
            })
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock {
                        if (latest != null) database.saveTask(latest.toInput())
                        database.deleteSubtask(subtaskId)
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Settings

    fun saveWorkspaceName(name: String) {
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    writeMutex.withLock { database.setWorkspaceName(name) }
                }
                val current = _snapshot.value
                if (current != null) _snapshot.value = current.copy(workspaceName = saved)
                updateSyncInfo()
                notify("Workspace renamed to \"$saved\"")
            } catch (e: Exception) {
                notify(e.message ?: "Could not rename workspace")
            }
        }
    }

    fun resetDemoData() {
        pendingSaves.values.forEach { it.cancel() }
        pendingSaves.clear()
        viewModelScope.launch {
            try {
                val snap = withContext(Dispatchers.IO) { writeMutex.withLock { database.resetDemoData() } }
                _snapshot.value = snap
                updateSyncInfo()
                notify("Demo data restored")
            } catch (e: Exception) {
                notify(e.message ?: "Could not restore demo data")
            }
        }
    }

    fun exportJson(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val json = runCatching {
                withContext(Dispatchers.IO) { writeMutex.withLock { database.exportJson() } }
            }.getOrNull()
            onResult(json)
        }
    }

    // ---------------------------------------------------------------- LAN transfer

    fun discoverDevices() {
        if (_discovering.value) return
        viewModelScope.launch {
            _discovering.value = true
            try {
                val devices = withContext(Dispatchers.IO) { sync.discoverDevices() }
                _discovered.value = devices
                if (devices.isEmpty()) notify("No nearby Kepler Todo devices found")
            } finally {
                _discovering.value = false
            }
        }
    }

    fun sendToDevice(device: DeviceInfo) {
        sendTransfer { sync.transferToDevice(device) }
    }

    fun sendToAddress(host: String, port: Int = LanSyncService.HTTP_PORT) {
        sendTransfer { sync.transferToAddress(host, port) }
    }

    private fun sendTransfer(transfer: suspend () -> com.kepler.todo.data.TransferResult) {
        if (_outgoing.value?.running == true) return
        _outgoing.value = OutgoingState(
            phase = "verifying",
            percent = 8,
            message = "Checking target device...",
            running = true,
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { transfer() }
            _outgoing.value = OutgoingState(
                phase = if (result.success) "done" else "error",
                percent = if (result.success) 100 else 0,
                message = result.message,
                running = false,
                success = result.success,
            )
        }
    }

    fun cancelOutgoing() {
        if (_outgoing.value?.running != true) return
        sync.cancelOutgoing()
    }

    fun clearOutgoing() {
        if (_outgoing.value?.running != true) _outgoing.value = null
    }

    private fun onIncomingState(state: IncomingTransferState) {
        _incoming.value = state
    }

    fun acceptIncoming(id: String) {
        sync.acceptIncoming(id)
    }

    fun refuseIncoming(id: String) {
        sync.refuseIncoming(id)
    }

    fun dismissIncoming() {
        val state = _incoming.value ?: return
        if (state.phase == IncomingPhase.PENDING) {
            sync.refuseIncoming(state.id)
            _incoming.value = null
        } else if (state.phase != IncomingPhase.RECEIVING && state.phase != IncomingPhase.INSTALLING) {
            _incoming.value = null
        }
    }

    override fun onCleared() {
        pendingSaves.values.forEach { it.cancel() }
        pendingSaves.clear()
        sync.stop()
        database.close()
        super.onCleared()
    }

    companion object {
        private const val SAVE_DEBOUNCE_MS = 350L
    }
}
