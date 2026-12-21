package com.lockedin.morning.learn

import kotlin.random.Random

/** A short list of kept ideas: a set of text keys, at most [max] long. Used by the story and name tools. */
object KeepList {
    const val MAX = 30

    /** Add or take away [key]. A full list does not take a new key. */
    fun toggle(keys: Set<String>, key: String, max: Int = MAX): Set<String> = when {
        key.isBlank() -> keys
        key in keys -> keys - key
        keys.size >= max -> keys
        else -> keys + key
    }

    /** The keys that pass [valid], at most [max], in a fixed order. */
    fun clean(keys: Set<String>, max: Int = MAX, valid: (String) -> Boolean = { true }): List<String> = keys.filter(valid).sorted().take(max)
}

/** Story openers, and the "who, where, trouble" mixer. */
object StoryKit {
    val LINES = listOf(
        "The last bus of the night left without its driver.",
        "On the morning the river turned silver, Nora found a key in her shoe.",
        "Nobody in the village had ever seen the clock tower open.",
        "The map said the island was empty, but someone had lit a lamp.",
        "Every night at nine, the library cat knocked on the same shelf.",
        "My grandfather's boat had not moved in years, yet it was wet.",
        "The first snow fell upward that year.",
        "When the lights went out, the whole street heard a violin.",
        "Tilda owned a kite that only flew at midnight.",
        "There was a door in the garden wall that was never there before.",
        "The letter had no stamp, no address, and my name in gold.",
        "Mr. Fenn kept a jar of thunder on his kitchen shelf.",
        "At the edge of the market, a stall sold only lost things.",
        "The robot woke up in a field of sunflowers and could not remember why.",
        "Three knocks came from inside the old piano.",
        "The new kid carried a suitcase that hummed.",
        "It rained for forty days, and on the forty-first the puddles began to talk.",
        "Under the lighthouse, someone had been writing in the sand every night.",
        "The mountain kept one secret, and today it was ready to tell it.",
        "Sam found a tiny door at the bottom of the swimming pool.",
        "Every clock in town stopped at 4:17, except one.",
        "The dragon was not scary. The dragon was lost.",
        "On the last day of summer, the sea went quiet.",
        "A paper boat floated past the window, and it had a passenger.",
        "Leo's shadow decided to take a day off.",
        "The attic smelled of cinnamon and old maps.",
        "No one asked the moon to come down, but there it was in the pond.",
        "The twins found a staircase that went down to the sky.",
        "At exactly noon, every bird in the park turned north.",
        "The train station had a platform that no train ever used, until Tuesday.",
        "Grandma's teapot began to whistle a tune I knew from a dream.",
        "A single green balloon sat on the doorstep with a note tied to it.",
        "The farm dog dug up a coin from a country that did not exist.",
        "On Ivy's tenth birthday, her umbrella started to glow.",
        "The ice cream truck came at dawn, and it played a sad song.",
        "In the museum, one painting changed its mind every night.",
        "The wind carried a map from house to house, and every house added a line.",
        "It was the smallest ship in the harbour, and the only one that could leave.",
        "Mara counted the stars every night, and tonight she counted one too many.",
        "The cave echoed back words that nobody had said yet.",
        "The baker found a message in the dough: do not open the shop today.",
        "Far below the town, a bell was ringing, and it rang for her.",
        "Oscar's goldfish gave him a very important piece of advice.",
        "All the street lamps turned toward the old oak tree at once.",
        "Somewhere between the third and fourth floor, the lift found a new floor.",
        "The scarecrow in the cornfield waved first.",
        "The snow globe on the shelf showed a different town each morning.",
        "A stranger left a telescope on the bench and walked away without a word.",
        "When Pia opened the book, the first page was already turning.",
        "The desert had one rule, and the traveller broke it before breakfast.",
        "Only the youngest cat in the village could see the bridge.",
        "A boy, a bicycle and a very small cloud set off together.",
        "The last page of the diary was torn out, and the missing words were on the wall.",
        "The garden gnomes had moved again overnight, and this time they had left a trail.",
        "Anya was sure the sound came from the old well, and then it spoke her name.",
        "The kettle boiled, the clock struck thirteen, and the cat sat up.",
        "In the town of Low Marsh, it was never Monday.",
        "The pirates were very polite, which is what made them so strange.",
        "Beneath the floor of the school gym, something was keeping the beat.",
        "The sky above the farm turned the colour of peaches, and the cows began to sing.",
    )

