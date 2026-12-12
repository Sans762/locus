package ai.doubleassistant.memory

enum class MemoryKind { PREFERENCE, FACT, PROJECT, LESSON }

data class MemoryRecord(
    val id: String,
    val kind: MemoryKind,
    val key: String,
    val value: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long = createdAtEpochMs,
) {
    init {
        require(id.isNotBlank() && key.isNotBlank())
        require(value.isNotBlank())
        require(updatedAtEpochMs >= createdAtEpochMs)
    }
}

interface MemoryRepository {
    fun all(): List<MemoryRecord>
    fun put(record: MemoryRecord)
    fun delete(id: String): Boolean
    fun clear()
}
