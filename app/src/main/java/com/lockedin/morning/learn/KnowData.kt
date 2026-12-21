package com.lockedin.morning.learn

import java.math.BigDecimal
import java.util.Locale

/** Facts for the "Know it" tools. Numbers are rounded, and none of them change with time. */

/** A short text matcher: every word of the query must be in the text. */
internal fun matches(query: String, vararg parts: String): Boolean {
    val words = Find.words(query)
    if (words.isEmpty()) return true
    val text = Find.plain(parts.joinToString(" "))
    return words.all { text.contains(it) }
}

// ---------- Planets

class Planet(
    val name: String, val order: Int, val diameterKm: Int, val diameter: String, val day: String, val year: String,
    val moons: String, val fact: String, val color: Long,
)

object Planets {
    /** Sizes are rounded across the equator. Times are rounded. */
    val ALL: List<Planet> = listOf(
        Planet("Mercury", 1, 4879, "about 4,900 km", "about 59 Earth days to spin once", "88 Earth days", "0 moons", "The smallest planet, and the closest to the Sun.", 0xFF9C9A97),
        Planet("Venus", 2, 12104, "about 12,100 km", "about 243 Earth days to spin once", "about 225 Earth days", "0 moons", "It spins backwards, and a day there is longer than its year.", 0xFFD9B26F),
        Planet("Earth", 3, 12756, "about 12,800 km", "about 24 hours", "about 365 days", "1 moon", "The only planet that we know has life.", 0xFF3E7CC8),
        Planet("Mars", 4, 6792, "about 6,800 km", "about 24 hours 37 minutes", "about 687 Earth days", "2 moons", "It has Olympus Mons, the tallest known volcano in the Solar System.", 0xFFC1582F),
        Planet("Jupiter", 5, 142984, "about 143,000 km", "about 10 hours", "about 12 Earth years", "dozens of moons", "The biggest planet. Over 1,300 Earths could fit inside it.", 0xFFD2A679),
        Planet("Saturn", 6, 120536, "about 120,500 km", "about 10.7 hours", "about 29.5 Earth years", "dozens of moons", "Its bright rings are made mostly of ice.", 0xFFE3C98A),
        Planet("Uranus", 7, 51118, "about 51,100 km", "about 17 hours", "about 84 Earth years", "dozens of moons", "It spins tipped on its side.", 0xFF8ED3DA),
        Planet("Neptune", 8, 49528, "about 49,500 km", "about 16 hours", "about 165 Earth years", "16 known moons", "It is the farthest planet, and it has very strong winds.", 0xFF3F5FC4),
    )

    /** The circle sizes for a row of planets that is [width] wide, with [gap] between them. All to the same scale. */
    fun radii(width: Float, gap: Float): List<Float> {
        val scale = (width - gap * (ALL.size - 1)) / ALL.sumOf { it.diameterKm }
        return ALL.map { it.diameterKm * scale / 2f }
    }
}

// ---------- Animals

class Animal(val name: String, val group: String, val fact: String)

object Animals {
    val GROUPS = listOf("Mammals", "Birds", "Sea", "Insects", "Reptiles")

    private fun m(n: String, f: String) = Animal(n, "Mammals", f)
    private fun b(n: String, f: String) = Animal(n, "Birds", f)
    private fun s(n: String, f: String) = Animal(n, "Sea", f)
    private fun i(n: String, f: String) = Animal(n, "Insects", f)
    private fun r(n: String, f: String) = Animal(n, "Reptiles", f)

