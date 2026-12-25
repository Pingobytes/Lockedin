package com.lockedin.morning.learn

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SubmissionTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun comparison() {
        val bytes = ByteArray(65539) { (it % 239).toByte() }
        val folder = temp.newFolder()
        val a =
            Submission.archive(
                folder,
                "Math",
                "Receipt 42",
                "../../abc.bin",
                1234,
                bytes.inputStream(),
            )
        assertEquals("abc.bin", a.fileName)
        assertEquals(a, Submission.receipts(folder).single())
        assertTrue(
            Submission.same(
                a,
                folder,
                object : ByteArrayInputStream(bytes) {
                    override fun read(b: ByteArray, off: Int, len: Int) =
                        super.read(b, off, minOf(7, len))
                },
            )
        )
        assertFalse(Submission.same(a, folder, bytes.copyOf(100).inputStream()))
        assertFalse(Submission.same(a, folder, (bytes + 1.toByte()).inputStream()))
        bytes[65538]++
        assertFalse(Submission.same(a, folder, bytes.inputStream()))
        assertTrue(
            runCatching {
                    Submission.archive(
                        folder,
                        "Math",
                        "Receipt 43",
                        "empty",
                        1235,
                        byteArrayOf().inputStream(),
                    )
                }
                .isFailure
        )
        assertEquals(2, folder.listFiles()!!.size)
    }

    @Test
    fun lineMoves() {
        assertEquals(listOf(2), Submission.locate("A.", "B.\n\nA."))
        assertEquals(listOf(1, 3), Submission.locate("A.", "A. B. A."))
        assertTrue(Submission.locate("A.", "A changed.").isEmpty())
    }

    @Test
    fun privacy() {
        assertEquals(
            "[hidden] · [email]",
            Submission.redact("Alex K · Alex@domain.net", listOf("Alex", "alex k")),
        )
        assertEquals(
            listOf("B · missing source", "C · missing caption"),
            Submission.gaps("A|Line|Ref\nB|Line|\nC||Ref"),
        )
    }

    @Test
    fun timing() {
        assertEquals(8, Submission.timing("one two", 5, "one two three"))
        assertNull(Submission.timing("", 5, "one two three"))
    }
}
