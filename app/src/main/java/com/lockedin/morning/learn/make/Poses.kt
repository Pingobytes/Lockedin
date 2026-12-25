package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable

/** Key poses, sketches of rocks and projects, and an object with a limit for its material. */
internal object Poses {
    /** Places from 0 to 1: head, neck, hip, left elbow, left hand, right elbow, right hand, left knee, left foot, right knee, right foot. */
    val stand = listOf(.5f, .15f, .5f, .28f, .5f, .55f, .4f, .4f, .36f, .54f, .6f, .4f, .64f, .54f, .45f, .74f, .43f, .93f, .55f, .74f, .57f, .93f)
    val bones = listOf(0 to 1, 1 to 2, 1 to 3, 3 to 4, 1 to 5, 5 to 6, 2 to 7, 7 to 8, 2 to 9, 9 to 10)
    val joints = listOf("Head", "Neck", "Hip", "Left elbow", "Left hand", "Right elbow", "Right hand", "Left knee", "Left foot", "Right knee", "Right foot")
    @Serializable data class Key(val frame: Int, val body: List<Float>, val note: String = "")
    @Serializable data class Film(val name: String = "My film", val frames: Int = 48, val rate: Int = 12, val keys: List<Key> = emptyList())
    /** One line of a drawing: x, y, x, y … from 0 to 1. */
    @Serializable data class Line(val dots: List<Float>, val color: Int = 0, val width: Float = 3f)
    @Serializable data class Stamp(val kind: String, val x: Float, val y: Float)
    @Serializable data class Rock(val day: String, val place: String, val lines: List<Line>, val stamps: List<Stamp>, val note: String = "", val guess: String = "")
    @Serializable data class Step(val kind: String, val text: String, val lines: List<Line> = emptyList(), val photo: String = "", val day: String = "")
    @Serializable data class Work(val name: String, val steps: List<Step> = emptyList())
    @Serializable data class Item(val name: String, val sizes: Map<String, List<Float>> = emptyMap(), val limit: Int = 60)
    @Serializable data class State(val film: Film = Film(), val rocks: List<Rock> = emptyList(), val question: String = "", val works: List<Work> = emptyList(), val item: Item = Item("Stool"))
    val shelf = Shelf("poses", State.serializer()) { State() }

    /** The body at a frame. Between two keys it moves softly from one to the other. */
    fun at(f: Film, frame: Float): List<Float>? { val k = f.keys.sortedBy { it.frame }; if (k.isEmpty()) return null; val b = k.firstOrNull { it.frame >= frame } ?: return k.last().body; val a = k.lastOrNull { it.frame <= frame } ?: return k.first().body; if (a.frame == b.frame) return a.body
        val t = (frame - a.frame) / (b.frame - a.frame); val s = t * t * (3 - 2 * t); return a.body.zip(b.body) { x, y -> x + (y - x) * s } }
    fun put(f: Film, k: Key) = f.copy(keys = (f.keys.filter { it.frame != k.frame } + k).sortedBy { it.frame })
    /** Frames that you must draw between two keys, and what to think about. */
    fun gaps(f: Film): List<String> = f.keys.sortedBy { it.frame }.zipWithNext().map { (a, b) -> val n = b.frame - a.frame - 1; val far = a.body.zip(b.body).chunked(2).maxOf { p -> p.sumOf { (x, y) -> ((y - x) * (y - x)).toDouble() } }.let { Math.sqrt(it) }
        "Frame ${a.frame} to ${b.frame}: $n drawings" + if (n > 0 && far / (n + 1) > .12) ". The body jumps. Add a pose or more frames." else if (far < .02 && n > 6) ". Almost nothing moves. This is a pause." else "" }

