package com.lockedin.morning.learn

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Opens Zstandard data (RFC 8878). New Anki files use it, and Android has no reader for it.
 * It only unpacks, with no dictionary, and it keeps one window in memory, not the whole file.
 */
object Zstd {
    private const val BLOCK = 128 * 1024
    private const val MAX_WINDOW = 64L * 1024 * 1024
    class Bad(m: String) : IOException("The file is damaged ($m)")

    private class Fse(val log: Int, val symbol: ByteArray, val bits: ByteArray, val next: IntArray)
    private class Huff(val log: Int, val symbol: ByteArray, val bits: ByteArray)

    private val LL_BASE = IntArray(36) { if (it < 16) it else intArrayOf(16, 18, 20, 22, 24, 28, 32, 40, 48, 64, 128, 256, 512, 1024, 2048, 4096, 8192, 16384, 32768, 65536)[it - 16] }
    private val LL_BITS = IntArray(36) { if (it < 16) 0 else intArrayOf(1, 1, 1, 1, 2, 2, 3, 3, 4, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)[it - 16] }
    private val ML_BASE = IntArray(53) { if (it < 32) it + 3 else intArrayOf(35, 37, 39, 41, 43, 47, 51, 59, 67, 83, 99, 131, 259, 515, 1027, 2051, 4099, 8195, 16387, 32771, 65539)[it - 32] }
    private val ML_BITS = IntArray(53) { if (it < 32) 0 else intArrayOf(1, 1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16)[it - 32] }
    private val LL_FIX by lazy { table(6, intArrayOf(4, 3, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 2, 1, 1, 1, 1, 1, -1, -1, -1, -1), 36) }
    private val ML_FIX by lazy { table(6, IntArray(53) { when { it == 1 -> 4; it == 2 -> 3; it in 3..8 -> 2; it >= 46 -> -1; else -> 1 } }, 53) }
    private val OF_FIX by lazy { table(5, IntArray(29) { when { it in 6..8 -> 2; it >= 24 -> -1; else -> 1 } }, 29) }

    private fun top(v: Int) = 31 - Integer.numberOfLeadingZeros(v)

    private fun table(log: Int, norm: IntArray, count: Int): Fse {
        val size = 1 shl log
        val sym = ByteArray(size); val bits = ByteArray(size); val next = IntArray(size)
        val at = IntArray(count)
        var high = size
        for (s in 0 until count) if (norm[s] == -1) { sym[--high] = s.toByte(); at[s] = 1 }
        val step = (size shr 1) + (size shr 3) + 3
        var pos = 0
        for (s in 0 until count) if (norm[s] > 0) {
            at[s] = norm[s]
            repeat(norm[s]) { sym[pos] = s.toByte(); do pos = (pos + step) and (size - 1) while (pos >= high) }
        }
        if (pos != 0) throw Bad("table")
        for (i in 0 until size) {
            val s = sym[i].toInt() and 255
            val n = at[s]++
            val b = log - top(n)
            bits[i] = b.toByte(); next[i] = (n shl b) - size
        }
        return Fse(log, sym, bits, next)
    }

    /** Reads bits from the end of a part to its start. */
    private class Back(val b: ByteArray, val from: Int, to: Int) {
        var left: Int // bits that are left
        init {
            if (to <= from || b[to - 1].toInt() == 0) throw Bad("bits")
            left = (to - from) * 8 - 8 + top(b[to - 1].toInt() and 255)
        }
        /** The next [n] bits (0..25) without a step. Past the start there are zeros. */
        fun peek(n: Int): Int {
            if (n == 0) return 0
            val p = left - n
            if (p >= 0) return at(p, n)
            return if (left <= 0) 0 else at(0, left) shl (n - left)
        }
        private fun at(p: Int, n: Int): Int {
            val i = from + (p shr 3)
            var v = 0L
            for (k in 0..4) if (i + k < b.size) v = v or ((b[i + k].toLong() and 255) shl (8 * k))
            return ((v ushr (p and 7)) and ((1L shl n) - 1)).toInt()
        }
        fun read(n: Int): Int { val v = peek(n); left -= n; return v }
    }