    val ALL: List<Animal> = listOf(
        m("Cheetah", "The fastest land animal. It runs about 100 km/h in short bursts."),
        m("African elephant", "The biggest land animal. It lives about 60 to 70 years."),
        m("Giraffe", "The tallest land animal, up to about 5.5 m. Its neck has 7 bones, the same as yours."),
        m("Bat", "The only mammal that can truly fly."),
        m("Platypus", "A mammal that lays eggs."),
        m("Sloth", "It moves very slowly and spends most of its life in trees."),
        m("Kangaroo", "A baby kangaroo, called a joey, is only about 2 cm long at birth."),
        m("Polar bear", "Its skin is black. Its fur looks white, but each hair is clear."),
        m("Koala", "It has fingerprints that look very much like human fingerprints."),
        m("Hippo", "It spends much of the day in water to keep cool."),
        m("Pangolin", "The only mammal with scales over its whole body."),
        m("Wombat", "Its droppings are shaped like little cubes."),
        m("Rabbit", "Its front teeth never stop growing."),
        m("Tiger", "No two tigers have the same stripes."),
        m("Horse", "A horse can sleep standing up."),
        m("Camel", "A camel's hump stores fat. It does not store water."),
        b("Peregrine falcon", "The fastest animal in a dive. It can top 300 km/h."),
        b("Ostrich", "The biggest bird. It cannot fly, but it can run about 70 km/h."),
        b("Hummingbird", "It can hover, and it can fly backwards."),
        b("Bee hummingbird", "The smallest bird. It is only about 5 to 6 cm long."),
        b("Wandering albatross", "Its wings span over 3 m. It can glide for hours."),
        b("Emperor penguin", "The biggest penguin. It stands about 1.1 m tall and cannot fly, but it swims well."),
        b("Owl", "An owl can turn its head about 270 degrees."),
        b("Arctic tern", "It flies from pole to pole each year. The trip is about 70,000 km (rounded)."),
        b("Kiwi", "A bird of New Zealand that cannot fly. Its egg is huge for its body."),
        b("Crow", "Some crows make and use tools."),
        b("Parrot", "Some parrots can copy human words."),
        b("Woodpecker", "It uses its stiff tail to prop itself up against a tree."),
        b("Flamingo", "Its pink colour comes from the food that it eats."),
        b("Common swift", "It can stay in the air for months without landing."),
        s("Blue whale", "The biggest animal known to have lived. It grows up to about 30 m long."),
        s("Shark", "A shark's skeleton is made of cartilage, not bone."),
        s("Octopus", "It has three hearts and blue blood."),
        s("Jellyfish", "It has no brain and no heart."),
        s("Sea otter", "It has the thickest fur of any animal."),
        s("Seahorse", "The male seahorse carries the babies."),
        s("Whale shark", "The biggest fish. It grows up to about 12 m and eats tiny sea life."),
        s("Sea turtle", "A female comes back to the beach where she was born to lay her eggs."),
        s("Narwhal", "Its long tusk is really a tooth."),
        s("Sea star", "It has no brain, and it can regrow a lost arm."),
        s("Pufferfish", "It puffs up its body by swallowing water."),
        s("Orca", "It is the biggest dolphin."),
        s("Clownfish", "It lives safely among the arms of sea anemones."),
        s("Humpback whale", "The males sing long songs."),
        s("Dolphin", "It sleeps with one half of its brain at a time."),
        s("Greenland shark", "It may live 250 years or more. This is an estimate."),
        i("Ant", "An ant can carry many times its own weight."),
        i("Honey bee", "A bee does a dance to tell the others where the flowers are."),
        i("Butterfly", "It tastes with its feet."),
        i("Dragonfly", "Dragonflies have been on Earth for more than 300 million years."),
        i("Mosquito", "Only the female mosquito bites."),
        i("Firefly", "It makes light with its body. This light gives off very little heat."),
        i("Cricket", "A cricket chirps by rubbing its wings together."),
        i("Cockroach", "Cockroaches have lived on Earth for hundreds of millions of years."),
        i("Ladybird", "It eats aphids, which are tiny pests of plants."),
        i("Monarch butterfly", "It flies thousands of kilometres to a warmer place each autumn."),
        i("Beetle", "There are more kinds of beetle than any other kind of animal."),
        i("Stick insect", "It looks like a twig so that other animals do not see it."),
        i("Mayfly", "Many adult mayflies live for only a day or two."),
        r("Komodo dragon", "The biggest lizard. It grows up to about 3 m long."),
        r("Saltwater crocodile", "The biggest living reptile. It grows up to about 6 m long."),
        r("Galapagos tortoise", "It can live for over 100 years."),
        r("Chameleon", "Each of its eyes can move on its own."),
        r("Leatherback turtle", "The biggest turtle in the world."),
        r("Snake", "A snake flicks its tongue to pick up smells."),
        r("King cobra", "The longest venomous snake. It grows up to about 5.5 m."),
        r("Gecko", "Its toes have tiny hairs that let it climb smooth walls."),
        r("Reticulated python", "The longest snake. It can grow over 6 m long."),
        r("Marine iguana", "It lives on the Galapagos Islands. It swims in the sea and eats seaweed."),
        r("Lizard", "Many lizards can drop their tail and grow a new one."),
    )

    fun search(query: String, group: String?): List<Animal> =
        ALL.filter { (group == null || it.group == group) && matches(query, it.name, it.fact) }
}

// ---------- Human body

class BodyFact(val group: String, val text: String)

object Body {
    val GROUPS = listOf("Bones and muscles", "Heart and blood", "Brain and senses", "Skin and inside")

    private fun a(t: String) = BodyFact("Bones and muscles", t)
    private fun b(t: String) = BodyFact("Heart and blood", t)
    private fun c(t: String) = BodyFact("Brain and senses", t)
    private fun d(t: String) = BodyFact("Skin and inside", t)

