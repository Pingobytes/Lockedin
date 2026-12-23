package com.lockedin.morning.learn

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** A small Python that runs inside the app. It knows what beginners use, and it keeps every step, so that the page can show what each line does. */
object Py {
    /** An error, with the name that Python uses and plain words. */
    class Oops(val kind: String, val say: String, var line: Int = 0) : Exception(say)
    /** One step. [line] ran, [note] says what it did, [vars] = the names and values after it, [out] = how much text is printed now. [where] = the function, or empty. */
    class Step(val line: Int, val note: String, val vars: List<Pair<String, String>>, val out: Int, val where: String)
    class Run(val out: String, val steps: List<Step>, val error: Oops?)

    private const val STEPS = 3000; private const val TURNS = 100_000; private const val BIG = 20_000; private const val DEEP = 80
    /** How many letters and list places a run made. A program cannot fill the memory of the phone. */
    private val used = ThreadLocal<LongArray>()
    private fun take(n: Int) { val u = used.get() ?: return; u[0] += n.toLong(); if (n > BIG || u[0] > 2_000_000) throw big() }

    // ------------------------------------------------------------------ values: Long, Double, String, Boolean, null, MutableList, Tup, MutableMap, Rng, View, Fn, Kind

    data class Tup(val items: List<Any?>)
    data class Rng(val from: Long, val to: Long, val by: Long) { val size: Long get() = if (by > 0) maxOf(0, (to - from + by - 1) / by) else maxOf(0, (from - to - by - 1) / -by); fun list(): List<Any?> { take(minOf(size, BIG + 1L).toInt()); return List(size.toInt()) { from + it * by } } }
    /** What keys(), values(), items(), zip() and the like give. */
    class View(val name: String, val items: List<Any?>)
    data class Kind(val name: String)
    class Fn(val name: String, val call: (List<Any?>, Map<String, Any?>) -> Any?)

