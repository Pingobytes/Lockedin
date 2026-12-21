package com.lockedin.morning.learn

import kotlin.random.Random

/**
 * A guess at the syllables of English words. It counts groups of vowels and fixes a few common cases
 * (a silent e, "-ed", "-es", "-le", "-ia", "-io", "-ua"). Some words are wrong, for example "poem", "idea" and "science".
 */
object Syllables {
    private const val VOWELS = "aeiou"

    /** Words are letters; a hyphen or a space splits them. An apostrophe is dropped. */
    fun words(text: String): List<String> =
        Regex("[A-Za-z']+").findAll(text).map { it.value.replace("'", "") }.filter { it.isNotEmpty() }.toList()

    fun word(raw: String): Int {
        var w = raw.lowercase().filter { it in 'a'..'z' }
        if (w.isEmpty()) return 0
        if (w.length <= 3) return 1
        when {
            w.endsWith("ed") && w[w.length - 3] !in "td" -> w = w.dropLast(2)
            w.endsWith("es") && !keepsEs(w) -> w = w.dropLast(2)
            w.endsWith("e") && !(w.endsWith("le") && w[w.length - 3] !in "aeiouy") -> w = w.dropLast(1)
        }
        var n = 0
        var before = false
        for ((i, c) in w.withIndex()) {
            val vowel = c in VOWELS || (c == 'y' && i > 0)
            if (vowel && !before) n++
            before = vowel
        }
        n += extra(w, "ia") { prev, _ -> prev !in "tcsxg" }
        n += extra(w, "io") { prev, next -> prev !in "tscxgln" && next != 'u' }
        n += extra(w, "ua") { prev, _ -> prev !in "qg" }
        return maxOf(1, n)
    }

    // "boxes" and "wishes" keep the "es" as a syllable. "makes" and "goes" do not.
    private fun keepsEs(w: String): Boolean {
        val stem = w.dropLast(2)
        return stem.endsWith("ch") || stem.endsWith("sh") || stem.last() in "sxzcgj"
    }

    /** A pair of letters that are two syllables when [rule] (given the letter before and the letter after) is true. */
    private fun extra(w: String, pair: String, rule: (Char, Char) -> Boolean): Int {
        var n = 0
        var from = w.indexOf(pair)
        while (from >= 0) {
            val prev = if (from > 0) w[from - 1] else ' '
            val next = if (from + 2 < w.length) w[from + 2] else ' '
            if (rule(prev, next)) n++
            from = w.indexOf(pair, from + 1)
        }
        return n
    }

    fun line(text: String): Int = words(text).sumOf { word(it) }

    fun perWord(text: String): List<Pair<String, Int>> = words(text).map { it to word(it) }
}

/** The 5-7-5 check. */
object Haiku {
    val TARGET = listOf(5, 7, 5)

    class Row(val text: String, val count: Int, val target: Int?) {
        val ok: Boolean get() = target != null && count == target
    }

    /** The lines of [text] that are not blank, each with its count and the target for that line. */
    fun rows(text: String): List<Row> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { i, t -> Row(t, Syllables.line(t), TARGET.getOrNull(i)) }

    fun isHaiku(rows: List<Row>): Boolean = rows.size == TARGET.size && rows.all { it.ok }
}

/** A family of words that end the same way. Every word ends with [ending]. */
class RhymeFamily(val ending: String, val words: List<String>)