    val WHO = listOf(
        "A shy baker", "A retired astronaut", "Two sleepy twins", "A clumsy knight", "A very old turtle",
        "A girl with a red umbrella", "A travelling musician", "A nervous dragon", "The new teacher", "A lighthouse keeper",
        "A brave little mouse", "A grumpy wizard", "A boy who collects keys", "A talking crow", "A tired sailor",
        "A young inventor", "A forgetful ghost", "A farmer with a purple tractor", "A very small giant", "A detective cat",
        "A runaway robot", "A librarian with a secret",
    )

    val WHERE = listOf(
        "in a floating market", "on a train with no end", "in a lighthouse at the edge of the map", "at the bottom of a dry lake",
        "in a town with no streets", "inside a giant clock", "on a hill of glass", "in a forest of tall umbrellas",
        "on a ship in a bottle", "in an old cinema at midnight", "in a village above the clouds", "in a garden that grows overnight",
        "in a tiny café on the moon", "on a bridge that never ends", "in a cave of singing stones", "in a school after dark",
        "at a fair where nothing is for sale", "in a house with a hundred doors", "on a quiet island of cats", "in a snow-covered library",
        "in a city made of paper",
    )

    val TROUBLE = listOf(
        "Every clock has stopped.", "A map has changed overnight.", "The only bridge has vanished.", "A key will not stop growing.",
        "Someone has swapped all the names.", "The wind has stolen the voices.", "A storm will arrive at noon.", "An important letter was never sent.",
        "The lamp has lost its light.", "A door has opened that should stay shut.", "The ice is starting to sing.", "A promise must be kept before sunset.",
        "The moon is missing from the sky.", "A strange egg has begun to hatch.", "Every shadow points the wrong way.", "A friend has forgotten how to laugh.",
        "The tide will not come in.", "A secret has been hidden in the soup.", "A tiny sound is getting louder.", "No one can find the way home.",
        "The last page is blank.", "A very big mistake has been made.",
    )

    /** "who | where | trouble" as one key, for example "3-14-9". */
    fun mixKey(who: Int, where: Int, trouble: Int) = "M$who-$where-$trouble"

    fun lineKey(i: Int) = "L$i"

    fun isValid(key: String): Boolean = text(key) != null

    /** The text of a kept key, or null if the key is not valid. */
    fun text(key: String): String? {
        if (key.startsWith("L")) return key.drop(1).toIntOrNull()?.let { LINES.getOrNull(it) }
        if (key.startsWith("M")) {
            val p = key.drop(1).split("-").map { it.toIntOrNull() }
            if (p.size != 3) return null
            val w = WHO.getOrNull(p[0] ?: return null) ?: return null
            val pl = WHERE.getOrNull(p[1] ?: return null) ?: return null
            val tr = TROUBLE.getOrNull(p[2] ?: return null) ?: return null
            return mix(w, pl, tr)
        }
        return null
    }

    fun mix(who: String, where: String, trouble: String) = "$who $where. $trouble"
}

/** "Draw a <thing> <doing>." A thing and a place or action, 15 x 8 = 120 prompts. */
object DrawKit {
    val THINGS = listOf(
        "a sleepy fox", "a tall giraffe", "an old robot", "a tiny dragon", "a friendly ghost", "a clumsy penguin", "a brave knight", "a curious cat",
        "a grumpy wizard", "a happy snail", "an astronaut", "a pirate parrot", "a shy octopus", "a snowman", "a very small elephant",
    )
    val DOINGS = listOf(
        "riding a bike down a hill", "eating a giant ice cream", "lost in a thick forest", "standing on top of a lighthouse",
        "sailing on a paper boat", "having tea in a tree house", "flying a kite in a storm", "dancing under the moon",
    )
    val COUNT = THINGS.size * DOINGS.size

    fun prompt(i: Int): String {
        val k = Math.floorMod(i, COUNT)
        return "Draw ${THINGS[k / DOINGS.size]} ${DOINGS[k % DOINGS.size]}."
    }

    val ALL: List<String> get() = List(COUNT) { prompt(it) }

    /** A new prompt number that is not [not]. */
    fun another(not: Int, rnd: Random): Int {
        val n = rnd.nextInt(COUNT - 1)
        return if (n >= Math.floorMod(not, COUNT)) n + 1 else n
    }

    const val TIMER_SECONDS = 5 * 60
}

