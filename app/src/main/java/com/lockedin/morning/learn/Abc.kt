package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.random.Random

/** Learn an alphabet: the letters with their sounds, the steps of a lesson, and the check of a letter that you draw with your finger. */
object Abc {
    /** [small] = the small letter, if there is one. [sound] = the answer in the quiz. [voice] = what the phone says. */
    class Letter(val sign: String, val small: String, val sound: String, val hint: String, val voice: String) {
        val both get() = if (small.isEmpty()) sign else "$sign $small"
        /** What you trace. The small letter comes too if it has a form of its own: А and а, but not К and к. */
        val forms get() = listOf(sign) + if (small.isEmpty() || small in SAME) emptyList() else listOf(small)
    }
    private const val SAME = "вгджзийклмнопстхцчшщъыьэюяκοχ"
    class Set(val id: String, val name: String, val about: String, val tag: String, val row: Int, val letters: List<Letter>) {
        fun letter(sign: String) = letters.firstOrNull { it.sign == sign }
        /** In Greek you learn the name of a letter. In the others you learn its sound. */
        val names get() = id == "greek"
    }

    // sign (and small letter) | sound | hint | voice, if it is not the sign
    private fun read(s: String) = s.trim().lines().map { l ->
        val p = l.trim().split('|'); val sign = p[0].split(' ')
        Letter(sign[0], sign.getOrElse(1) { "" }, p[1], p[2], p.getOrNull(3) ?: sign.last())
    }

