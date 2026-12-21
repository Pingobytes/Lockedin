package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class MindMapTest {
    private fun tree(seed: Int, n: Int): MindMap.Map {
        val r = Random(seed)
        var m = MindMap.Map(1, "Topic")
        repeat(n) { m = MindMap.add(m, if (m.nodes.isEmpty() || r.nextInt(3) == 0) 0 else m.nodes.random(r).id, "n$it") }
        return m
    }

    @Test fun boxesNeverOverlap() {
        for (seed in 0 until 100) {
            val r = Random(seed)
            val m = tree(seed, 1 + r.nextInt(60))
            val sizes = (m.nodes.map { it.id } + 0).associateWith { MindMap.Dim(20f + r.nextInt(150), 20f + r.nextInt(90)) }
            val at = MindMap.layout(m, sizes, 10f, 4f)
            assertEquals(m.nodes.size + 1, at.size)
            val ids = at.keys.toList()
            for (i in ids.indices) for (j in i + 1 until ids.size) {
                val a = at.getValue(ids[i]); val b = at.getValue(ids[j])
                val s = sizes.getValue(ids[i]); val t = sizes.getValue(ids[j])
                assertTrue("seed $seed", abs(a.x - b.x) >= (s.w + t.w) / 2 - 0.01f || abs(a.y - b.y) >= (s.h + t.h) / 2 - 0.01f)
            }
        }
    }

    @Test fun sidesAreBalanced() {
        var m = MindMap.Map(1, "T")
        repeat(6) { m = MindMap.add(m, 0, "b$it") }
        val (right, left) = MindMap.sides(m)
        assertEquals(3, right.size)
        assertEquals(3, left.size)
        repeat(4) { m = MindMap.add(m, 1, "c$it") }
        assertEquals(1, MindMap.sides(m).first.count { it.id == 1 })
        assertTrue(MindMap.sides(m).second.size > MindMap.sides(m).first.size)
    }

    @Test fun aMovedNodeTakesItsBranch() {
        var m = MindMap.add(MindMap.add(MindMap.Map(1, "T"), 0, "a"), 1, "b")
        val sizes = (0..2).associateWith { MindMap.Dim(10f, 10f) }
        val before = MindMap.layout(m, sizes, 5f, 5f)
        m = MindMap.move(m, 1, 7f, -3f)
        val after = MindMap.layout(m, sizes, 5f, 5f, 2f)
        for (id in 1..2) {
            assertEquals(before.getValue(id).x + 14f, after.getValue(id).x, 0.001f)
            assertEquals(before.getValue(id).y - 6f, after.getValue(id).y, 0.001f)
        }
    }

    @Test fun deleteTakesTheWholeBranch() {
        var m = MindMap.Map(1, "T")
        m = MindMap.add(m, 0, "a"); m = MindMap.add(m, 1, "b"); m = MindMap.add(m, 2, "c"); m = MindMap.add(m, 0, "d")
        assertEquals(listOf("d"), MindMap.delete(m, 1).nodes.map { it.text })
        assertEquals(m, MindMap.delete(m, 0))
    }

    @Test fun limitsHold() {
        var m = tree(1, 80)
        assertEquals(MindMap.MAX_NODES, m.nodes.size)
        m = MindMap.rename(m, 1, "x".repeat(200))
        assertEquals(MindMap.MAX_TEXT, m.text(1).length)
        assertEquals(m, MindMap.rename(m, 1, "  "))
        assertEquals(MindMap.Map(1, "T"), MindMap.add(MindMap.Map(1, "T"), 9, "lost"))
        var json = ""
        repeat(35) { json = MindMap.create(json, "map $it").first }
        assertEquals(MindMap.MAX_MAPS, MindMap.all(json).size)
        assertEquals(0L, MindMap.create(json, "one more").second)
    }

    @Test fun jsonRoundTripAndBrokenJson() {
        val m = MindMap.move(tree(3, 30), 2, 4.5f, -8f)
        assertEquals(listOf(m), MindMap.all(MindMap.write(listOf(m))))
        listOf("", "{", "{}", "[1,2]", """[{"t":"no id"}]""").forEach { assertTrue(it, MindMap.all(it).isEmpty()) }
        val bad = """[{"id":1,"t":"T","n":[{"i":1,"p":2,"t":"loop"},{"i":2,"p":1,"t":"loop"},{"i":3,"p":0,"t":"ok","c":99},{"i":3,"p":0,"t":"twice"}]}]"""
        assertEquals(listOf(MindMap.Node(3, 0, "ok", MindMap.COLOURS - 1)), MindMap.all(bad).single().nodes)
    }

    @Test fun cardsAskForTheParts() {
        var m = MindMap.Map(1, "Heart")
        assertTrue(MindMap.cards(m).isEmpty())
        m = MindMap.add(m, 0, "Chambers"); m = MindMap.add(m, 0, "Valves"); m = MindMap.add(m, 1, "Atrium"); m = MindMap.add(m, 1, "Ventricle")
        assertEquals(listOf("What belongs to Heart?" to "Chambers\nValves", "Heart: name the parts of Chambers" to "Atrium\nVentricle"), MindMap.cards(m))
    }
}