    val textures = listOf("Layers", "Large crystals", "Fine grains", "Holes", "Round pebbles", "Wavy bands", "Shells")
    /** What the textures of a sketch point to. A clue, not a proof. */
    fun clue(s: Collection<String>): String = when {
        "Shells" in s || "Layers" in s && "Round pebbles" in s -> "Water probably put it down: a sedimentary rock."
        "Wavy bands" in s -> "Bands that bend point to heat and pressure: a metamorphic rock."
        "Large crystals" in s -> "Large crystals grow when melted rock cools slowly and deep: an igneous rock."
        "Holes" in s -> "Holes come from gas in lava: a volcanic rock."
        "Layers" in s || "Round pebbles" in s -> "Layers or round pebbles point to a sedimentary rock."
        "Fine grains" in s -> "Fine grains alone fit many rocks. Look for layers, holes or bands."
        else -> "Add a texture to get a clue." }
    /** One story from all stops of a walk. */
    fun walk(l: List<Rock>): List<String> { val k = l.map { clue(it.stamps.map { s -> s.kind }) }; return buildList {
        listOf("sedimentary" to "water or wind", "igneous" to "melted rock deep in the ground", "volcanic" to "a volcano", "metamorphic" to "heat and pressure").forEach { (a, b) -> val n = k.count { a in it }; if (n > 0) add("$n of ${l.size} stops point to $b.") }
        val kinds = k.mapNotNull { t -> listOf("sedimentary", "igneous", "volcanic", "metamorphic").firstOrNull { it in t } }; kinds.zipWithNext().indexOfFirst { (a, b) -> a != b }.takeIf { it >= 0 }?.let { add("The rock changes between stop ${it + 1} and stop ${it + 2}. Look for the border there.") } } }

    data class Bit(val name: String, val count: Int, val size: List<Float>, val min: List<Float>)
    data class Thing(val name: String, val bits: List<Bit>, val rule: String)
    /** Sizes in centimetres: length, width, thickness. */
    val things = listOf(
        Thing("Stool", listOf(Bit("Seat", 1, listOf(36f, 36f, 2.5f), listOf(26f, 26f, 1.2f)), Bit("Leg", 4, listOf(45f, 4f, 4f), listOf(38f, 2f, 2f)), Bit("Bar", 2, listOf(30f, 3f, 2f), listOf(0f, 0f, 0f))), "A person of 80 kg must sit on it."),
        Thing("Book shelf", listOf(Bit("Board", 3, listOf(80f, 24f, 2f), listOf(50f, 16f, 1.2f)), Bit("Side", 2, listOf(90f, 24f, 2f), listOf(60f, 16f, 1.2f)), Bit("Back", 1, listOf(90f, 80f, .5f), listOf(0f, 0f, 0f))), "It must hold books of 25 cm."),
        Thing("Phone stand", listOf(Bit("Back", 1, listOf(12f, 8f, .6f), listOf(7f, 4f, .3f)), Bit("Foot", 1, listOf(10f, 8f, .6f), listOf(6f, 4f, .3f)), Bit("Stop", 1, listOf(8f, 1.5f, .6f), listOf(3f, .8f, .3f))), "The phone must not fall forward."))
    fun used(t: Thing, s: Map<String, List<Float>>) = t.bits.sumOf { b -> (s[b.name] ?: b.size).fold(1.0) { a, x -> a * x } * b.count }
    /** Reasons why the new object does not work. */
    fun weak(t: Thing, s: Map<String, List<Float>>): List<String> = buildList { t.bits.forEach { b -> val x = s[b.name] ?: b.size; listOf("short", "narrow", "thin").forEachIndexed { i, w -> if (x[i] < b.min[i] - .01f) add("${b.name}: too $w. The minimum is ${b.min[i]} cm.") } }
        t.bits.maxByOrNull { it.size[0] }?.let { b -> val x = s[b.name] ?: b.size; if (x[2] > 0 && x[0] / x[2] > 60) add("${b.name}: it is ${Math.round(x[0] / x[2])} times longer than thick, so it bends.") } }
}
