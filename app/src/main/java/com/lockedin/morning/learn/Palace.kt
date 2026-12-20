package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject

/**
 * Memory palace: you put each item at a place on a walk through a house, and picture something silly there.
 * Stored as JSON in Settings: [{"id": 1, "n": name, "i": [{"t": item, "p": picture note}], "b": best, "bb": best backwards}].
 * A best of -1 means "not walked yet".
 */
object Palace {
    const val MAX_PALACES = 20
    const val MAX_ITEMS = 12
    const val MAX_NAME = 40
    const val MAX_ITEM = 60
    const val MAX_NOTE = 120

    /** The stops of the walk, in this order. [picture] has a %s for the item. */
    enum class Place(val label: String, private val picture: String) {
        Door("Front door", "%s is stuck in the door and knocks very hard."),
        Hook("Coat hook", "%s hangs on the hook and wears your coat."),
        Sofa("Sofa", "%s jumps on the sofa until the springs fly out."),
        Tv("TV", "%s is on every channel and sings loudly."),
        Window("Window", "%s crashes in through the window."),
        Table("Table", "%s dances on the table in big boots."),
        Fridge("Fridge", "You open the fridge and a giant %s falls on you."),
        Stove("Stove", "%s boils over in the pot and covers the floor."),
        Stairs("Stairs", "%s bounces down the stairs, step by step."),
        Bath("Bathtub", "%s splashes in a bath full of bubbles."),
        Bed("Bed", "%s snores in your bed with your pillow."),
        Desk("Desk", "%s does your homework and gets it all wrong."),
        ;
        fun prompt(item: String) = picture.format(item.trim().ifEmpty { "your item" }).replaceFirstChar { it.uppercase() }
    }

    data class Item(val text: String, val note: String = "")
    data class House(val id: Long, val name: String, val items: List<Item>, val best: Int = -1, val bestBack: Int = -1)

    fun all(json: String): List<House> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val arr = o.optJSONArray("i") ?: JSONArray()
            val items = clean((0 until arr.length()).mapNotNull { k -> arr.optJSONObject(k)?.let { Item(it.optString("t", ""), it.optString("p", "")) } })
            if (items.isEmpty()) return@mapNotNull null
            House(id, o.optString("n", "").trim().take(MAX_NAME).ifEmpty { "My palace" }, items, o.optInt("b", -1), o.optInt("bb", -1))
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    private fun write(list: List<House>): String = JSONArray().also { a ->
        list.forEach { h ->
            val items = JSONArray()
            h.items.forEach { items.put(JSONObject().put("t", it.text).put("p", it.note)) }
            a.put(JSONObject().put("id", h.id).put("n", h.name).put("i", items).put("b", h.best).put("bb", h.bestBack))
        }
    }.toString()

    /** Trims the text and drops empty items. */
    fun clean(items: List<Item>): List<Item> =
        items.map { Item(it.text.trim().take(MAX_ITEM), it.note.trim().take(MAX_NOTE)) }.filter { it.text.isNotEmpty() }.take(MAX_ITEMS)

    fun byId(json: String, id: Long): House? = all(json).firstOrNull { it.id == id }

    fun full(json: String) = all(json).size >= MAX_PALACES

    /**
     * Saves a new palace (id 0) or changes one. Gives the new JSON and the id, or id 0 when nothing was saved.
     * New item words start the best scores again, because it is a different list.
     */
    fun save(json: String, id: Long, name: String, items: List<Item>): kotlin.Pair<String, Long> {
        val list = all(json)
        val kept = clean(items)
        val old = list.firstOrNull { it.id == id }
        if (kept.isEmpty() || (old == null && list.size >= MAX_PALACES)) return json to 0L
        val n = name.trim().take(MAX_NAME).ifEmpty { "My palace" }
        val newId = old?.id ?: ((list.maxOfOrNull { it.id } ?: 0L) + 1L)
        val same = old != null && old.items.map { it.text } == kept.map { it.text }
        val house = House(newId, n, kept, if (same) old!!.best else -1, if (same) old!!.bestBack else -1)
        val next = if (old != null) list.map { if (it.id == newId) house else it } else list + house
        return write(next) to newId
    }

    fun remove(json: String, id: Long): String = write(all(json).filterNot { it.id == id })

    /** Keeps the best number of right answers for this direction. */
    fun record(json: String, id: Long, backwards: Boolean, right: Int): String = write(all(json).map {
        if (it.id != id) it
        else if (backwards) it.copy(bestBack = maxOf(it.bestBack, right.coerceIn(0, it.items.size)))
        else it.copy(best = maxOf(it.best, right.coerceIn(0, it.items.size)))
    })

    /** The stops in the order of the walk. */
    fun order(size: Int, backwards: Boolean): List<Int> = (0 until size.coerceIn(0, MAX_ITEMS)).toList().let { if (backwards) it.reversed() else it }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<House> = all(s.palaces)
    fun byId(id: Long): House? = byId(s.palaces, id)
    @Synchronized fun save(id: Long, name: String, items: List<Item>): Long { val (json, newId) = save(s.palaces, id, name, items); s.palaces = json; return newId }
    @Synchronized fun remove(id: Long) { s.palaces = remove(s.palaces, id) }
    @Synchronized fun record(id: Long, backwards: Boolean, right: Int) { s.palaces = record(s.palaces, id, backwards, right) }
}