/** Words that rhyme, by the last letters of the word. English spelling can trick this, so it is a guide. */
object Rhymes {
    val FAMILIES: List<RhymeFamily> = listOf(
        RhymeFamily("at", listOf("cat", "hat", "mat", "bat", "rat", "sat", "fat", "flat", "chat")),
        RhymeFamily("ight", listOf("light", "night", "right", "sight", "bright", "tight", "flight", "might", "fight")),
        RhymeFamily("ake", listOf("cake", "lake", "make", "take", "bake", "shake", "snake", "wake", "rake")),
        RhymeFamily("ay", listOf("day", "play", "say", "stay", "way", "gray", "tray", "clay", "pray")),
        RhymeFamily("un", listOf("sun", "run", "fun", "bun", "gun", "spun", "stun")),
        RhymeFamily("ell", listOf("bell", "tell", "well", "sell", "shell", "smell", "spell", "yell", "fell")),
        RhymeFamily("ill", listOf("hill", "fill", "will", "still", "spill", "chill", "drill", "grill", "mill")),
        RhymeFamily("op", listOf("hop", "top", "stop", "shop", "drop", "mop", "pop", "crop", "flop")),
        RhymeFamily("ug", listOf("bug", "hug", "mug", "rug", "jug", "dug", "plug", "snug")),
        RhymeFamily("ed", listOf("bed", "red", "fed", "led", "shed", "sled", "wed")),
        RhymeFamily("ine", listOf("line", "mine", "fine", "nine", "pine", "shine", "vine", "wine")),
        RhymeFamily("ore", listOf("more", "store", "shore", "core", "bore", "chore", "score", "sore", "wore", "tore")),
        RhymeFamily("eet", listOf("feet", "meet", "sweet", "street", "sheet", "greet", "beet")),
        RhymeFamily("ound", listOf("sound", "round", "found", "ground", "hound", "pound", "bound", "around")),
        RhymeFamily("ong", listOf("long", "song", "strong", "wrong", "gong", "along")),
        RhymeFamily("ack", listOf("back", "black", "pack", "snack", "track", "sack", "crack", "stack", "quack")),
        RhymeFamily("est", listOf("best", "nest", "rest", "test", "west", "chest", "guest", "pest", "vest", "zest")),
        RhymeFamily("ail", listOf("mail", "tail", "sail", "snail", "nail", "pail", "fail", "trail", "rail")),
        RhymeFamily("ain", listOf("rain", "train", "brain", "chain", "main", "pain", "gain", "drain", "plain", "grain")),
        RhymeFamily("ate", listOf("late", "gate", "date", "plate", "state", "skate", "mate", "hate", "crate")),
        RhymeFamily("ool", listOf("cool", "pool", "school", "tool", "fool", "stool", "spool", "drool")),
        RhymeFamily("oon", listOf("moon", "soon", "noon", "spoon", "balloon", "cartoon", "afternoon")),
        RhymeFamily("ook", listOf("book", "cook", "look", "hook", "took", "shook", "brook", "crook")),
        RhymeFamily("eam", listOf("team", "dream", "cream", "stream", "beam", "steam", "seam")),
        RhymeFamily("eep", listOf("sleep", "deep", "keep", "jeep", "sheep", "sweep", "creep", "peep", "weep")),
        RhymeFamily("oat", listOf("boat", "coat", "goat", "float", "throat", "moat")),
        RhymeFamily("eer", listOf("deer", "cheer", "beer", "steer", "career")),
        RhymeFamily("air", listOf("hair", "chair", "pair", "fair", "stair", "lair", "repair")),
        RhymeFamily("ime", listOf("time", "lime", "dime", "chime", "crime", "prime", "slime")),
        RhymeFamily("oke", listOf("joke", "poke", "woke", "smoke", "spoke", "broke", "choke", "stroke")),
        RhymeFamily("ide", listOf("ride", "side", "wide", "hide", "slide", "tide", "pride", "guide", "bride")),
        RhymeFamily("ute", listOf("cute", "mute", "flute", "salute", "dispute")),
        RhymeFamily("ee", listOf("tree", "free", "three", "see", "bee", "knee", "flee", "agree", "degree")),
        RhymeFamily("igh", listOf("high", "sigh", "thigh")),
        RhymeFamily("ew", listOf("new", "few", "grew", "blew", "chew", "drew", "flew", "crew", "threw", "knew")),
        RhymeFamily("ue", listOf("blue", "true", "glue", "clue", "due", "sue")),
        RhymeFamily("ust", listOf("dust", "must", "trust", "rust", "bust", "just", "crust", "gust")),
        RhymeFamily("ock", listOf("clock", "rock", "sock", "lock", "block", "shock", "knock", "stock", "dock", "flock")),
        RhymeFamily("ick", listOf("kick", "pick", "sick", "quick", "stick", "brick", "trick", "thick", "click", "lick")),
        RhymeFamily("ink", listOf("pink", "sink", "drink", "think", "wink", "blink", "link", "ink")),
        RhymeFamily("and", listOf("hand", "land", "sand", "band", "stand", "brand", "grand", "and")),
        RhymeFamily("old", listOf("gold", "cold", "hold", "bold", "fold", "sold", "told", "old")),
        RhymeFamily("ent", listOf("tent", "went", "bent", "sent", "rent", "spent", "lent", "dent", "cent")),
        RhymeFamily("ump", listOf("jump", "bump", "lump", "pump", "dump", "stump", "plump", "hump")),
        RhymeFamily("all", listOf("ball", "call", "fall", "hall", "tall", "wall", "small", "stall", "mall")),
        RhymeFamily("ose", listOf("nose", "rose", "hose", "pose", "those", "chose")),
        RhymeFamily("ouse", listOf("house", "mouse", "louse", "blouse", "spouse", "grouse")),
        RhymeFamily("ish", listOf("fish", "dish", "wish", "swish", "squish")),
        RhymeFamily("ank", listOf("bank", "tank", "thank", "rank", "blank", "drank", "prank", "sank")),
        RhymeFamily("oy", listOf("boy", "toy", "joy", "enjoy", "destroy", "coy")),
        RhymeFamily("ade", listOf("made", "shade", "grade", "trade", "blade", "fade", "parade", "lemonade", "jade", "spade")),
        RhymeFamily("ale", listOf("tale", "sale", "pale", "whale", "scale", "male", "stale")),
        RhymeFamily("ave", listOf("cave", "wave", "brave", "save", "gave", "grave", "shave", "slave")),
        RhymeFamily("ip", listOf("ship", "trip", "drip", "chip", "lip", "slip", "tip", "skip", "flip", "grip", "zip")),
        RhymeFamily("ag", listOf("bag", "tag", "flag", "rag", "wag", "drag", "brag", "snag")),
        RhymeFamily("ig", listOf("big", "pig", "dig", "wig", "twig", "jig", "fig")),
        RhymeFamily("ice", listOf("ice", "mice", "nice", "rice", "twice", "dice", "price", "slice", "spice")),
        RhymeFamily("orn", listOf("corn", "horn", "born", "torn", "worn", "morn", "acorn", "thorn")),
        RhymeFamily("ark", listOf("park", "dark", "bark", "mark", "spark", "shark", "lark")),
        RhymeFamily("art", listOf("art", "cart", "part", "start", "heart", "smart", "chart", "apart")),
    )

