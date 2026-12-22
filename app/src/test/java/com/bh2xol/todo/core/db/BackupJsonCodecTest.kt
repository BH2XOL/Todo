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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonCodecTest {

    @Test
    fun `full 6-table backup snapshot roundtrips cleanly`() {
        val snapshot = BackupSnapshot(
            schemaVersion = BackupJsonCodec.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = 1_700_000_000_000L,
            folders = listOf(
                TodoFolder(
                    id = TodoFolder.ID_INBOX,
                    name = "收集箱",
                    kind = FolderKind.INBOX,
                    isPinned = true,
                    sortOrder = 1,
                    isHidden = false,
                    colorHex = 0xFF0B57D0,
                ),
                TodoFolder(
                    id = "custom_1",
                    name = "项目",
                    kind = FolderKind.CUSTOM,
                    isPinned = false,
                    sortOrder = 5,
                    isHidden = true,
                    colorHex = 0xFF006A6A,
                ),
            ),
            items = listOf(
                TodoItem(
                    id = "root_1",
                    folderId = "custom_1",
                    parentId = null,
                    title = "发布版本",
                    note = "完整备注",
                    isNoteMode = false,
                    priority = Priority.HIGH,
                    status = TaskStatus.ACTIVE,
                    isPinned = true,
                    colorHex = 0xFF6750A4,
                    startAtMillis = 1_700_000_000_000L,
                    endAtMillis = 1_700_086_400_000L,
                    isRangeMode = true,
                    reminderAtMillis = 1_700_003_600_000L,
                    repeatRule = RepeatRule.WEEKLY,
                    tags = listOf("release", "mobile"),
                    attachments = listOf("/storage/doc.pdf"),
                    sortOrder = 2,
                    completedAtMillis = null,
                    createdAtMillis = 1_699_999_000_000L,
                    updatedAtMillis = 1_699_999_500_000L,
                ),
                TodoItem(
                    id = "child_1",
                    folderId = "custom_1",
                    parentId = "root_1",
                    title = "回归测试",
                    note = "",
                    isNoteMode = true,
                    priority = Priority.MEDIUM,
                    status = TaskStatus.COMPLETED,
                    isPinned = false,
                    colorHex = 0xFF0B57D0,
                    startAtMillis = null,
                    endAtMillis = null,
                    isRangeMode = false,
                    reminderAtMillis = null,
                    repeatRule = RepeatRule.NONE,
                    tags = emptyList(),
                    attachments = emptyList(),
                    sortOrder = 0,
                    completedAtMillis = 1_700_010_000_000L,
                    createdAtMillis = 1_699_999_100_000L,
                    updatedAtMillis = 1_700_010_000_000L,
                ),
            ),
            pomodoroSessions = listOf(
                PomodoroSession(
                    id = "pomo_1",
                    taskId = "root_1",
                    durationMinutes = 25,
                    startedAtMillis = 1_700_001_000_000L,
                    completedAtMillis = 1_700_002_500_000L,
                ),
                PomodoroSession(
                    id = "pomo_2",
                    taskId = null,
                    durationMinutes = 15,
                    startedAtMillis = 1_700_003_000_000L,
                    completedAtMillis = 1_700_003_900_000L,
                ),
            ),
            habits = listOf(
                HabitItem(
                    id = "habit_1",
                    name = "晨跑",
                    targetPerWeek = 5,
                    colorHex = 0xFF1E8E3E,
                    createdAtMillis = 1_699_000_000_000L,
                ),
            ),
            habitLogs = listOf(
                HabitLog(
                    habitId = "habit_1",
                    dateEpochDay = 19675L,
                    completedAtMillis = 1_700_000_123_000L,
                ),
            ),
            countdowns = listOf(
                CountdownItem(
                    id = "cd_1",
                    title = "新年",
                    targetDateEpochDay = 20089L,
                    repeatYearly = true,
                    isPinned = true,
                    colorHex = 0xFFB3261E,
                ),
            ),
        )

        val encoded = BackupJsonCodec.encode(snapshot)
        val decoded = BackupJsonCodec.decode(encoded).getOrThrow()

        assertEquals(snapshot, decoded)
        assertNull(decoded.items[0].parentId)
        assertNull(decoded.items[0].completedAtMillis)
        assertNull(decoded.pomodoroSessions[1].taskId)
    }

    @Test
    fun `decodes v1 backup missing optional tables as empty lists`() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "exportedAtMillis": 12345,
              "folders": [
                {"id": "inbox", "name": "收集箱", "kind": "INBOX"}
              ],
              "items": []
            }
        """.trimIndent()

        val decoded = BackupJsonCodec.decode(v1Json).getOrThrow()
        assertEquals(1, decoded.schemaVersion)
        assertEquals(1, decoded.folders.size)
        assertTrue(decoded.items.isEmpty())
        assertTrue(decoded.pomodoroSessions.isEmpty())
        assertTrue(decoded.habits.isEmpty())
        assertTrue(decoded.habitLogs.isEmpty())
        assertTrue(decoded.countdowns.isEmpty())
    }

    @Test
    fun `rejects invalid or malformed backup json`() {
        assertTrue(BackupJsonCodec.decode("").isFailure)
        assertTrue(BackupJsonCodec.decode("{not valid json").isFailure)
        assertTrue(BackupJsonCodec.decode("""{"folders": [], "items": []}""").isFailure)
        assertTrue(BackupJsonCodec.decode("""{"schemaVersion": 0, "folders": [], "items": []}""").isFailure)
        assertTrue(BackupJsonCodec.decode("""{"schemaVersion": 2, "folders": []}""").isFailure)
        assertTrue(
            BackupJsonCodec.decode(
                """{"schemaVersion": 2, "folders": [], "items": [{"id": "", "folderId": "inbox", "title": "Bad"}]}"""
            ).isFailure
        )
        assertTrue(
            BackupJsonCodec.decode(
                """{"schemaVersion": 2, "folders": [], "items": [], "habits": "not-an-array"}"""
            ).isFailure
        )
    }
}
