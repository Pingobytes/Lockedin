package com.lockedin.morning.learn

import android.content.Context

/** Sleep stories: calm stories without a surprise, for the end of the day. The texts are in assets/stories. */
object Stories {
    val IDS = listOf("train", "lighthouse", "greenhouse", "boat", "bakery", "snow")
    /** The people of the human voice who fit a story best: Daniel, Emily, Sam, James, Sarah. */
    val READERS = listOf(9, 4, 8, 6, 0)
    /** How long the sound goes on after the story, in minutes. */
    val AFTER = listOf(0, 10, 30)
    /** A calm voice is slower than a normal one (1.05). */
    const val PACE = 0.88f

    class Story(val id: String, val title: String, val about: String, val parts: List<String>) { val words get() = parts.sumOf { p -> p.split(' ').size } }

    /** The first line is the title, the second one says what it is about, then a part on each line. */
    fun parse(id: String, text: String): Story = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.let { Story(id, it[0], it[1], it.drop(2)) }
    private val seen = HashMap<String, Story>()
    fun get(ctx: Context, id: String): Story? = if (id !in IDS) null else synchronized(seen) { seen.getOrPut(id) { parse(id, ctx.assets.open("stories/$id.txt").bufferedReader().use { it.readText() }) } }

    /** One or two sentences, then a rest. After each part the rest is longer, and near the end all of them get longer. */
    fun lines(s: Story): List<Cast.Say> = listOf(Cast.Say(0, s.title + ".", 2200, s.title)) + s.parts.flatMapIndexed { i, p ->
        val slow = 1f + 0.8f * i / s.parts.size
        val l = pairs(p); l.mapIndexed { k, t -> Cast.Say(0, t, ((if (k == l.lastIndex) 2600 else 1100) * slow).toInt()) }
    }
    private fun pairs(p: String): List<String> {
        val out = mutableListOf<String>()
        for (s in p.split(Regex("(?<=[.!?])\\s+"))) if (out.isNotEmpty() && out.last().length + s.length < 90) out[out.lastIndex] = out.last() + " " + s else out += s
        return out
    }
    /** The length in minutes, before the sound is there. Measured: the voice needs 336 ms for a word at [PACE], and the rests come on top. */
    fun minutes(s: Story) = Cast.minutes(s.words * 336 + lines(s).sumOf { it.rest })
}
