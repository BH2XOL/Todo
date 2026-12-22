package com.bh2xol.todo.core.db

import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.HabitItem
import com.bh2xol.todo.core.model.HabitLog
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.RepeatRule
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import org.json.JSONArray
import org.json.JSONObject

data class BackupSnapshot(
    val schemaVersion: Int = BackupJsonCodec.CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val folders: List<TodoFolder>,
    val items: List<TodoItem>,
    val pomodoroSessions: List<PomodoroSession>,
    val habits: List<HabitItem>,
    val habitLogs: List<HabitLog>,
    val countdowns: List<CountdownItem>,
)

data class BackupRestoreSummary(
    val folders: Int,
    val items: Int,
    val pomodoroSessions: Int,
    val habits: Int,
    val habitLogs: Int,
    val countdowns: Int,
)

/**
 * Pure-JVM JSON codec for full 6-table local database snapshots.
 */
object BackupJsonCodec {
    const val CURRENT_SCHEMA_VERSION = 2

    fun encode(snapshot: BackupSnapshot): String {
        val root = JSONObject()
        root.put("schemaVersion", snapshot.schemaVersion)
        root.put("exportedAtMillis", snapshot.exportedAtMillis)

        val foldersArr = JSONArray()
        snapshot.folders.forEach { f ->
            foldersArr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("kind", f.kind.name)
                    .put("isPinned", f.isPinned)
                    .put("sortOrder", f.sortOrder)
                    .put("isHidden", f.isHidden)
                    .put("colorHex", f.colorHex)
            )
        }
        root.put("folders", foldersArr)

