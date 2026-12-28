package com.phoneproof.report.pdf

import java.io.File
import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AtomicWriteTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a finished write lands under its final name`() {
        val target = File(folder.root, "reports/a.pdf")

        writeAtomically(target) { it.write("whole".toByteArray()) }

        assertEquals("whole", target.readText())
        assertEquals(listOf("a.pdf"), target.parentFile!!.list()!!.toList())
    }

    /** PdfDocument.writeTo logs a failed write and returns as if it had worked. */
    @Test
    fun `an error the writer swallowed still fails, and leaves no file`() {
        val target = File(folder.root, "a.pdf")
        val fullDisk: (File) -> OutputStream = { file ->
            file.writeText("half")
            object : OutputStream() {
                override fun write(b: Int): Unit = throw IOException("No space left on device")
            }
        }

        assertThrows(IOException::class.java) {
            writeAtomically(target, fullDisk) { runCatching { it.write(ByteArray(8)) } }
        }
        assertFalse(target.exists())
        assertEquals(emptyList<String>(), folder.root.list()!!.toList())
    }
}
