package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import kotlin.random.Random

/**
 * Mnemonic maker: a sentence whose words start with the first letters of your list.
 * All words come from a word bank in the app. No network and no AI.
 * Favourites are stored as JSON in Settings: [{"id": 1, "i": [items], "s": sentence}].
 */
object Mnemonic {
    const val MAX_ITEMS = 12
    const val MAX_ITEM = 60
    const val MAX_SENTENCE = 200
    const val MAX_SAVED = 50

    /** One line of the list and the letter that stands for it. */
    data class Line(val text: String, val letter: Char)

    /** The first letter A to Z. Accents are removed. Null when the line has no such letter. */
    fun letterOf(text: String): Char? =
        Normalizer.normalize(text, Normalizer.Form.NFD).firstOrNull { it in 'a'..'z' || it in 'A'..'Z' }?.uppercaseChar()

    /** One item for each line. Lines with no letter A to Z are left out. */
    fun parse(text: String): List<Line> =
        text.lines().mapNotNull { raw -> raw.trim().take(MAX_ITEM).let { t -> letterOf(t)?.let { Line(t, it) } } }.take(MAX_ITEMS)

    // ---- Word bank: describing words, more-than-one things, doing words, and "how" words ----

    private class Words(j: String, n: String, v: String, d: String) {
        val j = j.split(' '); val n = n.split(' '); val v = v.split(' '); val d = d.split(' ')
        fun of(kind: Char) = when (kind) { 'J' -> j; 'N' -> n; 'V' -> v; else -> d }
    }

    private val BANK: Map<Char, Words> = mapOf(
        'A' to Words("angry amazing ancient awkward", "ants apes aunts astronauts", "admire annoy attack adopt", "always angrily awkwardly"),
        'B' to Words("big brave blue bouncy", "bears babies bakers badgers", "bake bite borrow build", "boldly badly busily"),
        'C' to Words("clever crazy calm curly", "cats cows clowns crabs", "catch chase cook carry", "calmly cheerfully carefully"),
        'D' to Words("dizzy dusty daring dotty", "dogs ducks dragons dentists", "draw drag dislike deliver", "daily daringly dreamily"),
        'E' to Words("eager enormous elegant eerie", "eagles elves elephants engineers", "eat enjoy examine escort", "eagerly easily early"),
        'F' to Words("funny fluffy fierce fancy", "frogs foxes farmers fairies", "find fix follow fling", "fast fondly freely"),
        'G' to Words("green giant gentle grumpy", "goats geese giants ghosts", "grab greet guard gobble", "gladly gently greedily"),
        'H' to Words("happy hungry huge hairy", "horses hens heroes hippos", "hug hide hunt hoist", "happily hastily hourly"),
        'I' to Words("icy itchy idle important", "iguanas insects infants inventors", "inspect invite imitate ignore", "idly instantly inside"),
        'J' to Words("jolly jumpy jealous juicy", "judges jellyfish jugglers jaguars", "juggle join jab judge", "jokingly joyfully just"),
        'K' to Words("kind keen kooky kingly", "kings kittens koalas knights", "kick kiss keep knit", "kindly keenly knowingly"),
        'L' to Words("lazy little loud lucky", "lions llamas lizards ladies", "like lift lick lend", "loudly lazily lately"),
        'M' to Words("merry muddy mighty messy", "mice monkeys miners mermaids", "make munch mix move", "merrily madly mostly"),
        'N' to Words("noisy nervous neat naughty", "newts nurses ninjas neighbours", "need notice nibble nudge", "nicely nightly never"),
        'O' to Words("old odd orange oval", "owls otters oxen octopuses", "order open observe own", "often oddly openly"),
        'P' to Words("purple proud plump polite", "pigs pandas pirates parrots", "paint pack push pull", "proudly politely promptly"),
        'Q' to Words("quick quiet quirky queasy", "queens quails quokkas quizmasters", "question quote quiz quit", "quickly quietly quite"),
        'R' to Words("red rude rusty round", "rabbits rats robots rangers", "ride rescue race read", "rarely rudely really"),
        'S' to Words("silly sleepy shiny small", "snakes sheep sailors spiders", "sing sell spot squash", "slowly softly sometimes"),
        'T' to Words("tiny tall tired tasty", "tigers turtles teachers trolls", "take tickle throw toast", "today tightly twice"),
        'U' to Words("ugly unusual upset useful", "unicorns uncles umpires urchins", "use unpack upset untie", "usually urgently upstairs"),
        'V' to Words("vast violet vain velvet", "vultures vets vampires voles", "visit value view vacuum", "very vainly vaguely"),
        'W' to Words("wild wet wise wobbly", "wolves wizards whales worms", "wash want wear wave", "wildly warmly weekly"),
        'X' to Words("xenial xeric xanthic", "xylophonists xylophones x-rays", "x-ray xerox xylograph", "xenially xerically"),
        'Y' to Words("young yellow yummy yawning", "yaks yetis youths yodellers", "yank yodel yearn yield", "yearly yesterday yawningly"),
        'Z' to Words("zany zealous zippy zigzag", "zebras zombies zookeepers zoologists", "zap zip zoom zigzag", "zestfully zanily zealously"),
    )

