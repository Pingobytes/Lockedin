package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Chemistry: balance an equation, and build a molecule from atoms. */
object Chem {
    /** [bonds] = how many bonds an atom makes in the molecules of the builder. [r] = its size in a drawing. */
    class El(val name: String, val colour: Int, val low: Int, val r: Float, val bonds: Int = 0, val ink: Int = 0xFFFFFF)
    val ELEMENTS = mapOf("H" to El("Hydrogen", 0xFFFFFF, 0xC4D2E6, 0.66f, 1, 0x1C2C5B), "C" to El("Carbon", 0x7B8AA6, 0x4B5975, 1f, 4), "N" to El("Nitrogen", 0x6FA0FF, 0x3566D6, 0.95f, 3), "O" to El("Oxygen", 0xFF7470, 0xD13A3F, 0.95f, 2), "Cl" to El("Chlorine", 0x6FE09A, 0x259A58, 1.1f, 1, 0x062A17),
        "Na" to El("Sodium", 0xFFC765, 0xD9902A, 1.15f, ink = 0x3A2400), "Mg" to El("Magnesium", 0xC5E86C, 0x86A92E, 1.1f, ink = 0x24300A), "Al" to El("Aluminium", 0xDCE4EE, 0x98A6B8, 1.1f, ink = 0x1C2C5B), "Fe" to El("Iron", 0xF0935A, 0xB4551F, 1.12f), "Cu" to El("Copper", 0xF2A98A, 0xBE6440, 1.12f, ink = 0x3A1606),
        "Zn" to El("Zinc", 0xA9BDD6, 0x66809F, 1.12f, ink = 0x10203A), "Ca" to El("Calcium", 0x7FE0DA, 0x2D9C98, 1.18f, ink = 0x05302E), "K" to El("Potassium", 0xFFA6C8, 0xD05C8C, 1.2f, ink = 0x3A0A20), "S" to El("Sulfur", 0xFFE673, 0xD2AE1F, 1.05f, ink = 0x3A2F00), "Ag" to El("Silver", 0xEDF2F8, 0xA7B4C6, 1.15f, ink = 0x1C2C5B))

    /** How many atoms of each kind are in "Ca(OH)2". */
    fun atoms(f: String): Map<String, Int> {
        var i = 0
        fun number(): Int { val from = i; while (i < f.length && f[i].isDigit()) i++; return f.substring(from, i).toIntOrNull() ?: 1 }
        fun part(): Map<String, Int> {
            val m = LinkedHashMap<String, Int>()
            while (i < f.length && f[i] != ')') {
                if (f[i] == '(') { i++; val p = part(); i++; val n = number(); p.forEach { (e, k) -> m[e] = (m[e] ?: 0) + k * n } }
                else { val from = i++; while (i < f.length && f[i].isLowerCase()) i++; val e = f.substring(from, i); m[e] = (m[e] ?: 0) + number() }
            }
            return m
        }
        return part()
    }
    /** "H2O" with small numbers, as in a book. */
    fun pretty(f: String) = f.map { if (it.isDigit()) '₀' + (it - '0') else it }.joinToString("")

    // ------------------------------------------------------------------ equations