        val itemsArr = JSONArray()
        snapshot.items.forEach { item ->
            itemsArr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("folderId", item.folderId)
                    .put("parentId", item.parentId ?: JSONObject.NULL)
                    .put("title", item.title)
                    .put("note", item.note)
                    .put("isNoteMode", item.isNoteMode)
                    .put("priority", item.priority.name)
                    .put("status", item.status.name)
                    .put("isPinned", item.isPinned)
                    .put("colorHex", item.colorHex)
                    .put("startAtMillis", item.startAtMillis ?: JSONObject.NULL)
                    .put("endAtMillis", item.endAtMillis ?: JSONObject.NULL)
                    .put("isRangeMode", item.isRangeMode)
                    .put("reminderAtMillis", item.reminderAtMillis ?: JSONObject.NULL)
                    .put("repeatRule", item.repeatRule.name)
                    .put("tags", JSONArray(item.tags))
                    .put("attachments", JSONArray(item.attachments))
                    .put("sortOrder", item.sortOrder)
                    .put("completedAtMillis", item.completedAtMillis ?: JSONObject.NULL)
                    .put("createdAtMillis", item.createdAtMillis)
                    .put("updatedAtMillis", item.updatedAtMillis)
            )
        }
        root.put("items", itemsArr)

        val pomodoroArr = JSONArray()
        snapshot.pomodoroSessions.forEach { session ->
            pomodoroArr.put(
                JSONObject()
                    .put("id", session.id)
                    .put("taskId", session.taskId ?: JSONObject.NULL)
                    .put("durationMinutes", session.durationMinutes)
                    .put("startedAtMillis", session.startedAtMillis)
                    .put("completedAtMillis", session.completedAtMillis)
            )
        }
        root.put("pomodoroSessions", pomodoroArr)

        val habitsArr = JSONArray()
        snapshot.habits.forEach { habit ->
            habitsArr.put(
                JSONObject()
                    .put("id", habit.id)
                    .put("name", habit.name)
                    .put("targetPerWeek", habit.targetPerWeek)
                    .put("colorHex", habit.colorHex)
                    .put("createdAtMillis", habit.createdAtMillis)
            )
        }
        root.put("habits", habitsArr)

        val habitLogsArr = JSONArray()
        snapshot.habitLogs.forEach { log ->
            habitLogsArr.put(
                JSONObject()
                    .put("habitId", log.habitId)
                    .put("dateEpochDay", log.dateEpochDay)
                    .put("completedAtMillis", log.completedAtMillis)
            )
        }
        root.put("habitLogs", habitLogsArr)

        val countdownsArr = JSONArray()
        snapshot.countdowns.forEach { c ->
            countdownsArr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("title", c.title)
                    .put("targetDateEpochDay", c.targetDateEpochDay)
                    .put("repeatYearly", c.repeatYearly)
                    .put("isPinned", c.isPinned)
                    .put("colorHex", c.colorHex)
            )
        }
        root.put("countdowns", countdownsArr)

        return root.toString(2)
    }

    fun encode(
        folders: List<TodoFolder>,
        items: List<TodoItem>,
        pomodoroSessions: List<PomodoroSession> = emptyList(),
        habits: List<HabitItem> = emptyList(),
        habitLogs: List<HabitLog> = emptyList(),
        countdowns: List<CountdownItem> = emptyList(),
        exportedAtMillis: Long = System.currentTimeMillis(),
        schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    ): String = encode(
        BackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAtMillis,
            folders = folders,
            items = items,
            pomodoroSessions = pomodoroSessions,
            habits = habits,
            habitLogs = habitLogs,
            countdowns = countdowns,
        )
    )

    fun decode(rawJson: String): Result<BackupSnapshot> = runCatching {
        require(rawJson.isNotBlank()) { "Backup JSON is empty" }
        val root = JSONObject(rawJson)
        require(root.has("schemaVersion") && !root.isNull("schemaVersion")) {
            "Missing schemaVersion"
        }
        val schemaVersion = root.getInt("schemaVersion")
        require(schemaVersion >= 1) { "Unsupported schemaVersion: $schemaVersion" }
        val exportedAtMillis = root.optLong("exportedAtMillis", 0L)

        require(root.has("folders") && root.get("folders") is JSONArray) { "Missing folders array" }
        require(root.has("items") && root.get("items") is JSONArray) { "Missing items array" }

        val folders = parseArray(root.getJSONArray("folders")) { obj ->
            val id = obj.requireNonBlankString("id")
            val name = obj.requireNonBlankString("name")
            val kind = runCatching { FolderKind.valueOf(obj.optString("kind", FolderKind.CUSTOM.name)) }
                .getOrDefault(FolderKind.CUSTOM)
            TodoFolder(
                id = id,
                name = name,
                kind = kind,
                isPinned = obj.optBoolean("isPinned", kind != FolderKind.CUSTOM),
                sortOrder = obj.optInt("sortOrder", 0),
                isHidden = obj.optBoolean("isHidden", false),
                colorHex = obj.optLong("colorHex", 0xFF0B57D0),
            )
        }

        val items = parseArray(root.getJSONArray("items")) { obj ->
            val id = obj.requireNonBlankString("id")
            val folderId = obj.requireNonBlankString("folderId")
            require(obj.has("title") && !obj.isNull("title")) { "TodoItem missing title" }
            val createdAt = obj.optLong("createdAtMillis", 0L)
            TodoItem(
                id = id,
                folderId = folderId,
                parentId = obj.optNullableString("parentId"),
                title = obj.getString("title"),
                note = obj.optString("note", ""),
                isNoteMode = obj.optBoolean("isNoteMode", false),
                priority = runCatching { Priority.valueOf(obj.optString("priority", Priority.NONE.name)) }
                    .getOrDefault(Priority.NONE),
                status = runCatching { TaskStatus.valueOf(obj.optString("status", TaskStatus.ACTIVE.name)) }
                    .getOrDefault(TaskStatus.ACTIVE),
                isPinned = obj.optBoolean("isPinned", false),
                colorHex = obj.optLong("colorHex", 0xFF0B57D0),
                startAtMillis = obj.optNullableLong("startAtMillis"),
                endAtMillis = obj.optNullableLong("endAtMillis"),
                isRangeMode = obj.optBoolean("isRangeMode", false),
                reminderAtMillis = obj.optNullableLong("reminderAtMillis"),
                repeatRule = runCatching { RepeatRule.valueOf(obj.optString("repeatRule", RepeatRule.NONE.name)) }
                    .getOrDefault(RepeatRule.NONE),
                tags = obj.optStringList("tags"),
                attachments = obj.optStringList("attachments"),
                sortOrder = obj.optInt("sortOrder", 0),
                completedAtMillis = obj.optNullableLong("completedAtMillis"),
                createdAtMillis = createdAt,
                updatedAtMillis = obj.optLong("updatedAtMillis", createdAt),
            )
        }

        val pomodoroSessions = parseOptionalArray(root, "pomodoroSessions") { obj ->
            PomodoroSession(
                id = obj.requireNonBlankString("id"),
                taskId = obj.optNullableString("taskId"),
                durationMinutes = obj.getInt("durationMinutes"),
                startedAtMillis = obj.getLong("startedAtMillis"),
                completedAtMillis = obj.getLong("completedAtMillis"),
            )
        }

        val habits = parseOptionalArray(root, "habits") { obj ->
            HabitItem(
                id = obj.requireNonBlankString("id"),
                name = obj.requireNonBlankString("name"),
                targetPerWeek = obj.optInt("targetPerWeek", 7),
                colorHex = obj.optLong("colorHex", 0xFF0B57D0),
                createdAtMillis = obj.optLong("createdAtMillis", 0L),
            )
        }

        val habitLogs = parseOptionalArray(root, "habitLogs") { obj ->
            HabitLog(
                habitId = obj.requireNonBlankString("habitId"),
                dateEpochDay = obj.getLong("dateEpochDay"),
                completedAtMillis = obj.getLong("completedAtMillis"),
            )
        }

        val countdowns = parseOptionalArray(root, "countdowns") { obj ->
            CountdownItem(
                id = obj.requireNonBlankString("id"),
                title = obj.requireNonBlankString("title"),
                targetDateEpochDay = obj.getLong("targetDateEpochDay"),
                repeatYearly = obj.optBoolean("repeatYearly", false),
                isPinned = obj.optBoolean("isPinned", false),
                colorHex = obj.optLong("colorHex", 0xFF0B57D0),
            )
        }

        BackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAtMillis,
            folders = folders,
            items = items,
            pomodoroSessions = pomodoroSessions,
            habits = habits,
            habitLogs = habitLogs,
            countdowns = countdowns,
        )
    }

    private inline fun <T> parseOptionalArray(
        root: JSONObject,
        key: String,
        mapper: (JSONObject) -> T,
    ): List<T> {
        if (!root.has(key) || root.isNull(key)) return emptyList()
        val value = root.get(key)
        require(value is JSONArray) { "$key must be a JSON array" }
        return parseArray(value, mapper)
    }

    private inline fun <T> parseArray(arr: JSONArray, mapper: (JSONObject) -> T): List<T> =
        List(arr.length()) { i -> mapper(arr.getJSONObject(i)) }

    private fun JSONObject.requireNonBlankString(key: String): String {
        require(has(key) && !isNull(key)) { "Missing required field: $key" }
        val value = getString(key)
        require(value.isNotBlank()) { "Field $key must not be blank" }
        return value
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    private fun JSONObject.optStringList(key: String): List<String> {
        if (!has(key) || isNull(key)) return emptyList()
        val arr = getJSONArray(key)
        return List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
    }
}
