package com.vknxworks.cordctrl.data.discord

/**
 * A small QR code encoder for the QR sign-in (byte mode, error correction level M or better, versions 1–40, best mask), after
 * Project Nayuki's QR Code generator (MIT), which CordCtrl for Linux uses as qrcodegen. [modules] is size × size,
 * true for dark.
 */
class QrCode private constructor(val version: Int, val mask: Int, private val m: Array<BooleanArray>) {
    val size: Int get() = m.size
    fun get(x: Int, y: Int): Boolean = m[y][x]

    companion object {
        // Error correction levels M, Q and H (M asked for; Q or H when they fit the same version, like qrcodegen's boost).
        private val ECC_PER_BLOCK = arrayOf(
            intArrayOf(-1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28),
            intArrayOf(-1, 13, 22, 18, 26, 18, 24, 18, 22, 20, 24, 28, 26, 24, 20, 30, 24, 28, 28, 26, 30, 28, 30, 30, 30, 30, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30),
            intArrayOf(-1, 17, 28, 22, 16, 22, 28, 26, 26, 24, 28, 24, 28, 22, 24, 24, 30, 28, 28, 26, 28, 30, 24, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30),
        )
        private val NUM_BLOCKS = arrayOf(
            intArrayOf(-1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49),
            intArrayOf(-1, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8, 8, 10, 12, 16, 12, 17, 16, 18, 21, 20, 23, 23, 25, 27, 29, 34, 34, 35, 38, 40, 43, 45, 48, 51, 53, 56, 59, 62, 65, 68),
            intArrayOf(-1, 1, 1, 2, 4, 4, 4, 5, 6, 8, 8, 11, 11, 16, 16, 18, 16, 19, 21, 25, 25, 25, 34, 30, 32, 35, 37, 40, 42, 45, 48, 51, 54, 57, 60, 63, 66, 70, 74, 77, 81),
        )
        /** The format bits of M, Q and H. */
        private val FORMAT_BITS = intArrayOf(0, 3, 2)

        fun encodeText(text: String): QrCode = encodeBytes(text.toByteArray(Charsets.UTF_8))

        fun encodeBytes(data: ByteArray): QrCode {
            var ver = 1
            while (true) {
                val ccBits = if (ver <= 9) 8 else 16
                val used = 4 + ccBits + data.size * 8
                if (used <= dataCodewords(ver, 0) * 8) break
                ver++
                require(ver <= 40) { "data too long" }
            }
            val used = 4 + (if (ver <= 9) 8 else 16) + data.size * 8
            var ecl = 0
            for (e in 1..2) if (used <= dataCodewords(ver, e) * 8) ecl = e
            val bits = ArrayList<Boolean>()
            fun append(v: Int, n: Int) {
                for (i in n - 1 downTo 0) bits += (v ushr i) and 1 != 0
            }
            append(0x4, 4)
            append(data.size, if (ver <= 9) 8 else 16)
            for (b in data) append(b.toInt() and 0xFF, 8)
            val cap = dataCodewords(ver, ecl) * 8
            append(0, minOf(4, cap - bits.size))
            append(0, (8 - bits.size % 8) % 8)
            var pad = 0xEC
            while (bits.size < cap) {
                append(pad, 8)
                pad = pad xor (0xEC xor 0x11)
            }
            val codewords = ByteArray(bits.size / 8)
            for (i in bits.indices) if (bits[i]) codewords[i ushr 3] = (codewords[i ushr 3].toInt() or (1 shl (7 - (i and 7)))).toByte()
            return build(ver, ecl, codewords)
        }

        private fun rawDataModules(ver: Int): Int {
            var result = (16 * ver + 128) * ver + 64
            if (ver >= 2) {
                val numAlign = ver / 7 + 2
                result -= (25 * numAlign - 10) * numAlign - 55
                if (ver >= 7) result -= 36
            }
            return result
        }

        private fun dataCodewords(ver: Int, ecl: Int) = rawDataModules(ver) / 8 - ECC_PER_BLOCK[ecl][ver] * NUM_BLOCKS[ecl][ver]

        private fun build(ver: Int, ecl: Int, data: ByteArray): QrCode {
            val size = ver * 4 + 17
            val modules = Array(size) { BooleanArray(size) }
            val isFunction = Array(size) { BooleanArray(size) }
            fun set(x: Int, y: Int, dark: Boolean) {
                modules[y][x] = dark
                isFunction[y][x] = true
            }
            // Timing patterns.
            for (i in 0 until size) {
                set(6, i, i % 2 == 0)
                set(i, 6, i % 2 == 0)
            }
            // Finder patterns.
            fun finder(cx: Int, cy: Int) {
                for (dy in -4..4) for (dx in -4..4) {
                    val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val x = cx + dx
                    val y = cy + dy
                    if (x in 0 until size && y in 0 until size) set(x, y, d != 2 && d != 4)
                }
            }
            finder(3, 3)
            finder(size - 4, 3)
            finder(3, size - 4)
            // Alignment patterns.
            val align = alignmentPositions(ver)
            val n = align.size
            for (i in 0 until n) for (j in 0 until n) {
                if ((i == 0 && j == 0) || (i == 0 && j == n - 1) || (i == n - 1 && j == 0)) continue
                for (dy in -2..2) for (dx in -2..2) set(align[i] + dx, align[j] + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
            }
            // Format bits (dummy for now) and version.
            drawFormat(modules, isFunction, ecl, 0, true)
            if (ver >= 7) {
                var rem = ver
                repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
                val bits = (ver shl 12) or rem
                for (i in 0 until 18) {
                    val bit = (bits ushr i) and 1 != 0
                    val a = size - 11 + i % 3
                    val b = i / 3
                    set(a, b, bit)
                    set(b, a, bit)
                }
            }
            // Codewords with error correction, interleaved.
            val all = addEcc(ver, ecl, data)
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (vert in 0 until size) for (j in 0..1) {
                    val x = right - j
                    val upward = (right + 1) and 2 == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!isFunction[y][x] && i < all.size * 8) {
                        modules[y][x] = (all[i ushr 3].toInt() ushr (7 - (i and 7))) and 1 != 0
                        i++
                    }
                }
                right -= 2
            }
            // The mask with the lowest penalty.
            var best = 0
            var bestPenalty = Int.MAX_VALUE
            for (mask in 0 until 8) {
                applyMask(modules, isFunction, mask)
                drawFormat(modules, isFunction, ecl, mask, false)
                val p = penalty(modules)
                if (p < bestPenalty) {
                    best = mask
                    bestPenalty = p
                }
                applyMask(modules, isFunction, mask)
            }
            applyMask(modules, isFunction, best)
            drawFormat(modules, isFunction, ecl, best, false)
            return QrCode(ver, best, modules)
        }