    private fun big() = Oops("MemoryError", "This is too big for this page.")
    private fun type(v: Any?) = when (v) { null -> "NoneType"; is Boolean -> "bool"; is Long -> "int"; is Double -> "float"; is String -> "str"; is MutableList<*> -> "list"; is Tup -> "tuple"; is Map<*, *> -> "dict"; is Rng -> "range"; is Fn -> "function"; is Kind -> "type"; is View -> v.name; else -> "object" }
    private fun said(v: Any?) = when (v) { null -> "None"; is Boolean -> "True or False"; is Long -> "a whole number"; is Double -> "a number with a point"; is String -> "text"; is MutableList<*> -> "a list"; is Tup -> "a tuple"; is Map<*, *> -> "a dictionary"; is Rng -> "a range"; is Fn -> "a function"; else -> "this" }
    private fun float(d: Double): String {
        if (d.isNaN()) return "nan"; if (d.isInfinite()) return if (d > 0) "inf" else "-inf"
        if (d == 0.0) return if (1 / d < 0) "-0.0" else "0.0"
        val b = BigDecimal(d.toString()).stripTrailingZeros(); val a = abs(d)
        if (a >= 1e-4 && a < 1e16) return b.toPlainString().let { if ('.' in it) it else "$it.0" }
        val digits = b.unscaledValue().abs().toString(); val e = digits.length - 1 - b.scale()
        return (if (d < 0) "-" else "") + digits[0] + (if (digits.length > 1) "." + digits.drop(1) else "") + "e" + (if (e < 0) "-" else "+") + abs(e).toString().padStart(2, '0')
    }
    fun str(v: Any?): String = if (v is String) v else repr(v)
    fun repr(v: Any?): String = StringBuilder().also { write(v, it, BIG); take(it.length) }.toString()
    /** Puts a value into [o], the way Python shows it. It stops soon after [max] letters. */
    private fun write(v: Any?, o: StringBuilder, max: Int, deep: Int = 0) {
        if (o.length > max) { if (max == BIG) throw big(); return }
        if (deep > 40) { o.append("[...]"); return }
        fun all(l: Collection<Any?>, a: String, b: String) { o.append(a); var first = true; for (x in l) { if (!first) o.append(", "); first = false; write(x, o, max, deep + 1); if (o.length > max && max < BIG) return }; o.append(b) }
        when (v) {
            null -> o.append("None"); true -> o.append("True"); false -> o.append("False"); is Double -> o.append(float(v))
            is String -> { val q = if ('\'' in v && '"' !in v) '"' else '\''; o.append(q).append(v.take(max + 1).replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").let { if (q == '\'') it.replace("'", "\\'") else it }).append(q) }
            is MutableList<*> -> all(v, "[", "]")
            is Tup -> all(v.items, "(", if (v.items.size == 1) ",)" else ")")
            is Map<*, *> -> { o.append("{"); var first = true; for ((k, x) in v) { if (!first) o.append(", "); first = false; write(k, o, max, deep + 1); o.append(": "); write(x, o, max, deep + 1); if (o.length > max && max < BIG) return }; o.append("}") }
            is Rng -> o.append("range(${v.from}, ${v.to}${if (v.by == 1L) "" else ", ${v.by}"})")
            is View -> all(v.items, v.name + "([", "])")
            is Kind -> o.append("<class '${v.name}'>"); is Fn -> o.append("<function ${v.name}>"); else -> o.append(v.toString())
        }
    }
    private fun true_(v: Any?) = when (v) { null, false -> false; true -> true; is Long -> v != 0L; is Double -> v != 0.0; is String -> v.isNotEmpty(); is Collection<*> -> v.isNotEmpty(); is Map<*, *> -> v.isNotEmpty(); is Tup -> v.items.isNotEmpty(); is Rng -> v.size > 0; else -> true }
    private fun items(v: Any?): List<Any?> = when (v) { is MutableList<*> -> v; is Tup -> v.items; is String -> take(v.length).let { v }.map { it.toString() }; is Rng -> v.list(); is View -> v.items; is Map<*, *> -> v.keys.toList(); else -> throw Oops("TypeError", "Python cannot go through ${said(v)} one by one.") }
    private fun num(v: Any?): Number? = when (v) { is Boolean -> if (v) 1L else 0L; is Long -> v; is Double -> v; else -> null }
    private fun whole(v: Any?, what: String): Long = (num(v) as? Long) ?: throw Oops("TypeError", "$what must be a whole number, not ${said(v)}.")
    private fun same(a: Any?, b: Any?): Boolean {
        val x = num(a); val y = num(b); if (x != null && y != null) return if (x is Long && y is Long) x == y else x.toDouble() == y.toDouble()
        return when { a is MutableList<*> && b is MutableList<*> -> a.size == b.size && a.indices.all { same(a[it], b[it]) }
            a is Tup && b is Tup -> a.items.size == b.items.size && a.items.indices.all { same(a.items[it], b.items[it]) }
            a is Map<*, *> && b is Map<*, *> -> a.size == b.size && a.all { (k, v) -> b.containsKey(k) && same(v, b[k]) }
            else -> a == b }
    }
    private fun order(a: Any?, b: Any?, op: String): Int {
        val x = num(a); val y = num(b); if (x != null && y != null) return if (x is Long && y is Long) x.compareTo(y) else x.toDouble().compareTo(y.toDouble())
        if (a is String && b is String) return a.compareTo(b)
        val p = (a as? MutableList<*>) ?: (a as? Tup)?.items; val q = (b as? MutableList<*>) ?: (b as? Tup)?.items
        if (p != null && q != null && type(a) == type(b)) { for (i in 0 until minOf(p.size, q.size)) if (!same(p[i], q[i])) return order(p[i], q[i], op); return p.size.compareTo(q.size) }
        throw Oops("TypeError", "Python cannot compare ${said(a)} with ${said(b)} with $op.")
    }
    private fun key(v: Any?): Any? = when (v) { is MutableList<*>, is Map<*, *> -> throw Oops("TypeError", "${said(v).replaceFirstChar { it.uppercase() }} cannot be a key."); is Boolean -> if (v) 1L else 0L; is Double -> if (v == floor(v) && abs(v) < 1e15) v.toLong() else v; else -> v }

    private inline fun <T> fits(f: () -> T): T = try { f() } catch (_: ArithmeticException) { throw Oops("OverflowError", "This number is too big for this page.") }
    fun math(op: String, a: Any?, b: Any?): Any? {
        val x = num(a); val y = num(b)
        if (x != null && y != null) {
            if (op in listOf("/", "//", "%") && y.toDouble() == 0.0) throw Oops("ZeroDivisionError", "You cannot divide by zero.")
            if (x is Long && y is Long) return when (op) {
                "+" -> fits { Math.addExact(x, y) }; "-" -> fits { Math.subtractExact(x, y) }; "*" -> fits { Math.multiplyExact(x, y) }
                "/" -> x.toDouble() / y; "//" -> Math.floorDiv(x, y); "%" -> Math.floorMod(x, y)
                else -> if (y < 0) x.toDouble().pow(y.toDouble()) else { var r = 1L; if (x == 0L || x == 1L) (if (y == 0L) 1L else x) else if (x == -1L) (if (y % 2 == 0L) 1L else -1L) else { if (y > 64) throw Oops("OverflowError", "This number is too big for this page."); repeat(y.toInt()) { r = fits { Math.multiplyExact(r, x) } }; r } }
            }
            val p = x.toDouble(); val q = y.toDouble()
            return when (op) { "+" -> p + q; "-" -> p - q; "*" -> p * q; "/" -> p / q; "//" -> floor(p / q); "%" -> { val r = p % q; if (r != 0.0 && (r < 0) != (q < 0)) r + q else r }; else -> p.pow(q) }
        }
        if (op == "+") { if (a is String && b is String) { take(a.length + b.length); return a + b }; if (a is MutableList<*> && b is MutableList<*>) { take(a.size + b.size); return (a + b).toMutableList() }; if (a is Tup && b is Tup) { take(a.items.size + b.items.size); return Tup(a.items + b.items) } }
        if (op == "*") { val (s, n) = if (y is Long) a to y else b to x; if (n is Long) { val k = n.coerceIn(0, BIG + 1L); if (s is String) { take((s.length * k).coerceAtMost(BIG + 1L).toInt()); return s.repeat(k.toInt()) }; if (s is MutableList<*>) { take((s.size * k).coerceAtMost(BIG + 1L).toInt()); return List(k.toInt()) { s }.flatten().toMutableList() } } }
        if (op == "%" && a is String) throw Oops("TypeError", "This page does not know % with text. Use an f-string.")
        throw Oops("TypeError", if (op == "+" && (a is String || b is String)) "You cannot add ${said(a)} and ${said(b)}. Change one with str() or int()." else "You cannot use $op with ${said(a)} and ${said(b)}.")
    }

    // ------------------------------------------------------------------ words

    enum class T { NUM, STR, FSTR, NAME, OP, LINE, IN, OUT, END }
    class Tok(val t: T, val s: String, val line: Int)
    val WORDS = setOf("and", "or", "not", "if", "elif", "else", "for", "while", "in", "is", "def", "return", "break", "continue", "pass", "True", "False", "None", "global", "del")
    private val MORE = setOf("import", "from", "class", "try", "except", "with", "lambda", "yield", "raise", "async", "await", "assert", "finally", "nonlocal")
    private val OPS = listOf("**=", "//=", "**", "//", "==", "!=", "<=", ">=", "+=", "-=", "*=", "/=", "%=", "+", "-", "*", "/", "%", "<", ">", "=", "(", ")", "[", "]", "{", "}", ",", ":", ".")

    private fun tokens(code: String): List<Tok> {
        val out = ArrayList<Tok>(); val ins = ArrayDeque(listOf(0)); var open = 0; val lines = code.replace("\r", "").replace("\t", "    ").split("\n")
        lines.forEachIndexed { k, l ->
            val n = k + 1; fun bad(s: String): Nothing = throw Oops("SyntaxError", s, n)
            var i = l.length - l.trimStart().length
            if (i == l.length || l[i] == '#') return@forEachIndexed
            if (open == 0) {
                if (i > ins.last()) { ins += i; out += Tok(T.IN, "", n) }
                while (i < ins.last()) { ins.removeLast(); out += Tok(T.OUT, "", n); if (i > ins.last()) throw Oops("IndentationError", "The spaces at the start of this line do not fit the lines above.", n) }
            }
            while (i < l.length) {
                val c = l[i]
                if (c == ' ') { i++; continue }
                if (c == '#') break
                val f = (c == 'f' || c == 'F') && i + 1 < l.length && l[i + 1] in "'\""
                if (f || c in "'\"") {
                    if (f) i++; val q = l[i]; if (l.startsWith("$q$q$q", i)) bad("This page does not know text with three quotes."); i++
                    val s = StringBuilder(); while (true) {
                        if (i >= l.length) bad("The text has no closing $q.")
                        val d = l[i++]; if (d == q) break
                        if (d == '\\' && i < l.length) { val e = l[i++]; s.append(when (e) { 'n' -> "\n"; 't' -> "\t"; '\\' -> "\\"; '\'' -> "'"; '"' -> "\""; else -> "\\$e" }) } else s.append(d)
                    }
                    out += Tok(if (f) T.FSTR else T.STR, s.toString(), n); continue
                }
                if (c.isDigit() || c == '.' && i + 1 < l.length && l[i + 1].isDigit()) {
                    val from = i; while (i < l.length && (l[i].isDigit() || l[i] == '_')) i++
                    if (i < l.length && l[i] == '.') { i++; while (i < l.length && l[i].isDigit()) i++ }
                    if (i < l.length && l[i] in "eE" && (l.getOrNull(i + 1)?.isDigit() == true || l.getOrNull(i + 1) in listOf('+', '-') && l.getOrNull(i + 2)?.isDigit() == true)) { i += 2; while (i < l.length && l[i].isDigit()) i++ }
                    if (i < l.length && (l[i].isLetter() || l[i] == '_')) bad("A name cannot start with a number.")
                    out += Tok(T.NUM, l.substring(from, i).replace("_", ""), n); continue
                }
                if (c.isLetter() || c == '_') { val from = i; while (i < l.length && (l[i].isLetterOrDigit() || l[i] == '_')) i++; val w = l.substring(from, i); if (w in MORE) bad("This page does not know “$w”."); out += Tok(T.NAME, w, n); continue }
                val o = OPS.firstOrNull { l.startsWith(it, i) } ?: bad(when (c) { '“', '”', '‘', '’' -> "Python needs straight quotes: \" or '."; '!' -> "Use “not”, or != for “is not the same”."; '&', '|' -> "Use “and” or “or”."; ';' -> "Write each command on its own line."; else -> "Python does not know the sign $c here." })
                if (o in "([{") open++; if (o in ")]}") { open--; if (open < 0) bad("There is a $o too many.") }
                out += Tok(T.OP, o, n); i += o.length
            }
            if (open == 0) out += Tok(T.LINE, "", n)
        }
        if (open > 0) throw Oops("SyntaxError", "A bracket has no closing bracket.", out.lastOrNull { it.s in listOf("(", "[", "{") }?.line ?: lines.size)
        repeat(ins.size - 1) { out += Tok(T.OUT, "", lines.size) }
        out += Tok(T.END, "", lines.size); return out
    }

    // ------------------------------------------------------------------ sentences

    private class Frame(val name: String, val vars: MutableMap<String, Any?>, val global: MutableSet<String> = HashSet())
    private enum class Flow { ON, BREAK, NEXT, BACK }
    private abstract class Do(val line: Int) { abstract fun run(w: World): Flow }
    private fun interface Ex { fun get(w: World): Any? }
    private class Name(val n: String) : Ex { override fun get(w: World) = w.look(n) }
    private class At(val of: Ex, val i: Ex) : Ex { override fun get(w: World) = pick(of.get(w), i.get(w)) }
    private class Group(val list: List<Ex>, val tuple: Boolean) : Ex { override fun get(w: World): Any? { val l = list.map { it.get(w) }; return if (tuple) Tup(l) else l.toMutableList() } }

    private fun spot(i: Long, size: Int, what: String): Int { val k = if (i < 0) i + size else i; if (k < 0 || k >= size) throw Oops("IndexError", if (size == 0) "The $what is empty, so there is no place $i." else "There is no place $i. This $what goes from 0 to ${size - 1}."); return k.toInt() }
    private fun pick(o: Any?, i: Any?): Any? = when (o) {
        is String -> o[spot(whole(i, "The place"), o.length, "text")].toString()
        is MutableList<*> -> o[spot(whole(i, "The place"), o.size, "list")]
        is Tup -> o.items[spot(whole(i, "The place"), o.items.size, "tuple")]
        is Rng -> o.list().let { it[spot(whole(i, "The place"), it.size, "range")] }
        is Map<*, *> -> { val k = key(i); if (!o.containsKey(k)) throw Oops("KeyError", "The dictionary has no key ${repr(i)}."); o[k] }
        else -> throw Oops("TypeError", "You cannot use [ ] with ${said(o)}.")
    }
    private fun cut(o: Any?, a: Any?, b: Any?, c: Any?): Any? {
        val l = when (o) { is String, is MutableList<*>, is Tup -> items(o); else -> throw Oops("TypeError", "You cannot cut a part out of ${said(o)}.") }
        val by = if (c == null) 1L else whole(c, "The step"); if (by == 0L) throw Oops("ValueError", "The step cannot be zero.")
        fun at(v: Any?, d: Long): Long { if (v == null) return d; val x = whole(v, "The place"); val y = if (x < 0) x + l.size else x; return if (by > 0) y.coerceIn(0, l.size.toLong()) else y.coerceIn(-1, l.size - 1L) }
        val got = Rng(at(a, if (by > 0) 0 else l.size - 1L), at(b, if (by > 0) l.size.toLong() else -1), by).list().map { l[(it as Long).toInt()] }
        return when (o) { is String -> got.joinToString(""); is Tup -> Tup(got); else -> got.toMutableList() }
    }

    private class Parser(val ts: List<Tok>, var i: Int = 0) {
        val t get() = ts[i]
        fun bad(s: String, line: Int = t.line, kind: String = "SyntaxError"): Nothing = throw Oops(kind, s, line)
        fun op(s: String) = t.t == T.OP && t.s == s; fun word(s: String) = t.t == T.NAME && t.s == s
        fun eat(s: String): Boolean = if ((t.t == T.OP || t.t == T.NAME) && t.s == s) { i++; true } else false
        fun need(s: String, say: String) { if (!eat(s)) bad(say, if (t.t == T.LINE || i == 0) t.line else ts[i - 1].line) }
        fun name(): String { if (t.t != T.NAME || t.s in WORDS) bad("Python needs a name here."); return ts[i++].s }

        fun program(): List<Do> { val l = ArrayList<Do>(); while (t.t != T.END) { if (t.t == T.IN) bad("This line has too many spaces at the start.", kind = "IndentationError"); l += line() }; return l }
        fun block(after: String): List<Do> {
            need(":", "Put a : at the end of the $after line."); if (t.t != T.LINE) return listOf(line()); i++
            if (t.t != T.IN) bad("Python needs a line with 4 spaces at the start after “$after”.", kind = "IndentationError"); i++
            val l = ArrayList<Do>(); while (t.t != T.OUT && t.t != T.END) { if (t.t == T.IN) bad("This line has too many spaces at the start.", kind = "IndentationError"); l += line() }
            if (t.t == T.OUT) i++; return l
        }
        fun end() { if (t.t == T.LINE) i++ else if (t.t != T.END) bad(if (op("=")) "Use == to compare. One = gives a value to a name." else "Python does not understand “${t.s}” here.") }
        var loops = 0; var fn = false

        fun line(): Do {
            val n = t.line; val w = if (t.t == T.NAME) t.s else ""
            when (w) {
                "if" -> { i++; return If(n) }
                "elif", "else" -> bad("This $w has no “if” above it.")
                "while" -> { i++; val from = i; val c = expr(); val say = say(from, i); loops++; val b = block("while"); loops--; return object : Do(n) { override fun run(w: World): Flow {
                    while (true) { w.line = line; val yes = true_(c.get(w)); w.step(line, "$say is ${if (yes) "True" else "False"}" + if (yes) "" else ". The loop ends"); if (!yes) return Flow.ON; when (w.all(b)) { Flow.BREAK -> return Flow.ON; Flow.BACK -> return Flow.BACK; else -> {} } } } } }
                "for" -> { i++; val to = targets(); need("in", "Write “in” after the name: for x in …"); val l = expr(); loops++; val b = block("for"); loops--; return object : Do(n) { override fun run(w: World): Flow {
                    val src = l.get(w); var k = 0
                    while (true) { val all = if (src is MutableList<*>) src else if (k == 0) items(src).also { cache = it } else cache; if (k >= all.size) break; w.line = line; put(w, to, all[k++]); w.step(line, names(to).joinToString(" and ") { "$it is ${short(w.look(it))}" }); when (w.all(b)) { Flow.BREAK -> return Flow.ON; Flow.BACK -> return Flow.BACK; else -> {} } }
                    w.step(line, if (k == 0) "There is nothing to go through. The loop ends" else "There are no more. The loop ends"); return Flow.ON }
                    var cache: List<Any?> = emptyList() }
                }
                "def" -> { i++; val f = name(); need("(", "Put ( ) after the name of the function."); val ps = ArrayList<Pair<String, Ex?>>()
                    while (!op(")")) { val p = name(); ps += p to if (eat("=")) expr() else null; if (!eat(",") && !op(")")) bad("Put a comma between the names.") }; i++
                    val was = fn; val l = loops; fn = true; loops = 0; val b = block("def"); fn = was; loops = l
                    return object : Do(n) { override fun run(w: World): Flow { val d = ps.map { it.second?.get(w) }; w.set(f, w.function(f, ps.map { it.first }, ps.map { it.second != null }, d, b, line)); w.step(line, "Python keeps the function $f for later"); return Flow.ON } } }
                "return" -> { if (!fn) bad("“return” works only in a function."); i++; val e = if (t.t == T.LINE) null else list(); end(); return object : Do(n) { override fun run(w: World): Flow { w.back = e?.get(w); w.line = line; w.step(line, "${w.frame.name}() gives back ${short(w.back)}"); return Flow.BACK } } }
                "break", "continue" -> { if (loops == 0) bad("“$w” works only in a loop."); i++; end(); return object : Do(n) { override fun run(w2: World): Flow { w2.step(line, if (w == "break") "The loop stops now" else "Go to the next turn of the loop"); return if (w == "break") Flow.BREAK else Flow.NEXT } } }
                "pass" -> { i++; end(); return object : Do(n) { override fun run(w: World): Flow { w.step(line, "pass does nothing"); return Flow.ON } } }
                "global" -> { i++; val g = arrayListOf(name()); while (eat(",")) g += name(); end(); return object : Do(n) { override fun run(w: World): Flow { w.frame.global += g; return Flow.ON } } }
                "del" -> { i++; val e = post(); end(); return object : Do(n) { override fun run(w: World): Flow { when (e) { is Name -> { w.look(e.n); w.frame.vars.remove(e.n) }; is At -> when (val o = e.of.get(w)) { is MutableList<*> -> o.removeAt(spot(whole(e.i.get(w), "The place"), o.size, "list")); is MutableMap<*, *> -> { val k = e.i.get(w); pick(o, k); o.remove(key(k)) }; else -> throw Oops("TypeError", "You cannot take a part out of ${said(o)}.") }; else -> throw Oops("SyntaxError", "You cannot delete this.") }; w.step(line, "It is gone"); return Flow.ON } } }
            }
            if (w in WORDS && w !in listOf("not", "True", "False", "None")) bad("Python does not understand “$w” at the start of a line.")
            if (w == "print" && ts[i + 1].let { it.t == T.STR || it.t == T.FSTR || it.t == T.NUM || it.t == T.NAME }) bad("print needs brackets: print( … ).")
            val from = i; val left = list()
            val aug = if (t.t == T.OP && t.s.endsWith("=") && t.s !in listOf("=", "==", "<=", ">=", "!=")) t.s.dropLast(1) else null
            if (aug != null) { i++; if (left !is Name && left !is At) bad("Only a name can get a new value.", n); val r = list(); end()
                return object : Do(n) { override fun run(w: World): Flow {
                    val old = left.get(w); val add = r.get(w)
                    if (aug == "+" && old is MutableList<*>) { @Suppress("UNCHECKED_CAST") (old as MutableList<Any?>).addAll(items(add).toList()); if (old.size > BIG) throw big() } else put(w, left, math(aug, old, add))
                    w.line = line; w.step(line, "${say(from, from + span(from))} is now ${short(left.get(w))}"); return Flow.ON } } }
            if (op("=")) {
                val tos = arrayListOf(left); var r: Ex = left; while (eat("=")) { r = list(); tos += r }; tos.removeAt(tos.lastIndex); end()
                tos.forEach { if (!ok(it)) bad("Only a name can get a value. Put the name on the left of the =.", n) }
                return object : Do(n) { override fun run(w: World): Flow { val v = r.get(w); tos.forEach { put(w, it, v) }; w.line = line
                    val ns = tos.flatMap(::names); w.step(line, if (ns.isEmpty()) "${say(from, from + span(from))} is now ${short(v)}" else ns.joinToString(" and ") { "$it is now ${short(w.look(it))}" }); return Flow.ON } }
            }
            end()
            return object : Do(n) { override fun run(w: World): Flow { val was = w.out.length; left.get(w); w.line = line; val p = w.out.substring(was); w.step(line, if (p.isNotEmpty()) "It prints ${short(p.trimEnd('\n'), false)}" else if (left is Call && left.on != null) "${left.on.let { if (it is Name) it.n else "The value" }} is now ${short(left.on.get(w))}" else "This line is done"); return Flow.ON } }
        }
        /** How many words the left side of a sentence has: up to the first = sign. */
        private fun span(from: Int): Int { var k = from; while (!(ts[k].t == T.OP && ts[k].s.endsWith("=") && ts[k].s !in listOf("==", "<=", ">=", "!="))) k++; return k - from }
        fun If(n: Int): Do {
            val from = i; val c = expr(); val say = say(from, i); val yes = block("if")
            val no: List<Do> = if (word("elif")) { val l = t.line; i++; listOf(If(l)) } else if (word("else")) { i++; block("else") } else emptyList()
            return object : Do(n) { override fun run(w: World): Flow { val b = true_(c.get(w)); w.line = line; w.step(line, "$say is ${if (b) "True" else "False"}"); return w.all(if (b) yes else no) } }
        }
        fun ok(e: Ex): Boolean = e is Name || e is At || e is Group && e.list.all(::ok)
        fun names(e: Ex): List<String> = if (e is Name) listOf(e.n) else if (e is Group) e.list.flatMap(::names) else emptyList()
        fun put(w: World, to: Ex, v: Any?) { when (to) {
            is Name -> w.set(to.n, v)
            is At -> { val k = to.i.get(w); @Suppress("UNCHECKED_CAST") when (val o = to.of.get(w)) { is MutableList<*> -> (o as MutableList<Any?>)[spot(whole(k, "The place"), o.size, "list")] = v; is MutableMap<*, *> -> { (o as MutableMap<Any?, Any?>)[key(k)] = v; if (o.size > BIG) throw big() }; else -> throw Oops("TypeError", if (o is String) "You cannot change one letter of a text. Make a new text." else "You cannot change a part of ${said(o)}.") } }
            is Group -> { val l = items(v).toList(); if (l.size != to.list.size) throw Oops("ValueError", "There are ${to.list.size} names, but ${l.size} ${if (l.size == 1) "value" else "values"}."); to.list.forEachIndexed { i, e -> put(w, e, l[i]) } }
            else -> throw Oops("SyntaxError", "Only a name can get a value.") } }
        fun targets(): Ex { val l = arrayListOf<Ex>(); var many = false; do { l += if (eat("(")) targets().also { need(")", "A bracket has no closing bracket.") } else Name(name()); if (op(",")) many = true } while (eat(",")); return if (many) Group(l, true) else l[0] }

        fun say(from: Int, to: Int): String { val s = StringBuilder(); for (k in from until to) { val a = ts[k]; val x = when (a.t) { T.STR -> repr(a.s); T.FSTR -> "f" + repr(a.s); else -> a.s }; val p = ts.getOrNull(k - 1)
            val tight = k == from || a.s in listOf(")", "]", ",", ".", ":", "}") || p!!.s in listOf("(", "[", ".", "{") || a.s in listOf("(", "[") && a.t == T.OP && (p.t == T.NAME && p.s !in WORDS || p.s in listOf(")", "]")) || p.s == "-" && (k - 2 < from || ts[k - 2].let { it.t == T.OP && it.s !in listOf(")", "]") || it.s in WORDS })
            if (!tight) s.append(' '); s.append(x) }; return s.toString() }

        // Sums, from the weakest sign to the strongest.
        fun list(): Ex { val a = expr(); if (!op(",")) return a; val l = arrayListOf(a); while (eat(",")) { if (t.t == T.LINE || op("=") || op(")")) break; l += expr() }; return Group(l, true) }
        fun expr(): Ex { val a = or(); if (!eat("if")) return a; val c = or(); need("else", "This “if” needs an “else”."); val b = expr(); return Ex { w -> if (true_(c.get(w))) a.get(w) else b.get(w) } }
        fun or(): Ex { var a = and(); while (eat("or")) { val x = a; val b = and(); a = Ex { w -> x.get(w).let { if (true_(it)) it else b.get(w) } } }; return a }
        fun and(): Ex { var a = not(); while (eat("and")) { val x = a; val b = not(); a = Ex { w -> x.get(w).let { if (true_(it)) b.get(w) else it } } }; return a }
        fun not(): Ex { if (!eat("not")) return compare(); val a = not(); return Ex { w -> !true_(a.get(w)) } }
        fun compare(): Ex {
            val first = sum(); val more = ArrayList<Pair<String, Ex>>()
            while (true) { val o = when { t.t == T.OP && t.s in listOf("==", "!=", "<", ">", "<=", ">=") -> t.s; word("in") -> "in"; word("not") && ts[i + 1].s == "in" -> { i++; "not in" }; word("is") -> if (ts[i + 1].s == "not") { i++; "is not" } else "is"; else -> break }; i++; more += o to sum() }
            if (more.isEmpty()) return first
            return Ex { w -> var a = first.get(w); var r = true; for ((o, e) in more) { val b = e.get(w); r = test(o, a, b); if (!r) break; a = b }; r }
        }
        fun sum(): Ex { var a = times(); while (op("+") || op("-")) { val o = ts[i++].s; val x = a; val b = times(); a = Ex { w -> math(o, x.get(w), b.get(w)) } }; return a }
        fun times(): Ex { var a = sign(); while (t.t == T.OP && t.s in listOf("*", "/", "//", "%")) { val o = ts[i++].s; val x = a; val b = sign(); a = Ex { w -> math(o, x.get(w), b.get(w)) } }; return a }
        fun sign(): Ex { if (!op("-") && !op("+")) return power(); val minus = ts[i++].s == "-"; val a = sign(); return Ex { w -> when (val v = num(a.get(w))) { is Long -> if (minus) -v else v; is Double -> if (minus) -v else v; else -> throw Oops("TypeError", "You cannot use - with ${said(a.get(w))}.") } } }
        fun power(): Ex { val a = post(); if (!eat("**")) return a; val b = sign(); return Ex { w -> math("**", a.get(w), b.get(w)) } }
        fun post(): Ex {
            var a = atom()
            while (true) a = when {
                eat("(") -> args(a, null, null)
                eat("[") -> { val from = if (op(":")) null else list(); if (eat("]")) { from ?: bad("Put a place between [ and ]."); At(a, from) } else { need(":", "A [ has no closing ]."); val to = if (op(":") || op("]")) null else expr(); val by = if (eat(":")) (if (op("]")) null else expr()) else null; need("]", "A [ has no closing ]."); val o = a; Ex { w -> cut(o.get(w), from?.get(w), to?.get(w), by?.get(w)) } } }
                eat(".") -> { val m = name(); need("(", "Put ( ) after .$m to use it."); args(null, a, m) }
                else -> return a
            }
        }
        fun args(f: Ex?, on: Ex?, m: String?): Ex {
            val l = ArrayList<Ex>(); val named = LinkedHashMap<String, Ex>(); val n = t.line
            while (!op(")")) {
                if (t.t == T.NAME && ts[i + 1].let { it.t == T.OP && it.s == "=" }) { val k = name(); i++; named[k] = expr() } else { val e = expr(); l += if (word("for")) each(e, ")") else e }
                if (!eat(",") && !op(")")) bad("Put a comma between the values, or close the bracket with ).")
            }; i++
            return Call(f, on, m, l, named, n)
        }
        /** The end of [x for x in list if x > 1]. */
        fun each(e: Ex, close: String): Ex {
            i++; val to = targets(); need("in", "Write “in” after the name."); val l = or(); val c = if (eat("if")) or() else null; if (!op(close)) bad("Python does not understand “${t.s}” here.")
            return Ex { w -> val keep = names(to).associateWith { w.frame.vars[it] to (it in w.frame.vars) }; val out = ArrayList<Any?>(); for (v in items(l.get(w)).toList()) { w.tick(); put(w, to, v); if (c == null || true_(c.get(w))) out += e.get(w) }; keep.forEach { (k, v) -> if (v.second) w.frame.vars[k] = v.first else w.frame.vars.remove(k) }; out }
        }
        fun atom(): Ex {
            val a = ts[i]
            when (a.t) {
                T.NUM -> { i++; val v: Any = if ('.' in a.s || 'e' in a.s || 'E' in a.s) a.s.toDouble() else if (a.s.length > 1 && a.s[0] == '0' && a.s.any { it != '0' }) bad("A number cannot start with 0.") else a.s.toLongOrNull() ?: bad("This number is too big for this page."); return Ex { v } }
                T.STR, T.FSTR -> { val parts = ArrayList<Ex>(); while (t.t == T.STR || t.t == T.FSTR) { val s = t.s; parts += if (t.t == T.STR) Ex { s } else format(s, t.line); i++ }; return if (parts.size == 1) parts[0] else Ex { w -> parts.joinToString("") { str(it.get(w)) } } }
                T.NAME -> { if (a.s == "True" || a.s == "False") { i++; return Ex { a.s == "True" } }; if (a.s == "None") { i++; return Ex { null } }; if (a.s in WORDS) bad("Python does not understand “${a.s}” here."); i++; return Name(a.s) }
                else -> {}
            }
            if (eat("(")) { if (eat(")")) return Group(emptyList(), true); val e = list(); val r = if (word("for")) each(e, ")") else e; need(")", "A ( has no closing )."); return r.let { x -> if (x is Name || x is At || x is Group) x else Ex { w -> x.get(w) } } }
            if (eat("[")) { val l = ArrayList<Ex>(); while (!op("]")) { val e = expr(); if (l.isEmpty() && word("for")) { val r = each(e, "]"); i++; return r }; l += e; if (!eat(",") && !op("]")) bad("Put a comma between the things in the list.") }; i++; return Group(l, false) }
            if (eat("{")) { val l = ArrayList<Pair<Ex, Ex>>(); while (!op("}")) { val k = expr(); need(":", "A dictionary needs key: value."); l += k to expr(); if (!eat(",") && !op("}")) bad("Put a comma between the pairs in the dictionary.") }; i++; return Ex { w -> LinkedHashMap<Any?, Any?>().also { m -> l.forEach { (k, v) -> m[key(k.get(w))] = v.get(w) } } } }
            bad(if (a.t == T.LINE || a.t == T.END) "This line is not complete." else "Python does not understand “${a.s}” here.")
        }
        /** f"{name} is {age:.1f}" */
        fun format(s: String, line: Int): Ex {
            val parts = ArrayList<Ex>(); val lit = StringBuilder(); var k = 0
            fun flush() { if (lit.isNotEmpty()) { val x = lit.toString(); parts += Ex { x }; lit.clear() } }
            while (k < s.length) { val c = s[k]
                if (c == '{' && s.getOrNull(k + 1) == '{' || c == '}' && s.getOrNull(k + 1) == '}') { lit.append(c); k += 2 }
                else if (c == '{') {
                    var d = 0; var q = ' '; var e = k + 1; var colon = -1
                    while (e < s.length) { val x = s[e]; if (q != ' ') { if (x == q) q = ' ' } else when (x) { '\'', '"' -> q = x; '(', '[', '{' -> d++; ')', ']' -> d--; '}' -> if (d == 0) break else d--; ':' -> if (d == 0 && colon < 0) colon = e }; e++ }
                    if (e >= s.length) bad("A { in the text has no closing }.", line)
                    val p = Parser(tokens(s.substring(k + 1, if (colon > 0) colon else e).trim()).map { Tok(it.t, it.s, line) }); if (p.t.t == T.END) bad("Put a name between { and }.", line); val x = p.list(); if (p.t.t != T.LINE) bad("Python does not understand “${p.t.s}” here.", line)
                    val spec = if (colon > 0) s.substring(colon + 1, e) else ""; flush(); parts += if (spec.isEmpty()) x else Ex { w -> shape(x.get(w), spec) }; k = e + 1
                } else if (c == '}') bad("A } in the text has no opening {.", line) else { lit.append(c); k++ } }
            flush(); return Ex { w -> parts.joinToString("") { str(it.get(w)) } }
        }
    }
    private fun shape(v: Any?, spec: String): String {
        val m = Regex("([<>^]?)(0?)(\\d*)(,?)(?:\\.(\\d+))?([fds%]?)").matchEntire(spec) ?: throw Oops("ValueError", "This page does not know “:$spec”.")
        val (side, zero, wide, comma, dots, kind) = m.destructured; val n = num(v)
        if (kind == "d" && n !is Long || kind in listOf("f", "%") && n == null || kind == "s" && v !is String) throw Oops("ValueError", "“:$spec” does not work with ${said(v)}.")
        var s = if (kind == "f" || kind == "%") BigDecimal(n!!.toDouble() * if (kind == "%") 100 else 1).setScale(if (dots.isEmpty()) 6 else dots.toInt(), RoundingMode.HALF_EVEN).toPlainString() + (if (kind == "%") "%" else "") else if (dots.isNotEmpty() && v is String) v.take(dots.toInt()) else if (dots.isNotEmpty()) throw Oops("ValueError", "Put an f after the number: “:.${dots}f”.") else str(v)
        if (comma.isNotEmpty() && n != null) { val neg = s.startsWith("-"); val whole = s.trimStart('-').substringBefore('.'); s = (if (neg) "-" else "") + whole.reversed().chunked(3).joinToString(",").reversed() + s.trimStart('-').drop(whole.length) }
        val w = wide.toIntOrNull() ?: 0; if (w > 200) throw big(); val gap = w - s.length; if (gap <= 0) return s
        if (zero.isNotEmpty() && n != null) return if (s.startsWith("-")) "-" + "0".repeat(gap) + s.drop(1) else "0".repeat(gap) + s
        return when (side.ifEmpty { if (n != null) ">" else "<" }) { ">" -> " ".repeat(gap) + s; "^" -> " ".repeat(gap / 2) + s + " ".repeat(gap - gap / 2); else -> s + " ".repeat(gap) }
    }
    private fun test(o: String, a: Any?, b: Any?): Boolean = when (o) {
        "==" -> same(a, b); "!=" -> !same(a, b); "<" -> order(a, b, o) < 0; ">" -> order(a, b, o) > 0; "<=" -> order(a, b, o) <= 0; ">=" -> order(a, b, o) >= 0
        "in" -> when (b) { is String -> if (a is String) a in b else throw Oops("TypeError", "Only text can be in a text."); is Map<*, *> -> b.containsKey(key(a)); else -> items(b).any { same(it, a) } }
        "not in" -> !test("in", a, b)
        "is" -> if (a is MutableList<*> || a is Map<*, *>) a === b else type(a) == type(b) && same(a, b); else -> !test("is", a, b)
    }

    private class Call(val f: Ex?, val on: Ex?, val m: String?, val args: List<Ex>, val named: Map<String, Ex>, val line: Int) : Ex {
        override fun get(w: World): Any? {
            if (on != null) { val o = on.get(w); val a = args.map { it.get(w) }; val n = named.mapValues { it.value.get(w) }; w.line = line; return method(w, o, m!!, a, n) }
            val g = f!!.get(w); val a = args.map { it.get(w) }; val n = named.mapValues { it.value.get(w) }; w.line = line
            if (g is Kind) return w.builtin.getValue(g.name).call(a, n)
            return (g as? Fn ?: throw Oops("TypeError", "You cannot use ( ) with ${said(g)}.${if (f is Name) " The name ${f.n} is not a function." else ""}")).call(a, n)
        }
    }
    fun short(v: Any?, quoted: Boolean = true): String = (if (!quoted && v is String) v.take(200) else StringBuilder().also { write(v, it, 80) }.toString()).replace("\n", " ⏎ ").let { if (it.length > 60) it.take(57) + "…" else it }

    private fun sorted(w: World, l: List<Any?>, n: Map<String, Any?>): MutableList<Any?> { take(l.size); val k = n["key"]; val pairs = l.map { (if (k == null) it else w.call(k, listOf(it))) to it }
        val s = pairs.sortedWith { a, b -> order(a.first, b.first, "<") }; return (if (true_(n["reverse"])) pairs.sortedWith { a, b -> order(b.first, a.first, "<") } else s).map { it.second }.toMutableList() }
    @Suppress("UNCHECKED_CAST")
    private fun method(w: World, o: Any?, m: String, a: List<Any?>, n: Map<String, Any?>): Any? {
        fun few(from: Int, to: Int = from) { if (a.size !in from..to) throw Oops("TypeError", ".$m() needs ${if (from == to) from else "$from to $to"} ${if (to == 1) "value" else "values"} in the brackets, not ${a.size}.") }
        fun text(i: Int) = a[i] as? String ?: throw Oops("TypeError", ".$m() needs text, not ${said(a[i])}.")
        if (o is String) when (m) {
            "upper" -> { few(0); return o.uppercase() }; "lower" -> { few(0); return o.lowercase() }; "title" -> { few(0); return Regex("\\p{L}+").replace(o) { it.value.lowercase().replaceFirstChar { c -> c.uppercase() } } }
            "capitalize" -> { few(0); return o.lowercase().replaceFirstChar { it.uppercase() } }; "strip" -> { few(0, 1); return if (a.isEmpty()) o.trim() else text(0).let { s -> o.trim { it in s } } }
            "replace" -> { few(2); return if (text(0).isEmpty()) throw Oops("ValueError", "Say which text to replace.") else { take(minOf(o.length.toLong() * maxOf(1, text(1).length), BIG + 1L).toInt()); o.replace(text(0), text(1)) } }
            "split" -> { few(0, 1); return (if (a.isEmpty()) o.trim().split(Regex("\\s+")).filter { it.isNotEmpty() } else if (text(0).isEmpty()) throw Oops("ValueError", "The text to split at is empty.") else o.split(text(0))).toMutableList() }
            "join" -> { few(1); take(minOf(items(a[0]).sumOf { ((it as? String)?.length ?: 0) + o.length.toLong() }, BIG + 1L).toInt()); return items(a[0]).joinToString(o) { it as? String ?: throw Oops("TypeError", ".join() needs a list with text only. It found ${said(it)}.") } }
            "count" -> { few(1); return if (text(0).isEmpty()) o.length + 1L else o.windowed(text(0).length).let { _ -> var c = 0L; var i = o.indexOf(text(0)); while (i >= 0) { c++; i = o.indexOf(text(0), i + text(0).length) }; c } }
            "find" -> { few(1); return o.indexOf(text(0)).toLong() }; "index" -> { few(1); return o.indexOf(text(0)).toLong().also { if (it < 0) throw Oops("ValueError", "${repr(a[0])} is not in the text.") } }
            "startswith" -> { few(1); return o.startsWith(text(0)) }; "endswith" -> { few(1); return o.endsWith(text(0)) }
            "isdigit" -> { few(0); return o.isNotEmpty() && o.all { it.isDigit() } }; "isalpha" -> { few(0); return o.isNotEmpty() && o.all { it.isLetter() } }; "isupper" -> { few(0); return o.any { it.isLetter() } && o == o.uppercase() }; "islower" -> { few(0); return o.any { it.isLetter() } && o == o.lowercase() }
        }
        if (o is MutableList<*>) { o as MutableList<Any?>; when (m) {
            "append" -> { few(1); if (o.size >= BIG) throw big(); o.add(a[0]); return null }; "extend" -> { few(1); o.addAll(items(a[0]).toList()); if (o.size > BIG) throw big(); return null }
            "insert" -> { few(2); if (o.size >= BIG) throw big(); val i = whole(a[0], "The place"); o.add((if (i < 0) i + o.size else i).coerceIn(0, o.size.toLong()).toInt(), a[1]); return null }
            "pop" -> { few(0, 1); return o.removeAt(spot(if (a.isEmpty()) -1 else whole(a[0], "The place"), o.size, "list")) }
            "remove" -> { few(1); val i = o.indexOfFirst { same(it, a[0]) }; if (i < 0) throw Oops("ValueError", "${repr(a[0])} is not in the list."); o.removeAt(i); return null }
            "index" -> { few(1); val i = o.indexOfFirst { same(it, a[0]) }; if (i < 0) throw Oops("ValueError", "${repr(a[0])} is not in the list."); return i.toLong() }
            "count" -> { few(1); return o.count { same(it, a[0]) }.toLong() }; "reverse" -> { few(0); o.reverse(); return null }; "clear" -> { few(0); o.clear(); return null }; "copy" -> { few(0); take(o.size); return o.toMutableList() }
            "sort" -> { few(0); val s = sorted(w, o.toList(), n); o.clear(); o.addAll(s); return null }
        } }
        if (o is Tup) when (m) { "count" -> { few(1); return o.items.count { same(it, a[0]) }.toLong() }; "index" -> { few(1); return o.items.indexOfFirst { same(it, a[0]) }.toLong().also { if (it < 0) throw Oops("ValueError", "${repr(a[0])} is not in the tuple.") } } }
        if (o is MutableMap<*, *>) { o as MutableMap<Any?, Any?>; when (m) {
            "keys" -> { few(0); return View("dict_keys", o.keys.toList()) }; "values" -> { few(0); return View("dict_values", o.values.toList()) }; "items" -> { few(0); return View("dict_items", o.entries.map { Tup(listOf(it.key, it.value)) }) }
            "get" -> { few(1, 2); return if (o.containsKey(key(a[0]))) o[key(a[0])] else a.getOrNull(1) }; "clear" -> { few(0); o.clear(); return null }; "copy" -> { few(0); take(o.size); return LinkedHashMap(o) }
            "pop" -> { few(1, 2); val k = key(a[0]); if (!o.containsKey(k)) { if (a.size == 2) return a[1]; throw Oops("KeyError", "The dictionary has no key ${repr(a[0])}.") }; return o.remove(k) }
            "update" -> { few(1); o.putAll(a[0] as? Map<Any?, Any?> ?: throw Oops("TypeError", ".update() needs a dictionary.")); return null }
        } }
        throw Oops("AttributeError", "${said(o).replaceFirstChar { it.uppercase() }} has no .$m() on this page.")
    }

    private class World {
        val out = StringBuilder(); val steps = ArrayList<Step>(); var line = 0; var back: Any? = null; var ticks = 0
        val base = Frame("", LinkedHashMap()); var frame = base; var deep = 0
        fun tick() { if (++ticks > TURNS) throw Oops("Stopped", "The program did not stop after 100,000 steps. Look for a loop that never ends.") }
        fun step(line: Int, note: String) {
            tick(); if (steps.size < STEPS) steps += Step(line, note, frame.vars.filter { it.value !is Fn }.map { it.key to short(it.value) }, out.length, frame.name)
        }
        fun look(n: String): Any? { if (n in frame.vars && n !in frame.global) return frame.vars[n]; if (n in base.vars) return base.vars[n]; if (n in KINDS) return Kind(n); return builtin[n] ?: throw unknown(n) }
        private fun unknown(n: String): Oops { val all = frame.vars.keys + base.vars.keys + builtin.keys; val near = all.firstOrNull { it.equals(n, true) } ?: all.filter { n.length > 3 && abs(it.length - n.length) <= 1 }.firstOrNull { near(it, n) }; return Oops("NameError", "Python does not know the name $n." + if (near != null) " Do you mean $near?" else " Give it a value first, or put quotes around a text.") }
        private fun near(a: String, b: String): Boolean { var i = 0; while (i < a.length && i < b.length && a[i] == b[i]) i++; val x = a.drop(i); val y = b.drop(i); return x.drop(1) == y.drop(1) || x.drop(1) == y || x == y.drop(1) || x.length > 1 && y.length > 1 && x[0] == y[1] && x[1] == y[0] && x.drop(2) == y.drop(2) }
        fun set(n: String, v: Any?) { if (n in frame.global) base.vars[n] = v else frame.vars[n] = v }
        fun all(l: List<Do>): Flow { for (d in l) { line = d.line; val f = d.run(this); if (f != Flow.ON) return f }; return Flow.ON }
        fun call(f: Any?, a: List<Any?>): Any? = when (f) { is Kind -> builtin.getValue(f.name).call(a, emptyMap()); is Fn -> f.call(a, emptyMap()); else -> throw Oops("TypeError", "You cannot use ( ) with ${said(f)}.") }
        fun function(name: String, ps: List<String>, has: List<Boolean>, d: List<Any?>, body: List<Do>, at: Int): Fn = Fn(name) { a, n ->
            if (a.size > ps.size) throw Oops("TypeError", "$name() takes ${ps.size} ${if (ps.size == 1) "value" else "values"}, but you gave ${a.size}.")
            n.keys.firstOrNull { it !in ps }?.let { throw Oops("TypeError", "$name() has no $it.") }
            val v = LinkedHashMap<String, Any?>(); ps.forEachIndexed { i, p -> v[p] = if (i < a.size) a[i] else if (p in n) n[p] else if (has[i]) d[i] else throw Oops("TypeError", "$name() needs a value for $p.") }
            if (++deep > DEEP) throw Oops("RecursionError", "$name() uses itself too many times. It never stops.")
            val was = frame; val from = line; frame = Frame(name, v); back = null
            step(at, "$name() starts" + if (v.isEmpty()) "" else " with " + v.entries.joinToString(" and ") { "${it.key} = ${short(it.value)}" })
            val f = all(body); val r = if (f == Flow.BACK) back else null; frame = was; line = from; deep--; r
        }
        val builtin: Map<String, Fn> by lazy { listOf<Pair<String, (List<Any?>, Map<String, Any?>) -> Any?>>(
            "print" to { a, n -> out.append(a.joinToString(n["sep"] as? String ?: " ") { str(it) }).append(n["end"] as? String ?: "\n"); if (out.length > BIG) throw big(); null },
            "len" to { a, _ -> one("len", a).let { when (it) { is String -> it.length.toLong(); is Rng -> it.size; is Map<*, *> -> it.size.toLong(); is MutableList<*>, is Tup, is View -> items(it).size.toLong(); else -> throw Oops("TypeError", "${said(it).replaceFirstChar { c -> c.uppercase() }} has no length.") } } },
            "range" to { a, _ -> val v = a.map { whole(it, "range()") }; when (v.size) { 1 -> Rng(0, v[0], 1); 2 -> Rng(v[0], v[1], 1); 3 -> if (v[2] == 0L) throw Oops("ValueError", "The step of range() cannot be zero.") else Rng(v[0], v[1], v[2]); else -> throw Oops("TypeError", "range() needs 1 to 3 numbers.") } },
            "str" to { a, _ -> if (a.isEmpty()) "" else str(a[0]) }, "bool" to { a, _ -> a.isNotEmpty() && true_(a[0]) },
            "int" to { a, _ -> when (val v = if (a.isEmpty()) 0L else one("int", a)) { is String -> v.trim().replace("_", "").toLongOrNull() ?: throw Oops("ValueError", "int() cannot read ${repr(v)} as a whole number."); is Double -> if (abs(v) < 9e18) v.toLong() else throw Oops("OverflowError", "This number is too big for this page."); else -> whole(v, "The value") } },
            "float" to { a, _ -> when (val v = if (a.isEmpty()) 0L else one("float", a)) { is String -> v.trim().toDoubleOrNull() ?: throw Oops("ValueError", "float() cannot read ${repr(v)} as a number."); else -> num(v)?.toDouble() ?: throw Oops("TypeError", "float() cannot use ${said(v)}.") } },
            "abs" to { a, _ -> when (val v = num(one("abs", a))) { is Long -> abs(v); is Double -> abs(v); else -> throw Oops("TypeError", "abs() needs a number.") } },
            "min" to { a, n -> best("min", a, n, -1) }, "max" to { a, n -> best("max", a, n, 1) },
            "sum" to { a, _ -> items(a.getOrNull(0)).fold(a.getOrNull(1) ?: 0L) { x: Any?, y -> math("+", x, y) } },
            "sorted" to { a, n -> sorted(this, items(one("sorted", a)).toList(), n) }, "reversed" to { a, _ -> View("reversed", items(one("reversed", a)).reversed()) },
            "list" to { a, _ -> if (a.isEmpty()) ArrayList<Any?>() else items(one("list", a)).let { take(it.size); it.toMutableList() } }, "tuple" to { a, _ -> Tup(if (a.isEmpty()) emptyList() else items(a[0]).toList()) },
            "dict" to { a, n -> LinkedHashMap<Any?, Any?>().also { m -> if (a.isNotEmpty()) (a[0] as? Map<*, *>)?.let { m.putAll(it) } ?: items(a[0]).forEach { p -> items(p).let { m[key(it[0])] = it[1] } }; m.putAll(n) } },
            "round" to { a, _ -> val v = num(a.getOrNull(0)) ?: throw Oops("TypeError", "round() needs a number."); val d = a.getOrNull(1); if (d == null) (if (v is Long) v else Math.rint(v.toDouble()).toLong()) else if (v is Long) v else BigDecimal(v.toDouble()).setScale(whole(d, "The number of digits").coerceIn(-300, 300).toInt(), RoundingMode.HALF_EVEN).toDouble() },
            "enumerate" to { a, n -> val s = whole(a.getOrNull(1) ?: n["start"] ?: 0L, "The start"); View("enumerate", items(a.getOrNull(0)).mapIndexed { i, v -> Tup(listOf(s + i, v)) }) },
            "zip" to { a, _ -> val l = a.map(::items); View("zip", List(l.minOfOrNull { it.size } ?: 0) { i -> Tup(l.map { it[i] }) }) },
            "any" to { a, _ -> items(one("any", a)).any(::true_) }, "all" to { a, _ -> items(one("all", a)).all(::true_) },
            "ord" to { a, _ -> (one("ord", a) as? String)?.singleOrNull()?.code?.toLong() ?: throw Oops("TypeError", "ord() needs one letter.") }, "chr" to { a, _ -> whole(one("chr", a), "The number").let { if (it in 0..0xFFFF) it.toInt().toChar().toString() else throw Oops("ValueError", "There is no letter with this number.") } },
            "type" to { a, _ -> Kind(type(one("type", a))) }, "input" to { _, _ -> throw Oops("Not here", "This page has no input(). Give the name a value with =.") },
        ).associate { (k, f) -> k to Fn(k, f) } }
        private fun one(n: String, a: List<Any?>): Any? { if (a.size != 1) throw Oops("TypeError", "$n() needs one value, not ${a.size}."); return a[0] }
        private fun best(n: String, a: List<Any?>, o: Map<String, Any?>, s: Int): Any? {
            val l = if (a.size == 1) items(a[0]) else a; if (l.isEmpty()) throw Oops("ValueError", "$n() got an empty list.")
            val k = o["key"]; val v = { x: Any? -> if (k == null) x else call(k, listOf(x)) }; val sign = if (s > 0) ">" else "<"
            var b = l[0]
            for (x in l.drop(1)) { val d = order(v(x), v(b), sign); if (d * s > 0) b = x }
            return b
        }
    }
    private val KINDS = setOf("int", "str", "float", "bool", "list", "tuple", "dict")

    /** Runs a program. It never throws: an error is in the answer. */
    fun run(code: String): Run {
        val w = World(); used.set(LongArray(1))
        val e = try { val p = Parser(tokens(code)).program(); w.all(p); null }
        catch (o: Oops) { if (o.line == 0) o.line = w.line; o }
        catch (_: StackOverflowError) { Oops("RecursionError", "The program goes too deep.", w.line) }
        used.remove(); return Run(w.out.toString(), w.steps, e)
    }

    // ------------------------------------------------------------------ colours of the code

    enum class Paint { PLAIN, WORD, TEXT, NUMBER, CALL, NOTE }
    private val PIECES = Regex("(#.*)|([fF]?\"(?:\\\\.|[^\"\\\\])*\"?|[fF]?'(?:\\\\.|[^'\\\\])*'?)|(\\b\\d[\\d._]*)|([\\p{L}_][\\p{L}\\d_]*)")
    /** The parts of one line that have a colour of their own. */
    fun paint(line: String): List<Triple<Int, Int, Paint>> = PIECES.findAll(line).mapNotNull { m ->
        val p = when { m.groups[1] != null -> Paint.NOTE; m.groups[2] != null -> Paint.TEXT; m.groups[3] != null -> Paint.NUMBER; m.value in WORDS -> Paint.WORD; line.getOrNull(m.range.last + 1) == '(' -> Paint.CALL; else -> null }
        p?.let { Triple(m.range.first, m.range.last + 1, it) } }.toList()
}
