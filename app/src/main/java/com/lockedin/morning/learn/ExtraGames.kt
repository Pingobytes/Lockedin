package com.lockedin.morning.learn

import java.util.Random
import kotlin.math.log2

/** The logic of the "Password maker", "Secret Santa", "Typing speed" and "Reading speed" tools. No Android here. */

object Password {
    const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val DIGITS = "0123456789"
    const val SYMBOLS = "!@#$%^&*-_=+?"

    val LENGTHS = 8..40
    val WORD_COUNTS = 4..8

    /** The characters that the chosen kinds allow. */
    fun pool(lower: Boolean, upper: Boolean, digits: Boolean, symbols: Boolean): String =
        (if (lower) LOWER else "") + (if (upper) UPPER else "") + (if (digits) DIGITS else "") + (if (symbols) SYMBOLS else "")

    /**
     * A random password with at least one character of each chosen kind. Pass a `SecureRandom` for real use.
     * With no kind chosen, lower case letters are used.
     */
    fun make(length: Int, lower: Boolean, upper: Boolean, digits: Boolean, symbols: Boolean, random: Random): String {
        val none = !lower && !upper && !digits && !symbols
        val sets = listOf((lower || none) to LOWER, upper to UPPER, digits to DIGITS, symbols to SYMBOLS).filter { it.first }.map { it.second }
        val all = sets.joinToString("")
        val n = length.coerceIn(sets.size, 200)
        val chars = MutableList(n) { i -> if (i < sets.size) sets[i][random.nextInt(sets[i].length)] else all[random.nextInt(all.length)] }
        for (i in chars.lastIndex downTo 1) { val j = random.nextInt(i + 1); val t = chars[i]; chars[i] = chars[j]; chars[j] = t }
        return chars.joinToString("")
    }

    fun passphrase(words: Int, random: Random, separator: String = "-"): String =
        List(words.coerceIn(1, 20)) { WORDS[random.nextInt(WORDS.size)] }.joinToString(separator)

    /** The bits of a password of [length] characters from a pool of [poolSize]. */
    fun passwordBits(length: Int, poolSize: Int): Double = if (poolSize < 2) 0.0 else length * log2(poolSize.toDouble())

    fun passphraseBits(words: Int): Double = words * log2(WORDS.size.toDouble())

    /** Weak under 40 bits, fair 40 to 59, strong 60 to 79, very strong 80 or more. */
    fun strength(bits: Double) = when { bits < 40 -> "weak"; bits < 60 -> "fair"; bits < 80 -> "strong"; else -> "very strong" }

    /** Common short words. No two are the same. */
    val WORDS: List<String> = (
        "able acid aged also area army away baby back ball band bank base bath bear beat bed bell belt bike bird blue boat body bone book boot " +
        "born both bowl box boy bread brick bridge brush bus cake calm camp card care cart cash cat cave chair chalk chef chip city clay clean " +
        "clock cloud coat coin cold cook cool copy corn cost couch crab crow cup dark data dawn day deer desk dish dive dock dog door dove down " +
        "draw dream drink drum duck dust each earn east easy edge egg end face fair fall farm fast fear feet fern film find fire fish flag flat " +
        "float floor flour fly fog food foot fork form fox frog fruit game gate gift girl glad glass goal goat gold good grape grass green grow " +
        "gym hair half hall hand hat hawk heat help herb hill hold home hope horn horse hour house ice idea iron isle jam jar jazz jeans joke " +
        "jump keep key kind king kite knee lake lamp land lane leaf left lemon lens lift lime line lion list loaf lock long loop luck lunch " +
        "mail main map mask meal melon mice mild milk mint mist moon moss move music nail name navy neck nest net nice night noon nose note " +
        "nut oak oat ocean olive onion open orbit otter oven owl pace page paint pair palm pan park path pear pen pie pilot pine pink plan plum " +
        "pond pool port pot rain rake reed rest rice ride ring river road rock roof room root rope rose rug sail salt sand scale seal seed " +
        "shell ship shoe shop silk sing sink sky slow snow soap sock soft song soup star stone storm sun swan swim table tail tea tent tide " +
        "tiger toad tool tower town toy train tree tulip tune turn twin vase vest view vine walk wall warm wave web well west whale wheel " +
        "wind wing wolf wood wool yard yarn year yoga zebra zero zone"
        ).split(" ")
}

