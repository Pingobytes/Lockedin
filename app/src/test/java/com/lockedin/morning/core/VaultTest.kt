package com.lockedin.morning.core

import com.lockedin.morning.data.Card
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.ProjectBook
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class VaultTest {
    private val day = 86_400_000L

    @Test fun profileNames() {
        assertEquals("settings.xml", Profiles.plain("settings.xml", "")); assertNull(Profiles.plain("p_u1__settings.xml", "")); assertNull(Profiles.plain("video_settings.xml", ""))
        assertEquals("settings.xml", Profiles.plain("p_u1__settings.xml", "u1")); assertNull(Profiles.plain("settings.xml", "u1")); assertEquals("projects.xml", Profiles.plain("projects.xml", ""))
        assertEquals("p_u1__lock", Profiles.prefs("lock", "u1")); assertEquals("lock", Profiles.prefs("lock", ""))
    }
    @Test fun otherProfilesCloseAtMidnight() {
        val b = Profiles.Book(listOf(Profiles.Person("u1", "Mia")), "u1", "2026-12-25")
        assertEquals("u1", Profiles.openAt(b, "2026-12-25")); assertEquals("", Profiles.openAt(b, "2026-12-26")); assertEquals("", Profiles.openAt(b.copy(open = "gone"), "2026-12-25")); assertEquals("temp", Profiles.openAt(b.copy(open = "temp"), "2026-12-25"))
    }
    @Test fun takesOutParts() {
        val p = Outbox.split("Line one.\nMy phone is 12345.\nLine three."); assertEquals("Line one.\nMy phone is 12345.\nLine three.", p.joinToString("")); assertEquals(3, p.size)
        assertEquals("Line one.\nLine three.", Outbox.join(p, listOf(true, false, true))); assertTrue(Outbox.split("A long sentence is here. ".repeat(20)).size > 5)
        assertTrue("A photo" in Outbox.kinds("x", true, false)); assertTrue("Your answer" in Outbox.kinds("The learner says", false, false))
    }
    @Test fun permissionsWithoutUse() {
        val g = setOf("android.permission.CAMERA", "android.permission.RECORD_AUDIO"); val s = Vault.State(since = day, used = mapOf("camera" to 50 * day))
        assertEquals(listOf("Microphone" to null), Vault.unused(g, s, 60 * day, 30).map { it.first.name to it.second }); assertEquals(2, Vault.unused(g, s, 90 * day, 30).size); assertTrue(Vault.unused(g, s.copy(since = 0, used = emptyMap()), 90 * day, 30).isEmpty())
    }
    @Test fun limitDeletesOnlyFilesThatComeBack() {
        val d = java.nio.file.Files.createTempDirectory("v").toFile(); fun f(n: String, k: Int, t: Long) = File(d, n).apply { writeBytes(ByteArray(k)); setLastModified(t) }
        val a = f("a.txt", 100, 1000); val b = f("b.txt", 100, 2000); val c = f("c.jpg", 500, 1)
        val l = listOf(Vault.Part("x", listOf(b, a), true, ""), Vault.Part("own", listOf(c), false, ""))
        assertEquals(listOf(a), Vault.evict(l, 600) { false }); assertEquals(listOf(b), Vault.evict(l, 600) { it == a }); assertEquals(listOf(a, b), Vault.evict(l, 10) { false }); assertTrue(Vault.evict(l, 700) { false }.isEmpty()); d.deleteRecursively()
    }
    @Test fun downloadGoesOnAfterTheLastGoodPart() {
        val f = File.createTempFile("part", null); val b = ByteArray(35) { it.toByte() }; f.writeBytes(b); val sums = (0..2).map { i -> CRC32().apply { update(b, i * 10, 10) }.value }
        assertEquals(3, Fetch.verified(f, sums, 10)); b[12] = 99; f.writeBytes(b); assertEquals(1, Fetch.verified(f, sums, 10)); f.writeBytes(b.copyOf(9)); assertEquals(0, Fetch.verified(f, sums, 10)); f.delete(); assertEquals(0, Fetch.verified(f, sums, 10))
        assertEquals("book.pdf", Fetch.nameOf("https://a.b/c/book.pdf?x=1")); assertEquals("file", Fetch.nameOf("https:///?"))
        val z = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { it.putNextEntry(ZipEntry("a")); it.write(ByteArray(5000)); it.putNextEntry(ZipEntry("b")); it.write(ByteArray(10)) } }.toByteArray(); assertEquals(5010L to 2, Fetch.unpacked({ z.inputStream() }))
    }
    @Test fun waitsForAnotherConnection() {
        val s = Vault.State(fails = 3, failNet = 7); assertTrue(Vault.waits(s, 7)); assertFalse(Vault.waits(s, 8)); assertFalse(Vault.waits(s.copy(fails = 2), 7)); assertEquals("5 min ago", Vault.ago(1000, 301_000)); assertEquals("never", Vault.ago(0, 5))
        assertEquals(30..120, Vault.data(600)); assertEquals("Full", Vault.level(List(50) { 16.6f }, 16.6f)); assertEquals("Less", Vault.level(List(50) { 40f }, 16.6f)); assertEquals("Still", Vault.level(List(50) { 90f }, 16.6f))
        assertEquals(listOf(1L), Vault.oldSounds(Vault.State(soundDays = 7, written = mapOf(1L to 0L, 2L to 5 * day)), 8 * day)); assertTrue(Vault.oldSounds(Vault.State(written = mapOf(1L to 0L)), 80 * day).isEmpty())
    }
    @Test fun differentTexts() {
        val mine = listOf(Library.row(Video("v", "Title", "C", notes = "mine", summary = "same"))); val t = listOf(mapOf("id" to "v", "title" to "Title", "notes" to "theirs", "summary" to "same", "explainText" to ""), mapOf("id" to "new", "notes" to "x"))
        val c = Card(5, "v", "flash", "Q", "A", createdAt = 9); val o = listOf(mapOf("videoId" to "v", "kind" to "flash", "createdAt" to "9", "front" to "Q", "back" to "B"))
        assertEquals(listOf("notes", "answer"), Library.clashes(mine, t, listOf(c), o).map { it.field }); assertEquals(listOf("question"), Library.clashes(mine, emptyList(), listOf(c), listOf(o[0] + ("front" to "Q2") + ("back" to "A"))).map { it.field })
        val p = ProjectBook.Project("Boat"); val n = Library.copyOf(p, "2026-12-25"); assertNotEquals(p.id, n.id); assertTrue(n.title.startsWith("Boat"))
    }
    @Test fun exportWithoutPersonalTexts() {
        val l = listOf(Video("a", "One", "C", notes = "secret", summary = "Public"), Video("b", "Two", "C", notes = "open")); val t = Library.course("C", l, emptyMap(), setOf("a"), "2026-12-25")
        assertFalse("secret" in t); assertTrue("Public" in t && "open" in t); val x = Library.explained(l, listOf(Card(1, "a", "flash", "=1+1", "2")), emptyList()); assertTrue("\"'=1+1\"" in x); assertTrue(x.lines().filter { it.isNotEmpty() }.all { it.count { c -> c == '"' } % 2 == 0 }); assertTrue("Your own text" in x)
    }
    @Test fun findsBrokenThings() {
        val l = Vault.broken(listOf(Card(1, "gone", "flash", "Q", "A"), Card(2, "v", "flash", "Q", "A")), setOf("v"), listOf("p.jpg" to "Leaf", "q.jpg" to ""), listOf("1.m4a" to "Class"), listOf(Triple("v|s", "s", false))) { it == "pictures/p.jpg" }
        assertEquals(listOf("Cards", "Picture", "Recording", "Linked file"), l.map { it.kind })
        assertEquals("Lesson" to 2, Vault.board(listOf(Vault.Seen(1, "Lesson", "x"), Vault.Seen(2, "Lesson", "x"), Vault.Seen(3, "Export", "x"))).single().second[0])
    }
}