    private class State(val t: Fse, s: Back) {
        var at = s.read(t.log)
        fun sym() = t.symbol[at].toInt() and 255
        fun step(s: Back) { at = t.next[at] + s.read(t.bits[at].toInt()) }
    }

    fun unpack(input: InputStream, out: OutputStream, max: Long = 600L * 1024 * 1024) {
        var any = false
        while (true) {
            val m = input.read()
            if (m < 0) { if (!any) throw Bad("empty"); return }
            val magic = m or (one(input) shl 8) or (one(input) shl 16) or (one(input) shl 24)
            if (magic ushr 4 == 0x0184D2A5) { var n = le(input, 4); while (n-- > 0) one(input); any = true; continue }
            if (magic != 0xFD2FB528.toInt()) throw Bad("no Zstandard data")
            Frame(input, out, max).run()
            any = true
        }
    }

    private fun one(i: InputStream): Int = i.read().also { if (it < 0) throw Bad("it ends too early") }
    private fun le(i: InputStream, n: Int): Long { var v = 0L; for (k in 0 until n) v = v or (one(i).toLong() shl (8 * k)); return v }

    private class Frame(val input: InputStream, val out: OutputStream, val max: Long) {
        private var win = ByteArray(0)
        private var window = 0
        /** The end of the bytes in [win], and the part that is not written yet. */
        private var end = 0
        private var sent = 0
        private var total = 0L
        private val src = ByteArray(BLOCK + 32)
        private val lit = ByteArray(BLOCK + 32)
        private var litSize = 0
        private var huff: Huff? = null
        private var ll: Fse? = null
        private var ml: Fse? = null
        private var of: Fse? = null
        private val rep = intArrayOf(1, 4, 8)

        fun run() {
            val d = one(input)
            val single = d and 0x20 != 0
            var w = 0L
            if (!single) { val b = one(input); val base = 1L shl (10 + (b shr 3)); w = base + (base / 8) * (b and 7) }
            val dict = le(input, intArrayOf(0, 1, 2, 4)[d and 3])
            if (dict != 0L) throw Bad("it needs a dictionary")
            val size = when (d ushr 6) { 0 -> if (single) le(input, 1) else -1L; 1 -> le(input, 2) + 256; 2 -> le(input, 4); else -> le(input, 8) }
            if (single) w = size
            if (w < 0 || w > MAX_WINDOW) throw Bad("it is too big")
            if (size > max) throw Bad("it is too big")
            window = maxOf(w.toInt(), 1024)
            win = ByteArray(window + 4 * BLOCK)
            while (true) {
                val h = le(input, 3).toInt()
                val n = h ushr 3
                room()
                when (h ushr 1 and 3) {
                    0 -> { if (n > BLOCK) throw Bad("block"); fill(win, end, n); end += n; total += n }
                    1 -> { if (n > BLOCK) throw Bad("block"); val b = one(input).toByte(); java.util.Arrays.fill(win, end, end + n, b); end += n; total += n }
                    2 -> { if (n > BLOCK) throw Bad("block"); fill(src, 0, n); block(n) }
                    else -> throw Bad("block")
                }
                if (total > max) throw Bad("it is too big")
                if (h and 1 != 0) break
            }
            if (d and 4 != 0) le(input, 4)
            out.write(win, sent, end - sent)
        }

        private fun fill(b: ByteArray, at: Int, n: Int) {
            var p = 0
            while (p < n) { val r = input.read(b, at + p, n - p); if (r < 0) throw Bad("it ends too early"); p += r }
        }

        /** Keeps one window before [end] and room for one block after it. */
        private fun room() {
            if (end + BLOCK <= win.size) return
            out.write(win, sent, end - sent)
            val keep = minOf(window, end)
            System.arraycopy(win, end - keep, win, 0, keep)
            end = keep; sent = keep
        }

        private fun b(i: Int) = src[i].toInt() and 255

