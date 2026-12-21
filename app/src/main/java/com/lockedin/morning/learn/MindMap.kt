package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/** Mind maps. The centre is the title and has id 0. A node with parent 0 is a main branch. All of this is pure. */
object MindMap {
    const val MAX_MAPS = 30
    const val MAX_NODES = 60
    const val MAX_TEXT = 60
    const val COLOURS = 6

    data class Node(val id: Int, val parent: Int, val text: String, val colour: Int = 0, val dx: Float = 0f, val dy: Float = 0f)
    data class Map(val id: Long, val title: String, val nodes: List<Node> = emptyList()) {
        fun node(id: Int) = nodes.firstOrNull { it.id == id }
        fun children(id: Int) = nodes.filter { it.parent == id }
        fun text(id: Int) = if (id == 0) title else node(id)?.text.orEmpty()
        /** The main branch that [id] belongs to. */
        fun main(id: Int): Node? {
            var n = node(id)
            while (n != null && n.parent != 0) n = node(n.parent)
            return n
        }
        /** [id] and all below it. */
        fun branch(id: Int): Set<Int> = buildSet { add(id); children(id).forEach { addAll(branch(it.id)) } }
    }

    data class Pt(val x: Float, val y: Float)
    data class Dim(val w: Float, val h: Float)

    private fun clean(s: String) = s.replace(Regex("\\s+"), " ").trim().take(MAX_TEXT)

    fun add(m: Map, parent: Int, text: String): Map {
        val t = clean(text)
        if (t.isEmpty() || m.nodes.size >= MAX_NODES || (parent != 0 && m.node(parent) == null)) return m
        val colour = if (parent == 0) m.children(0).size % COLOURS else m.main(parent)?.colour ?: 0
        return m.copy(nodes = m.nodes + Node((m.nodes.maxOfOrNull { it.id } ?: 0) + 1, parent, t, colour))
    }

    fun rename(m: Map, id: Int, text: String): Map {
        val t = clean(text)
        return when {
            t.isEmpty() -> m
            id == 0 -> m.copy(title = t)
            else -> m.copy(nodes = m.nodes.map { if (it.id == id) it.copy(text = t) else it })
        }
    }

    fun delete(m: Map, id: Int): Map = if (id == 0) m else m.branch(id).let { gone -> m.copy(nodes = m.nodes.filterNot { it.id in gone }) }

    fun move(m: Map, id: Int, dx: Float, dy: Float): Map = m.copy(nodes = m.nodes.map { if (it.id == id) it.copy(dx = it.dx + dx, dy = it.dy + dy) else it })

    /** Changes the colour of a main branch and all below it. */
    fun recolour(m: Map, id: Int): Map {
        val main = m.main(id) ?: return m
        val c = (main.colour + 1) % COLOURS
        val all = m.branch(main.id)
        return m.copy(nodes = m.nodes.map { if (it.id in all) it.copy(colour = c) else it })
    }

    private fun leaves(m: Map, id: Int): Int = m.children(id).let { c -> if (c.isEmpty()) 1 else c.sumOf { leaves(m, it.id) } }

    /** The main branches on the right and on the left, balanced by their leaves. */
    fun sides(m: Map): kotlin.Pair<List<Node>, List<Node>> {
        val right = mutableListOf<Node>()
        val left = mutableListOf<Node>()
        var r = 0
        var l = 0
        m.children(0).forEach { n ->
            val k = leaves(m, n.id)
            if (r <= l) { right.add(n); r += k } else { left.add(n); l += k }
        }
        return right to left
    }