/** Secret Santa: a draw in which nobody gets their own name. */
object SecretSanta {
    val COUNT = 3..20

    /** One name on each line. Blank lines go. */
    fun names(text: String): List<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

    /** A plain message if the names are not right, or null. */
    fun problem(names: List<String>): String? = when {
        names.size < COUNT.first -> "Type at least ${COUNT.first} names, one on each line."
        names.size > COUNT.last -> "Use at most ${COUNT.last} names."
        names.map { it.lowercase() }.toSet().size != names.size -> "Each name must be different."
        else -> null
    }

    /**
     * Who each person gives to: `result[i]` is the person that person i gives a gift to.
     * The people stand in a random order and each gives to the next one in a circle. So nobody gets themself, and it never has to try again.
     */
    fun draw(n: Int, random: Random): List<Int> {
        val order = (0 until n).toMutableList()
        for (i in order.lastIndex downTo 1) { val j = random.nextInt(i + 1); val t = order[i]; order[i] = order[j]; order[j] = t }
        val to = MutableList(n) { 0 }
        for (k in 0 until n) to[order[k]] = order[(k + 1) % n]
        return to
    }
}

object Typing {
    /** Words a minute from the correct letters (5 letters make a word). */
    fun wpm(correctChars: Int, ms: Long): Int {
        if (ms <= 0 || correctChars <= 0) return 0
        return Math.round(correctChars / 5.0 / (ms / 60000.0)).toInt()
    }

    fun correct(target: String, typed: String): Int = typed.indices.count { it < target.length && typed[it] == target[it] }

    /** The percent of the sentence that you typed right. */
    fun accuracy(target: String, typed: String): Int =
        if (target.isEmpty()) 0 else Math.round(100.0 * correct(target, typed) / maxOf(target.length, typed.length)).toInt()

    val SENTENCES = listOf(
        "The cat sat by the window and watched the rain.",
        "We walked along the river as the sun went down.",
        "A warm cup of tea makes a grey morning better.",
        "She found a small blue shell on the sandy beach.",
        "The bus was late, so we shared a snack and waited.",
        "Fresh bread smells wonderful in the early morning.",
        "He pinned the map to the wall and picked a new trip.",
        "Please close the gate so the sheep stay in the field.",
        "The children built a tall tower out of wooden blocks.",
        "A gentle breeze moved the leaves of the old oak tree.",
        "Our neighbour grows red tomatoes and sweet green peas.",
        "I left my umbrella at home and got wet on the way.",
        "The little boat rocked slowly on the quiet lake.",
        "They sang a happy song while they washed the dishes.",
        "Look for the key under the flower pot by the door.",
        "The train leaves at noon, so pack your bag tonight.",
        "A quick walk after lunch can clear a tired mind.",
        "The baker put a dozen warm rolls in a paper bag.",
        "Moonlight shone on the snow and the whole street glowed.",
        "She wrote a short note and left it on the kitchen table.",
        "We planted seeds in small pots and set them in the sun.",
        "The old clock in the hall ticks softly all day long.",
        "He learned to ride a bike without any help at all.",
        "A friendly dog ran across the park to meet us.",
        "Turn left at the corner and look for the yellow door.",
        "The soup was hot, so we waited a minute to eat it.",
        "Every evening the birds gather on the roof and sing.",
        "Pack a warm coat because the hills are cold at night.",
        "I like to read a few pages of a good book in bed.",
        "The market opens early and sells fruit from nearby farms.",
        "Two ducks swam under the bridge and past the reeds.",
        "She tied her shoes, picked up her bag and went to school.",
        "A clear sky means we can see many stars tonight.",
        "He painted the fence white and the gate bright red.",
        "The library is quiet, so please speak in a low voice.",
        "We shared a big pizza and laughed about the long day.",
        "A small kindness can make someone's whole week brighter.",
        "The mountain path was steep, but the view was worth it.",
        "My grandmother tells the best stories about her garden.",
        "Put the milk back in the fridge when you are done.",
        "The kite climbed higher and higher into the windy sky.",
        "They packed sandwiches, apples and juice for the picnic.",
    )
}

object Reading {
    class Question(val statement: String, val isTrue: Boolean)
    class Passage(val title: String, val text: String, val questions: List<Question>)