    class Equation(val id: String, val level: Int, val title: String, val left: List<String>, val right: List<String>, val answer: List<Int>, val fact: String) {
        val all get() = left + right
        val elements by lazy { all.flatMap { atoms(it).keys }.distinct() }
        val text get() = left.joinToString(" + ", transform = ::pretty) + " → " + right.joinToString(" + ", transform = ::pretty)
        /** The atoms of one kind before and after, with these numbers in front. */
        fun count(e: String, n: List<Int>): Pair<Int, Int> { val c = all.mapIndexed { i, f -> n[i] * (atoms(f)[e] ?: 0) }; return c.take(left.size).sum() to c.drop(left.size).sum() }
        fun balanced(n: List<Int>) = elements.all { e -> count(e, n).let { it.first == it.second } }
        fun smallest(n: List<Int>) = n.reduce(::gcd) == 1
        /** The kind of atom to look at now: one that is wrong and sits in few places comes first, and the pure ones last. */
        fun hint(n: List<Int>): String? = elements.filter { e -> count(e, n).let { it.first != it.second } }.minByOrNull { e -> all.count { e in atoms(it) } * 10 + if (all.any { atoms(it).keys == setOf(e) }) 100 else 0 }
    }
    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    val LEVELS = listOf("Start", "Step up", "Hard")
    val EQUATIONS: List<Equation> by lazy { """
water|0|Burn hydrogen|H2 + O2|H2O|2 1 2|Some rockets fly with this. The only thing that comes out is water.
ammonia|0|Make ammonia|N2 + H2|NH3|1 3 2|Ammonia becomes fertilizer. It helps to grow the food of about half of all people.
salt|0|Make table salt|Na + Cl2|NaCl|2 1 2|A soft metal and a poisonous green gas become the salt in your kitchen.
magnesium|0|Burn magnesium|Mg + O2|MgO|2 1 2|It burns with a very bright white light. Some fireworks use it.
peroxide|0|Foam on a cut|H2O2|H2O + O2|2 2 1|Hydrogen peroxide breaks up when it touches blood. The bubbles are oxygen.
gas|0|Light a gas stove|CH4 + O2|CO2 + H2O|1 2 1 2|Natural gas is mostly CH₄, methane. This is the blue flame.
exhaust|0|Clean the air of a car|CO + O2|CO2|2 1 2|CO is a poison that you cannot smell. The catalyst of a car turns it into CO₂.
zinc|0|Zinc in acid|Zn + HCl|ZnCl2 + H2|1 2 1 1|The bubbles are hydrogen gas.
aluminium|1|Aluminium in the air|Al + O2|Al2O3|4 3 2|This makes a thin, hard skin on the metal. It protects the aluminium below it.
rust|1|Iron and oxygen|Fe + O2|Fe2O3|4 3 2|Rust is Fe₂O₃ with water in it. So iron rusts faster in wet air.
acidrain|1|A step to acid rain|SO2 + O2|SO3|2 1 2|SO₂ comes from burning coal. SO₃ and water make sulfuric acid.
oxygen|1|Oxygen in the school lab|KClO3|KCl + O2|2 2 3|You heat the white powder, and oxygen comes out.
sodium|1|Sodium on water|Na + H2O|NaOH + H2|2 2 2 1|The metal floats, melts and runs over the water. The hydrogen can catch fire.
silver|1|Grow silver|Cu + AgNO3|Cu(NO3)2 + Ag|1 2 1 2|Silver grows on a copper wire, like a small tree. The water turns blue.
chalk|1|Acid on limestone|CaCO3 + HCl|CaCl2 + H2O + CO2|1 2 1 1 1|It foams. With this test, geologists find limestone.
stomach|1|Calm a sour stomach|Mg(OH)2 + HCl|MgCl2 + H2O|1 2 1 2|HCl is the acid in your stomach. Mg(OH)₂ is in some stomach medicines.
soda|1|Baking soda in the oven|NaHCO3|Na2CO3 + H2O + CO2|2 1 1 1|The CO₂ makes bubbles, and they lift the cake.
iron|2|Make iron|Fe2O3 + CO|Fe + CO2|1 3 2 3|This happens in a blast furnace. It is the first step to steel.
rails|2|Join two rails|Al + Fe2O3|Al2O3 + Fe|2 1 1 2|It gets so hot that the iron runs out as a liquid. It fills the gap between the rails.
propane|2|Camping stove|C3H8 + O2|CO2 + H2O|1 5 3 4|C₃H₈ is propane, the gas in many bottles for camping.
lighter|2|A lighter|C4H10 + O2|CO2 + H2O|2 13 8 10|C₄H₁₀ is butane. It is a liquid in the lighter and a gas when it comes out.
plants|2|What a leaf does|CO2 + H2O|C6H12O6 + O2|6 6 1 6|This is photosynthesis. The energy comes from light. C₆H₁₂O₆ is sugar.
yeast|2|Yeast in bread|C6H12O6|C2H5OH + CO2|1 2 2|Yeast eats sugar. The CO₂ makes the holes in the bread.
nitric|2|Burn ammonia|NH3 + O2|NO + H2O|4 5 4 6|This is a step from ammonia to fertilizer.
neutral|2|Acid meets base|H2SO4 + NaOH|Na2SO4 + H2O|1 2 1 2|An acid and a base make a salt and water. It gets hot.
""".trim().lines().map { l -> val p = l.split('|'); Equation(p[0], p[1].toInt(), p[2], p[3].split(" + "), p[4].split(" + "), p[5].split(' ').map(String::toInt), p[6]) } }