    val ALL = listOf(
        Set("hiragana", "Hiragana", "Japanese, the round letters", "ja-JP", 5, read("""
            あ|a|An anchor on a round rope.
            い|i|Two eels, side by side.
            う|u|A person with a bent back says: oo!
            え|e|An exotic bird with a feather on its head.
            お|o|A golf ball near the hole. Oh!
            か|ka|A kite with a loose string.
            き|ki|A key with two teeth.
            く|ku|The open beak of a cuckoo.
            け|ke|A keg with a handle.
            こ|ko|Two coins, one above the other.
            さ|sa|A sad face that looks down.
            し|shi|She has long hair that goes up at the end.
            す|su|A straw with a loop. You sip your soup.
            せ|se|A mouth that wants to say something.
            そ|so|One thread. You sew in a zigzag.
            た|ta|The letters t and a, close together.
            ち|chi|The number 5. Five cheerful children.
            つ|tsu|A big wave: a tsunami.
            て|te|A table with one bent leg.
            と|to|A toe with a nail in it.
            な|na|A cross with a knot in a rope next to it.
            に|ni|A needle and two short threads.
            ぬ|nu|Noodles with a loop at the end.
            ね|ne|A cat with a curled tail. Cat is “neko”.
            の|no|A round sign that says no.
            は|ha|An H and an a, side by side.
            ひ|hi|A wide smile. Hee hee!
            ふ|fu|Mount Fuji between two clouds.
            へ|he|A small hill. Help me up!
            ほ|ho|Like は, but this house has a roof.
            ま|ma|Mama with two arms and a long skirt.
            み|mi|The number 21. Who is 21? Me!
            む|mu|A cow with a tail. Moo!
            め|me|An eye. Eye is “me” in Japanese.
            も|mo|A hook with two worms, to catch more fish.
            や|ya|A yak with a big horn.
            ゆ|yu|A fish that swims around you.
            よ|yo|A yo-yo on its string.
            ら|ra|A rabbit that sits up.
            り|ri|Two reeds in a river.
            る|ru|A route that ends in a loop.
            れ|re|Like ね, but the tail goes out, like a ray.
            ろ|ro|A road with a bend and no loop.
            わ|wa|Like ね, but with a round belly. Wow!
            を|wo|A man who steps into cold water. Whoa! You hear only “o”.
            ん|n|The letter n, written fast.""")),
        Set("katakana", "Katakana", "Japanese, for words from other languages", "ja-JP", 5, read("""
            ア|a|An axe with a short handle.
            イ|i|An easel that stands on one leg.
            ウ|u|Like う, with corners.
            エ|e|The door of an elevator, from the front.
            オ|o|A dancer with one leg out. Oh!
            カ|ka|Like か, without the small line.
            キ|ki|Like き: a key with two teeth.
            ク|ku|A cook with a tall hat.
            ケ|ke|A letter K that fell over.
            コ|ko|Two corners.
            サ|sa|A saddle with two straps.
            シ|shi|She smiles and looks up. The long line goes up.
            ス|su|A hanger for a suit.
            セ|se|Like せ, with one line less.
            ソ|so|One stitch, and a needle that goes down. You sew.
            タ|ta|ク with a tail in the middle.
            チ|chi|A cheerleader with her arms out.
            ツ|tsu|Two drops and a big wave. The long line goes down.
            テ|te|A telephone pole with two wires.
            ト|to|A totem pole with one arm.
            ナ|na|A knife with a short handle.
            ニ|ni|Two lines. Two is “ni” in Japanese.
            ヌ|nu|Chopsticks that hold noodles.
            ネ|ne|A neck with a tie.
            ノ|no|One long nose.
            ハ|ha|A hat that broke in two halves.
            ヒ|hi|A heel on the floor.
            フ|fu|A roof over your food.
            ヘ|he|The same hill as へ.
            ホ|ho|A holy cross with light on both sides.
            マ|ma|An arm that points: mama is there.
            ミ|mi|Three lines of music: do, re, mi.
            ム|mu|The head of a cow. Moo!
            メ|me|An X on a map. Meet me here.
            モ|mo|Like も, with a corner.
            ヤ|ya|Like や, with straight lines.
            ユ|yu|A submarine: a U-boat.
            ヨ|yo|A letter E that looks back. Yo!
            ラ|ra|A bowl of ramen with a chopstick on top.
            リ|ri|The same two reeds as り.
            ル|ru|Two roots of a tree.
            レ|re|A ray of light that comes back up.
            ロ|ro|The square mouth of a robot.
            ワ|wa|A glass for water.
            ヲ|wo|A flag with two lines. You see it rarely.
            ン|n|Like ソ, but the long line goes up.""")),
        Set("hangul", "Hangul", "Korean, 24 letters", "ko-KR", 5, read("""
            ㄱ|g|Your tongue goes up at the back when you say g.|가
            ㄴ|n|Your tongue touches the top of your mouth.|나
            ㄷ|d|ㄴ with a line on top. A door frame.|다
            ㄹ|r|A road with many bends. Between r and l.|라
            ㅁ|m|A closed mouth. Mmm.|마
            ㅂ|b|A bucket with water in it.|바
            ㅅ|s|Two legs that make a step.|사
            ㅇ|ng|A ring. It has no sound at the start of a part, and “ng” at the end.|앙
            ㅈ|j|ㅅ with a line on top.|자
            ㅊ|ch|ㅈ with one more line: more air.|차
            ㅋ|k|ㄱ with one more line: more air.|카
            ㅌ|t|ㄷ with one more line: more air.|타
            ㅍ|p|Two posts between two lines.|파
            ㅎ|h|A head with a hat.|하
            ㅏ|a|The short line is outside, on the right.|아
            ㅑ|ya|ㅏ with one more line gives a y.|야
            ㅓ|eo|The short line is inside. Like the o in “son”.|어
            ㅕ|yeo|ㅓ with one more line gives a y.|여
            ㅗ|o|The short line goes up.|오
            ㅛ|yo|ㅗ with one more line gives a y.|요
            ㅜ|u|The short line goes down. Like the oo in “moon”.|우
            ㅠ|yu|ㅜ with one more line gives a y.|유
            ㅡ|eu|One flat line. Say “oo” with a wide smile.|으
            ㅣ|i|One line that stands. Like the ee in “see”.|이""")),
        Set("cyrillic", "Cyrillic", "Russian, 33 letters", "ru-RU", 5, read("""
            А а|a|As in “father”. мама = mum
            Б б|b|Not the same as В. банан = banana
            В в|v|It looks like a B, but it is a v. вода = water
            Г г|g|As in “go”. город = city
            Д д|d|A house on two feet. дом = house
            Е е|ye|As in “yes”. нет = no
            Ё ё|yo|As in “yoga”. ёлка = fir tree
            Ж ж|zh|Like the s in “measure”. жук = beetle
            З з|z|It looks like a 3. зима = winter
            И и|ee|As in “see”. рис = rice
            Й й|y|A short y, as in “boy”. чай = tea
            К к|k|кот = cat
            Л л|l|луна = moon
            М м|m|молоко = milk
            Н н|n|It looks like an H, but it is an n. нос = nose
            О о|o|окно = window
            П п|p|A gate. папа = dad
            Р р|r|It looks like a P, but it is an r. рыба = fish
            С с|s|It looks like a C, but it is an s. сок = juice
            Т т|t|там = there
            У у|oo|It looks like a Y, but it is “oo”. утро = morning
            Ф ф|f|футбол = football
            Х х|kh|Like the ch in “loch”. хлеб = bread
            Ц ц|ts|As in “cats”. цирк = circus
            Ч ч|ch|It looks like a 4. час = hour
            Ш ш|sh|Three lines that stand. школа = school
            Щ щ|shch|Ш with a small tail. борщ = beetroot soup
            Ъ ъ|hard sign|No sound. It keeps two sounds apart.|твёрдый знак
            Ы ы|i, deep|Say “ee” with your tongue far back. сыр = cheese
            Ь ь|soft sign|No sound. The letter before it gets soft. день = day|мягкий знак
            Э э|e|As in “met”. это = this
            Ю ю|yu|As in “you”. юг = south
            Я я|ya|An R that looks back. яблоко = apple""")),
        Set("greek", "Greek", "24 letters, also for maths and science", "el-GR", 4, read("""
            Α α|alpha|a as in “father”. In physics, α is an angle or a particle.|άλφα
            Β β|beta|In Greek it sounds like a v.|βήτα
            Γ γ|gamma|A soft g. In physics, γ is a strong ray.|γάμμα
            Δ δ|delta|th as in “this”. In maths, Δ is a change.|δέλτα
            Ε ε|epsilon|e as in “met”. In maths, ε is a very small number.|έψιλον
            Ζ ζ|zeta|z as in “zoo”.|ζήτα
            Η η|eta|ee as in “see”. In physics, η is the efficiency.|ήτα
            Θ θ|theta|th as in “think”. In maths, θ is an angle.|θήτα
            Ι ι|iota|ee as in “see”. The smallest letter.|γιώτα
            Κ κ|kappa|k as in “key”.|κάππα
            Λ λ|lambda|l as in “lamp”. In physics, λ is the length of a wave.|λάμδα
            Μ μ|mu|m as in “mum”. In science, μ means one millionth.|μι
            Ν ν|nu|n as in “no”. The small one looks like a v.|νι
            Ξ ξ|xi|ks as in “box”.|ξι
            Ο ο|omicron|o as in “hot”. The small o.|όμικρον
            Π π|pi|p as in “pen”. In maths, π is 3.14159.|πι
            Ρ ρ|rho|It looks like a P, but it is an r. In physics, ρ is the density.|ρο
            Σ σ|sigma|s as in “sun”. In maths, Σ is a sum.|σίγμα
            Τ τ|tau|t as in “tea”.|ταυ
            Υ υ|upsilon|ee as in “see”.|ύψιλον
            Φ φ|phi|f as in “fun”.|φι
            Χ χ|chi|Like the ch in “loch”.|χι
            Ψ ψ|psi|ps as in “lapse”. A fork with three teeth.|ψι
            Ω ω|omega|The big o, and the last letter. In physics, Ω is the ohm.|ωμέγα""")),
    )
    fun set(id: String) = ALL.firstOrNull { it.id == id }

