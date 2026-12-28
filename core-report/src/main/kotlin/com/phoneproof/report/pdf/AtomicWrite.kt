package com.phoneproof.report.pdf

import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Writes [target] through a temporary file, so [target] only ever exists complete.
 *
 * PdfDocument.writeTo catches an error from the stream, logs it and returns normally, so the error
 * is remembered here and rethrown.
 */
internal fun writeAtomically(
    target: File,
    open: (File) -> OutputStream = ::FileOutputStream,
    write: (OutputStream) -> Unit,
) {
    target.parentFile?.mkdirs()
    val temp = File(target.path + ".tmp")
    try {
        val stream = RememberingStream(open(temp))
        stream.use {
            write(it)
            it.flush()
        }
        stream.failure?.let { throw it }
        if (!temp.renameTo(target)) throw IOException("Could not move the finished report into place")
    } finally {
        temp.delete()
    }
}

private class RememberingStream(out: OutputStream) : FilterOutputStream(out) {
    var failure: IOException? = null
        private set

    override fun write(b: Int) = remembering { out.write(b) }

    override fun write(b: ByteArray, off: Int, len: Int) = remembering { out.write(b, off, len) }

    override fun flush() = remembering { out.flush() }

    private fun remembering(block: () -> Unit) {
        try {
            block()
        } catch (e: IOException) {
            failure = e
            throw e
        }
    }
}