    val ALL: List<BodyFact> = listOf(
        a("An adult has 206 bones."),
        a("A baby is born with about 300 bones. Many of them join together as the child grows."),
        a("The smallest bone is the stirrup, in the ear. It is about 3 mm long."),
        a("The thigh bone is the longest bone in the body."),
        a("Each hand has 27 bones."),
        a("Each foot has 26 bones. About a quarter of all your bones are in your feet."),
        a("Your neck has 7 bones. A giraffe has 7 neck bones too."),
        a("You have more than 600 muscles."),
        a("The biggest muscle in the body is the gluteus maximus, in your bottom."),
        a("Bones are living parts of the body. They can mend themselves after a break."),
        a("Most people have 12 pairs of ribs."),
        a("An adult spine has 33 bones, and some of them are joined together."),
        b("Your heart beats about 100,000 times a day."),
        b("Your heart is about the size of your fist."),
        b("An adult has about 5 litres of blood."),
        b("A red blood cell lives about 120 days."),
        b("The four main blood groups are A, B, AB and O."),
        b("Your heart has four chambers."),
        b("Arteries carry blood away from the heart. Veins carry blood back to it."),
        b("Your heart beats faster when you run, because your muscles need more oxygen."),
        b("The liquid part of blood is called plasma. It is a little more than half of your blood."),
        c("An adult brain weighs about 1.3 kg."),
        c("Your brain uses about a fifth of the energy that your body uses."),
        c("Your brain has about 86 billion nerve cells (rounded)."),
        c("The brain feels no pain. It has no pain sensors."),
        c("You blink about 15 to 20 times a minute."),
        c("The picture on the back of your eye is upside down. Your brain turns it the right way up."),
        c("Your tongue can sense five basic tastes: sweet, sour, salty, bitter and umami."),
        c("The three smallest bones in the body are in your ear. They are the hammer, the anvil and the stirrup."),
        c("Nerve signals can travel up to about 100 metres each second."),
        c("Your inner ear helps you keep your balance."),
        d("Skin is the biggest organ of the body."),
        d("The liver is the biggest organ inside the body."),
        d("Your skin makes a new outer layer about every month."),
        d("An adult has about 1.5 to 2 square metres of skin."),
        d("An adult body is about 60 percent water (rounded)."),
        d("You breathe about 20,000 times a day (rounded)."),
        d("Your right lung is a little bigger than your left lung. The heart needs room on the left."),
        d("The small intestine is about 6 metres long (rounded)."),
        d("Your mouth makes about a litre of saliva a day (rounded)."),
        d("Hair grows about 1 cm a month."),
        d("Fingernails grow about 3 mm a month. They grow faster than toenails."),
        d("An adult has 32 teeth. A child has 20 baby teeth."),
        d("Tooth enamel is the hardest substance in the body."),
        d("Nobody has the same fingerprints as you, not even an identical twin."),
        d("Normal body temperature is about 37 degrees Celsius. It changes a little through the day."),
        d("Your body has tens of trillions of cells."),
    )

    fun search(query: String, group: String?): List<BodyFact> =
        ALL.filter { (group == null || it.group == group) && matches(query, it.text) }
}

// ---------- NATO phonetic alphabet

class Phonetic(val symbol: Char, val word: String, val say: String)

object Nato {
    val LETTERS: List<Phonetic> = listOf(
        "Alfa", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf", "Hotel", "India", "Juliett", "Kilo", "Lima", "Mike",
        "November", "Oscar", "Papa", "Quebec", "Romeo", "Sierra", "Tango", "Uniform", "Victor", "Whiskey", "X-ray", "Yankee", "Zulu",
    ).mapIndexed { i, w -> Phonetic('A' + i, w, w) }

    /** The word, and how the radio rules say it out loud. */
    val DIGITS: List<Phonetic> = listOf(
        Phonetic('0', "Zero", "Zero"), Phonetic('1', "One", "Wun"), Phonetic('2', "Two", "Too"), Phonetic('3', "Three", "Tree"),
        Phonetic('4', "Four", "Fower"), Phonetic('5', "Five", "Fife"), Phonetic('6', "Six", "Six"), Phonetic('7', "Seven", "Seven"),
        Phonetic('8', "Eight", "Ait"), Phonetic('9', "Nine", "Niner"),
    )

    val ALL: List<Phonetic> = LETTERS + DIGITS

    fun of(c: Char): Phonetic? = ALL.firstOrNull { it.symbol == c.uppercaseChar() }

    /** The code word for each letter and digit in [text]. Other signs are skipped. */
    fun spell(text: String): List<Phonetic> = text.mapNotNull { of(it) }

    fun search(query: String): List<Phonetic> = ALL.filter { matches(query, it.symbol.toString(), it.word, it.say) }
}

// ---------- Braille

