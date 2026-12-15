package com.vknxworks.cordctrl.data.discord

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The Gateway's zlib-stream transport compression: one inflate context for the whole connection; a message is
 * complete when a frame ends with the Z_SYNC_FLUSH marker 00 00 FF FF.
 */
class ZlibStream {
    private val inflater = Inflater()
    private val buf = ByteArrayOutputStream()
    private val chunk = ByteArray(64 * 1024)

    /** Adds a binary frame; returns the message once one is complete (null: wait for more). Throws on bad data. */
    fun push(data: ByteArray): String? {
        buf.write(data)
        val all = buf.toByteArray()
        if (all.size < 4 || !endsWithSuffix(all)) return null
        buf.reset()
        inflater.setInput(all)
        val out = ByteArrayOutputStream(all.size * 4 + 1024)
        while (true) {
            val n = inflater.inflate(chunk)
            if (n > 0) out.write(chunk, 0, n)
            if (n == 0) {
                if (inflater.needsDictionary()) throw java.util.zip.DataFormatException("dictionary")
                break
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    fun close() = inflater.end()

    companion object {
        private fun endsWithSuffix(b: ByteArray): Boolean {
            val n = b.size
            return b[n - 4] == 0.toByte() && b[n - 3] == 0.toByte() && b[n - 2] == 0xFF.toByte() && b[n - 1] == 0xFF.toByte()
        }
    }
}

/** The other side (for tests): deflates messages into one zlib stream with sync flushes. */
class ZlibDeflater {
    private val d = Deflater(Deflater.BEST_SPEED)
    private val chunk = ByteArray(16 * 1024)

    fun compress(text: String): ByteArray {
        d.setInput(text.toByteArray())
        val out = ByteArrayOutputStream()
        while (true) {
            val n = d.deflate(chunk, 0, chunk.size, Deflater.SYNC_FLUSH)
            out.write(chunk, 0, n)
            if (n < chunk.size && d.needsInput()) break
        }
        return out.toByteArray()
    }
}
