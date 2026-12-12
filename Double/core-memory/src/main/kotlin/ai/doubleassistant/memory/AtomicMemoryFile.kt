package ai.doubleassistant.memory

import java.io.File
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64

/**
 * Versioned, app-private memory storage with atomic replacement and strict backup validation.
 * Android internal storage is protected by OS file-based encryption.
 */
class AtomicMemoryFile(private val file: File) : MemoryRepository {
    private val lock = Any()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()

    override fun all(): List<MemoryRecord> = synchronized(lock) {
        if (!file.exists()) return@synchronized emptyList()
        require(file.isFile) { "Memory path is not a regular file" }
        parse(file.readLines(UTF_8))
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
        require(destination.absoluteFile != file.absoluteFile) { "Backup destination must differ from live memory" }
        writeAtomically(destination, encodeFile(all()))
    }

    fun exportEncryptedTo(destination: File, passphrase: CharArray) = synchronized(lock) {
        require(destination.absoluteFile != file.absoluteFile) { "Backup destination must differ from live memory" }
        val plaintext = encodeFile(all()).toByteArray(UTF_8)
        val encrypted = EncryptedMemoryBackup.encrypt(plaintext, passphrase)
        writeAtomically(destination, encrypted)
    }

    fun importFrom(source: File, replace: Boolean = false) = synchronized(lock) {
        require(source.isFile) { "Memory backup does not exist" }
        require(source.absoluteFile != file.absoluteFile) { "Backup source must differ from live memory" }
        val imported = parse(source.readLines(UTF_8))
        val existing = if (replace) emptyMap() else all().associateBy { it.id }
        val merged = (existing.values + imported).associateBy { it.id }.values
        write(merged.sortedBy { it.createdAtEpochMs })
    }

    fun importEncryptedFrom(
        source: File,
        passphrase: CharArray,
        replace: Boolean = false,
    ) = synchronized(lock) {
        require(source.isFile) { "Encrypted memory backup does not exist" }
        require(source.absoluteFile != file.absoluteFile) { "Backup source must differ from live memory" }
        val plaintext = EncryptedMemoryBackup.decrypt(source.readBytes(), passphrase)
        val imported = parse(String(plaintext, UTF_8).lineSequence().toList())
        val existing = if (replace) emptyMap() else all().associateBy { it.id }
        val merged = (existing.values + imported).associateBy { it.id }.values
        write(merged.sortedBy { it.createdAtEpochMs })
    }

    private fun write(records: List<MemoryRecord>) {
        writeAtomically(file, encodeFile(records))
    }

    private fun writeAtomically(destination: File, content: String) =
        writeAtomically(destination, content.toByteArray(UTF_8))

    private fun writeAtomically(destination: File, content: ByteArray) {
        val parent = destination.absoluteFile.parentFile
        check(parent == null || (parent.exists() || parent.mkdirs())) { "Could not create memory directory" }
        val directory = parent ?: File(".").absoluteFile
        val temporary = File.createTempFile(destination.name + ".", ".tmp", directory)
        try {
            temporary.outputStream().use { output -> output.write(content) }
            check(temporary.renameTo(destination)) { "Could not atomically replace memory file" }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun encodeFile(records: List<MemoryRecord>) = buildString {
        appendLine(HEADER)
        records.forEach { record ->
            appendLine(
                listOf(
                    record.id,
                    record.kind.name,
                    record.key,
                    record.value,
                    record.createdAtEpochMs.toString(),
                    record.updatedAtEpochMs.toString(),
                ).joinToString("\t") { encoder.encodeToString(it.toByteArray(UTF_8)) },
            )
        }
    }

    private fun parse(lines: List<String>): List<MemoryRecord> {
        require(lines.firstOrNull() == HEADER) { "Unsupported or corrupt memory format" }
        return lines.drop(1).filter { it.isNotEmpty() }.mapIndexed { index, line ->
            runCatching {
                val fields = line.split('\t').map { String(decoder.decode(it), UTF_8) }
                require(fields.size == 6) { "Invalid field count" }
                MemoryRecord(
                    id = fields[0],
                    kind = MemoryKind.valueOf(fields[1]),
                    key = fields[2],
                    value = fields[3],
                    createdAtEpochMs = fields[4].toLong(),
                    updatedAtEpochMs = fields[5].toLong(),
                )
            }.getOrElse { error ->
                throw IllegalArgumentException("Corrupt memory record at line ${index + 2}", error)
            }
        }
    }

    private companion object {
        const val HEADER = "DOUBLE_MEMORY_V1"
    }
}
