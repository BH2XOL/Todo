package com.bh2xol.todo.core.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.bh2xol.todo.core.model.FolderKind
import com.bh2xol.todo.core.model.TodoFolder

/**
 * Local-first SQLite database with WAL mode and foreign key cascading enabled.
 */
class TodoDatabaseHelper(
    context: Context,
    dbName: String = DEFAULT_DB_NAME,
) : SQLiteOpenHelper(context, dbName, null, DB_VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE folders (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                kind TEXT NOT NULL,
                is_pinned INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL DEFAULT 0,
                is_hidden INTEGER NOT NULL DEFAULT 0,
                color_hex INTEGER NOT NULL DEFAULT 4278933456
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE todo_items (
                id TEXT PRIMARY KEY,
                folder_id TEXT NOT NULL,
                parent_id TEXT NULL,
                title TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                is_note_mode INTEGER NOT NULL DEFAULT 0,
                priority_rank INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                is_pinned INTEGER NOT NULL DEFAULT 0,
                color_hex INTEGER NOT NULL DEFAULT 4278933456,
                start_at_millis INTEGER NULL,
                end_at_millis INTEGER NULL,
                is_range_mode INTEGER NOT NULL DEFAULT 0,
                reminder_at_millis INTEGER NULL,
                repeat_rule TEXT NOT NULL DEFAULT 'NONE',
                tags_json TEXT NOT NULL DEFAULT '[]',
                attachments_json TEXT NOT NULL DEFAULT '[]',
                sort_order INTEGER NOT NULL DEFAULT 0,
                completed_at_millis INTEGER NULL,
                created_at_millis INTEGER NOT NULL,
                updated_at_millis INTEGER NOT NULL,
                FOREIGN KEY (folder_id) REFERENCES folders(id) ON DELETE CASCADE,
                FOREIGN KEY (parent_id) REFERENCES todo_items(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_items_folder ON todo_items(folder_id)")
        db.execSQL("CREATE INDEX idx_items_parent ON todo_items(parent_id)")
        db.execSQL("CREATE INDEX idx_items_time ON todo_items(start_at_millis, end_at_millis)")

        db.execSQL(
            """
            CREATE TABLE pomodoro_sessions (
                id TEXT PRIMARY KEY,
                task_id TEXT NULL,
                duration_minutes INTEGER NOT NULL,
                started_at_millis INTEGER NOT NULL,
                completed_at_millis INTEGER NOT NULL,
                FOREIGN KEY (task_id) REFERENCES todo_items(id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE habits (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                target_per_week INTEGER NOT NULL DEFAULT 7,
                color_hex INTEGER NOT NULL DEFAULT 4278933456,
                created_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE habit_logs (
                habit_id TEXT NOT NULL,
                date_epoch_day INTEGER NOT NULL,
                completed_at_millis INTEGER NOT NULL,
                PRIMARY KEY (habit_id, date_epoch_day),
                FOREIGN KEY (habit_id) REFERENCES habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE countdowns (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                target_date_epoch_day INTEGER NOT NULL,
                repeat_yearly INTEGER NOT NULL DEFAULT 0,
                is_pinned INTEGER NOT NULL DEFAULT 0,
                color_hex INTEGER NOT NULL DEFAULT 4278933456
            )
            """.trimIndent()
        )

        createTrashTable(db)

        seedDefaultFolders(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                UPDATE folders
                SET is_hidden = 1
                WHERE id = '${TodoFolder.ID_SUBSCRIBED_CALENDAR}'
                  AND NOT EXISTS (SELECT 1 FROM todo_items WHERE folder_id = '${TodoFolder.ID_SUBSCRIBED_CALENDAR}')
                """.trimIndent()
            )
        }
        if (oldVersion < 3) {
            createTrashTable(db)
        }
    }

    private fun createTrashTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS trashed_items (
                id TEXT PRIMARY KEY,
                original_folder_id TEXT NOT NULL,
                original_folder_name TEXT NOT NULL DEFAULT '',
                parent_id TEXT NULL,
                root_deleted_id TEXT NOT NULL,
                title TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                is_note_mode INTEGER NOT NULL DEFAULT 0,
                priority_rank INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                is_pinned INTEGER NOT NULL DEFAULT 0,
                color_hex INTEGER NOT NULL DEFAULT 4278933456,
                start_at_millis INTEGER NULL,
                end_at_millis INTEGER NULL,
                is_range_mode INTEGER NOT NULL DEFAULT 0,
                reminder_at_millis INTEGER NULL,
                repeat_rule TEXT NOT NULL DEFAULT 'NONE',
                tags_json TEXT NOT NULL DEFAULT '[]',
                attachments_json TEXT NOT NULL DEFAULT '[]',
                sort_order INTEGER NOT NULL DEFAULT 0,
                completed_at_millis INTEGER NULL,
                created_at_millis INTEGER NOT NULL,
                updated_at_millis INTEGER NOT NULL,
                deleted_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trashed_deleted_at ON trashed_items(deleted_at_millis DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_trashed_root ON trashed_items(root_deleted_id)")
    }

    private fun seedDefaultFolders(db: SQLiteDatabase) {
        val defaults = listOf(
            TodoFolder(
                id = TodoFolder.ID_TODAY,
                name = "今天",
                kind = FolderKind.TODAY,
                isPinned = true,
                sortOrder = 0,
            ),
            TodoFolder(
                id = TodoFolder.ID_INBOX,
                name = "收集箱",
                kind = FolderKind.INBOX,
                isPinned = true,
                sortOrder = 1,
            ),
            TodoFolder(
                id = TodoFolder.ID_SUBSCRIBED_CALENDAR,
                name = "订阅日历",
                kind = FolderKind.SUBSCRIBED_CALENDAR,
                isPinned = true,
                sortOrder = 2,
                isHidden = true,
            ),
        )
        defaults.forEach { folder ->
            val values = ContentValues().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("kind", folder.kind.name)
                put("is_pinned", if (folder.isPinned) 1 else 0)
                put("sort_order", folder.sortOrder)
                put("is_hidden", if (folder.isHidden) 1 else 0)
                put("color_hex", folder.colorHex)
            }
            db.insertWithOnConflict("folders", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    companion object {
        const val DEFAULT_DB_NAME = "todo_local.db"
        const val DB_VERSION = 3
    }
}
