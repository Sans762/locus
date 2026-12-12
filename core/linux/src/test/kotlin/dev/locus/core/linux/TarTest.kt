package dev.locus.core.linux

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TarTest {

    @Test
    fun `extracts regular files and reports copied bytes`() {
        val root = Files.createTempDirectory("locus-tar-test").toFile()
        try {
            var reported = 0L
            Tar.extract(tar("hello.txt", "hello".toByteArray()), root) { reported += it }
            assertEquals("hello", File(root, "hello.txt").readText())
            assertEquals(5L, reported)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `hard links cannot read files outside the extraction root`() {
        val parent = Files.createTempDirectory("locus-tar-hardlink").toFile()
        val root = File(parent, "root").apply { mkdirs() }
        val secret = File(parent, "secret.txt").apply { writeText("private host data") }
        try {
            Tar.extract(hardLinkTar("copied.txt", "../secret.txt"), root)
            assertEquals("private host data", secret.readText())
            assertEquals(false, File(root, "copied.txt").exists())
        } finally {
            parent.deleteRecursively()
        }
    }

    @Test
    fun `propagates cancellation from extraction checkpoints`() {
        val root = Files.createTempDirectory("locus-tar-cancel").toFile()
        try {
            assertFailsWith<kotlinx.coroutines.CancellationException> {
                Tar.extract(tar("large.bin", ByteArray(128 * 1024) { 1 }), root) {
                    throw kotlinx.coroutines.CancellationException("test cancellation")
                }
            }
        } finally {
            root.deleteRecursively()
        }
    }

    private fun hardLinkTar(name: String, link: String): java.io.ByteArrayInputStream {
        val header = ByteArray(512)
        name.toByteArray().copyInto(header)
        octal(header, 100, 8, 0x1a4)
        octal(header, 108, 8, 0)
        octal(header, 116, 8, 0)
        octal(header, 124, 12, 0)
        octal(header, 136, 12, 0)
        header[156] = '1'.code.toByte()
        link.toByteArray().copyInto(header, 157)
        "ustar".toByteArray().copyInto(header, 257)
        header[262] = 0
        header[263] = '0'.code.toByte()
        header[264] = '0'.code.toByte()
        val checksum = header.sumOf { it.toInt() and 0xff }
        octal(header, 148, 8, checksum)
        return java.io.ByteArrayInputStream(header + ByteArray(1024))
    }

    private fun tar(name: String, data: ByteArray): java.io.ByteArrayInputStream {
        val header = ByteArray(512)
        name.toByteArray().copyInto(header)
        octal(header, 100, 8, 0x1a4) // 0644
        octal(header, 108, 8, 0)
        octal(header, 116, 8, 0)
        octal(header, 124, 12, data.size)
        octal(header, 136, 12, 0)
        header[156] = '0'.code.toByte()
        "ustar".toByteArray().copyInto(header, 257)
        header[262] = 0
        header[263] = '0'.code.toByte()
        header[264] = '0'.code.toByte()
        val checksum = header.sumOf { it.toInt() and 0xff }
        octal(header, 148, 8, checksum)
        val out = ByteArrayOutputStream()
        out.write(header)
        out.write(data)
        val padding = (512 - data.size % 512) % 512
        out.write(ByteArray(padding))
        out.write(ByteArray(1024))
        return java.io.ByteArrayInputStream(out.toByteArray())
    }

    private fun octal(target: ByteArray, offset: Int, length: Int, value: Int) {
        val encoded = value.toString(8).padStart(length - 1, '0') + "\u0000"
        encoded.toByteArray().copyInto(target, offset, 0, length)
    }
}