    // Sentence shapes: J describing word, N things, V doing word, D how word.
    private val SHAPES: List<List<String>> = listOf(
        listOf("N"),
        listOf("JN", "NV"),
        listOf("NVN", "JNV", "NVD"),
        listOf("JNVN", "NVJN", "NVND"),
        listOf("JNVJN", "JNVND", "NVJND"),
        listOf("JNVJND", "JJNVJN", "JNDVJN"),
    )

    /** The shape of a sentence with [n] words. A long list makes two short parts with a comma between them. */
    private fun shape(n: Int, random: Random): String = if (n <= SHAPES.size) SHAPES[n - 1].random(random)
    else shape(n - n / 2, random) + "," + shape(n / 2, random)

    /** A sentence for [letters]. The same [seed] gives the same sentence. */
    fun sentence(letters: List<Char>, seed: Int): String {
        val list = letters.take(MAX_ITEMS).filter { it in BANK }
        if (list.isEmpty()) return ""
        val random = Random(seed * 7919 + list.joinToString("").hashCode())
        val used = mutableSetOf<String>()
        val out = StringBuilder()
        var at = 0
        for (kind in shape(list.size, random)) {
            if (kind == ',') { out.append(','); continue }
            val words = BANK.getValue(list[at++]).of(kind)
            val word = words.filter { it !in used }.ifEmpty { words }.random(random)
            used += word
            if (out.isNotEmpty()) out.append(' ')
            out.append(word)
        }
        return out.toString().replaceFirstChar { it.uppercase() } + "."
    }

    /** The next seed that gives a sentence that reads differently from the one of [seed]. */
    fun another(letters: List<Char>, seed: Int): Int {
        val now = sentence(letters, seed)
        return (seed + 1..seed + 20).firstOrNull { sentence(letters, it) != now } ?: (seed + 1)
    }

    // ---- Your own sentence ----

    /** One word of your sentence against one letter. [word] is null when it is missing; [letter] is null for an extra word. */
    data class Mark(val letter: Char?, val word: String?) {
        val ok get() = letter != null && word != null && letterOf(word) == letter
    }

    fun check(sentence: String, letters: List<Char>): List<Mark> {
        val words = sentence.split(Regex("\\s+")).filter { letterOf(it) != null }
        return (0 until maxOf(words.size, letters.size)).map { Mark(letters.getOrNull(it), words.getOrNull(it)) }
    }

    fun matches(sentence: String, letters: List<Char>): Boolean = letters.isNotEmpty() && check(sentence, letters).all { it.ok }

    // ---- Favourites ----

    data class Saved(val id: Long, val items: List<String>, val sentence: String)

    fun saved(json: String): List<Saved> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val s = o.optString("s", "").trim().take(MAX_SENTENCE)
            val arr = o.optJSONArray("i") ?: JSONArray()
            val items = (0 until arr.length()).map { arr.optString(it, "").trim().take(MAX_ITEM) }.filter { it.isNotEmpty() }.take(MAX_ITEMS)
            if (s.isEmpty() || items.isEmpty()) null else Saved(o.optLong("id", 0L), items, s)
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    private fun write(list: List<Saved>): String = JSONArray().also { a ->
        list.forEach { x -> a.put(JSONObject().put("id", x.id).put("i", JSONArray(x.items)).put("s", x.sentence)) }
    }.toString()

    /** Newest last. The same sentence for the same list is saved one time. The oldest go when there are too many. */
    fun save(json: String, items: List<String>, sentence: String): String {
        val s = sentence.trim().take(MAX_SENTENCE)
        val kept = items.map { it.trim().take(MAX_ITEM) }.filter { it.isNotEmpty() }.take(MAX_ITEMS)
        val list = saved(json)
        if (s.isEmpty() || kept.isEmpty() || list.any { it.sentence == s && it.items == kept }) return json
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        return write((list + Saved(id, kept, s)).takeLast(MAX_SAVED))
    }

    fun remove(json: String, id: Long): String = write(saved(json).filterNot { it.id == id })

    fun cardFront(sentence: String) = "What does “${sentence.trim()}” stand for?"
    fun cardBack(items: List<String>) = items.mapIndexed { i, t -> "${i + 1}. $t" }.joinToString("\n")

    // ---- With Settings and the database ----

    private val s get() = App.settings
    fun saved(): List<Saved> = saved(s.mnemonics)
    @Synchronized fun save(items: List<String>, sentence: String) { s.mnemonics = save(s.mnemonics, items, sentence) }
    @Synchronized fun remove(id: Long) { s.mnemonics = remove(s.mnemonics, id) }

    private const val NOTE_ID = "mnemonics"

    /** Makes a flashcard from a sentence. False when you have this card already. */
    suspend fun makeCard(items: List<String>, sentence: String): Boolean = withContext(Dispatchers.IO) {
        val now = Time.now()
        if (App.db.videos().get(NOTE_ID) == null)
            App.db.videos().upsert(Video(NOTE_ID, "Memory sentences", "Study", durationSec = 0, status = VideoStatus.DONE, addedAt = now, completedAt = now, notes = ""))
        val front = cardFront(sentence)
        val back = cardBack(items)
        if (App.db.cards().all().any { it.videoId == NOTE_ID && it.front == front && it.back == back }) return@withContext false
        App.db.cards().insertAll(listOf(Card(videoId = NOTE_ID, kind = CardKind.FLASH, front = front, back = back, createdAt = now)))
        true
    }
}
