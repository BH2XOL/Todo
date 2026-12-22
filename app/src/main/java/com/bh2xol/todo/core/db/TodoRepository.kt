package com.bh2xol.todo.core.db

import android.content.ContentValues
import android.database.Cursor
import com.bh2xol.todo.core.model.CountdownItem
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.HabitItem
import com.bh2xol.todo.core.model.HabitLog
import com.bh2xol.todo.core.model.PomodoroSession
import com.bh2xol.todo.core.model.Priority
import com.bh2xol.todo.core.model.RepeatRule
import com.bh2xol.todo.core.model.TaskStatus
import com.bh2xol.todo.core.model.TimeConstraintValidator
import com.bh2xol.todo.core.model.TimeValidationResult
import com.bh2xol.todo.core.model.TodoFolder
import com.bh2xol.todo.core.model.TodoItem
import org.json.JSONArray
import org.json.JSONObject

sealed interface SaveItemResult {
    data class Success(val item: TodoItem) : SaveItemResult
    data class InvalidTime(val reason: TimeValidationResult) : SaveItemResult
}

/**
 * Local SQLite persistence repository enforcing parent-child time constraints and JSON backup.
 */
class TodoRepository(private val dbHelper: TodoDatabaseHelper) {

    fun listFolders(includeHidden: Boolean = false): List<TodoFolder> {
        val db = dbHelper.readableDatabase
        val selection = if (includeHidden) null else "is_hidden = 0"
        val out = mutableListOf<TodoFolder>()
        db.query(
            "folders",
            null,
            selection,
            null,
            null,
            null,
            "is_pinned DESC, sort_order ASC, name ASC",
        ).use { c ->
            while (c.moveToNext()) {
                out.add(c.toFolder())
            }
        }
        return out
    }

