package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnkiTest {
    private val basic = Anki.Kind("Basic", false, listOf("Front", "Back"), listOf(Anki.Template("{{Front}}", "{{FrontSide}}\n\n<hr id=answer>\n\n{{Back}}"), Anki.Template("{{Back}}", "{{FrontSide}}<hr id=\"answer\">{{Front}}")))
    private val gap = Anki.Kind("Cloze", true, listOf("Text", "Back Extra"), listOf(Anki.Template("{{cloze:Text}}", "{{cloze:Text}}<br>\n{{Back Extra}}")))

    @Test fun basicCards() {
        val v = listOf("Capital of <b>France</b>?", "Paris&nbsp;<br>[sound:p.mp3]")
        assertEquals(Mine.QA("Capital of France?", "Paris"), Anki.card(basic, v, 0).card)
        assertEquals(Mine.QA("Paris", "Capital of France?"), Anki.card(basic, v, 1).card)
        assertEquals(Anki.Skip.Picture, Anki.card(basic, listOf("What is this?<img src=\"a.jpg\">", "A bone"), 0).skip)
        assertEquals(Anki.Skip.Picture, Anki.card(basic, listOf("Heart", "<img src='h.png'>"), 0).skip)
        assertEquals(Anki.Skip.Empty, Anki.card(basic, listOf("Heart", ""), 0).skip)
        assertNull(Anki.card(basic, v, 5).card)
    }

    @Test fun gapCards() {
        val v = listOf("{{c1::Paris}} is the capital of {{c2::France::country}}.", "Europe")
        assertEquals(Mine.QA("_____ is the capital of France.", "Paris\nEurope"), Anki.card(gap, v, 0).card)
        assertEquals(Mine.QA("Paris is the capital of [country].", "France\nEurope"), Anki.card(gap, v, 1).card)
        assertNull(Anki.card(gap, v, 2).card)
        // One gap in another.
        assertEquals(Mine.QA("_____ x", "a b c\n"), Anki.card(gap, listOf("{{c1::a {{c2::b}} c}} x", ""), 0).card!!.let { it.copy(back = it.back + "\n") })
        assertEquals("a _____ c x", Anki.card(gap, listOf("{{c1::a {{c2::b}} c}} x", ""), 1).card!!.front)
    }

    @Test fun partsOfTemplates() {
        val k = Anki.Kind("X", false, listOf("Word", "Note", "Pic"), listOf(Anki.Template("{{Word}}{{#Note}} ({{Note}}){{/Note}}{{^Note}} -{{/Note}}{{#Pic}}{{Pic}}{{/Pic}}", "{{Word}}{{#Pic}}yes{{/Pic}}: {{text:Note}}{{type:Word}}{{tts en_US:Word}}")))
        assertEquals("cat (pet)", Anki.card(k, listOf("cat", "pet", ""), 0).card!!.front)
        assertEquals("cat -", Anki.card(k, listOf("cat", "", ""), 0).card!!.front)
        assertEquals("東京 (とうきょう)", Anki.card(Anki.Kind("J", false, listOf("E", "J"), listOf(Anki.Template("{{E}}", "{{furigana:J}}"))), listOf("Tokyo", "東京[とうきょう]"), 0).card!!.back)
    }

    @Test fun plainText() {
        assertEquals("a < b & c\n• one\n• two", Anki.plain("<style>.x{}</style><div>a &lt; b &amp; c</div><ul><li>one</li><li>two</li></ul>"))
        assertEquals("H₂O and x²", Anki.plain("H<sub>2</sub>O and x<sup>2</sup>"))
        assertEquals("é &unknown; A", Anki.plain("&#233; &unknown; &#x41;"))
        assertEquals("1 < 2 and 3 > 2", Anki.plain("1 < 2 and 3 > 2"))
        assertEquals("French, Verbs", Anki.title("Languages::French::Verbs"))
        assertEquals("French, Verbs", Anki.title("French\u001fVerbs"))
        assertNotEquals(Anki.id("A"), Anki.id("B"))
        assertTrue(Anki.id("A::B").startsWith("study-anki-"))
    }

    @Test fun kindsOfNotes() {
        val m = Anki.models("""{"1700":{"name":"Basic","type":0,"flds":[{"name":"Back","ord":1},{"name":"Front","ord":0}],"tmpls":[{"ord":0,"qfmt":"{{Front}}","afmt":"{{Back}}"}]}}""")
        assertEquals(listOf("Front", "Back"), m[1700L]!!.fields)
        assertEquals(mapOf(1L to "Default", 9L to "A::B"), Anki.decks("""{"1":{"name":"Default"},"9":{"name":"A::B"}}"""))
        // field 1 = "{{F}}", field 2 = "{{B}}", and a number in field 5
        val b = byteArrayOf(10, 5) + "{{F}}".toByteArray() + byteArrayOf(40, -84, 2, 18, 5) + "{{B}}".toByteArray()
        assertEquals("{{F}}", Anki.proto(b, 1)); assertEquals("{{B}}", Anki.proto(b, 2)); assertEquals(300L, Anki.proto(b, 5)); assertNull(Anki.proto(b, 9))
        assertNull(Anki.proto(byteArrayOf(10, 99, 1), 1))
    }

    @Test fun whatYouKnow() {
        val day = 86_400_000L
        val now = 1000 * day
        assertNull(Anki.memory(0, 0, 5, 0, 0, 0, "", 0, now))
        val m = Anki.memory(2, 30, 1010, 2500, 6, 1, "", 0, now)!!
        assertEquals(30.0, m.stability, 0.0); assertEquals(5.0, m.difficulty, 0.0); assertEquals(1010 * day, m.due); assertEquals(980 * day, m.last)
        val late = Anki.memory(2, 10, 900, 1300, 6, 1, """{"s":12.5,"d":7.1}""", 0, now)!!
        assertEquals(now, late.due); assertEquals(12.5, late.stability, 0.0); assertEquals(7.1, late.difficulty, 0.0); assertEquals(890 * day, late.last)
    }

    @Test fun textFiles() {
        val t = "#separator:tab\n#html:true\n#deck column:1\n#tags column:4\nBio\tCell<br>wall\t\"a \"\"thick\"\" layer\nof plants\"\tx y\nBio\tempty\t\t\n"
        assertEquals(listOf(Anki.Row("Bio", "Cell\nwall", "a \"thick\" layer\nof plants")), Anki.text(t))
        assertEquals(listOf(Anki.Row("", "chien", "dog"), Anki.Row("", "chat", "cat, small")), Anki.text("chien;dog\r\nchat;cat, small\r\n"))
        assertEquals("_____ is red", Anki.text("{{c1::Blood}} is red\tyes").single().front)
        assertTrue(Anki.text("").isEmpty())
    }

    @Test fun yourOwnCardsDoNotWait() {
        assertEquals(0L, (Anki.turn(19, 20, 0) - 19))
        assertEquals(86_400_000L * 5 + 100, Anki.turn(100, 20, 0))
    }
}