        private fun alignmentPositions(ver: Int): IntArray {
            if (ver == 1) return IntArray(0)
            val num = ver / 7 + 2
            val step = (ver * 8 + num * 3 + 5) / (num * 4 - 4) * 2
            val result = IntArray(num)
            result[0] = 6
            var pos = ver * 4 + 17 - 7
            for (k in num - 1 downTo 1) {
                result[k] = pos
                pos -= step
            }
            return result
        }

        private fun drawFormat(m: Array<BooleanArray>, f: Array<BooleanArray>, ecl: Int, mask: Int, mark: Boolean) {
            val size = m.size
            val data = (FORMAT_BITS[ecl] shl 3) or mask
            var rem = data
            repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
            val bits = ((data shl 10) or rem) xor 0x5412
            fun set(x: Int, y: Int, dark: Boolean) {
                m[y][x] = dark
                if (mark) f[y][x] = true
            }
            fun bit(i: Int) = (bits ushr i) and 1 != 0
            for (i in 0..5) set(8, i, bit(i))
            set(8, 7, bit(6))
            set(8, 8, bit(7))
            set(7, 8, bit(8))
            for (i in 9 until 15) set(14 - i, 8, bit(i))
            for (i in 0 until 8) set(size - 1 - i, 8, bit(i))
            for (i in 8 until 15) set(8, size - 15 + i, bit(i))
            set(8, size - 8, true)
        }