/** A game character: a name, a class, a trait, a quirk, a goal and six ability scores. */
object CharacterKit {
    val FIRST = listOf("Ar", "Bel", "Cor", "Dun", "El", "Fen", "Gar", "Hal", "Il", "Jor", "Kes", "Lyn", "Mar", "Nor", "Pel", "Quin", "Ros", "Syl", "Tor", "Vel", "Wyn", "Yar", "Zev")
    val MIDDLE = listOf("", "", "", "a", "e", "o", "la", "ri", "ta", "ne", "do")
    val LAST = listOf("a", "an", "dric", "dor", "el", "ia", "in", "mar", "on", "ra", "rik", "wen", "ther", "vin", "wick", "yn", "zo", "dra", "lin", "mund")

    val CLASSES = listOf("Knight", "Wizard", "Rogue", "Ranger", "Healer", "Bard", "Monk", "Druid", "Inventor", "Pirate", "Alchemist", "Scout")
    val TRAITS = listOf(
        "Brave", "Curious", "Stubborn", "Kind", "Sly", "Cheerful", "Careful", "Loud", "Dreamy", "Loyal",
        "Clever", "Shy", "Proud", "Patient", "Restless", "Honest", "Funny", "Calm", "Bold", "Gentle",
    )
    val QUIRKS = listOf(
        "Hums while fighting.", "Never goes anywhere without a spoon.", "Talks to the weather.", "Collects odd buttons.", "Is afraid of ducks.",
        "Always eats first.", "Counts every step.", "Names every sword.", "Cannot whisper.", "Draws maps on napkins.",
        "Believes the moon is watching.", "Carries a very small umbrella.", "Hates being early.", "Laughs at the wrong time.", "Wears two different boots.",
        "Keeps a pet pebble.", "Sings to doors.", "Never says goodbye.", "Writes tiny poems.", "Is sure that left is the right way.",
    )
    val GOALS = listOf(
        "Find a lost sister.", "Win the great race.", "Build a ship that can fly.", "Repay an old debt.", "Learn the oldest song.",
        "Open a tiny bakery.", "Bring back the spring.", "Climb the highest peak.", "Find a quiet place to read.", "Protect a small village.",
        "Map the whole coast.", "Return a stolen bell.", "Make one true friend.", "Cook the perfect stew.", "Prove the old stories are true.",
        "Plant a forest.", "Fix the broken clock tower.", "Find the end of the river.", "Train a very stubborn goat.", "See the northern lights.",
    )
    val ABILITIES = listOf("Strength", "Dexterity", "Constitution", "Intelligence", "Wisdom", "Charisma")

    /** The sum of the three highest of [dice]. */
    fun dropLowest(dice: List<Int>): Int = dice.sortedDescending().take(3).sum()

    /** Roll four six-sided dice and keep the three highest: 3 to 18. */
    fun roll4d6(rnd: Random): Int = dropLowest(List(4) { rnd.nextInt(1, 7) })

    class Character(val name: String, val cls: String, val trait: String, val quirk: String, val goal: String, val scores: List<Int>) {
        /** A modifier from a score, as in many tabletop games: (score - 10) / 2, rounded down. */
        fun mod(i: Int): Int = Math.floorDiv(scores[i] - 10, 2)

        fun asText(): String = buildString {
            appendLine("$name, the $trait $cls")
            appendLine("Quirk: $quirk")
            appendLine("Goal: $goal")
            ABILITIES.forEachIndexed { i, a -> appendLine("$a: ${scores[i]}") }
        }.trimEnd()
    }

    fun name(rnd: Random): String = (FIRST.random(rnd) + MIDDLE.random(rnd) + LAST.random(rnd)).replaceFirstChar { it.uppercase() }

    fun make(rnd: Random): Character = Character(name(rnd), CLASSES.random(rnd), TRAITS.random(rnd), QUIRKS.random(rnd), GOALS.random(rnd), List(6) { roll4d6(rnd) })
}