    // ------------------------------------------------------------------ what you know

    /** One line for each alphabet: its id and the letters that you know. */
    fun known(id: String, s: String = App.settings.abcKnown): kotlin.collections.Set<String> = s.lines().firstOrNull { it.startsWith("$id ") }?.substringAfter(' ')?.split(' ')?.filter { it.isNotEmpty() }?.toSet().orEmpty()
    fun write(s: String, id: String, letters: kotlin.collections.Set<String>) = (s.lines().filter { it.isNotBlank() && !it.startsWith("$id ") } + "$id ${letters.joinToString(" ")}").joinToString("\n")
    @Synchronized fun answer(id: String, sign: String, right: Boolean) { val s = App.settings; val k = known(id, s.abcKnown); if ((sign in k) != right) s.abcKnown = write(s.abcKnown, id, if (right) k + sign else k - sign) }

    // ------------------------------------------------------------------ a lesson

    enum class Do { TRACE, READ, PICK, WRITE }
    /** [options] = 4 letters for a question, and an empty list for a drawing. */
    class Step(val what: Do, val letter: Letter, val options: List<Letter> = emptyList())
    const val NEW = 5
    const val XP = 5

    /** The next letters that you do not know. */
    fun next(set: Set, known: kotlin.collections.Set<String>) = set.letters.filter { it.sign !in known }.take(if (set.row == 4) 4 else NEW)