    // ------------------------------------------------------------------ the builder: a board of 5 × 4 places

    const val COLS = 5; const val ROWS = 4
    /** Atoms on places, and bonds between places that touch. A bond is "a to b" with a < b. */
    data class Board(val atoms: Map<Int, String> = emptyMap(), val bonds: Map<Pair<Int, Int>, Int> = emptyMap()) {
        fun free(c: Int): Int = (atoms[c]?.let { ELEMENTS.getValue(it).bonds } ?: 0) - bonds.entries.sumOf { (k, n) -> if (k.first == c || k.second == c) n else 0 }
        fun order(a: Int, b: Int) = bonds[minOf(a, b) to maxOf(a, b)] ?: 0
        fun put(c: Int, el: String): Board {
            if (c !in 0 until COLS * ROWS) return this
            var b = remove(c).let { it.copy(atoms = it.atoms + (c to el)) }
            // It joins each neighbour that still has a free bond. The one with the most free bonds comes first.
            near(c).filter { b.free(it) > 0 }.sortedByDescending { b.free(it) }.forEach { n -> if (b.free(c) > 0) b = b.copy(bonds = b.bonds + ((minOf(c, n) to maxOf(c, n)) to 1)) }
            return b
        }
        fun remove(c: Int) = Board(atoms - c, bonds.filterKeys { it.first != c && it.second != c })
        /** One tap on a bond: one more, and after the last one no bond. */
        fun tap(a: Int, b: Int): Board {
            val k = minOf(a, b) to maxOf(a, b); if (a !in atoms || b !in atoms || b !in near(a)) return this
            val n = order(a, b); return if (n < 3 && free(a) > 0 && free(b) > 0) copy(bonds = bonds + (k to n + 1)) else copy(bonds = bonds - k)
        }
        /** Pairs of atoms that touch. */
        val pairs get() = atoms.keys.flatMap { a -> near(a).filter { it > a && it in atoms }.map { a to it } }
        fun formula() = atoms.values.groupingBy { it }.eachCount()
    }
    fun near(c: Int) = listOfNotNull((c - 1).takeIf { c % COLS > 0 }, (c + 1).takeIf { c % COLS < COLS - 1 }, (c - COLS).takeIf { it >= 0 }, (c + COLS).takeIf { it < COLS * ROWS })

    /** The same atoms with the same bonds, wherever they are on the board. */
    fun same(a: Board, b: Board): Boolean {
        if (a.formula() != b.formula() || a.bonds.size != b.bonds.size) return false
        val from = a.atoms.keys.sortedByDescending { c -> near(c).count { a.order(c, it) > 0 } }
        fun fit(i: Int, map: Map<Int, Int>): Boolean {
            if (i == from.size) return true; val c = from[i]
            return b.atoms.keys.any { d -> d !in map.values && b.atoms[d] == a.atoms[c] && map.all { (x, y) -> a.order(c, x) == b.order(d, y) } && fit(i + 1, map + (c to d)) }
        }
        return fit(0, emptyMap())
    }

