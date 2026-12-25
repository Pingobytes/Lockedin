package com.lockedin.morning.core

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class BackupIndexTest {
    private fun fixture(version: String = "v1", body: String = "test") =
        ByteArrayOutputStream()
            .apply {
                ZipOutputStream(this).use { z ->
                    for ((name, text) in
                        mapOf(
                            "lockedin-backup.txt" to "Locked In backup 2026-12-24 $version",
                            "db/lockedin.db" to body,
                        )) {
                        z.putNextEntry(ZipEntry(name))
                        z.write(text.toByteArray())
                        z.closeEntry()
                    }
                }
            }
            .toByteArray()
            .inputStream()

    @Test
    fun sameLengthChange() {
        val a = BackupIndex.inspect(fixture())
        val b = BackupIndex.inspect(fixture(body = "edit"))
        assertEquals(listOf("Changed · db/lockedin.db"), BackupIndex.compare(a.files, b.files))
        assertTrue(BackupIndex.compare(a.files, a.files).isEmpty())
    }

    @Test
    fun incompatibleMetadataStillVisible() {
        val result = BackupIndex.inspect(fixture("v99"))
        assertEquals(2, result.files.size)
        assertTrue(result.note.contains("Unrecognised"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun bounded() {
        BackupIndex.inspect(fixture(), 10)
    }
}