    /** New letters: trace each one, then read them, find them and write them from memory. */
    fun lesson(set: Set, new: List<Letter>, r: Random = Random): List<Step> =
        new.map { Step(Do.TRACE, it) } + new.shuffled(r).map { ask(set, Do.READ, it, new, r) } + new.shuffled(r).take(3).map { ask(set, Do.PICK, it, new, r) } + new.shuffled(r).take(2).map { Step(Do.WRITE, it) }
    /** Ten letters that you know, mixed. */
    fun mix(set: Set, known: kotlin.collections.Set<String>, r: Random = Random): List<Step> {
        val all = set.letters.filter { it.sign in known }
        return all.shuffled(r).take(10).mapIndexed { i, l -> when (i % 5) { 1, 3 -> ask(set, Do.PICK, l, all, r); 4 -> Step(Do.WRITE, l); else -> ask(set, Do.READ, l, all, r) } }
    }
    /** One letter alone: trace it, then write it from memory. */
    fun one(l: Letter) = listOf(Step(Do.TRACE, l), Step(Do.WRITE, l))
    private fun ask(set: Set, what: Do, l: Letter, near: List<Letter>, r: Random) = Step(what, l, ((near - l).shuffled(r) + (set.letters - near.toSet() - l).shuffled(r)).distinctBy { it.sound }.filter { it.sound != l.sound }.take(3).plus(l).shuffled(r))

    // ------------------------------------------------------------------ the check of a drawing

    const val GRID = 48

    /** A letter as the thin line in the middle of its ink. [ink] = [GRID] × [GRID] places, true = ink. */
    class Shape(ink: BooleanArray) { val line: FloatArray = thin(ink) }

    /** [cover] = how much of the letter you drew. [clean] = how much of your line is on the letter. [like] = how near the two are. All 0 to 1. */
    class Drawn(val cover: Float, val clean: Float, val like: Float)

    /** You traced the grey letter: nearly all of it, and not much outside. */
    fun traced(d: Drawn) = d.cover >= 0.9f && d.clean >= 0.85f

