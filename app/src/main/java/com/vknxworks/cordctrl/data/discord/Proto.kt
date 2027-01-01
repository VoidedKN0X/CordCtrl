package com.vknxworks.cordctrl.data.discord

import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * The bits of Discord's settings protobuf (PreloadedUserSettings) CordCtrl reads and writes: the server folders
 * (field 14) and your status (field 11). A tiny protobuf reader and writer; fields it doesn't know are kept byte for
 * byte, because Discord resets whatever a changed top-level field leaves out.
 */
object Proto {
    data class Field(val num: Int, val wire: Int, val int: Long = 0, val bytes: ByteArray = ByteArray(0)) {
        override fun equals(other: Any?) = other is Field && num == other.num && wire == other.wire && int == other.int && bytes.contentEquals(other.bytes)
        override fun hashCode() = num * 31 + wire
    }

    data class Folder(val id: Long? = null, val name: String? = null, val color: Long? = null, val guildIds: List<Long> = emptyList())

    data class CustomStatus(val text: String = "", val emojiId: Long = 0, val emojiName: String = "", val expiresAtMs: Long = 0)

    /** What CordCtrl reads from the settings, plus the raw status field to write back. */
    data class Settings(
        val folders: List<Folder> = emptyList(),
        val status: String? = null,
        val customStatus: CustomStatus? = null,
        val rawStatus: List<Field> = emptyList(),
    ) {
        /** Your custom status, unless its end has come: Discord keeps an ended one in the settings until an app takes it out. */
        fun customNow(nowMs: Long = Snowflake.nowMs()): CustomStatus? = customStatus?.takeIf { it.expiresAtMs == 0L || it.expiresAtMs > nowMs }
    }

    private class Reader(val b: ByteArray) {
        var i = 0
        fun varint(): Long? {
            var v = 0L
            var shift = 0
            while (true) {
                if (i >= b.size) return null
                val byte = b[i++].toInt() and 0xFF
                v = v or ((byte and 0x7F).toLong() shl shift)
                if (byte and 0x80 == 0) return v
                shift += 7
                if (shift > 63) return null
            }
        }
        fun fixed(n: Int): Long? {
            if (i + n > b.size) return null
            var v = 0L
            for (k in 0 until n) v = v or ((b[i + k].toLong() and 0xFF) shl (8 * k))
            i += n
            return v
        }
    }

