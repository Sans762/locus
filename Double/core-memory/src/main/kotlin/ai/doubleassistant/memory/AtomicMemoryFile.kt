package ai.doubleassistant.memory

import java.io.File
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64

/** App-private, versioned, atomic memory file. Android internal storage is protected by OS file encryption. */
class AtomicMemoryFile(private val file: File) : MemoryRepository {
    private val lock = Any()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    override fun all(): List<MemoryRecord> = synchronized(lock) {
        if (!file.isFile) return@synchronized emptyList()
        file.readLines(UTF_8).drop(1).mapNotNull(::decode)
    }

    override fun put(record: MemoryRecord) = synchronized(lock) {
        val records = all().associateBy { it.id }.toMutableMap()
        records[record.id] = record
        write(records.values.sortedBy { it.createdAtEpochMs })
    }

    override fun delete(id: String): Boolean = synchronized(lock) {
        val records = all()
        if (records.none { it.id == id }) return@synchronized false
        write(records.filterNot { it.id == id })
        true
    }

    override fun clear() = synchronized(lock) { write(emptyList()) }

    fun exportTo(destination: File) = synchronized(lock) {
        destination.parentFile?.mkdirs()
        val temporary = File(destination.parentFile, destination.name + ".tmp")
        temporary.writeText(encodeFile(all()), UTF_8)
        check(temporary.renameTo(destination)) { "Could not atomically export memory" }
    }

    fun importFrom(source: File, replace: Boolean = false) = synchronized(lock) {
        val imported = source.readLines(UTF_8).let { lines ->
            require(lines.firstOrNull() == HEADER) { "Unsupported memory backup format" }
            lines.drop(1).mapNotNull(::decode)
        }
        val merged = if (replace) emptyMap() else all().associateBy { it.id }
        write((merged.values + imported).associateBy { it.id }.values.toList())
    }

    private fun write(records: List<MemoryRecord>) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(encodeFile(records), UTF_8)
        check(temporary.renameTo(file)) { "Could not atomically save memory" }
    }

    private fun encodeFile(records: List<MemoryRecord>) = buildString {
        appendLine(HEADER)
        records.forEach { record ->
            appendLine(listOf(record.id, record.kind.name, record.key, record.value, record.createdAtEpochMs, record.updatedAtEpochMs)
                .joinToString("\\t") { encoder.encodeToString(it.toString().toByteArray(UTF_8)) })
        }
    }

    private fun decode(line: String): MemoryRecord? = runCatching {
        val fields = line.split('\\t').map { String(decoder.decode(it), UTF_8) }
        require(fields.size == 6)
        MemoryRecord(fields[0], MemoryKind.valueOf(fields[1]), fields[2], fields[3], fields[4].toLong(), fields[5].toLong())
    }.getOrNull()

    private companion object { const val HEADER = "DOUBLE_MEMORY_V1" }
}
