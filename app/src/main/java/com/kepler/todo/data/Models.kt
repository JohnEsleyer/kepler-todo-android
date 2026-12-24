package com.kepler.todo.data

import org.json.JSONArray
import org.json.JSONObject

data class Project(
    val id: String,
    val name: String,
    val description: String,
    val emoji: String,
    val color: String,
    val isPinned: Boolean,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

data class Subtask(
    val id: String,
    val taskId: String,
    val title: String,
    val done: Boolean,
    val position: Int,
)

data class Task(
    val id: String,
    val projectId: String?,
    val title: String,
    val notes: String,
    val emoji: String,
    val color: String,
    val status: String,
    val priority: String,
    val dueDate: String,
    val dueTime: String = "",
    val starred: Boolean,
    val tags: List<String>,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val subtasks: List<Subtask>,
)

data class WorkspaceSnapshot(
    val workspaceName: String,
    val dbPath: String,
    val projects: List<Project>,
    val tasks: List<Task>,
)

data class SaveProjectInput(
    val id: String,
    val name: String,
    val description: String,
    val emoji: String,
    val color: String,
    val isPinned: Boolean,
)

data class SaveTaskInput(
    val id: String,
    val projectId: String?,
    val title: String,
    val notes: String,
    val emoji: String,
    val color: String,
    val status: String,
    val priority: String,
    val dueDate: String,
    val dueTime: String = "",
    val starred: Boolean,
    val tags: List<String>,
)

data class DeviceInfo(
    val id: String,
    val name: String,
    val platform: String,
    val workspaceName: String,
    val address: String = "",
    val port: Int = 53329,
    val version: String = "1.0",
) {
    fun toJson(includeAddress: Boolean = true): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("platform", platform)
        put("workspaceName", workspaceName)
        if (includeAddress) put("address", address)
        put("port", port)
        put("version", version)
    }

    companion object {
        fun fromJson(json: JSONObject): DeviceInfo = DeviceInfo(
            id = json.optString("id"),
            name = json.optString("name").ifBlank { "Kepler Todo Device" },
            platform = json.optString("platform"),
            workspaceName = json.optString("workspaceName"),
            address = json.optString("address"),
            port = json.optInt("port", 53329).let { if (it <= 0) 53329 else it },
            version = json.optString("version", "1.0"),
        )
    }
}

data class TransferResult(
    val success: Boolean,
    val message: String,
    val targetName: String = "",
    val targetWorkspaceName: String = "",
    val bytes: Long = 0,
)

enum class IncomingPhase { PENDING, RECEIVING, INSTALLING, DONE, REFUSED, ERROR }

data class IncomingTransferState(
    val id: String,
    val senderName: String,
    val senderPlatform: String,
    val workspaceName: String,
    val phase: IncomingPhase,
    val receivedBytes: Long = 0,
    val totalBytes: Long = 0,
    val percent: Int = -1,
    val message: String = "",
)

fun Task.toInput(): SaveTaskInput = SaveTaskInput(
    id = id,
    projectId = projectId,
    title = title,
    notes = notes,
    emoji = emoji,
    color = color,
    status = status,
    priority = priority,
    dueDate = dueDate,
    dueTime = dueTime,
    starred = starred,
    tags = tags,
)

fun JSONArray.toStringList(): List<String> {
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        val value = optString(i)
        if (value.isNotBlank()) out.add(value)
    }
    return out
}