    fun upsertFolder(folder: TodoFolder) {
        val db = dbHelper.writableDatabase
        db.insertWithOnConflict("folders", null, folder.toValues(), android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteFolder(folderId: String) {
        if (folderId == TodoFolder.ID_TODAY || folderId == TodoFolder.ID_INBOX || folderId == TodoFolder.ID_SUBSCRIBED_CALENDAR) {
            return
        }
        dbHelper.writableDatabase.delete("folders", "id = ?", arrayOf(folderId))
    }

    fun listAllItems(): List<TodoItem> {
        val out = mutableListOf<TodoItem>()
        dbHelper.readableDatabase.query(
            "todo_items",
            null,
            null,
            null,
            null,
            null,
            "is_pinned DESC, priority_rank DESC, sort_order ASC, created_at_millis ASC",
        ).use { c ->
            while (c.moveToNext()) {
                out.add(c.toTodoItem())
            }
        }
        return out
    }

    fun listTopLevelItemsByFolder(folderId: String): List<TodoItem> =
        TimeConstraintValidator.sortByPriority(
            listAllItems().filter { it.folderId == folderId && it.parentId == null }
        )

    fun saveItem(item: TodoItem): SaveItemResult {
        val all = listAllItems()
        val byId = all.associateBy { it.id }

        if (item.parentId != null) {
            val childCheck = TimeConstraintValidator.validateAgainstAncestors(
                parentId = item.parentId,
                startAtMillis = item.startAtMillis,
                endAtMillis = item.endAtMillis,
                itemsById = byId,
            )
            if (childCheck != TimeValidationResult.Valid) {
                return SaveItemResult.InvalidTime(childCheck)
            }
        }

        if (byId.containsKey(item.id)) {
            val parentCheck = TimeConstraintValidator.validateParentTimeChange(
                parentId = item.id,
                newStartAtMillis = item.startAtMillis,
                newEndAtMillis = item.endAtMillis,
                allItems = all,
            )
            if (parentCheck != TimeValidationResult.Valid) {
                return SaveItemResult.InvalidTime(parentCheck)
            }
        }

        dbHelper.writableDatabase.insertWithOnConflict(
            "todo_items",
            null,
            item.toValues(),
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
        return SaveItemResult.Success(item)
    }

    fun moveIdeaToFolder(rootItemId: String, targetFolderId: String, nowMillis: Long = System.currentTimeMillis()) {
        val all = listAllItems()
        val ids = buildList {
            add(rootItemId)
            addAll(TimeConstraintValidator.collectDescendants(rootItemId, all).map { it.id })
        }
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id ->
                val cv = ContentValues().apply {
                    put("folder_id", targetFolderId)
                    put("updated_at_millis", nowMillis)
                }
                db.update("todo_items", cv, "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteItemCascade(itemId: String) {
        dbHelper.writableDatabase.delete("todo_items", "id = ?", arrayOf(itemId))
    }

    /**
     * Re-activate completed daily repeating tasks once the effective day rolls past their completion timestamp.
     */
    fun rolloverDailyTasks(currentDayStartMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val candidates = listAllItems().filter {
            it.repeatRule == RepeatRule.DAILY &&
                it.status == TaskStatus.COMPLETED &&
                (it.completedAtMillis ?: 0L) < currentDayStartMillis
        }
        if (candidates.isEmpty()) return 0
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            candidates.forEach { item ->
                val cv = ContentValues().apply {
                    put("status", TaskStatus.ACTIVE.name)
                    putNull("completed_at_millis")
                    put("updated_at_millis", nowMillis)
                }
                db.update("todo_items", cv, "id = ?", arrayOf(item.id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return candidates.size
    }

    fun recordPomodoro(session: PomodoroSession) {
        val cv = ContentValues().apply {
            put("id", session.id)
            if (session.taskId != null) put("task_id", session.taskId) else putNull("task_id")
            put("duration_minutes", session.durationMinutes)
            put("started_at_millis", session.startedAtMillis)
            put("completed_at_millis", session.completedAtMillis)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "pomodoro_sessions",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun listPomodoroSessions(): List<PomodoroSession> {
        val out = mutableListOf<PomodoroSession>()
        dbHelper.readableDatabase.query(
            "pomodoro_sessions",
            null,
            null,
            null,
            null,
            null,
            "completed_at_millis DESC",
        ).use { c ->
            while (c.moveToNext()) {
                val taskIdx = c.getColumnIndexOrThrow("task_id")
                out.add(
                    PomodoroSession(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        taskId = if (c.isNull(taskIdx)) null else c.getString(taskIdx),
                        durationMinutes = c.getInt(c.getColumnIndexOrThrow("duration_minutes")),
                        startedAtMillis = c.getLong(c.getColumnIndexOrThrow("started_at_millis")),
                        completedAtMillis = c.getLong(c.getColumnIndexOrThrow("completed_at_millis")),
                    )
                )
            }
        }
        return out
    }

    fun upsertHabit(habit: HabitItem) {
        val cv = ContentValues().apply {
            put("id", habit.id)
            put("name", habit.name)
            put("target_per_week", habit.targetPerWeek)
            put("color_hex", habit.colorHex)
            put("created_at_millis", habit.createdAtMillis)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "habits",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun toggleHabitLog(habitId: String, dateEpochDay: Long, nowMillis: Long = System.currentTimeMillis()) {
        val db = dbHelper.writableDatabase
        val deleted = db.delete(
            "habit_logs",
            "habit_id = ? AND date_epoch_day = ?",
            arrayOf(habitId, dateEpochDay.toString()),
        )
        if (deleted == 0) {
            val cv = ContentValues().apply {
                put("habit_id", habitId)
                put("date_epoch_day", dateEpochDay)
                put("completed_at_millis", nowMillis)
            }
            db.insert("habit_logs", null, cv)
        }
    }

    fun listHabits(): List<HabitItem> {
        val out = mutableListOf<HabitItem>()
        dbHelper.readableDatabase.query("habits", null, null, null, null, null, "created_at_millis ASC").use { c ->
            while (c.moveToNext()) {
                out.add(
                    HabitItem(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        targetPerWeek = c.getInt(c.getColumnIndexOrThrow("target_per_week")),
                        colorHex = c.getLong(c.getColumnIndexOrThrow("color_hex")),
                        createdAtMillis = c.getLong(c.getColumnIndexOrThrow("created_at_millis")),
                    )
                )
            }
        }
        return out
    }

    fun listHabitLogs(): List<HabitLog> {
        val out = mutableListOf<HabitLog>()
        dbHelper.readableDatabase.query("habit_logs", null, null, null, null, null, "date_epoch_day DESC").use { c ->
            while (c.moveToNext()) {
                out.add(
                    HabitLog(
                        habitId = c.getString(c.getColumnIndexOrThrow("habit_id")),
                        dateEpochDay = c.getLong(c.getColumnIndexOrThrow("date_epoch_day")),
                        completedAtMillis = c.getLong(c.getColumnIndexOrThrow("completed_at_millis")),
                    )
                )
            }
        }
        return out
    }

    fun upsertCountdown(item: CountdownItem) {
        val cv = ContentValues().apply {
            put("id", item.id)
            put("title", item.title)
            put("target_date_epoch_day", item.targetDateEpochDay)
            put("repeat_yearly", if (item.repeatYearly) 1 else 0)
            put("is_pinned", if (item.isPinned) 1 else 0)
            put("color_hex", item.colorHex)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "countdowns",
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun listCountdowns(): List<CountdownItem> {
        val out = mutableListOf<CountdownItem>()
        dbHelper.readableDatabase.query(
            "countdowns",
            null,
            null,
            null,
            null,
            null,
            "is_pinned DESC, target_date_epoch_day ASC",
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    CountdownItem(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        targetDateEpochDay = c.getLong(c.getColumnIndexOrThrow("target_date_epoch_day")),
                        repeatYearly = c.getInt(c.getColumnIndexOrThrow("repeat_yearly")) == 1,
                        isPinned = c.getInt(c.getColumnIndexOrThrow("is_pinned")) == 1,
                        colorHex = c.getLong(c.getColumnIndexOrThrow("color_hex")),
                    )
                )
            }
        }
        return out
    }

    /** Export full local database snapshot as JSON for local backup before third-party imports. */
    fun exportBackupJson(exportedAtMillis: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAtMillis", exportedAtMillis)

        val foldersArr = JSONArray()
        listFolders(includeHidden = true).forEach { f ->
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
        listAllItems().forEach { item ->
            itemsArr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("folderId", item.folderId)
                    .put("parentId", item.parentId)
                    .put("title", item.title)
                    .put("note", item.note)
                    .put("isNoteMode", item.isNoteMode)
                    .put("priority", item.priority.name)
                    .put("status", item.status.name)
                    .put("isPinned", item.isPinned)
                    .put("colorHex", item.colorHex)
                    .put("startAtMillis", item.startAtMillis)
                    .put("endAtMillis", item.endAtMillis)
                    .put("isRangeMode", item.isRangeMode)
                    .put("reminderAtMillis", item.reminderAtMillis)
                    .put("repeatRule", item.repeatRule.name)
                    .put("tags", JSONArray(item.tags))
                    .put("attachments", JSONArray(item.attachments))
                    .put("sortOrder", item.sortOrder)
                    .put("completedAtMillis", item.completedAtMillis)
                    .put("createdAtMillis", item.createdAtMillis)
                    .put("updatedAtMillis", item.updatedAtMillis)
            )
        }
        root.put("items", itemsArr)
        return root.toString(2)
    }

    private fun TodoFolder.toValues() = ContentValues().apply {
        put("id", id)
        put("name", name)
        put("kind", kind.name)
        put("is_pinned", if (isPinned) 1 else 0)
        put("sort_order", sortOrder)
        put("is_hidden", if (isHidden) 1 else 0)
        put("color_hex", colorHex)
    }

    private fun TodoItem.toValues() = ContentValues().apply {
        put("id", id)
        put("folder_id", folderId)
        if (parentId != null) put("parent_id", parentId) else putNull("parent_id")
        put("title", title)
        put("note", note)
        put("is_note_mode", if (isNoteMode) 1 else 0)
        put("priority_rank", priority.rank)
        put("status", status.name)
        put("is_pinned", if (isPinned) 1 else 0)
        put("color_hex", colorHex)
        if (startAtMillis != null) put("start_at_millis", startAtMillis) else putNull("start_at_millis")
        if (endAtMillis != null) put("end_at_millis", endAtMillis) else putNull("end_at_millis")
        put("is_range_mode", if (isRangeMode) 1 else 0)
        if (reminderAtMillis != null) put("reminder_at_millis", reminderAtMillis) else putNull("reminder_at_millis")
        put("repeat_rule", repeatRule.name)
        put("tags_json", JSONArray(tags).toString())
        put("attachments_json", JSONArray(attachments).toString())
        put("sort_order", sortOrder)
        if (completedAtMillis != null) put("completed_at_millis", completedAtMillis) else putNull("completed_at_millis")
        put("created_at_millis", createdAtMillis)
        put("updated_at_millis", updatedAtMillis)
    }

    private fun Cursor.toFolder(): TodoFolder = TodoFolder(
        id = getString(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        kind = runCatching { FolderKind.valueOf(getString(getColumnIndexOrThrow("kind"))) }
            .getOrDefault(FolderKind.CUSTOM),
        isPinned = getInt(getColumnIndexOrThrow("is_pinned")) == 1,
        sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
        isHidden = getInt(getColumnIndexOrThrow("is_hidden")) == 1,
        colorHex = getLong(getColumnIndexOrThrow("color_hex")),
    )

    private fun Cursor.toTodoItem(): TodoItem {
        fun optNullableLong(col: String): Long? {
            val idx = getColumnIndexOrThrow(col)
            return if (isNull(idx)) null else getLong(idx)
        }

        fun optNullableString(col: String): String? {
            val idx = getColumnIndexOrThrow(col)
            return if (isNull(idx)) null else getString(idx)
        }

        fun parseStringArray(raw: String): List<String> = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.optString(i) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        return TodoItem(
            id = getString(getColumnIndexOrThrow("id")),
            folderId = getString(getColumnIndexOrThrow("folder_id")),
            parentId = optNullableString("parent_id"),
            title = getString(getColumnIndexOrThrow("title")),
            note = getString(getColumnIndexOrThrow("note")),
            isNoteMode = getInt(getColumnIndexOrThrow("is_note_mode")) == 1,
            priority = Priority.fromRank(getInt(getColumnIndexOrThrow("priority_rank"))),
            status = runCatching { TaskStatus.valueOf(getString(getColumnIndexOrThrow("status"))) }
                .getOrDefault(TaskStatus.ACTIVE),
            isPinned = getInt(getColumnIndexOrThrow("is_pinned")) == 1,
            colorHex = getLong(getColumnIndexOrThrow("color_hex")),
            startAtMillis = optNullableLong("start_at_millis"),
            endAtMillis = optNullableLong("end_at_millis"),
            isRangeMode = getInt(getColumnIndexOrThrow("is_range_mode")) == 1,
            reminderAtMillis = optNullableLong("reminder_at_millis"),
            repeatRule = runCatching { RepeatRule.valueOf(getString(getColumnIndexOrThrow("repeat_rule"))) }
                .getOrDefault(RepeatRule.NONE),
            tags = parseStringArray(getString(getColumnIndexOrThrow("tags_json"))),
            attachments = parseStringArray(getString(getColumnIndexOrThrow("attachments_json"))),
            sortOrder = getInt(getColumnIndexOrThrow("sort_order")),
            completedAtMillis = optNullableLong("completed_at_millis"),
            createdAtMillis = getLong(getColumnIndexOrThrow("created_at_millis")),
            updatedAtMillis = getLong(getColumnIndexOrThrow("updated_at_millis")),
        )
    }
}
