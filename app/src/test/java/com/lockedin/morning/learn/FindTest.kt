package com.lockedin.morning.learn

import com.lockedin.morning.learn.Find.Item
import com.lockedin.morning.learn.Find.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FindTest {
    private val all = listOf(
        Item(Kind.Exam, "Biology", "Cells\nPhotosynthesis", "exam/1"),
        Item(Kind.Card, "What is a café?", "A place for coffee", "card/1"),
        Item(Kind.Card, "Powerhouse of the cell", "Mitochondria", "card/2"),
        Item(Kind.Card, "Mitochondria", "In the cell", "card/3"),
    )

    @Test fun emptyQueryFindsNothing() {
        assertTrue(Find.search(all, "").isEmpty())
        assertTrue(Find.search(all, "   ").isEmpty())
    }

    @Test fun groupsByKindAndPutsTitleMatchesFirst() {
        val g = Find.search(all, "mitochondria")
        assertEquals(listOf(Kind.Card), g.map { it.kind })
        assertEquals(listOf("card/3", "card/2"), g[0].items.map { it.route })
        assertEquals(listOf(Kind.Card, Kind.Exam), Find.search(all, "cell").map { it.kind })
    }

    @Test fun ignoresCaseAndAccents() {
        assertEquals("card/1", Find.search(all, "CAFE").single().items.single().route)
    }

    @Test fun eachWordMustMatch() {
        assertEquals("card/1", Find.search(all, "coffee what").single().items.single().route)
        assertTrue(Find.search(all, "coffee cell").isEmpty())
    }

    @Test fun snippetShowsTheFoundWord() {
        assertEquals("short text", Find.snippet("short\ntext", "text"))
        val s = Find.snippet("a ".repeat(100) + "needle " + "b ".repeat(100), "needle")
        assertTrue(s, "needle" in s && s.startsWith("…") && s.endsWith("…") && s.length <= 82)
    }
}
