package com.doubleassistant.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.doubleassistant.runtime.ChatTurn

data class MemoryRecord(
    val id: Long,
    val category: String,
    val title: String,
    val content: String,
    val tags: String,
    val updatedAt: Long,
    val pinned: Boolean
)

class DoubleDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "double_local.db",
    null,
    DATABASE_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE chat_messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                conversation_id TEXT NOT NULL DEFAULT 'main',
                role TEXT NOT NULL CHECK(role IN ('user','assistant')),
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX chat_messages_conversation_id_idx ON chat_messages(conversation_id, id)")
        db.execSQL(
            """
            CREATE TABLE memories (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                tags TEXT NOT NULL DEFAULT '',
                source TEXT NOT NULL DEFAULT 'user',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX memories_category_updated_idx ON memories(category, updated_at DESC)")
        db.execSQL("CREATE TABLE agent_audit (id INTEGER PRIMARY KEY AUTOINCREMENT, tool_name TEXT NOT NULL, risk TEXT NOT NULL, outcome TEXT NOT NULL, duration_ms INTEGER NOT NULL, created_at INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS agent_audit (id INTEGER PRIMARY KEY AUTOINCREMENT, tool_name TEXT NOT NULL, risk TEXT NOT NULL, outcome TEXT NOT NULL, duration_ms INTEGER NOT NULL, created_at INTEGER NOT NULL)")
        }
    }

    fun loadChat(limit: Int = 100): List<ChatTurn> {
        val result = mutableListOf<ChatTurn>()
        readableDatabase.query(
            "chat_messages",
            arrayOf("role", "content"),
            "conversation_id = ?",
            arrayOf("main"),
            null,
            null,
            "id DESC",
            limit.coerceIn(1, 500).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += ChatTurn(cursor.getString(0), cursor.getString(1))
            }
        }
        return result.asReversed()
    }

    fun insertChat(turn: ChatTurn) {
        require(turn.role == "user" || turn.role == "assistant")
        require(turn.content.isNotBlank() && turn.content.length <= 64_000)
        val values = ContentValues().apply {
            put("conversation_id", "main")
            put("role", turn.role)
            put("content", turn.content)
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow("chat_messages", null, values)
        writableDatabase.execSQL(
            "DELETE FROM chat_messages WHERE conversation_id = 'main' AND id NOT IN " +
                "(SELECT id FROM chat_messages WHERE conversation_id = 'main' ORDER BY id DESC LIMIT 500)"
        )
    }

    fun recordAudit(event: com.doubleassistant.agent.ToolAuditEvent) {
        val values = ContentValues().apply {
            put("tool_name", event.toolName)
            put("risk", event.risk.name)
            put("outcome", event.outcome)
            put("duration_ms", event.durationMillis)
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow("agent_audit", null, values)
        writableDatabase.execSQL("DELETE FROM agent_audit WHERE id NOT IN (SELECT id FROM agent_audit ORDER BY id DESC LIMIT 500)")
    }

    fun loadAudit(limit: Int = 50): List<String> {
        val result = mutableListOf<String>()
        readableDatabase.query(
            "agent_audit",
            arrayOf("tool_name", "risk", "outcome", "duration_ms"),
            null, null, null, null, "id DESC",
            limit.coerceIn(1, 10_000).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += cursor.getString(0) + " · " + cursor.getString(1) + " · " +
                    cursor.getString(2) + " · " + cursor.getLong(3) + " ms"
            }
        }
        return result
    }
    fun clearChat() {
        writableDatabase.delete("chat_messages", "conversation_id = ?", arrayOf("main"))
    }

    fun saveMemory(category: String, title: String, content: String, tags: String = ""): Long {
        require(category in MEMORY_CATEGORIES)
        require(title.isNotBlank() && title.length <= 120)
        require(content.isNotBlank() && content.length <= 8_000)
        require(tags.length <= 500)
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("category", category)
            put("title", title.trim())
            put("content", content.trim())
            put("tags", tags.trim())
            put("source", "user")
            put("created_at", now)
            put("updated_at", now)
        }
        return writableDatabase.insertOrThrow("memories", null, values)
    }

    fun searchMemories(query: String = "", limit: Int = 100): List<MemoryRecord> {
        val cleaned = query.trim().take(120)
        val selection: String?
        val args: Array<String>?
        if (cleaned.isEmpty()) {
            selection = null
            args = null
        } else {
            selection = "title LIKE ? OR content LIKE ? OR tags LIKE ?"
            val pattern = "%" + cleaned.replace("%", "\\%").replace("_", "\\_") + "%"
            args = arrayOf(pattern, pattern, pattern)
        }
        val result = mutableListOf<MemoryRecord>()
        readableDatabase.query(
            "memories",
            arrayOf("id", "category", "title", "content", "tags", "updated_at", "pinned"),
            selection,
            args,
            null,
            null,
            "pinned DESC, updated_at DESC",
            limit.coerceIn(1, 10_000).toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += MemoryRecord(
                    id = cursor.getLong(0),
                    category = cursor.getString(1),
                    title = cursor.getString(2),
                    content = cursor.getString(3),
                    tags = cursor.getString(4),
                    updatedAt = cursor.getLong(5),
                    pinned = cursor.getInt(6) != 0
                )
            }
        }
        return result
    }


    fun exportMemoryJson(): String {
        val records = org.json.JSONArray()
        searchMemories(limit = 10_000).forEach { memory ->
            records.put(org.json.JSONObject()
                .put("category", memory.category)
                .put("title", memory.title)
                .put("content", memory.content)
                .put("tags", memory.tags)
                .put("updatedAt", memory.updatedAt)
                .put("pinned", memory.pinned))
        }
        return org.json.JSONObject()
            .put("schema", "double.memory")
            .put("version", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("memories", records)
            .toString()
    }

    /** Validates the entire payload before opening a transaction; merge avoids destructive restore. */
    fun importMemoryJson(payload: String): Int {
        require(payload.toByteArray(Charsets.UTF_8).size <= 12 * 1024 * 1024) { "Backup is too large." }
        val root = org.json.JSONObject(payload)
        require(root.getString("schema") == "double.memory" && root.getInt("version") == 1) {
            "Unsupported memory backup schema."
        }
        val records = root.getJSONArray("memories")
        require(records.length() <= 10_000) { "Backup contains too many memory records." }
        val validated = (0 until records.length()).map { index ->
            val item = records.getJSONObject(index)
            val category = item.getString("category")
            val title = item.getString("title").trim()
            val content = item.getString("content").trim()
            val tags = item.optString("tags", "")
            require(category in MEMORY_CATEGORIES)
            require(title.isNotBlank() && title.length <= 120)
            require(content.isNotBlank() && content.length <= 8_000)
            require(tags.length <= 500)
            MemoryImport(category, title, content, tags, item.optBoolean("pinned", false))
        }
        val db = writableDatabase
        var imported = 0
        db.beginTransaction()
        try {
            validated.forEach { item ->
                val exists = db.query(
                    "memories", arrayOf("id"),
                    "category = ? AND title = ? AND content = ?",
                    arrayOf(item.category, item.title, item.content), null, null, null, "1"
                ).use { it.moveToFirst() }
                if (!exists) {
                    val values = ContentValues().apply {
                        put("category", item.category)
                        put("title", item.title)
                        put("content", item.content)
                        put("tags", item.tags)
                        put("source", "backup")
                        put("created_at", System.currentTimeMillis())
                        put("updated_at", System.currentTimeMillis())
                        put("pinned", if (item.pinned) 1 else 0)
                    }
                    db.insertOrThrow("memories", null, values)
                    imported++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return imported
    }

    private data class MemoryImport(
        val category: String, val title: String, val content: String, val tags: String, val pinned: Boolean
    )

    fun updateMemory(id: Long, category: String, title: String, content: String, tags: String = ""): Int {
        require(category in MEMORY_CATEGORIES)
        require(title.isNotBlank() && title.length <= 120)
        require(content.isNotBlank() && content.length <= 8_000)
        require(tags.length <= 500)
        val values = ContentValues().apply {
            put("category", category)
            put("title", title.trim())
            put("content", content.trim())
            put("tags", tags.trim())
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update("memories", values, "id = ?", arrayOf(id.toString()))
    }
    fun deleteMemory(id: Long): Int =
        writableDatabase.delete("memories", "id = ?", arrayOf(id.toString()))

    companion object {
        private const val DATABASE_VERSION = 2
        val MEMORY_CATEGORIES = setOf("profile", "event", "project", "skill", "knowledge")
    }
}



