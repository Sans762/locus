package ai.doubleassistant.data

import ai.doubleassistant.agent.ActionReceipt
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class StoredChatMessage(
    val role: String,
    val content: String,
)

/**
 * Private on-device transcript and action-receipt storage. This is not the durable user profile
 * or semantic memory system; those remain separate components.
 */
class LocalChatStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION,
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_MESSAGES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                role TEXT NOT NULL CHECK (role IN ('$ROLE_USER', '$ROLE_ASSISTANT')),
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        createReceiptsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createReceiptsTable(db)
    }

    fun readAll(): List<StoredChatMessage> {
        val result = ArrayList<StoredChatMessage>()
        readableDatabase.query(
            TABLE_MESSAGES,
            arrayOf(COLUMN_ROLE, COLUMN_CONTENT),
            null,
            null,
            null,
            null,
            "id ASC",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += StoredChatMessage(
                    role = cursor.getString(0),
                    content = cursor.getString(1),
                )
            }
        }
        return result
    }

    fun appendUser(content: String) = append(ROLE_USER, content)

    fun appendAssistant(content: String) = append(ROLE_ASSISTANT, content)

    fun appendReceipt(receipt: ActionReceipt) {
        val values = ContentValues().apply {
            put(COLUMN_ACTION_ID, receipt.actionId)
            put(COLUMN_TOOL_NAME, receipt.toolName)
            put(COLUMN_STATE, receipt.state.name)
            put(COLUMN_OUTPUT, receipt.output)
            put(COLUMN_REASON, receipt.reason)
            put(COLUMN_CREATED_AT, System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow(TABLE_RECEIPTS, null, values)
    }

    private fun append(role: String, content: String) {
        require(content.isNotBlank()) { "A stored chat message cannot be blank" }
        val values = ContentValues().apply {
            put(COLUMN_ROLE, role)
            put(COLUMN_CONTENT, content)
            put(COLUMN_CREATED_AT, System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow(TABLE_MESSAGES, null, values)
    }

    private fun createReceiptsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RECEIPTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                action_id TEXT NOT NULL,
                tool_name TEXT NOT NULL,
                state TEXT NOT NULL,
                output TEXT,
                reason TEXT,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    private companion object {
        const val DATABASE_NAME = "double_conversations.db"
        const val DATABASE_VERSION = 2
        const val TABLE_MESSAGES = "messages"
        const val TABLE_RECEIPTS = "action_receipts"
        const val COLUMN_ROLE = "role"
        const val COLUMN_CONTENT = "content"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_ACTION_ID = "action_id"
        const val COLUMN_TOOL_NAME = "tool_name"
        const val COLUMN_STATE = "state"
        const val COLUMN_OUTPUT = "output"
        const val COLUMN_REASON = "reason"
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}