        private fun applyMask(m: Array<BooleanArray>, f: Array<BooleanArray>, mask: Int) {
            val size = m.size
            for (y in 0 until size) for (x in 0 until size) {
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                }
                if (invert && !f[y][x]) m[y][x] = !m[y][x]
            }
        }

        private fun addEcc(ver: Int, ecl: Int, data: ByteArray): ByteArray {
            val numBlocks = NUM_BLOCKS[ecl][ver]
            val blockEcc = ECC_PER_BLOCK[ecl][ver]
            val raw = rawDataModules(ver) / 8
            val numShort = numBlocks - raw % numBlocks
            val shortLen = raw / numBlocks
            val div = rsDivisor(blockEcc)
            val blocks = ArrayList<ByteArray>()
            var k = 0
            for (i in 0 until numBlocks) {
                val datLen = shortLen - blockEcc + if (i < numShort) 0 else 1
                val dat = data.copyOfRange(k, k + datLen)
                k += datLen
                val ecc = rsRemainder(dat, div)
                val block = ByteArray(shortLen + 1)
                // Short blocks get a placeholder byte (skipped when interleaving).
                val withPad = if (i < numShort) dat + ByteArray(1) else dat
                System.arraycopy(withPad, 0, block, 0, withPad.size)
                System.arraycopy(ecc, 0, block, shortLen + 1 - blockEcc, blockEcc)
                blocks += block
            }
            val out = ByteArray(raw)
            var o = 0
            for (i in 0 until shortLen + 1) for (j in blocks.indices) {
                if (i != shortLen - blockEcc || j >= numShort) out[o++] = blocks[j][i]
            }
            return out
        }

        private fun rsMultiply(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor (((y ushr i) and 1) * x)
            }
            return z and 0xFF
        }

        private fun rsDivisor(degree: Int): IntArray {
            val result = IntArray(degree)
            result[degree - 1] = 1
            var root = 1
            for (i in 0 until degree) {
                for (j in 0 until degree) {
                    result[j] = rsMultiply(result[j], root)
                    if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
                }
                root = rsMultiply(root, 0x02)
            }
            return result
        }

        private fun rsRemainder(data: ByteArray, div: IntArray): ByteArray {
            val result = IntArray(div.size)
            for (b in data) {
                val factor = (b.toInt() and 0xFF) xor result[0]
                System.arraycopy(result, 1, result, 0, result.size - 1)
                result[result.size - 1] = 0
                for (i in result.indices) result[i] = result[i] xor rsMultiply(div[i], factor)
            }
            return ByteArray(result.size) { result[it].toByte() }
        }

        private fun penalty(m: Array<BooleanArray>): Int {
            val size = m.size
            var result = 0
            fun lines(get: (Int, Int) -> Boolean) {
                for (a in 0 until size) {
                    var runColor = false
                    var run = 0
                    val history = IntArray(7)
                    fun addHistory(r: Int) {
                        var rr = r
                        if (history[0] == 0) rr += size
                        System.arraycopy(history, 0, history, 1, 6)
                        history[0] = rr
                    }
                    fun countPatterns(): Int {
                        val n = history[1]
                        val core = n > 0 && history[2] == n && history[3] == n * 3 && history[4] == n && history[5] == n
                        return (if (core && history[0] >= n * 4 && history[6] >= n) 1 else 0) + (if (core && history[6] >= n * 4 && history[0] >= n) 1 else 0)
                    }
                    for (b in 0 until size) {
                        val c = get(a, b)
                        if (c == runColor) {
                            run++
                            if (run == 5) result += 3 else if (run > 5) result++
                        } else {
                            addHistory(run)
                            if (!runColor) result += countPatterns() * 40
                            runColor = c
                            run = 1
                        }
                    }
                    // Terminate the run.
                    if (runColor) {
                        addHistory(run)
                        run = 0
                    }
                    run += size
                    addHistory(run)
                    result += countPatterns() * 40
                }
            }
            lines { a, b -> m[a][b] }
            lines { a, b -> m[b][a] }
            for (y in 0 until size - 1) for (x in 0 until size - 1) {
                val c = m[y][x]
                if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) result += 3
            }
            var dark = 0
            for (row in m) for (c in row) if (c) dark++
            val total = size * size
            val k = (kotlin.math.abs(dark * 20 - total * 10) + total - 1) / total - 1
            result += k * 10
            return result
        }
    }
}