    class Molecule(val id: String, val level: Int, val name: String, val formula: String, val fact: String, val board: Board)
    private fun board(rows: List<String>): Board {
        val at = HashMap<Int, String>(); val bonds = HashMap<Pair<Int, Int>, Int>(); val left = (COLS - (rows.maxOf { it.length } + 1) / 2) / 2; val top = if (rows.size <= 5) 1.coerceAtMost(ROWS - (rows.size + 1) / 2) else 0
        fun cell(x: Int, y: Int) = (y / 2 + top) * COLS + x / 2 + left
        rows.forEachIndexed { y, r -> r.forEachIndexed { x, c -> if (c != ' ') { if (x % 2 == 0 && y % 2 == 0) at[cell(x, y)] = if (c == 'L') "Cl" else c.toString()
            else { val n = when (c) { '-', '|' -> 1; '=', ':' -> 2; else -> 3 }; if (y % 2 == 0) bonds[cell(x - 1, y) to cell(x + 1, y)] = n else bonds[cell(x, y - 1) to cell(x, y + 1)] = n } } } }
        return Board(at, bonds)
    }
    /** "L" = chlorine. - and | = one bond, = and : = two, # = three. */
    val MOLECULES: List<Molecule> by lazy { """
hydrogen;0;Hydrogen;H2;The lightest gas. The sun is mostly hydrogen.;H-H
water;0;Water;H2O;More than half of your body is water.;H-O-H
acid;0;Hydrogen chloride;HCl;In water, it is the acid of your stomach.;H-L
ammonia;0;Ammonia;NH3;It has a strong smell. It is in some cleaners, and most of it becomes fertilizer.;H-N-H/  |/  H
methane;0;Methane;CH4;Natural gas for stoves. Cows make it too.;  H/  |/H-C-H/  |/  H
oxygen;1;Oxygen;O2;One fifth of the air. The two atoms share two bonds.;O=O
nitrogen;1;Nitrogen;N2;Most of the air. Three bonds are very strong, so it almost never reacts.;N#N
co2;1;Carbon dioxide;CO2;You breathe it out. It makes the bubbles in a soda.;O=C=O
methanal;1;Formaldehyde;CH2O;It is in some glues. In water, it keeps dead animals for museums.;  O/  :/H-C-H
hcn;1;Hydrogen cyanide;HCN;A strong poison. Astronomers find it in comets.;H-C#N
peroxide;1;Hydrogen peroxide;H2O2;It makes hair blond and cleans cuts.;H-O-O-H
chloro;1;Chloromethane;CH3Cl;Algae in the sea make a lot of it.;  H/  |/H-C-L/  |/  H
ethene;2;Ethene;C2H4;A gas that makes fruit ripe. Many of them in a row are plastic bags.;H H/| |/C=C/| |/H H
ethyne;2;Ethyne;C2H2;It burns very hot. People cut steel with it.;H-C#C-H
methanol;2;Methanol;CH4O;The simplest alcohol. It is a poison.;  H/  |/H-C-O-H/  |/  H
ethane;2;Ethane;C2H6;A small part of natural gas. It becomes plastic.;  H H/  | |/H-C-C-H/  | |/  H H
formic;2;Formic acid;CH2O2;Ants squirt it at their enemies.;  O/  :/H-C-O-H
amine;2;Methylamine;CH5N;It smells like fish.;  H H/  | |/H-C-N-H/  |/  H
ethanol;3;Ethanol;C2H6O;The alcohol in drinks and in hand gel.;  H H/  | |/H-C-C-O-H/  | |/  H H
vinegar;3;Acetic acid;C2H4O2;The sour part of vinegar.;  H O/  | :/H-C-C-O-H/  |/  H
propane;3;Propane;C3H8;The gas in bottles for camping and the barbecue.;  H H H/  | | |/H-C-C-C-H/  | | |/  H H H
acetone;3;Acetone;C3H6O;It takes off nail polish.;  H O H/  | : |/H-C-C-C-H/  |   |/  H   H
urea;3;Urea;CH4N2O;Your body makes it, and it leaves with your urine. It is also a fertilizer.;    O/    :/H-N-C-N-H/  |   |/  H   H
""".trim().lines().map { l -> val p = l.split(';'); Molecule(p[0], p[1].toInt(), p[2], p[3], p[4], board(p[5].split('/'))) } }
    fun molecule(id: String) = MOLECULES.firstOrNull { it.id == id }
    fun equation(id: String) = EQUATIONS.firstOrNull { it.id == id }

    /** What is still wrong with a board, in words. Null = it is the molecule. */
    fun judge(b: Board, m: Molecule): String? {
        val want = m.board.formula(); val have = b.formula()
        have.keys.firstOrNull { it !in want }?.let { return "There is no ${name(it)} in ${m.name.lowercase()}." }
        have.entries.firstOrNull { (e, n) -> n > want.getValue(e) }?.let { (e, n) -> return "You have $n ${e}. It needs only ${want[e]}." }
        want.entries.firstOrNull { (e, n) -> n > (have[e] ?: 0) }?.let { (e, n) -> val k = n - (have[e] ?: 0); return if (have.isEmpty()) "Pick an atom below. Then tap a place." else "It needs $k more $e." }
        b.atoms.entries.filter { b.free(it.key) > 0 }.let { l -> l.firstOrNull { ELEMENTS.getValue(it.value).bonds == 1 }?.let { return "One ${it.value} is alone. Put it next to an atom with a free bond." }; if (l.isNotEmpty()) return "The yellow dots are free bonds. Tap a bond to make it a double bond." }
        return if (same(b, m.board)) null else "The atoms are right, but this is another molecule. Join them in another way."
    }
    private fun name(e: String) = ELEMENTS.getValue(e).name.lowercase()