    /** Words a minute. */
    fun wpm(words: Int, ms: Long): Int = if (ms <= 0 || words <= 0) 0 else Math.round(words * 60000.0 / ms).toInt()

    fun words(text: String) = text.trim().split(Regex("\\s+")).size

    /** The speed counts only when every answer is right. */
    fun counts(right: Int, asked: Int) = asked > 0 && right == asked

    val PASSAGES = listOf(
        Passage(
            "The lighthouse keeper",
            "On a rocky point at the edge of a small island stood an old lighthouse. Every evening, just before sunset, the keeper climbed " +
                "the two hundred steps to the top. He cleaned the great glass lens until it shone, then lit the lamp. Its beam swept slowly " +
                "across the dark water, warning the fishing boats of the rocks below. The keeper lived alone with a grey cat named Pepper, " +
                "who liked to sleep in the warm room beneath the lamp. In winter, storms shook the tower and waves crashed against the cliffs, " +
                "but the keeper never missed a night. On calm mornings he walked along the shore and collected driftwood for his stove. " +
                "Sometimes a passing sailor would wave from the deck of a ship, and the keeper always waved back. He often said that his job " +
                "was simple: keep the light burning, and everyone else could find their way home.",
            listOf(
                Question("The lighthouse keeper lived alone with a cat.", true),
                Question("The keeper lit the lamp every morning.", false),
            ),
        ),
        Passage(
            "Bees and flowers",
            "A honey bee spends most of its day visiting flowers. It drinks a sweet liquid called nectar and carries it back to the hive in a " +
                "special stomach. While it feeds, tiny grains of yellow pollen stick to the hairs on its body. When the bee flies to the next " +
                "flower, some of that pollen rubs off, and this helps the plants make seeds. Without bees, we would have far fewer apples, " +
                "berries and almonds. Back in the hive, the worker bees turn the nectar into honey by fanning it with their wings until " +
                "the water dries out. They store the honey in small wax rooms with six sides. A single bee makes only a twelfth of a spoonful " +
                "of honey in its whole life, so a full jar is the work of thousands of tiny helpers. Gardeners can help bees by planting " +
                "flowers that bloom in spring, summer and autumn, and by leaving a shallow dish of water outside.",
            listOf(
                Question("Bees help plants make seeds by carrying pollen.", true),
                Question("A single bee makes a full jar of honey.", false),
            ),
        ),
        Passage(
            "The night train",
            "Maya had never travelled on a night train before, and she was excited. The platform was busy with people carrying bags and " +
                "paper cups of coffee. When the train arrived, she found her small cabin with a narrow bed, a tiny table and a round window. " +
                "A friendly guard brought her a blanket and told her that breakfast would be served at seven. As the train slid out of " +
                "the station, the lights of the city slowly faded and a dark countryside took their place. Maya opened her book, but " +
                "she kept looking out of the window at the moon that followed the train across the fields. Soon the gentle rocking made " +
                "her sleepy. She woke to bright light and the smell of toast. Outside, a wide green valley stretched toward blue mountains, " +
                "and a white mist floated over a quiet river. It was the most beautiful morning she could remember.",
            listOf(
                Question("Maya was travelling on a night train for the first time.", true),
                Question("Breakfast was served at nine.", false),
            ),
        ),
        Passage(
            "Learning to bake bread",
            "Bread needs only four things: flour, water, salt and yeast. Yeast is a tiny living thing that eats the sugar in flour and makes " +
                "bubbles of gas. These bubbles make the dough rise and give the finished loaf its soft, airy inside. To start, mix the " +
                "ingredients in a big bowl until they form a sticky ball. Then knead the dough on a table for about ten minutes, pushing " +
                "it away and folding it back. It will slowly become smooth and stretchy. Place the dough in a bowl, cover it with a damp cloth " +
                "and leave it somewhere warm for an hour. By then it should be twice as big. Shape it into a loaf, let it rest a little " +
                "longer, and bake it in a hot oven until the crust turns golden brown. When you tap the bottom, it should sound hollow. " +
                "Let the loaf cool before you slice it, even though the smell will make that hard to do.",
            listOf(
                Question("Yeast makes bubbles of gas that help the dough rise.", true),
                Question("You should slice the bread as soon as it comes out of the oven.", false),
            ),
        ),
    )
}

