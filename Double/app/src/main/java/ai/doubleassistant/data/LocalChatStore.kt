package ai.doubleassistant.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class StoredChatMessage(
    val role: String,
    val content: String,
)

/**
 * Private on-device transcript storage. This is conversation history, not the durable user profile
 * or semantic memory system; those are separate planned components.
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
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema changes must be added as explicit, data-preserving migrations.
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

    private fun append(role: String, content: String) {
        require(content.isNotBlank()) { "A stored chat message cannot be blank" }
        val values = ContentValues().apply {
            put(COLUMN_ROLE, role)
            put(COLUMN_CONTENT, content)
            put(COLUMN_CREATED_AT, System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow(TABLE_MESSAGES, null, values)
    }

    private companion object {
        const val DATABASE_NAME = "double_conversations.db"
        const val DATABASE_VERSION = 1
        const val TABLE_MESSAGES = "messages"
        const val COLUMN_ROLE = "role"
        const val COLUMN_CONTENT = "content"
        const val COLUMN_CREATED_AT = "created_at"
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}