    // ------------------------------------------------------------------ what you did

    const val XP = 5
    fun done(s: String = App.settings.chemDone): Set<String> = s.split(',').filter { it.isNotEmpty() }.toSet()
    /** "e:water" = the equation, "m:water" = the molecule. True = the first time, and you get points. */
    @Synchronized fun did(k: String): Boolean { val d = done(); if (k in d) return false; App.settings.chemDone = (d + k).joinToString(","); Progress.award(XP); return true }

    // ------------------------------------------------------------------ the drawings, on the stage of a Toon (160 × 140)

    class Ball(val el: String, val x: Float, val y: Float)
    /** The balls of one substance, about its middle. One unit = the size of a carbon atom. */
    fun shape(f: String): List<Ball> {
        val a = atoms(f); val list = a.flatMap { (e, n) -> List(n) { e } }; fun r(e: String) = ELEMENTS.getValue(e).r
        if (list.size == 1) return listOf(Ball(list[0], 0f, 0f))
        if (list.size == 2) { val d = (r(list[0]) + r(list[1])) * 0.72f; return listOf(Ball(list[0], -d / 2, 0f), Ball(list[1], d / 2, 0f)) }
        val c = a["C"] ?: 0
        if (f == "H2O2") return listOf(Ball("H", -1.3f, -0.85f), Ball("O", -0.65f, 0f), Ball("O", 0.65f, 0f), Ball("H", 1.3f, 0.85f))
        // A chain of carbon with the hydrogen around it.
        if (c in 1..4 && a.keys.all { it in listOf("C", "H", "O") } && (a["H"] ?: 0) >= 2 * c) {
            val out = ArrayList<Ball>(); val o = a["O"] ?: 0; val long = c + o; val from = -(long - 1) * 0.7f
            repeat(c) { i -> val x = from + i * 1.4f; out += Ball("H", x, -1.2f); out += Ball("H", x, 1.2f) }
            out += Ball("H", from - 1.2f, 0f); out += Ball("H", from + (long - 1) * 1.4f + 1.15f, 0f)
            repeat(c) { i -> out += Ball("C", from + i * 1.4f, 0f) }; repeat(o) { i -> out += Ball("O", from + (c + i) * 1.4f, 0f) }
            return out
        }
        val one = a.keys.firstOrNull { a[it] == 1 && it != "H" }
        if (a.size == 2 && one != null && list.size <= 4) {
            val e = a.keys.first { it != one }; val n = list.size - 1; val d = (r(one) + r(e)) * 0.7f
            val turn = when { f == "CO2" || r(one) > 1.09f && n == 2 -> listOf(0.0, 180.0); n == 2 -> listOf(38.0, 142.0); else -> listOf(90.0, 210.0, 330.0) }
            return turn.map { Ball(e, (d * cos(it * PI / 180)).toFloat(), (d * sin(it * PI / 180)).toFloat()) }.let { l -> if (r(one) > r(e)) l + Ball(one, 0f, 0f) else listOf(Ball(one, 0f, 0f)) + l }
        }
        // All others: a tight heap, the big atoms in the middle.
        val spots = ArrayList<Pair<Float, Float>>(); for (y in -4..4) for (x in -4..4) spots += (x + if (y % 2 == 0) 0f else 0.5f) * 1.95f to y * 1.66f
        val near = spots.sortedBy { (x, y) -> hypot(x - 0.45f, y * 1.1f - 0.35f) }
        val put = list.sortedByDescending { r(it) + (if (a[it] == 1) 1f else 0f) }.mapIndexed { i, e -> Ball(e, near[i].first, near[i].second) }
        val mx = (put.minOf { it.x } + put.maxOf { it.x }) / 2; val my = (put.minOf { it.y } + put.maxOf { it.y }) / 2
        return put.map { Ball(it.el, it.x - mx, it.y - my) }
    }