object WouldYouRather {
    val QUESTIONS: List<Pair<String, String>> = listOf(
        "Be able to fly" to "Be able to breathe under water",
        "Have a pet dragon the size of a cat" to "Have a pet cat the size of a dragon",
        "Live in a treehouse" to "Live in a houseboat",
        "Only eat pizza for a year" to "Only eat pasta for a year",
        "Always have to hop" to "Always have to skip",
        "Have a robot that cleans your room" to "Have a robot that cooks your dinner",
        "Visit the moon" to "Dive to the bottom of the sea",
        "Be the fastest runner in the world" to "Be the best singer in the world",
        "Have summer all year" to "Have winter all year",
        "Talk to animals" to "Speak every language",
        "Have a very tiny house" to "Have a house with a hundred rooms",
        "Always know what the time is" to "Always know what the weather will be",
        "Eat breakfast for dinner" to "Eat dinner for breakfast",
        "Have a pet parrot that tells jokes" to "Have a pet owl that tells stories",
        "Go on a trip to the mountains" to "Go on a trip to the beach",
        "Be able to pause time" to "Be able to rewind time by ten minutes",
        "Have a snow day every week" to "Have a sunny picnic every week",
        "Be a famous painter" to "Be a famous inventor",
        "Never have to do the dishes" to "Never have to make your bed",
        "Have a magic pencil that draws real things" to "Have a magic book that tells any story",
        "Walk everywhere on stilts" to "Roll everywhere on skates",
        "Live in a lighthouse" to "Live in a castle",
        "Have super hearing" to "Have super eyesight",
        "Have ice cream for every dessert" to "Have chocolate for every dessert",
        "Explore a jungle" to "Explore a desert",
        "Be able to jump as high as a house" to "Be able to run as fast as a car",
        "Always wear your favourite hat" to "Always wear your favourite socks",
        "Have a day with no screens" to "Have a day with no chairs",
        "Be able to turn invisible" to "Be able to shrink to the size of an ant",
        "Hear music when you walk" to "See colours when you hear music",
        "Learn to play the drums" to "Learn to play the piano",
        "Have a garden full of fruit trees" to "Have a garden full of butterflies",
        "Sleep in a hammock every night" to "Sleep in a tent every night",
        "Ride a horse to school" to "Ride a hot air balloon to school",
        "Know the answer to every quiz question" to "Win every board game you play",
        "Have a pool in your garden" to "Have a trampoline in your garden",
        "Live next to a library" to "Live next to a park",
        "Eat soup with a fork" to "Eat cereal with chopsticks",
        "Have a day on a farm" to "Have a day at a zoo",
        "Be a bird for a day" to "Be a fish for a day",
        "Have a pen pal on the other side of the world" to "Have a best friend next door",
        "Always find a coin on the street" to "Always find a good parking spot",
        "Cook a meal for a hundred people" to "Bake a cake as tall as you",
        "Have wheels instead of shoes" to "Have springs instead of shoes",
        "Ski down a snowy hill" to "Surf on a gentle wave",
        "Spend a night in a cave" to "Spend a night on a boat",
        "Have a secret door in your room" to "Have a slide from your room to the kitchen",
        "Be in a band" to "Be in a play",
        "Always be five minutes early" to "Always be five minutes late",
        "Have a rainbow follow you" to "Have a small cloud that gives shade",
        "Find a treasure chest" to "Find a secret garden",
        "Never get lost" to "Never lose your keys",
        "Be able to paint with light" to "Be able to sculpt with sound",
        "Sing every word you say for a day" to "Dance every step you take for a day",
        "Spend a day in a bakery" to "Spend a day in a toy shop",
        "Have a pet turtle that lives for 100 years" to "Have a pet rabbit that does tricks",
        "Wake up to birdsong" to "Wake up to the smell of fresh bread",
        "Travel by train across a country" to "Travel by bike across a country",
        "Be able to cook any dish perfectly" to "Be able to fix anything that breaks",
        "Have a lemonade fountain at home" to "Have a hot chocolate tap at home",
        "Live on a small island with a palm tree" to "Live in a cabin in a snowy forest",
        "Find out what your pet is thinking" to "Find out what the stars are saying",
        "Have one big birthday party" to "Have twelve small birthday treats",
    )
}