        private fun block(n: Int) {
            var p = literals(n)
            if (p >= n) throw Bad("block")
            var count = b(p++)
            if (count > 127) count = if (count < 255) ((count - 128) shl 8) + b(p++) else { val v = b(p) + (b(p + 1) shl 8) + 0x7F00; p += 2; v }
            if (count == 0) { copy(0, litSize); return }
            val modes = b(p++)
            fun pick(mode: Int, old: Fse?, fix: Fse, most: Int, symbols: Int): Fse = when (mode) {
                0 -> fix
                1 -> Fse(0, byteArrayOf(src[p++]), ByteArray(1), IntArray(1)).also { if ((it.symbol[0].toInt() and 255) >= symbols) throw Bad("symbol") }
                2 -> { val (t, e) = fse(p, n, most, symbols); p = e; t }
                else -> old ?: throw Bad("table")
            }
            val l = pick(modes shr 6 and 3, ll, LL_FIX, 9, 36); ll = l
            val o = pick(modes shr 4 and 3, of, OF_FIX, 8, 32); of = o
            val m = pick(modes shr 2 and 3, ml, ML_FIX, 9, 53); ml = m
            val s = Back(src, p, n)
            val sl = State(l, s); val so = State(o, s); val sm = State(m, s)
            var used = 0
            for (i in 0 until count) {
                val oc = so.sym(); val mc = sm.sym(); val lc = sl.sym()
                // An offset can have up to 31 bits: read it in two parts.
                val value = if (oc > 24) (1L shl oc) + (s.read(oc - 16).toLong() shl 16) + s.read(16) else (1L shl oc) + s.read(oc)
                val len = ML_BASE[mc] + s.read(ML_BITS[mc])
                val before = LL_BASE[lc] + s.read(LL_BITS[lc])
                if (s.left < 0) throw Bad("bits")
                val off: Int
                if (value > 3) { if (value - 3 > Int.MAX_VALUE) throw Bad("offset"); off = (value - 3).toInt(); rep[2] = rep[1]; rep[1] = rep[0]; rep[0] = off }
                else {
                    val k = value.toInt() - 1 + if (before == 0) 1 else 0
                    off = if (k < 3) rep[k] else rep[0] - 1
                    if (k > 1) rep[2] = rep[1]
                    if (k > 0) { rep[1] = rep[0]; rep[0] = off }
                }
                if (i < count - 1) { sl.step(s); sm.step(s); so.step(s) }
                copy(used, before); used += before
                if (off <= 0 || off > end || end + len > win.size) throw Bad("offset")
                if (off >= len) System.arraycopy(win, end - off, win, end, len) else for (k in 0 until len) win[end + k] = win[end + k - off]
                end += len; total += len
            }
            copy(used, litSize - used)
        }

        private fun copy(at: Int, n: Int) {
            if (n < 0 || at + n > litSize || end + n > win.size) throw Bad("size")
            System.arraycopy(lit, at, win, end, n); end += n; total += n
        }

        /** Unpacks the plain bytes of a block into [lit]. Returns where the next part starts. */
        private fun literals(n: Int): Int {
            if (n < 2) throw Bad("block")
            val kind = b(0) and 3
            val f = b(0) shr 2 and 3
            if (kind < 2) {
                val head = when (f) { 1 -> 2; 3 -> 3; else -> 1 }
                val size = when (f) { 1 -> (b(0) shr 4) + (b(1) shl 4); 3 -> (b(0) shr 4) + (b(1) shl 4) + (b(2) shl 12); else -> b(0) shr 3 }
                if (size > BLOCK) throw Bad("size")
                litSize = size
                if (kind == 1) { java.util.Arrays.fill(lit, 0, size, src[head]); return head + 1 }
                if (head + size > n) throw Bad("size")
                System.arraycopy(src, head, lit, 0, size)
                return head + size
            }
            val head = when (f) { 2 -> 4; 3 -> 5; else -> 3 }
            val wide = when (f) { 2 -> 14; 3 -> 18; else -> 10 }
            var v = 0L
            for (k in 0 until head) v = v or (b(k).toLong() shl (8 * k))
            val size = (v shr 4 and ((1L shl wide) - 1)).toInt()
            val packed = (v shr (4 + wide) and ((1L shl wide) - 1)).toInt()
            if (size > BLOCK || head + packed > n) throw Bad("size")
            litSize = size
            var p = head
            val stop = head + packed
            if (kind == 2) p = tree(p, stop)
            val h = huff ?: throw Bad("tree")
            if (f == 0) stream(h, p, stop, 0, size)
            else {
                val part = (size + 3) / 4
                val a = b(p) + (b(p + 1) shl 8); val c = b(p + 2) + (b(p + 3) shl 8); val d = b(p + 4) + (b(p + 5) shl 8)
                p += 6
                if (p + a + c + d > stop || part * 3 > size) throw Bad("size")
                stream(h, p, p + a, 0, part); stream(h, p + a, p + a + c, part, part); stream(h, p + a + c, p + a + c + d, part * 2, part)
                stream(h, p + a + c + d, stop, part * 3, size - part * 3)
            }
            return stop
        }

