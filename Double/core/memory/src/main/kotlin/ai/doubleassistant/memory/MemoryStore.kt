package ai.doubleassistant.memory

import java.io.File
import java.util.Properties
import java.util.UUID

/** A small, inspectable, file-backed memory store. It never transmits data. */
data class MemoryRecord(
    val id: String,
    val category: String,
    val content: String,
    val createdAtEpochMillis: Long,
)

class MemoryStore(private val file: File) {
    private val lock = Any()

    fun put(category: String, content: String, nowEpochMillis: Long = System.currentTimeMillis()): MemoryRecord {
        require(category.isNotBlank()) { "category must not be blank" }
        require(content.isNotBlank()) { "content must not be blank" }
        val record = MemoryRecord(UUID.randomUUID().toString(), category.trim(), content.trim(), nowEpochMillis)
        synchronized(lock) {
            val properties = load()
            properties.setProperty("${record.id}.category", record.category)
            properties.setProperty("${record.id}.content", record.content)
            properties.setProperty("${record.id}.created", record.createdAtEpochMillis.toString())
            save(properties)
        }
        return record
    }

    fun all(): List<MemoryRecord> = synchronized(lock) {
        val properties = load()
        properties.stringPropertyNames()
            .filter { it.endsWith(".category") }
            .mapNotNull { key ->
                val id = key.removeSuffix(".category")
                val category = properties.getProperty(key) ?: return@mapNotNull null
                val content = properties.getProperty("$id.content") ?: return@mapNotNull null
                val created = properties.getProperty("$id.created")?.toLongOrNull() ?: return@mapNotNull null
                MemoryRecord(id, category, content, created)
            }
            .sortedBy { it.createdAtEpochMillis }
    }

    fun search(query: String): List<MemoryRecord> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return all().filter {
            it.category.contains(needle, ignoreCase = true) ||
                it.content.contains(needle, ignoreCase = true)
        }
    }

    fun delete(id: String): Boolean = synchronized(lock) {
        val properties = load()
        val existed = properties.containsKey("$id.category")
        properties.remove("$id.category")
        properties.remove("$id.content")
        properties.remove("$id.created")
        if (existed) save(properties)
        existed
    }

    fun exportTo(destination: File) = synchronized(lock) {
        destination.parentFile?.mkdirs()
        file.copyTo(destination, overwrite = true)
    }

    fun importFrom(source: File, replace: Boolean = false) = synchronized(lock) {
        require(source.isFile) { "Import source does not exist" }
        val incoming = Properties().apply { source.inputStream().use(::load) }
        validate(incoming)
        val merged = if (replace) incoming else load().apply {
            incoming.stringPropertyNames().forEach { key ->
                if (key.endsWith(".category")) {
                    val id = key.removeSuffix(".category")
                    if (!containsKey("$id.category")) {
                        listOf("category", "content", "created").forEach { suffix ->
                            incoming.getProperty("$id.$suffix")?.let { setProperty("$id.$suffix", it) }
                        }
                    }
                }
            }
        }
        save(merged)
    }

    private fun load(): Properties = Properties().also { properties ->
        if (file.isFile) file.inputStream().use(properties::load)
    }

    private fun save(properties: Properties) {
        file.parentFile?.mkdirs()
        file.outputStream().use { properties.store(it, "Double local memory") }
    }

    private fun validate(properties: Properties) {
        properties.stringPropertyNames().filter { it.endsWith(".category") }.forEach { key ->
            val id = key.removeSuffix(".category")
            require(!properties.getProperty("$id.content").isNullOrBlank()) { "Invalid memory record: $id" }
            require(properties.getProperty("$id.created")?.toLongOrNull() != null) { "Invalid timestamp: $id" }
        }
    }
}