    /** The family whose ending is the longest match for the end of [text], or null. */
    fun find(text: String): RhymeFamily? {
        val w = text.trim().lowercase().filter { it in 'a'..'z' }
        if (w.length < 2) return null
        return FAMILIES.filter { w.endsWith(it.ending) }.maxByOrNull { it.ending.length }
    }

    /** The words of the family of [text], without [text] itself. */
    fun rhymesFor(text: String): List<String> {
        val w = text.trim().lowercase()
        return find(text)?.words?.filter { it != w }.orEmpty()
    }
}

/** Playful made-up words: prefix + root + suffix, and a made-up meaning built from the parts. */
object Invent {
    class Prefix(val text: String, val sense: String)
    class Root(val text: String)
    class Suffix(val text: String, val template: String)

    val PREFIXES = listOf(
        Prefix("omni", "all-round"), Prefix("micro", "tiny"), Prefix("mega", "huge"), Prefix("hyper", "extra"),
        Prefix("retro", "backward"), Prefix("tri", "triple"), Prefix("proto", "first"), Prefix("neo", "new"),
        Prefix("poly", "many-sided"), Prefix("pre", "earlier"), Prefix("anti", "opposing"), Prefix("semi", "half"),
        Prefix("uni", "single"), Prefix("ultra", "extreme"), Prefix("auto", "self-made"),
    )

    val ROOTS = listOf(
        "snack", "cloud", "sock", "giggle", "pocket", "puddle", "wobble", "noodle", "whistle", "bubble",
        "pillow", "button", "feather", "marble", "pebble", "sneeze", "yawn", "doodle", "jelly", "teapot",
    ).map { Root(it) }

    // In a template, "%A" is the idea with "a" or "an" in front, like "a tiny sock".
    val SUFFIXES = listOf(
        Suffix("ology", "A made-up science about %A."),
        Suffix("ish", "Looking a bit like %A."),
        Suffix("ful", "As much as %A can hold."),
        Suffix("less", "Without %A."),
        Suffix("ness", "The feeling you get near %A."),
        Suffix("ster", "Someone who is always with %A."),
        Suffix("let", "A very small version of %A."),
        Suffix("able", "Something you can use as %A."),
        Suffix("ify", "To turn something into %A."),
        Suffix("ism", "A strong belief in %A."),
    )

    /** "a" or "an" in front of [phrase]. */
    fun withA(phrase: String): String = (if (phrase.firstOrNull()?.lowercaseChar()?.let { it in "aeiou" } == true) "an " else "a ") + phrase

    class Made(val word: String, val meaning: String, val parts: String)

    fun make(rnd: Random): Made {
        val root = ROOTS.random(rnd)
        val suffix = SUFFIXES.random(rnd)
        val prefix = if (rnd.nextInt(4) == 0) null else PREFIXES.random(rnd)
        return build(prefix, root, suffix)
    }

    fun build(prefix: Prefix?, root: Root, suffix: Suffix): Made {
        val idea = if (prefix == null) root.text else "${prefix.sense} ${root.text}"
        val parts = listOfNotNull(prefix?.let { "${it.text}- (${it.sense})" }, root.text, "-${suffix.text}").joinToString(" + ")
        return Made((prefix?.text.orEmpty()) + root.text + suffix.text, suffix.template.replace("%A", withA(idea)), parts)
    }
}