    /** [tx] and [ty] move the letter: a ball that lies behind another one shows it on the part that you see. */
    fun ball(s: Sketch, e: String, x: Float, y: Float, r: Float, tx: Float = 0f, ty: Float = 0f) {
        val el = ELEMENTS.getValue(e); s.dot(x, y, r * 1.06f, 0x070D1A, a = 0.55f); s.dot(x, y, r, el.colour, el.low); s.dot(x - r * 0.32f, y - r * 0.4f, r * 0.26f, 0xFFFFFF, a = 0.5f, ry = r * 0.19f)
        if (r >= 3f) s.text(e, x + tx, y + ty + r * 0.05f, r * (if (e.length == 1) 1.1f else 0.92f), el.ink)
    }

    /** From the middle of ball [i] to the middle of the part that you see: the balls after it are drawn over it. */
    private fun free(l: List<Ball>, i: Int): Pair<Float, Float> {
        val b = l[i]; val r = ELEMENTS.getValue(b.el).r; var tx = 0f; var ty = 0f
        for (o in l.drop(i + 1)) {
            val dx = o.x - b.x; val dy = o.y - b.y; val d = hypot(dx, dy); val hidden = r + ELEMENTS.getValue(o.el).r - d
            if (hidden > 0 && d > 0) { tx -= dx / d * hidden / 2; ty -= dy / d * hidden / 2 }
        }
        val n = hypot(tx, ty); val most = r * 0.45f
        return if (n > most) tx / n * most to ty / n * most else tx to ty
    }

    /** All molecules of one side, in rows. The picture shows the stage from y = 70 - [high]/2 to 70 + [high]/2. */
    fun drawSide(pen: Toon.Pen, side: List<Pair<String, Int>>, high: Float) {
        val s = Sketch(pen); val shapes = side.map { (f, _) -> shape(f) }
        fun wide(l: List<Ball>) = l.maxOf { it.x + ELEMENTS.getValue(it.el).r } - l.minOf { it.x - ELEMENTS.getValue(it.el).r }
        fun tall(l: List<Ball>) = l.maxOf { it.y + ELEMENTS.getValue(it.el).r } - l.minOf { it.y - ELEMENTS.getValue(it.el).r }
        val each = side.flatMapIndexed { i, (_, n) -> List(n) { i } }; if (each.isEmpty()) return
        var k = 12f; var rows: List<List<Int>>
        while (true) {
            rows = ArrayList<ArrayList<Int>>().also { r -> var x = 0f; var last = -1; each.forEach { i -> val w = wide(shapes[i]) * k + 5f + if (last >= 0 && last != i) 5f else 0f; if (r.isEmpty() || x + w > 150f) { r += ArrayList<Int>(); x = 0f }; r.last() += i; x += w; last = i } }
            if (k < 1f || rows.all { r -> r.sumOf { (wide(shapes[it]) * k).toDouble() + 5 } <= 152 } && rows.sumOf { r -> r.maxOf { tall(shapes[it]) } * k.toDouble() + 3 } <= high - 4) break
            k *= 0.93f
        }
        var y = 70f - rows.sumOf { r -> r.maxOf { tall(shapes[it]) } * k.toDouble() + 3 }.toFloat() / 2
        rows.forEach { r ->
            val h = r.maxOf { tall(shapes[it]) } * k + 3; fun gap(j: Int) = if (j > 0 && r[j] != r[j - 1]) 5f else 0f
            var x = 80f - r.indices.sumOf { (wide(shapes[r[it]]) * k + 5f + gap(it)).toDouble() }.toFloat() / 2
            r.forEachIndexed { j, i -> val w = wide(shapes[i]) * k; x += gap(j) + 2.5f; val l = shapes[i]; val mx = l.minOf { it.x - ELEMENTS.getValue(it.el).r }; val my = (l.minOf { it.y - ELEMENTS.getValue(it.el).r } + l.maxOf { it.y + ELEMENTS.getValue(it.el).r }) / 2
                l.forEachIndexed { q, b -> val (tx, ty) = free(l, q); ball(s, b.el, x + (b.x - mx) * k, y + h / 2 + (b.y - my) * k, ELEMENTS.getValue(b.el).r * k, tx * k, ty * k) }; x += w + 2.5f }
            y += h
        }
    }