        private fun stream(h: Huff, from: Int, to: Int, at: Int, n: Int) {
            val s = Back(src, from, to)
            for (k in at until at + n) { val i = s.peek(h.log); lit[k] = h.symbol[i]; s.left -= h.bits[i].toInt() }
            if (s.left != 0) throw Bad("bits")
        }

        private fun tree(from: Int, stop: Int): Int {
            val w = IntArray(256)
            var count = 0
            val head = b(from)
            val next: Int
            if (head >= 128) {
                count = head - 127
                for (i in 0 until count) w[i] = b(from + 1 + i / 2).let { if (i % 2 == 0) it shr 4 else it and 15 }
                next = from + 1 + (count + 1) / 2
            } else {
                next = from + 1 + head
                if (next > stop) throw Bad("tree")
                val (t, p) = fse(from + 1, next, 6, 13)
                val s = Back(src, p, next)
                var a = State(t, s); var c = State(t, s)
                while (true) {
                    if (count > 253) throw Bad("tree")
                    w[count++] = a.sym(); a.step(s)
                    if (s.left < 0) { w[count++] = c.sym(); break }
                    val x = a; a = c; c = x
                }
            }
            if (next > stop) throw Bad("tree")
            var sum = 0
            for (i in 0 until count) if (w[i] > 0) sum += 1 shl (w[i] - 1)
            if (sum == 0) throw Bad("tree")
            val log = top(sum) + 1
            val left = (1 shl log) - sum
            if (log > 11 || left and (left - 1) != 0) throw Bad("tree")
            w[count++] = top(left) + 1
            val sym = ByteArray(1 shl log); val bits = ByteArray(1 shl log)
            var at = 0
            // Low weights have the longest codes, and they come first.
            for (k in 1..log) for (i in 0 until count) if (w[i] == k) {
                val n = 1 shl (k - 1)
                if (at + n > sym.size) throw Bad("tree")
                java.util.Arrays.fill(sym, at, at + n, i.toByte()); java.util.Arrays.fill(bits, at, at + n, (log + 1 - k).toByte()); at += n
            }
            if (at != sym.size) throw Bad("tree")
            huff = Huff(log, sym, bits)
            return next
        }

        /** Reads a table. Returns it and the next byte. */
        private fun fse(from: Int, stop: Int, most: Int, symbols: Int): Pair<Fse, Int> {
            var bit = from * 8
            fun peek(n: Int): Int { val i = bit shr 3; var v = 0; for (k in 0..3) if (i + k < stop) v = v or (b(i + k) shl (8 * k)); return (v ushr (bit and 7)) and ((1 shl n) - 1) }
            val log = peek(4) + 5; bit += 4
            if (log > most) throw Bad("table")
            var left = 1 shl log
            val norm = IntArray(symbols)
            var s = 0
            while (left > 0) {
                if (s >= symbols) throw Bad("table")
                val n = top(left + 1) + 1
                var v = peek(n)
                val low = (1 shl (n - 1)) - 1
                val line = (1 shl n) - 1 - (left + 1)
                if (v and low < line) { bit += n - 1; v = v and low } else { bit += n; if (v > low) v -= line }
                val p = v - 1
                left -= kotlin.math.abs(p)
                norm[s++] = p
                if (p == 0) while (true) { val z = peek(2); bit += 2; s += z; if (s > symbols) throw Bad("table"); if (z < 3) break }
            }
            val next = (bit + 7) shr 3
            if (left < 0 || next > stop) throw Bad("table")
            return table(log, norm, symbols) to next
        }
    }
}
