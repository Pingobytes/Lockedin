package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.puzzle.Pt
import org.junit.Assert.*
import org.junit.Test

class BenchTest {
    @Test
    fun plansFromOneLength() {
        val p = listOf(Pt(0.0, 0.0), Pt(20.0, 0.0), Pt(20.0, 10.0), Pt(0.0, 10.0))
        assertEquals(listOf(4.0, 2.0, 4.0, 2.0), Bench.sides(p, 0, 4.0))
        assertEquals(8.0, Bench.area(p, 0, 4.0), 1e-9)
        val s = Bench.square(listOf(Pt(0.0, 0.0), Pt(20.0, 1.0), Pt(21.0, 10.0), Pt(1.0, 11.0)))
        assertEquals(s[0].y, s[1].y, 1e-9)
        assertEquals(s[1].x, s[2].x, 1e-9)
    }

    @Test
    fun foldsKeepTheShapeOfEachPanel() {
        val f = listOf(Bench.through(Pt(30.0, 10.0), Pt(30.0, 40.0), 100.0, 60.0)!!, Bench.through(Pt(70.0, 10.0), Pt(70.0, 40.0), 100.0, 60.0)!!, Bench.through(Pt(85.0, 10.0), Pt(85.0, 40.0), 100.0, 60.0)!!)
        assertFalse(Bench.crosses(f[0], f[1]))
        assertTrue(Bench.crosses(f[0], Bench.through(Pt(10.0, 30.0), Pt(50.0, 30.0), 100.0, 60.0)!!))
        val flat = Bench.fold(100.0, 60.0, f, listOf(90, 90, 90), 0.0)
        assertEquals(4, flat.size)
        assertTrue(flat.flatten().all { kotlin.math.abs(it.z) < 1e-9 })
        val box = Bench.fold(100.0, 60.0, f, listOf(90, 90, 90), 1.0)
        fun edges(p: List<Bench.V3>) = p.indices.map { (p[it] - p[(it + 1) % p.size]).len }
        flat.zip(box).forEach { (a, b) -> edges(a).zip(edges(b)).forEach { (x, y) -> assertEquals(x, y, 1e-6) } }
        // The last panel turns twice, so it lies above the base again.
        val top = box.last { p -> p.all { it.z > 14 } || p.all { it.z < -14 } }
        assertEquals(15.0, kotlin.math.abs(top[0].z), 1e-6)
        assertTrue(top.all { it.x in 54.9..70.1 })
        // Neighbours still touch at the fold.
        assertTrue(box.indices.all { i -> box.indices.any { j -> i != j && box[i].count { p -> box[j].any { (it - p).len < 1e-6 } } >= 2 } })
        assertNull(Bench.through(Pt(1.0, 1.0), Pt(2.0, 1.0), 100.0, 60.0))
    }

    @Test
    fun brokenChartsAreHardAndCanBeRepaired() {
        Bench.BROKEN.forEach { c -> assertTrue(Bench.worst(c).values.any { it.third < Bench.CLEAR }) }
        assertTrue(Bench.worst(listOf(0x000000, 0x0072B2, 0xE69F00, 0xFFFFFF)).values.all { it.third >= Bench.CLEAR })
        assertEquals(0x808080, Bench.seen(0x808080, Bench.Eyes.All))
        for (e in Bench.Eyes.entries) assertTrue(Bench.apart(0x808080, Bench.seen(0x808080, e)) < 3)
    }

    @Test
    fun cutsWithoutOverlap() {
        repeat(8) { n ->
            val p = Bench.parts(n)
            val put = Bench.pack(40, 12, p, tries = 60)!!
            assertNull(Bench.problem(40, 12, p, put))
            assertTrue(Bench.used(p, put) * 12 >= p.sumOf { it.w * it.h })
        }
        assertNotNull(Bench.problem(10, 10, listOf(Bench.Part(4, 4, "A"), Bench.Part(4, 4, "B")), listOf(Bench.Put(0, 0), Bench.Put(3, 3))))
        assertNotNull(Bench.problem(10, 10, listOf(Bench.Part(4, 4, "A")), listOf(Bench.Put(7, 0))))
    }

    @Test
    fun assemblyCircuitsAndHallsCanBeSolved() {
        Bench.KITS.forEach { k -> assertEquals(-1, Bench.early(k, k.pieces.indices.toList())); assertEquals(0, Bench.early(k, k.pieces.indices.toList().reversed())) }
        repeat(25) { val c = Bench.circuit(it); val p = Bench.paths(c).single(); p.zipWithNext().indices.forEach { i -> assertEquals(Bench.Step.Ok, Bench.step(c, p.take(i + 1), p[i + 1])) } }
        Bench.HALLS.forEach { h -> assertTrue(h.all { it.length == h[0].length }); assertTrue(Bench.shortest(h) > 5); assertTrue(Bench.visitors(h, emptyMap()).found > 0) }
        val h = Bench.HALLS[0]
        // Signs along the shortest way must help.
        val plain = Bench.visitors(h, emptyMap())
        val led = Bench.visitors(h, mapOf((1 to 2) to 2, (2 to 2) to 2, (3 to 2) to 1, (3 to 3) to 1, (3 to 4) to 1, (3 to 5) to 1, (3 to 6) to 2, (4 to 6) to 1, (4 to 7) to 2, (5 to 7) to 2))
        assertEquals(100, led.found)
        assertEquals(Bench.shortest(h), led.steps)
        assertTrue(plain.steps > led.steps)
    }

    @Test
    fun findsCrashesVanishingPointsAndLostDetails() {
        val fixed = listOf(Bench.Block("Wall", 50, 0, 0, 5, 20, 20))
        val m = Bench.Block("Part", 0, 0, 0, 10, 10, 10)
        assertEquals("Wall", Bench.crash(m, Triple(80, 0, 0), fixed)!!.second)
        assertNull(Bench.crash(m, Triple(80, 0, 0), listOf(fixed[0].copy(z = 10))))
        repeat(20) { val v = Bench.perspective(it); val p = Bench.meet(v.top, v.a.first, v.bottom, v.a.second)!!; assertTrue(p.to(v.left) < 1e-6); assertTrue(Bench.meet(v.top, v.b.first, v.bottom, v.b.second)!!.to(v.right) < 1e-6) }
        val line = List(576) { it % 24 == 5 }
        assertEquals(1f, Bench.shrink(List(576) { true }, 24, 16)[0], 1e-5f)
        assertTrue(Bench.blur(Bench.shrink(line, 24, 8)) == 100)
        assertEquals(100, Bench.overlap(Bench.SHAPES.getValue("Cup"), Bench.SHAPES.getValue("Cup")))
        assertTrue(Bench.overlap(Bench.SHAPES.getValue("Cup"), Bench.SHAPES.getValue("Key")) < 60)
        assertEquals("Adult, 1.7 m", Bench.beside(165.0).first)
    }
}