    private fun putVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while (true) {
            val b = (v and 0x7F).toInt()
            v = v ushr 7
            if (v == 0L) {
                out.write(b)
                return
            }
            out.write(b or 0x80)
        }
    }

    fun parse(b: ByteArray): List<Field>? {
        val r = Reader(b)
        val out = mutableListOf<Field>()
        while (r.i < b.size) {
            val key = r.varint() ?: return null
            val num = (key ushr 3).toInt()
            val wire = (key and 7).toInt()
            out += when (wire) {
                0 -> Field(num, wire, r.varint() ?: return null)
                1 -> Field(num, wire, r.fixed(8) ?: return null)
                2 -> {
                    val len = r.varint() ?: return null
                    if (len < 0 || r.i + len > b.size) return null
                    val v = b.copyOfRange(r.i, r.i + len.toInt())
                    r.i += len.toInt()
                    Field(num, wire, 0, v)
                }
                5 -> Field(num, wire, r.fixed(4) ?: return null)
                else -> return null
            }
        }
        return out
    }

    fun encode(fields: List<Field>): ByteArray {
        val out = ByteArrayOutputStream()
        for (f in fields) {
            putVarint(out, (f.num.toLong() shl 3) or f.wire.toLong())
            when (f.wire) {
                0 -> putVarint(out, f.int)
                1 -> for (k in 0 until 8) out.write(((f.int ushr (8 * k)) and 0xFF).toInt())
                5 -> for (k in 0 until 4) out.write(((f.int ushr (8 * k)) and 0xFF).toInt())
                else -> {
                    putVarint(out, f.bytes.size.toLong())
                    out.write(f.bytes)
                }
            }
        }
        return out.toByteArray()
    }

    private fun msg(num: Int, bytes: ByteArray) = Field(num, 2, 0, bytes)
    private fun stringOf(f: Field) = String(f.bytes, Charsets.UTF_8)

    /** The value inside a wrapper (StringValue, Int64Value…): its field 1. */
    private fun wrapped(f: Field): Field? = parse(f.bytes)?.firstOrNull { it.num == 1 }

    /** Fixed64 values, packed or one per field. */
    private fun fixed64s(fields: List<Field>, num: Int): List<Long> {
        val out = mutableListOf<Long>()
        for (f in fields.filter { it.num == num }) {
            when (f.wire) {
                1 -> out += f.int
                2 -> {
                    var k = 0
                    while (k + 8 <= f.bytes.size) {
                        var v = 0L
                        for (x in 0 until 8) v = v or ((f.bytes[k + x].toLong() and 0xFF) shl (8 * x))
                        out += v
                        k += 8
                    }
                }
            }
        }
        return out
    }

    fun decodeB64(s: String): Settings? = runCatching { Base64.getDecoder().decode(s) }.getOrNull()?.let { decode(it) }

    fun decode(b: ByteArray): Settings? {
        val top = parse(b) ?: return null
        var folders = mutableListOf<Folder>()
        var status: String? = null
        var custom: CustomStatus? = null
        var raw = emptyList<Field>()
        for (f in top) {
            if (f.num == 14 && f.wire == 2) {
                val gf = parse(f.bytes) ?: emptyList()
                for (folder in gf.filter { it.num == 1 && it.wire == 2 }) {
                    val ff = parse(folder.bytes) ?: emptyList()
                    var fo = Folder(guildIds = fixed64s(ff, 1))
                    for (x in ff) when (x.num) {
                        2 -> fo = fo.copy(id = wrapped(x)?.int)
                        3 -> fo = fo.copy(name = wrapped(x)?.let { stringOf(it) }?.takeIf { it.isNotEmpty() })
                        4 -> fo = fo.copy(color = wrapped(x)?.int?.and(0xFFFFFFFFL))
                    }
                    folders += fo
                }
            } else if (f.num == 11 && f.wire == 2) {
                val st = parse(f.bytes) ?: emptyList()
                for (x in st) when (x.num) {
                    1 -> status = wrapped(x)?.let { stringOf(it) }?.takeIf { it.isNotEmpty() }
                    2 -> {
                        val cs = parse(x.bytes) ?: emptyList()
                        var c = CustomStatus()
                        for (y in cs) when (y.num) {
                            1 -> c = c.copy(text = stringOf(y))
                            2 -> c = c.copy(emojiId = y.int)
                            3 -> c = c.copy(emojiName = stringOf(y))
                            4 -> c = c.copy(expiresAtMs = y.int)
                        }
                        if (c.text.isNotEmpty() || c.emojiName.isNotEmpty() || c.emojiId != 0L) custom = c
                    }
                }
                raw = st
            }
        }
        return Settings(folders, status, custom, raw)
    }

    /**
     * The settings change that sets your status and custom status, keeping the status settings' other fields.
     * Base64, ready for PATCH /users/@me/settings-proto/1.
     */
    fun encodeStatus(raw: List<Field>, status: String, custom: CustomStatus?, nowMs: Long = Snowflake.nowMs()): String {
        val st = raw.filter { it.num != 1 && it.num != 2 }.toMutableList()
        st.add(0, msg(1, encode(listOf(msg(1, status.toByteArray())))))
        if (custom != null) {
            val cs = mutableListOf<Field>()
            if (custom.text.isNotEmpty()) cs += msg(1, custom.text.toByteArray())
            if (custom.emojiId != 0L) cs += Field(2, 1, custom.emojiId)
            if (custom.emojiName.isNotEmpty()) cs += msg(3, custom.emojiName.toByteArray())
            if (custom.expiresAtMs != 0L) cs += Field(4, 1, custom.expiresAtMs)
            cs += Field(5, 1, nowMs)
            st.add(1, msg(2, encode(cs)))
        }
        val sorted = st.sortedBy { it.num }
        return Base64.getEncoder().encodeToString(encode(listOf(msg(11, encode(sorted)))))
    }

    /** Builds settings with folders and a status (for tests). */
    fun encodeSettings(folders: List<Folder>, status: String): String {
        val gf = mutableListOf<Field>()
        for (f in folders) {
            val ids = ByteArrayOutputStream()
            for (g in f.guildIds) for (k in 0 until 8) ids.write(((g ushr (8 * k)) and 0xFF).toInt())
            val ff = mutableListOf(msg(1, ids.toByteArray()))
            f.id?.let { ff += msg(2, encode(listOf(Field(1, 0, it)))) }
            f.name?.let { ff += msg(3, encode(listOf(msg(1, it.toByteArray())))) }
            f.color?.let { ff += msg(4, encode(listOf(Field(1, 0, it)))) }
            gf += msg(1, encode(ff))
        }
        val st = listOf(msg(1, encode(listOf(msg(1, status.toByteArray())))), Field(3, 2, 0, encode(listOf(Field(1, 0, 1)))))
        return Base64.getEncoder().encodeToString(encode(listOf(msg(11, encode(st)), msg(14, encode(gf)))))
    }
}
