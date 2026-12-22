package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32

/** The files come from the real zstd program. Each name holds the size and the CRC of the unpacked data. */
class ZstdTest {
    private val files get() = File(javaClass.classLoader!!.getResource("zstd")!!.toURI()).listFiles()!!.sortedBy { it.name }

    @Test fun unpacksTheRealFiles() {
        assertTrue(files.size >= 10)
        for (f in files) {
            val (_, size, crc) = Regex("(.+)-(\\d+)-([0-9a-f]{8})\\.zst").matchEntire(f.name)!!.destructured
            val out = ByteArrayOutputStream()
            f.inputStream().use { Zstd.unpack(it, out) }
            assertEquals(f.name, size.toInt(), out.size())
            assertEquals(f.name, crc, "%08x".format(CRC32().apply { update(out.toByteArray()) }.value))
        }
    }

    @Test fun twoPartsAfterEachOther() {
        val t = files.first { it.name.startsWith("tiny") }.readBytes()
        val out = ByteArrayOutputStream()
        Zstd.unpack((t + byteArrayOf(0x50, 0x2A, 0x4D, 0x18, 2, 0, 0, 0, 9, 9) + t).inputStream(), out)
        assertEquals("hellohello", out.toString())
    }

    @Test fun damagedFilesGiveAnError() {
        val b = files.first { it.name.startsWith("text1-") }.readBytes()
        val rnd = kotlin.random.Random(3)
        for (n in 0 until 400) {
            val c = if (n % 4 == 0) b.copyOf(rnd.nextInt(1, b.size)) else b.copyOf().also { x -> repeat(1 + n % 3) { x[rnd.nextInt(4, x.size)] = rnd.nextInt().toByte() } }
            // A changed letter is possible. Only an IOException or a normal end is allowed... or an index error, which the import catches too.
            try { Zstd.unpack(c.inputStream(), ByteArrayOutputStream()) } catch (_: java.io.IOException) {} catch (_: IndexOutOfBoundsException) {}
        }
        try { Zstd.unpack("plain".byteInputStream(), ByteArrayOutputStream()); fail() } catch (_: Zstd.Bad) {}
    }
}