object Braille {
    /** The dot numbers of each cell. Dots 1, 2, 3 go down the left side. Dots 4, 5, 6 go down the right side. */
    private val LETTER_DOTS = listOf(
        "1", "12", "14", "145", "15", "124", "1245", "125", "24", "245", "13", "123", "134", "1345", "135",
        "1234", "12345", "1235", "234", "2345", "136", "1236", "2456", "1346", "13456", "1356",
    )
    const val NUMBER_SIGN = "3456"
    const val LETTER_SIGN = "56"

    val LETTERS: List<Pair<Char, String>> = LETTER_DOTS.mapIndexed { i, d -> ('a' + i) to d }

    /** The digits use the dots of a to j, after the number sign. 1 is a, ... 9 is i, 0 is j. */
    val DIGITS: List<Pair<Char, String>> = "1234567890".mapIndexed { i, c -> c to LETTER_DOTS[i] }

    fun letter(c: Char): String? = (c.lowercaseChar() - 'a').takeIf { it in 0..25 }?.let { LETTER_DOTS[it] }

    fun digit(c: Char): String? = DIGITS.firstOrNull { it.first == c }?.second

    class Cell(val dots: String, val label: String)

    /** The cells of [text]. A space is an empty cell. Signs other than letters, digits and spaces are skipped. */
    fun encode(text: String): List<Cell> {
        val out = ArrayList<Cell>()
        var numbers = false
        for (ch in text) {
            when {
                ch.isWhitespace() -> { out += Cell("", "space"); numbers = false }
                ch in '0'..'9' -> {
                    if (!numbers) { out += Cell(NUMBER_SIGN, "#"); numbers = true }
                    out += Cell(digit(ch)!!, ch.toString())
                }
                letter(ch) != null && ch.lowercaseChar() in 'a'..'z' -> {
                    // After digits, the letters a to j need a letter sign. Without it, they read as digits.
                    if (numbers && ch.lowercaseChar() in 'a'..'j') out += Cell(LETTER_SIGN, "letter")
                    numbers = false
                    out += Cell(letter(ch)!!, ch.lowercaseChar().toString())
                }
            }
        }
        return out
    }

    fun search(query: String): List<Pair<Char, String>> = (LETTERS + DIGITS).filter { (c, d) -> matches(query, c.toString(), d) }
}

// ---------- Metric prefixes and big numbers

class Prefix(val name: String, val symbol: String, val power: Int, val example: String)

object Prefixes {
    val ALL: List<Prefix> = listOf(
        Prefix("pico", "p", -12, "Light travels about 0.3 mm in one picosecond (rounded)."),
        Prefix("nano", "n", -9, "A DNA helix is about 2 nanometres wide."),
        Prefix("micro", "µ", -6, "A red blood cell is about 7 micrometres across (rounded)."),
        Prefix("milli", "m", -3, "A teaspoon holds about 5 millilitres."),
        Prefix("centi", "c", -2, "100 centimetres make one metre."),
        Prefix("(none)", "", 0, "The base unit, such as the metre, gram or second."),
        Prefix("kilo", "k", 3, "A kilometre is about a 12-minute walk (rounded)."),
        Prefix("mega", "M", 6, "A megapixel is one million pixels."),
        Prefix("giga", "G", 9, "A gigahertz is a billion cycles each second."),
        Prefix("tera", "T", 12, "A terabyte is a thousand gigabytes."),
    )

    /** The number [text] in prefix [from], written in prefix [to]. Null if the text is not a number. */
    fun convert(text: String, from: Prefix, to: Prefix): String? {
        val v = runCatching { BigDecimal(text.trim().replace(',', '.')) }.getOrNull() ?: return null
        val shifted = v.scaleByPowerOfTen(from.power - to.power)
        if (shifted.signum() == 0) return "0"
        val plain = shifted.stripTrailingZeros()
        return if (plain.precision() - plain.scale() > 26 || plain.scale() > 26) String.format(Locale.US, "%.6e", plain) else plain.toPlainString()
    }
}

object BigSeconds {
    private const val DAY = 86_400.0
    private const val YEAR = 365.25 * 86_400.0

    /** A time in plain words, rounded. */
    fun plain(seconds: Double): String {
        fun one(v: Double, unit: String) = String.format(Locale.US, "%.1f %s", v, unit)
        return when {
            seconds < 60 -> one(seconds, "seconds")
            seconds < 3600 -> one(seconds / 60, "minutes")
            seconds < DAY -> one(seconds / 3600, "hours")
            seconds < YEAR -> one(seconds / DAY, "days")
            seconds < YEAR * 1000 -> one(seconds / YEAR, "years")
            else -> String.format(Locale.US, "%,d years", Math.round(seconds / YEAR / 100.0) * 100L)
        }
    }

    val EXAMPLES: List<Pair<String, Double>> = listOf("a million" to 1e6, "a billion" to 1e9, "a trillion" to 1e12)
}
