package com.vknxworks.cordctrl.data.discord

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The QR encoder draws exactly what Project Nayuki's qrcodegen (CordCtrl for Linux's) draws: version, mask and every
 * module, for a QR sign-in address, a short text and a long one (qr-reference.txt was made with qrcodegen 1.8.0).
 */
class QrTest {
    @Test
    fun sameAsQrcodegen() {
        val ref = javaClass.getResource("/qr-reference.txt")!!.readText().trim().split("--").map { it.trim() }.filter { it.isNotEmpty() }
        val texts = listOf("https://discord.com/ra/abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG", "hello", "x".repeat(300))
        assertEquals(texts.size, ref.size)
        for ((t, r) in texts.zip(ref)) {
            val lines = r.lines()
            val (ver, mask) = lines[0].split(' ').map { it.toInt() }
            val q = QrCode.encodeText(t)
            assertEquals(t, ver, q.version)
            assertEquals(t, mask, q.mask)
            val drawn = (0 until q.size).joinToString("\n") { y -> (0 until q.size).joinToString("") { x -> if (q.get(x, y)) "1" else "0" } }
            assertEquals(t, lines.drop(1).joinToString("\n"), drawn)
        }
    }
}
