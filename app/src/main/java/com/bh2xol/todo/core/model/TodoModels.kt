package com.bh2xol.todo.core.model

/**
 * Navigation modules in the left vertical rail (top to bottom).
 * Settings is always visible; all others can be toggled hidden in Settings.
 */
enum class NavModule(val key: String, val hideable: Boolean = true) {
    TODO("todo"),
    CALENDAR("calendar"),
    SEARCH("search"),
    QUADRANT("quadrant"),
    POMODORO("pomodoro"),
    HABIT("habit"),
    COUNTDOWN("countdown"),
    ASSISTANT("assistant"),
    SETTINGS("settings", hideable = false),
}

/**
 * Priority levels mapped to flag colors and the 4 quadrants.
 * Higher rank always sorts first.
 */
enum class Priority(val rank: Int, val quadrant: Int) {
    HIGH(rank = 3, quadrant = 1),
    MEDIUM(rank = 2, quadrant = 2),
    LOW(rank = 1, quadrant = 3),
    NONE(rank = 0, quadrant = 4),
    ;

    companion object {
        fun fromRank(rank: Int): Priority = entries.firstOrNull { it.rank == rank } ?: NONE
    }
}

/**
 * Lifecycle state of a task or main idea.
 * ABANDONED sits in the completed bucket with an "abandoned" badge; clicking it again restores ACTIVE.
 */
enum class TaskStatus {
    ACTIVE,
    COMPLETED,
    ABANDONED,
    ;

    val isDoneOrAbandoned: Boolean
        get() = this == COMPLETED || this == ABANDONED
}

enum class RepeatRule {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

enum class FolderKind {
    TODAY,
    INBOX,
    SUBSCRIBED_CALENDAR,
    CUSTOM,
}

data class TodoFolder(
    val id: String,
    val name: String,
    val kind: FolderKind,
    val isPinned: Boolean = kind != FolderKind.CUSTOM,
    val sortOrder: Int = 0,
    val isHidden: Boolean = false,
    val colorHex: Long = 0xFF0B57D0,
) {
    companion object {
        const val ID_TODAY = "today"
        const val ID_INBOX = "inbox"
        const val ID_SUBSCRIBED_CALENDAR = "subscribed_calendar"
        const val ID_TRASH = "__trash__"
    }
}

/**
 * Core domain item representing both top-level Main Ideas / Parent Tasks (parentId == null)
 * and hierarchical outline children/grandchildren (1, 1.1, 1.2, ...).
 */
data class TodoItem(
    val id: String,
    val folderId: String,
    val parentId: String? = null,
    val title: String,
    val note: String = "",
    val isNoteMode: Boolean = false,
    val priority: Priority = Priority.NONE,
    val status: TaskStatus = TaskStatus.ACTIVE,
    val isPinned: Boolean = false,
    val colorHex: Long = DefaultParentPalette.first(),
    val startAtMillis: Long? = null,
    val endAtMillis: Long? = null,
    val isRangeMode: Boolean = false,
    val reminderAtMillis: Long? = null,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val tags: List<String> = emptyList(),
    val attachments: List<String> = emptyList(),
    val sortOrder: Int = 0,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = createdAtMillis,
) {
    fun toggleAbandon(nowMillis: Long = System.currentTimeMillis()): TodoItem {
        return if (status == TaskStatus.ABANDONED) {
            copy(status = TaskStatus.ACTIVE, completedAtMillis = null, updatedAtMillis = nowMillis)
        } else {
            copy(status = TaskStatus.ABANDONED, completedAtMillis = nowMillis, updatedAtMillis = nowMillis)
        }
    }

    fun toggleComplete(nowMillis: Long = System.currentTimeMillis()): TodoItem {
        return if (status.isDoneOrAbandoned) {
            copy(status = TaskStatus.ACTIVE, completedAtMillis = null, updatedAtMillis = nowMillis)
        } else {
            copy(status = TaskStatus.COMPLETED, completedAtMillis = nowMillis, updatedAtMillis = nowMillis)
        }
    }
}

data class TrashedTaskEntry(
    val rootDeletedId: String,
    val item: TodoItem,
    val originalFolderName: String,
    val deletedAtMillis: Long,
    val subtaskCount: Int,
)

data class PomodoroSession(
    val id: String,
    val taskId: String?,
    val durationMinutes: Int,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
)

data class HabitItem(
    val id: String,
    val name: String,
    val targetPerWeek: Int = 7,
    val colorHex: Long = 0xFF0B57D0,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class HabitLog(
    val habitId: String,
    val dateEpochDay: Long,
    val completedAtMillis: Long,
)

data class CountdownItem(
    val id: String,
    val title: String,
    val targetDateEpochDay: Long,
    val repeatYearly: Boolean = false,
    val isPinned: Boolean = false,
    val colorHex: Long = 0xFF0B57D0,
)

object DefaultParentPalette {
    val colors: List<Long> = listOf(
        0xFF0B57D0,
        0xFF006A6A,
        0xFF6750A4,
        0xFFB3261E,
        0xFF7D5700,
        0xFF1E8E3E,
        0xFF0277BD,
        0xFF8E24AA,
    )

    fun first(): Long = colors.first()

    fun nextForCount(existingParentCount: Int): Long =
        colors[Math.floorMod(existingParentCount, colors.size)]
}