    /**
     * Compares your lines with a letter. [lines] = x, y, x, y… from 0 to 1.
     * With [free], you wrote without the grey letter: your drawing can be smaller, bigger or at another place.
     */
    fun check(letter: Shape, lines: List<FloatArray>, free: Boolean = false): Drawn {
        val a = letter.line; val b = along(lines)
        if (a.isEmpty() || b.isEmpty()) return Drawn(0f, 0f, 0f)
        if (free) {
            val f = Atlas.frame(listOf(a)); val g = Atlas.frame(listOf(b)); val w = f[2] - f[0]; val h = f[3] - f[1]; val w2 = g[2] - g[0]; val h2 = g[3] - g[1]
            // One size for both ways, or a flat line would become a square. A little stretch is allowed.
            val k = maxOf(w, h) / maxOf(w2, h2, 1f)
            val kx = k * (w / maxOf(w2 * k, 1f)).coerceIn(0.8f, 1.25f); val ky = k * (h / maxOf(h2 * k, 1f)).coerceIn(0.8f, 1.25f)
            for (i in b.indices step 2) { b[i] = (f[0] + f[2]) / 2 + (b[i] - (g[0] + g[2]) / 2) * kx; b[i + 1] = (f[1] + f[3]) / 2 + (b[i + 1] - (g[1] + g[3]) / 2) * ky }
        }
        val reach = if (free) 4.6f else 3.8f
        val ab = gaps(a, b); val ba = gaps(b, a)
        fun near(x: FloatArray) = 1 - x.sumOf { minOf(it, 6f).toDouble() }.toFloat() / 6 / x.size
        return Drawn(ab.count { it < reach } / ab.size.toFloat(), ba.count { it < reach } / ba.size.toFloat(), (near(ab) + near(ba)) / 2)
    }
    /** For each point of [a], the distance to the nearest point of [b]. */
    private fun gaps(a: FloatArray, b: FloatArray) = FloatArray(a.size / 2) { i ->
        var d = 1e9f; for (k in b.indices step 2) { val x = a[i * 2] - b[k]; val y = a[i * 2 + 1] - b[k + 1]; val q = x * x + y * y; if (q < d) d = q }
        sqrt(d)
    }

    /**
     * What you wrote from memory: null = it is the letter [want]. Else the letter that it looks most like, or "" if it looks like none.
     * It is not enough that a drawing is near the letter: the other letters of the alphabet must be further away.
     */
    fun read(want: String, all: Map<String, Shape>, lines: List<FloatArray>): String? {
        val seen = all.mapValues { check(it.value, lines, true) }; val own = seen[want] ?: return ""
        val best = seen.maxBy { it.value.like }
        if (own.like >= best.value.like - 0.025f && own.like >= 0.66f && own.cover >= 0.78f && own.clean >= 0.78f) return null
        return if (best.key != want && best.value.like >= 0.74f) best.key else ""
    }

    /** The lines as many points with the same distance, so that a fast finger counts the same as a slow one. */
    private fun along(lines: List<FloatArray>): FloatArray {
        val out = ArrayList<Float>()
        for (l in lines) if (l.size >= 2) {
            var x = l[0] * GRID; var y = l[1] * GRID; out += x; out += y
            for (i in 2 until l.size - 1 step 2) {
                val dx = l[i] * GRID - x; val dy = l[i + 1] * GRID - y; val n = hypot(dx, dy).toInt(); if (n == 0) continue
                for (k in 1..n) { out += x + dx * k / n; out += y + dy * k / n }
                x += dx; y += dy
            }
        }
        return out.toFloatArray()
    }
    /** Takes ink away from the edges until only the line in the middle is left (Zhang and Suen, 1984). */
    private fun thin(ink: BooleanArray): FloatArray {
        val p = ink.copyOf(); val q = IntArray(8); val dx = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1); val dy = intArrayOf(-1, -1, 0, 1, 1, 1, 0, -1)
        do {
            var any = false
            for (k in 0..1) {
                val off = p.indices.filter { i ->
                    if (!p[i]) return@filter false
                    for (j in 0..7) { val x = i % GRID + dx[j]; val y = i / GRID + dy[j]; q[j] = if (x in 0 until GRID && y in 0 until GRID && p[y * GRID + x]) 1 else 0 }
                    q.sum() in 2..6 && (0..7).count { q[it] == 0 && q[(it + 1) % 8] == 1 } == 1 &&
                        (if (k == 0) q[0] * q[2] * q[4] + q[2] * q[4] * q[6] else q[0] * q[2] * q[6] + q[0] * q[4] * q[6]) == 0
                }
                off.forEach { p[it] = false }; if (off.isNotEmpty()) any = true
            }
        } while (any)
        return p.indices.filter { p[it] }.flatMap { listOf(it % GRID + 0.5f, it / GRID + 0.5f) }.toFloatArray()
    }
}