    /**
     * The middle of each node box. Each branch gets its own strip of height, so boxes cannot overlap.
     * Then your own moves are added (times [unit]); a moved node takes its branch along.
     */
    fun layout(m: Map, sizes: kotlin.collections.Map<Int, Dim>, gapX: Float, gapY: Float, unit: Float = 1f): kotlin.collections.Map<Int, Pt> {
        fun size(id: Int) = sizes[id] ?: Dim(1f, 1f)
        val heights = HashMap<Int, Float>()
        fun height(id: Int): Float = heights.getOrPut(id) {
            val c = m.children(id)
            maxOf(size(id).h, c.sumOf { height(it.id).toDouble() }.toFloat() + gapY * maxOf(0, c.size - 1))
        }
        val out = HashMap<Int, Pt>()
        out[0] = Pt(0f, 0f)
        fun stack(list: List<Node>, side: Int, edge: Float, top: Float, mx: Float, my: Float) {
            var y = top
            list.forEach { n ->
                val h = height(n.id)
                val s = size(n.id)
                val x = edge + side * (gapX + s.w / 2)
                val ox = mx + n.dx * unit
                val oy = my + n.dy * unit
                out[n.id] = Pt(x + ox, y + h / 2 + oy)
                val c = m.children(n.id)
                val below = c.sumOf { height(it.id).toDouble() }.toFloat() + gapY * maxOf(0, c.size - 1)
                stack(c, side, x + side * s.w / 2, y + (h - below) / 2, ox, oy)
                y += h + gapY
            }
        }
        val (right, left) = sides(m)
        listOf(right to 1, left to -1).forEach { (list, side) ->
            val total = list.sumOf { height(it.id).toDouble() }.toFloat() + gapY * maxOf(0, list.size - 1)
            stack(list, side, side * size(0).w / 2, -total / 2, 0f, 0f)
        }
        return out
    }

    /** One card for each node that has children: front to back. */
    fun cards(m: Map): List<kotlin.Pair<String, String>> = (listOf(0) + m.nodes.map { it.id }).mapNotNull { id ->
        val c = m.children(id)
        if (c.isEmpty()) return@mapNotNull null
        val front = if (id == 0) "What belongs to ${m.title}?" else "${m.title}: name the parts of ${m.text(id)}"
        front to c.joinToString("\n") { it.text }
    }

    fun outline(m: Map): String = buildString {
        append(m.title)
        fun walk(id: Int, depth: Int): Unit = m.children(id).forEach { append('\n').append("  ".repeat(depth)).append("- ").append(it.text); walk(it.id, depth + 1) }
        walk(0, 0)
    }

    fun all(json: String): List<Map> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val arr = o.optJSONArray("n") ?: JSONArray()
            val known = hashSetOf(0)
            val nodes = mutableListOf<Node>()
            // A parent is always written before its children, so a loop or a lost node is left out.
            for (k in 0 until arr.length()) {
                val n = arr.optJSONObject(k) ?: continue
                val node = Node(n.optInt("i", 0), n.optInt("p", -1), clean(n.optString("t", "")), n.optInt("c", 0).coerceIn(0, COLOURS - 1),
                    n.optDouble("x", 0.0).toFloat(), n.optDouble("y", 0.0).toFloat())
                if (nodes.size < MAX_NODES && node.id > 0 && node.text.isNotEmpty() && node.parent in known && known.add(node.id)) nodes.add(node)
            }
            Map(id, clean(o.optString("t", "")).ifEmpty { "My map" }, nodes)
        }.distinctBy { it.id }.take(MAX_MAPS)
    }.getOrDefault(emptyList())

    fun write(list: List<Map>): String = JSONArray().also { a ->
        list.forEach { m ->
            val nodes = JSONArray()
            m.nodes.forEach { nodes.put(JSONObject().put("i", it.id).put("p", it.parent).put("t", it.text).put("c", it.colour).put("x", it.dx.toDouble()).put("y", it.dy.toDouble())) }
            a.put(JSONObject().put("id", m.id).put("t", m.title).put("n", nodes))
        }
    }.toString()

    /** Adds an empty map. Gives the new JSON and its id, or id 0 when there is no room or no title. */
    fun create(json: String, title: String): kotlin.Pair<String, Long> {
        val list = all(json)
        val t = clean(title)
        if (t.isEmpty() || list.size >= MAX_MAPS) return json to 0L
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        return write(list + Map(id, t)) to id
    }

    fun put(json: String, m: Map): String = write(all(json).map { if (it.id == m.id) m else it })

    fun remove(json: String, id: Long): String = write(all(json).filterNot { it.id == id })
}