/** Name ideas for six kinds of thing. */
object NameKit {
    enum class Kind(val label: String, val first: List<String>, val second: List<String>, val patterns: List<String>) {
        Pet("Pet",
            listOf("Biscuit", "Pickle", "Mango", "Noodle", "Waffle", "Pepper", "Maple", "Button", "Pumpkin", "Nugget", "Clover", "Muffin", "Pebble", "Sprout", "Cocoa", "Peanut", "Ziggy", "Otis", "Fudge", "Tofu"),
            listOf("Bean", "Boots", "Socks", "Whiskers", "Paws", "Sparks", "Bubbles", "Toes", "Fluff", "Pants"),
            listOf("{a}", "{a}", "{a} {b}", "Sir {a}", "Captain {a}", "Little {a}", "Professor {a}")),
        Band("Band",
            listOf("Velvet", "Neon", "Paper", "Midnight", "Silver", "Wild", "Quiet", "Electric", "Golden", "Broken", "Lucky", "Hollow", "Cosmic", "Rusty", "Crimson", "Sleepy", "Thunder", "Mirror", "Glass", "Lonely"),
            listOf("Foxes", "Comets", "Engines", "Lanterns", "Echoes", "Tigers", "Orchids", "Rivers", "Satellites", "Ravens", "Pilots", "Wolves", "Parade", "Kites", "Static", "Moons", "Sparrows", "Anchors", "Gardens", "Pylons"),
            listOf("{a} {b}", "The {a} {b}", "The {b}", "{a} {b}")),
        Team("Team",
            listOf("Thunder", "Red", "Rapid", "Iron", "Northern", "Blue", "Fierce", "Golden", "Shadow", "Mighty", "Flying", "Lightning", "Wild", "Storm", "Swift", "Midnight", "Silver", "Brave", "Crimson", "Solar"),
            listOf("Hawks", "Wolves", "Falcons", "Panthers", "Rockets", "Sharks", "Bears", "Dragons", "Comets", "Owls", "Stallions", "Titans", "Foxes", "Tornadoes", "Knights", "Lynx", "Otters", "Badgers", "Pumas", "Cobras"),
            listOf("{a} {b}", "The {a} {b}", "{a} {b}")),
        Shop("Shop",
            listOf("Corner", "Little", "Golden", "Happy", "Cosy", "Bright", "Lucky", "Old Oak", "Blue Door", "Sunny", "Tiny", "Penny", "Daily", "Humble", "Fresh", "Maple", "Copper", "Wandering", "Honest", "Busy"),
            listOf("Basket", "Barn", "Bakery", "Bookshop", "Market", "Workshop", "Pantry", "Emporium", "Stall", "Shed", "Kettle", "Mill", "Cart", "Stop", "Cupboard", "Nook", "Studio", "House", "Larder", "Loft"),
            listOf("{a} {b}", "The {a} {b}", "{a} {b}")),
        Boat("Boat",
            listOf("Sea", "Wave", "Lucky", "Bold", "Salty", "Swift", "Merry", "Silver", "Morning", "Restless", "Gentle", "Dancing", "Wandering", "Little", "Brave", "Blue", "Happy", "Tidy", "Proud", "Quiet"),
            listOf("Breeze", "Wanderer", "Gull", "Pearl", "Star", "Dolphin", "Compass", "Anchor", "Dream", "Whisper", "Lark", "Tide", "Sparrow", "Mermaid", "Voyager", "Heron", "Otter", "Lantern", "Current", "Skipper"),
            listOf("{a} {b}", "The {a} {b}", "{a} {b}")),
        Plant("Plant",
            listOf("Leafy", "Sprout", "Sunny", "Mossy", "Fern", "Basil", "Clover", "Twiggy", "Ivy", "Bloom", "Petal", "Dewy", "Sage", "Willow", "Poppy", "Daisy", "Juniper", "Thorn", "Bud", "Olive"),
            listOf("Junior", "the Great", "the Green", "Jones", "McLeaf", "Sprouts", "Bloomington", "the Brave", "Greenfield", "the Calm", "the Tall", "the Small", "Thumb", "the First", "Leaf", "the Wise", "the Shy"),
            listOf("{a} {b}", "{a}", "Sir {a}", "Lady {a}", "Captain {a}")),
    }

    const val COUNT = 12

    fun one(kind: Kind, rnd: Random): String {
        val a = kind.first.random(rnd)
        val b = kind.second.random(rnd)
        return kind.patterns.random(rnd).replace("{a}", a).replace("{b}", b)
    }

    /** [COUNT] names that are all different. */
    fun make(kind: Kind, rnd: Random): List<String> {
        val out = LinkedHashSet<String>()
        var tries = 0
        while (out.size < COUNT && tries++ < 500) out += one(kind, rnd)
        return out.toList()
    }

    /** The key of a kept name: "Pet|Biscuit". */
    fun key(kind: Kind, name: String) = "${kind.label}|$name"

    fun isValid(key: String): Boolean {
        val p = key.split("|", limit = 2)
        return p.size == 2 && Kind.values().any { it.label == p[0] } && p[1].isNotBlank() && p[1].length <= 40
    }
}
