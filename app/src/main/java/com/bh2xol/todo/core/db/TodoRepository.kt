package com.bh2xol.todo.core.db

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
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
import com.bh2xol.todo.core.model.TrashedTaskEntry
import org.json.JSONArray
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID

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
        upsertRow("folders", folder.id, folder.toValues())
    }

    fun renameFolder(folderId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val cv = ContentValues().apply {
            put("name", trimmed)
        }
        dbHelper.writableDatabase.update("folders", cv, "id = ?", arrayOf(folderId))
    }

    fun deleteFolder(folderId: String) {
        if (folderId == TodoFolder.ID_TODAY || folderId == TodoFolder.ID_INBOX || folderId == TodoFolder.ID_SUBSCRIBED_CALENDAR) {
            return
        }
        val all = listAllItems()
        val folderName = listFolders(includeHidden = true).firstOrNull { it.id == folderId }?.name.orEmpty()
        val now = System.currentTimeMillis()
        val rootsInFolder = all.filter { it.folderId == folderId && it.parentId == null }
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            rootsInFolder.forEach { root ->
                val subtree = listOf(root) + TimeConstraintValidator.collectDescendants(root.id, all)
                subtree.forEach { item ->
                    db.insertWithOnConflict(
                        "trashed_items",
                        null,
                        item.toTrashValues(
                            originalFolderName = folderName,
                            rootDeletedId = root.id,
                            deletedAtMillis = now,
                        ),
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
            }
            db.delete("folders", "id = ?", arrayOf(folderId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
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
        if (item.startAtMillis != null && item.endAtMillis != null && item.startAtMillis > item.endAtMillis) {
            return SaveItemResult.InvalidTime(
                TimeValidationResult.InvalidOrder(item.startAtMillis, item.endAtMillis)
            )
        }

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

        upsertRow("todo_items", item.id, item.toValues())
        return SaveItemResult.Success(item)
    }

    fun duplicateSubtree(
        rootId: String,
        titleTransform: (String) -> String,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodoItem? {
        val all = listAllItems()
        val root = all.firstOrNull { it.id == rootId } ?: return null
        val descendants = TimeConstraintValidator.collectDescendants(rootId, all)
        val subtree = listOf(root) + descendants
        val idMap = subtree.associate { it.id to UUID.randomUUID().toString() }

        val copies = subtree.map { orig ->
            val isRoot = orig.id == root.id
            orig.copy(
                id = idMap.getValue(orig.id),
                parentId = if (isRoot) orig.parentId else idMap[orig.parentId],
                title = if (isRoot) titleTransform(orig.title) else orig.title,
                createdAtMillis = nowMillis,
                updatedAtMillis = nowMillis,
            )
        }

        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            copies.forEach { copy ->
                db.insertOrThrow("todo_items", null, copy.toValues())
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return copies.first()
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
        val all = listAllItems()
        val root = all.firstOrNull { it.id == itemId }
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            if (root != null) {
                val folderName = listFolders(includeHidden = true)
                    .firstOrNull { it.id == root.folderId }?.name.orEmpty()
                val now = System.currentTimeMillis()
                val subtree = listOf(root) + TimeConstraintValidator.collectDescendants(root.id, all)
                subtree.forEach { item ->
                    db.insertWithOnConflict(
                        "trashed_items",
                        null,
                        item.toTrashValues(
                            originalFolderName = folderName,
                            rootDeletedId = root.id,
                            deletedAtMillis = now,
                        ),
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
            }
            db.delete("todo_items", "id = ?", arrayOf(itemId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Restore a previously deleted item subtree (root + descendants) in parent-before-child order,
     * preserving original IDs, parent links, tags, attachments, and sortOrder.
     */
    fun restoreItemSubtree(items: List<TodoItem>) {
        if (items.isEmpty()) return
        val validFolderIds = listFolders(includeHidden = true).map { it.id }.toSet()
        val ordered = sortItemsTopologically(items).filter { it.folderId in validFolderIds }
        if (ordered.isEmpty()) return

        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            ordered.forEach { item ->
                upsertRow("todo_items", item.id, item.toValues(), db)
                db.delete("trashed_items", "id = ?", arrayOf(item.id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun listTrashedEntries(): List<TrashedTaskEntry> {
        val allTrashed = mutableListOf<Triple<TodoItem, String, Pair<String, Long>>>()
        dbHelper.readableDatabase.query(
            "trashed_items",
            null,
            null,
            null,
            null,
            null,
            "deleted_at_millis DESC, created_at_millis DESC",
        ).use { c ->
            while (c.moveToNext()) {
                val item = c.toTrashedTodoItem()
                val folderName = c.getString(c.getColumnIndexOrThrow("original_folder_name")) ?: ""
                val rootDeletedId = c.getString(c.getColumnIndexOrThrow("root_deleted_id"))
                val deletedAt = c.getLong(c.getColumnIndexOrThrow("deleted_at_millis"))
                allTrashed.add(Triple(item, folderName, rootDeletedId to deletedAt))
            }
        }
        val grouped = allTrashed.groupBy { it.third.first }
        return grouped.entries.mapNotNull { (rootId, rows) ->
            val rootRow = rows.firstOrNull { it.first.id == rootId } ?: rows.firstOrNull() ?: return@mapNotNull null
            TrashedTaskEntry(
                rootDeletedId = rootId,
                item = rootRow.first,
                originalFolderName = rootRow.second,
                deletedAtMillis = rootRow.third.second,
                subtaskCount = (rows.size - 1).coerceAtLeast(0),
            )
        }.sortedByDescending { it.deletedAtMillis }
    }

    fun restoreFromTrash(rootDeletedId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val rows = mutableListOf<TodoItem>()
        dbHelper.readableDatabase.query(
            "trashed_items",
            null,
            "root_deleted_id = ?",
            arrayOf(rootDeletedId),
            null,
            null,
            null,
        ).use { c ->
            while (c.moveToNext()) {
                rows.add(c.toTrashedTodoItem())
            }
        }
        if (rows.isEmpty()) return false

        val validFolderIds = listFolders(includeHidden = true).map { it.id }.toSet()
        val existingIds = listAllItems().map { it.id }.toSet()
        val restoredIds = rows.map { it.id }.toSet()

        val normalized = rows.map { item ->
            val targetFolder = if (item.folderId in validFolderIds) item.folderId else TodoFolder.ID_INBOX
            val targetParent = if (item.parentId != null && (item.parentId in existingIds || item.parentId in restoredIds)) {
                item.parentId
            } else {
                null
            }
            item.copy(
                folderId = targetFolder,
                parentId = targetParent,
                updatedAtMillis = nowMillis,
            )
        }
        val ordered = sortItemsTopologically(normalized)
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            ordered.forEach { item ->
                upsertRow("todo_items", item.id, item.toValues(), db)
            }
            db.delete("trashed_items", "root_deleted_id = ?", arrayOf(rootDeletedId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return true
    }

    fun permanentlyDeleteFromTrash(rootDeletedId: String) {
        dbHelper.writableDatabase.delete("trashed_items", "root_deleted_id = ?", arrayOf(rootDeletedId))
    }

    fun emptyTrash() {
        dbHelper.writableDatabase.delete("trashed_items", null, null)
    }

    /**
     * Swap the visual order of two sibling items (typically subtasks sharing the same parentId).
     * Normalizes all siblings' `sortOrder` sequentially so reordering works even when initial sortOrders are all 0.
     */
    fun swapSubtaskSortOrder(
        firstId: String,
        secondId: String,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (firstId == secondId) return
        val all = listAllItems()
        val first = all.firstOrNull { it.id == firstId } ?: return
        val second = all.firstOrNull { it.id == secondId } ?: return
        if (first.parentId != second.parentId) return
        if (first.parentId == null && first.folderId != second.folderId) return

        val siblings = if (first.parentId != null) {
            TimeConstraintValidator.sortSubtasks(
                all.filter { it.parentId == first.parentId }
            ).toMutableList()
        } else {
            TimeConstraintValidator.sortByPriority(
                all.filter { it.parentId == null && it.folderId == first.folderId }
            ).toMutableList()
        }

        val idxA = siblings.indexOfFirst { it.id == firstId }
        val idxB = siblings.indexOfFirst { it.id == secondId }
        if (idxA < 0 || idxB < 0) return

        val tmp = siblings[idxA]
        siblings[idxA] = siblings[idxB]
        siblings[idxB] = tmp

        reorderSubtasks(siblings.map { it.id }, nowMillis = nowMillis)
    }

    /**
     * Persist sequential `sortOrder` (`0, 1, 2, ...`) for [orderedIds] inside a single transaction.
     */
    fun reorderSubtasks(
        orderedIds: List<String>,
        nowMillis: Long = System.currentTimeMillis(),
    ) {
        if (orderedIds.isEmpty()) return
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            orderedIds.forEachIndexed { index, id ->
                val cv = ContentValues().apply {
                    put("sort_order", TimeConstraintValidator.MANUAL_ORDER_BASE + index)
                    put("updated_at_millis", nowMillis)
                }
                db.update("todo_items", cv, "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Re-activate completed repeating tasks once the effective date rolls past their completion period.
     * Kept for backward compatibility; delegates to [rolloverRepeatingTasks].
     */
    fun rolloverDailyTasks(currentDayStartMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val zone = ZoneId.systemDefault()
        val effectiveDate = Instant.ofEpochMilli(currentDayStartMillis).atZone(zone).toLocalDate()
        return rolloverRepeatingTasks(effectiveDate = effectiveDate, zone = zone, nowMillis = nowMillis)
    }

    /**
     * Re-activate completed repeating tasks (DAILY, WEEKLY, MONTHLY, YEARLY) whose completion timestamp
     * falls before the current period start, advancing any scheduled timestamps into the current period.
     */
    fun rolloverRepeatingTasks(
        effectiveDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Int {
        val candidates = listAllItems().mapNotNull { item ->
            if (item.repeatRule == RepeatRule.NONE || item.status != TaskStatus.COMPLETED) {
                return@mapNotNull null
            }
            val periodStartDate = periodStartFor(effectiveDate, item.repeatRule)
            val periodStartMillis = periodStartDate.atStartOfDay(zone).toInstant().toEpochMilli()
            if ((item.completedAtMillis ?: 0L) >= periodStartMillis) {
                return@mapNotNull null
            }
            item to periodStartDate
        }
        if (candidates.isEmpty()) return 0

        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            candidates.forEach { (item, periodStartDate) ->
                val steps = computeAdvanceSteps(item, periodStartDate, zone)
                val newStart = item.startAtMillis?.let { advanceMillis(it, item.repeatRule, steps, zone) }
                val newEnd = item.endAtMillis?.let { advanceMillis(it, item.repeatRule, steps, zone) }
                val newReminder = item.reminderAtMillis?.let { advanceMillis(it, item.repeatRule, steps, zone) }

                val cv = ContentValues().apply {
                    put("status", TaskStatus.ACTIVE.name)
                    putNull("completed_at_millis")
                    put("updated_at_millis", nowMillis)
                    if (newStart != null) put("start_at_millis", newStart) else putNull("start_at_millis")
                    if (newEnd != null) put("end_at_millis", newEnd) else putNull("end_at_millis")
                    if (newReminder != null) put("reminder_at_millis", newReminder) else putNull("reminder_at_millis")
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
        upsertRow("pomodoro_sessions", session.id, session.toValues())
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
        upsertRow("habits", habit.id, habit.toValues())
    }

    fun deleteHabit(habitId: String) {
        dbHelper.writableDatabase.delete("habits", "id = ?", arrayOf(habitId))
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
        upsertRow("countdowns", item.id, item.toValues())
    }

    fun deleteCountdown(countdownId: String) {
        dbHelper.writableDatabase.delete("countdowns", "id = ?", arrayOf(countdownId))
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

    /** Export full 6-table local database snapshot as JSON for local backup. */
    fun exportBackupJson(exportedAtMillis: Long = System.currentTimeMillis()): String =
        BackupJsonCodec.encode(
            folders = listFolders(includeHidden = true),
            items = listAllItems(),
            pomodoroSessions = listPomodoroSessions(),
            habits = listHabits(),
            habitLogs = listHabitLogs(),
            countdowns = listCountdowns(),
            exportedAtMillis = exportedAtMillis,
        )

    /**
     * Validate and restore a full 6-table JSON backup inside a single SQLite transaction.
     * Clears tables in reverse FK order and inserts in topological FK order.
     */
    fun importBackupJson(rawJson: String): Result<BackupRestoreSummary> {
        val snapshot = BackupJsonCodec.decode(rawJson).getOrElse { return Result.failure(it) }
        val orderedItems = sortItemsTopologically(snapshot.items)
        val db = dbHelper.writableDatabase
        return runCatching {
            db.beginTransaction()
            try {
                // Clear in reverse FK order
                db.delete("habit_logs", null, null)
                db.delete("habits", null, null)
                db.delete("pomodoro_sessions", null, null)
                db.delete("todo_items", null, null)
                db.delete("folders", null, null)
                db.delete("countdowns", null, null)

                // Insert in topological FK order
                snapshot.folders.forEach { folder ->
                    db.insertOrThrow("folders", null, folder.toValues())
                }
                orderedItems.forEach { item ->
                    db.insertOrThrow("todo_items", null, item.toValues())
                }
                snapshot.pomodoroSessions.forEach { session ->
                    db.insertOrThrow("pomodoro_sessions", null, session.toValues())
                }
                snapshot.habits.forEach { habit ->
                    db.insertOrThrow("habits", null, habit.toValues())
                }
                snapshot.habitLogs.forEach { log ->
                    db.insertOrThrow("habit_logs", null, log.toValues())
                }
                snapshot.countdowns.forEach { countdown ->
                    db.insertOrThrow("countdowns", null, countdown.toValues())
                }

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            BackupRestoreSummary(
                folders = snapshot.folders.size,
                items = orderedItems.size,
                pomodoroSessions = snapshot.pomodoroSessions.size,
                habits = snapshot.habits.size,
                habitLogs = snapshot.habitLogs.size,
                countdowns = snapshot.countdowns.size,
            )
        }
    }

    /**
     * Safe upsert that updates in place first and only inserts if no row existed.
     * Avoids SQLite CONFLICT_REPLACE delete-then-insert behavior that triggers ON DELETE CASCADE / SET NULL.
     */
    private fun upsertRow(
        table: String,
        id: String,
        values: ContentValues,
        db: SQLiteDatabase = dbHelper.writableDatabase,
    ) {
        val updated = db.update(table, values, "id = ?", arrayOf(id))
        if (updated == 0) {
            db.insertOrThrow(table, null, values)
        }
    }

    private fun periodStartFor(effectiveDate: LocalDate, rule: RepeatRule): LocalDate = when (rule) {
        RepeatRule.DAILY -> effectiveDate
        RepeatRule.WEEKLY -> effectiveDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        RepeatRule.MONTHLY -> effectiveDate.withDayOfMonth(1)
        RepeatRule.YEARLY -> effectiveDate.withDayOfYear(1)
        RepeatRule.NONE -> effectiveDate
    }

    private fun computeAdvanceSteps(item: TodoItem, periodStartDate: LocalDate, zone: ZoneId): Long {
        val anchor = item.startAtMillis ?: item.endAtMillis ?: item.reminderAtMillis ?: return 0L
        val anchorDate = Instant.ofEpochMilli(anchor).atZone(zone).toLocalDate()
        if (!anchorDate.isBefore(periodStartDate)) return 0L
        return when (item.repeatRule) {
            RepeatRule.DAILY -> ChronoUnit.DAYS.between(anchorDate, periodStartDate).coerceAtLeast(1L)
            RepeatRule.WEEKLY -> ((ChronoUnit.DAYS.between(anchorDate, periodStartDate) + 6L) / 7L).coerceAtLeast(1L)
            RepeatRule.MONTHLY -> {
                var steps = ChronoUnit.MONTHS.between(anchorDate, periodStartDate).coerceAtLeast(1L)
                while (anchorDate.plusMonths(steps).isBefore(periodStartDate)) steps++
                steps
            }
            RepeatRule.YEARLY -> {
                var steps = ChronoUnit.YEARS.between(anchorDate, periodStartDate).coerceAtLeast(1L)
                while (anchorDate.plusYears(steps).isBefore(periodStartDate)) steps++
                steps
            }
            RepeatRule.NONE -> 0L
        }
    }

    private fun advanceMillis(millis: Long, rule: RepeatRule, steps: Long, zone: ZoneId): Long {
        if (steps <= 0L) return millis
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        val next = when (rule) {
            RepeatRule.DAILY -> zdt.plusDays(steps)
            RepeatRule.WEEKLY -> zdt.plusWeeks(steps)
            RepeatRule.MONTHLY -> zdt.plusMonths(steps)
            RepeatRule.YEARLY -> zdt.plusYears(steps)
            RepeatRule.NONE -> zdt
        }
        return next.toInstant().toEpochMilli()
    }

    private fun sortItemsTopologically(items: List<TodoItem>): List<TodoItem> {
        val itemIds = items.map { it.id }.toSet()
        val remaining = items.toMutableList()
        val emitted = HashSet<String>(items.size)
        val result = ArrayList<TodoItem>(items.size)

        while (remaining.isNotEmpty()) {
            val iter = remaining.iterator()
            var progressed = false
            while (iter.hasNext()) {
                val item = iter.next()
                val parentId = item.parentId
                if (parentId == null || parentId !in itemIds || parentId in emitted) {
                    result.add(item)
                    emitted.add(item.id)
                    iter.remove()
                    progressed = true
                }
            }
            if (!progressed) {
                // Cycle fallback: append remaining items in original order
                result.addAll(remaining)
                break
            }
        }
        return result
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

    private fun PomodoroSession.toValues() = ContentValues().apply {
        put("id", id)
        if (taskId != null) put("task_id", taskId) else putNull("task_id")
        put("duration_minutes", durationMinutes)
        put("started_at_millis", startedAtMillis)
        put("completed_at_millis", completedAtMillis)
    }

    private fun HabitItem.toValues() = ContentValues().apply {
        put("id", id)
        put("name", name)
        put("target_per_week", targetPerWeek)
        put("color_hex", colorHex)
        put("created_at_millis", createdAtMillis)
    }

    private fun HabitLog.toValues() = ContentValues().apply {
        put("habit_id", habitId)
        put("date_epoch_day", dateEpochDay)
        put("completed_at_millis", completedAtMillis)
    }

    private fun CountdownItem.toValues() = ContentValues().apply {
        put("id", id)
        put("title", title)
        put("target_date_epoch_day", targetDateEpochDay)
        put("repeat_yearly", if (repeatYearly) 1 else 0)
        put("is_pinned", if (isPinned) 1 else 0)
        put("color_hex", colorHex)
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

    private fun TodoItem.toTrashValues(
        originalFolderName: String,
        rootDeletedId: String,
        deletedAtMillis: Long,
    ) = ContentValues().apply {
        put("id", id)
        put("original_folder_id", folderId)
        put("original_folder_name", originalFolderName)
        if (parentId != null) put("parent_id", parentId) else putNull("parent_id")
        put("root_deleted_id", rootDeletedId)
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
        put("deleted_at_millis", deletedAtMillis)
    }

    private fun Cursor.toTrashedTodoItem(): TodoItem {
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
            folderId = getString(getColumnIndexOrThrow("original_folder_id")),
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