    const val CW = Toon.W / COLS; const val CH = Toon.H / ROWS
    fun cx(c: Int) = (c % COLS + 0.5f) * CW
    fun cy(c: Int) = (c / COLS + 0.5f) * CH
    private fun radius(e: String) = 8.2f + ELEMENTS.getValue(e).r * 3.2f

    /** The board of the builder. With [edit], you see the empty places and the free bonds. */
    fun drawBoard(pen: Toon.Pen, b: Board, edit: Boolean = true) {
        val s = Sketch(pen)
        if (edit) for (c in 0 until COLS * ROWS) if (c !in b.atoms) s.dot(cx(c), cy(c), 1.3f, 0x6D84AE, a = 0.7f)
        b.pairs.forEach { (p, q) ->
            val n = b.order(p, q); val dx = cx(q) - cx(p); val dy = cy(q) - cy(p); val d = hypot(dx, dy); val ux = -dy / d; val uy = dx / d
            if (n == 0) { if (edit) s.dot((cx(p) + cx(q)) / 2, (cy(p) + cy(q)) / 2, 1f, 0x6D84AE, a = 0.9f) }
            else for (i in 0 until n) { val o = (i - (n - 1) / 2f) * 4.6f; s.lines(cx(p) + ux * o, cy(p) + uy * o, cx(q) + ux * o, cy(q) + uy * o, w = if (n == 1) 3.4f else 2.5f, c = 0xC9D6EA) }
        }
        b.atoms.forEach { (c, e) ->
            if (edit) { var left = b.free(c); val r = radius(e) + 2.6f
                val ways = listOf(1f to 0f, -1f to 0f, 0f to -1f, 0f to 1f).filter { (x, y) -> b.pairs.none { (p, q) -> (p == c || q == c) && b.order(p, q) > 0 && (if (p == c) q else p).let { o -> cx(o) - cx(c) == x * CW && cy(o) - cy(c) == y * CH } } }
                ways.take(left).forEach { (x, y) -> s.dot(cx(c) + x * r, cy(c) + y * r, 1.9f, 0xFFCF5E); left-- }
                repeat(left.coerceAtMost(4)) { i -> val a = (45 + i * 90) * PI / 180; s.dot(cx(c) + (r * cos(a)).toFloat(), cy(c) + (r * sin(a)).toFloat(), 1.9f, 0xFFCF5E) } }
            ball(s, e, cx(c), cy(c), radius(e))
        }
    }
    /** A finished molecule as a small picture: it fills the stage. */
    fun drawMolecule(pen: Toon.Pen, m: Molecule, turn: Float = 0f) {
        val s = Sketch(pen); val at = m.board.atoms; val x0 = at.keys.minOf(::cx); val x1 = at.keys.maxOf(::cx); val y0 = at.keys.minOf(::cy); val y1 = at.keys.maxOf(::cy)
        val k = minOf(132f / (x1 - x0 + 26f), 112f / (y1 - y0 + 26f), 1.7f); val a = turn * 0.05f
        fun px(c: Int): Float { val x = cx(c) - (x0 + x1) / 2; val y = cy(c) - (y0 + y1) / 2; return 80f + k * (x * cos(a) - y * sin(a)) }
        fun py(c: Int): Float { val x = cx(c) - (x0 + x1) / 2; val y = cy(c) - (y0 + y1) / 2; return 70f + k * (x * sin(a) + y * cos(a)) }
        m.board.bonds.forEach { (p, n) -> val (u, v) = p; val dx = px(v) - px(u); val dy = py(v) - py(u); val d = max(sqrt(dx * dx + dy * dy), 0.1f)
            for (i in 0 until n) { val o = (i - (n - 1) / 2f) * 4.6f * k; s.lines(px(u) - dy / d * o, py(u) + dx / d * o, px(v) - dy / d * o, py(v) + dx / d * o, w = (if (n == 1) 3.6f else 2.6f) * k, c = 0xC9D6EA) } }
        at.forEach { (c, e) -> ball(s, e, px(c), py(c), radius(e) * k * 1.06f) }
    }
}
