package com.lockedin.morning.learn.world

import com.lockedin.morning.learn.kit.Shelf
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Places that grow with learning. Nothing here dies or shrinks when somebody has a break. */
internal object Journey {
    @Serializable data class Star(val name: String, val x: Float, val y: Float)

    @Serializable data class Line(val a: Int, val b: Int, val why: String)

    @Serializable data class Secret(val cell: Int, val question: String, val answer: String)

    @Serializable data class Find(val file: String, val idea: String, val note: String, val day: Long)

    /** [note] is what the learner would do differently now. */
    @Serializable data class Chapter(val title: String, val text: String, val day: Long, val note: String = "")

    @Serializable data class Fact(val part: String, val value: Int, val sentence: String)

    @Serializable data class Place(val name: String, val source: String, val facts: List<Fact> = emptyList())

    @Serializable data class Offer(val who: String, val role: String, val text: String)

    @Serializable data class Trip(val id: String, val goal: String, val offers: List<Offer> = emptyList())

    @Serializable
    data class World(
        val term: String = "This term",
        val goal: String = "",
        val chapters: List<Chapter> = emptyList(),
        val stars: List<Star> = emptyList(),
        val lines: List<Line> = emptyList(),
        val scene: Map<Int, Int> = emptyMap(),
        val secret: Secret? = null,
        val finds: List<Find> = emptyList(),
        val place: Place? = null,
        val trips: List<Trip> = emptyList(),
        val pages: List<Int> = emptyList(),
        val taught: List<Int> = emptyList(),
        val invited: Boolean = false,
        /** 12 × 12 cells of a hat for Pip. */
        val hat: List<String> = emptyList(),
        val ends: List<String> = emptyList(),
        val built: List<Int> = emptyList(),
    )

    @Serializable data class Book(val now: World = World(), val old: List<World> = emptyList())

    val shelf = Shelf("journey", Book.serializer()) { Book() }

    @Serializable data class Scene(val from: String, val scene: Map<Int, Int>, val secret: Secret)

    /** Puts the full world away. It stays open for a visit, but it does not change again. */
    fun newTerm(b: Book, name: String) = Book(World(term = name, goal = b.now.goal, invited = b.now.invited, hat = b.now.hat), listOf(b.now) + b.old)

    // ---- Pond: each way to study feeds its own species ----
    data class Species(val name: String, val method: String, val step: Int)

    val POND = listOf(Species("Water lilies", "card reviews", 25), Species("Fish", "finished lessons", 2), Species("Reeds", "minutes of focus", 60), Species("Frogs", "own explanations", 2), Species("Dragonflies", "practical attempts", 2), Species("Snails", "written notes", 3))

    fun crowd(counts: List<Int>) = POND.mapIndexed { i, s -> (counts.getOrElse(i) { 0 } / s.step).coerceAtMost(12) }

    // ---- Building material ----
    val BLOCKS = listOf("Grass", "Wood", "Stone", "Glass", "Water", "Light")

    fun stock(reviews: Int, lessons: Int, focus: Int, skills: Int, used: Map<Int, Int>): List<Int> {
        val got = listOf(12 + reviews / 5, 4 + lessons * 2, 4 + focus / 20, skills * 3, 2 + reviews / 20, lessons / 2 + skills)
        return got.mapIndexed { i, n -> n - used.values.count { it == i } }
    }

    // ---- Dive ----
    data class Zone(val name: String, val from: Int, val needs: Int, val about: String)

    val SEA = listOf(Zone("Sunlight", 0, 0, "Basic questions"), Zone("Twilight", 200, 3, "Questions that you answer from memory"), Zone("Midnight", 1000, 8, "Questions that you missed before"), Zone("Abyss", 4000, 15, "Explain it in your own words"), Zone("Trench", 6000, 24, "Connect it with a second idea"))

    fun depth(right: Int) = SEA.last { right >= it.needs }

    // ---- Wrong ideas that Pip has ----
    data class Belief(val says: String, val teach: List<String>, val right: Int, val after: String)

    val BELIEFS =
        listOf(
            Belief("Summer is warm because the Earth is nearer to the Sun.", listOf("Then the north and the south would have summer together. They do not.", "The Sun is very hot.", "Summer days are longer in books."), 0, "Oh! So the tilt decides it, because it changes the angle of the light."),
            Belief("A heavy ball falls faster than a light one of the same size.", listOf("Heavy things are stronger.", "Drop both. The larger force must also move more mass, so both land together.", "Balls are round."), 1, "So the two effects cancel. I will test it from the stairs!"),
            Belief("Plants get their weight from the soil.", listOf("Plants are green.", "Soil contains minerals.", "Weigh the pot. The soil stays almost the same, while the tree gets heavy: most of its mass comes from air and water."), 2, "A tree is made of air? I must tell the birds."),
            Belief("After five heads, tails is more likely.", listOf("The coin has no memory. The next throw is one half again.", "You must throw it harder.", "Six heads never occur."), 0, "So the coin does not owe me anything."),
            Belief("0.35 is more than 0.4, because 35 is more than 4.", listOf("Decimals are short.", "Write 0.4 as 0.40. Now compare 35 and 40 hundredths.", "You must count all digits."), 1, "Same places first, then compare. Clear!"),
            Belief("The Great Wall is easy to see from the Moon.", listOf("The Moon is bright.", "It is very long.", "It is only some metres wide. From the Moon, this is like a hair from kilometres away."), 2, "Long is not the same as wide. Good."),
            Belief("If I read the page four times, I know it.", listOf("Reading makes it familiar. Close the page and write it down: this shows what you know.", "Read it five times.", "Read it faster."), 0, "Uh, I could write only two lines. I will practise this way now."),
            Belief("Salt makes water boil much sooner.", listOf("Salt is white.", "Salt raises the boiling point a little. It is in the water for the taste.", "Hot water is dangerous."), 1, "So my soup was never faster. It was only salty."),
        )

    // ---- Discoveries and who built on whom ----
    data class Mind(val name: String, val year: Int, val made: String, val from: Map<String, String>)

    val MINDS =
        listOf(
            Mind("Ibn al-Haytham", 1021, "Tests for how light and sight work", emptyMap()),
            Mind("Gutenberg", 1450, "Printing with movable metal type in Europe", emptyMap()),
            Mind("Copernicus", 1543, "A model with the Sun in the centre", mapOf("Gutenberg" to "Print spread his book across Europe.")),
            Mind("Galileo", 1610, "Moons of Jupiter, seen with a telescope", mapOf("Copernicus" to "He defended the Sun-centred model.")),
            Mind("Kepler", 1609, "Planets move on ellipses", mapOf("Copernicus" to "He corrected the circles of this model.", "Ibn al-Haytham" to "His optics continued the Arabic work, which he read in Latin.")),
            Mind("Newton", 1687, "One law of gravity for apples and planets", mapOf("Kepler" to "The law explains his ellipses.", "Galileo" to "He used his work on motion.")),
            Mind("Volta", 1800, "The first battery", emptyMap()),
            Mind("Faraday", 1831, "A moving magnet makes a current", mapOf("Volta" to "His experiments needed a steady current from a battery.")),
            Mind("Maxwell", 1865, "Light is an electromagnetic wave", mapOf("Faraday" to "He put the field lines into equations.")),
            Mind("Hertz", 1887, "Radio waves in the laboratory", mapOf("Maxwell" to "He tested what the equations predicted.")),
            Mind("Marconi", 1901, "A radio signal across the Atlantic", mapOf("Hertz" to "He made the laboratory waves travel far.")),
            Mind("Einstein", 1905, "Special relativity", mapOf("Maxwell" to "The constant speed of light in the equations was the start.", "Newton" to "He changed the ideas of space and time.")),
            Mind("Lovelace", 1843, "A published program for a planned machine", emptyMap()),
            Mind("Turing", 1936, "A model of what each computer can do", mapOf("Lovelace" to "In 1950 he answered her claim about what machines can start.")),
            Mind("Shannon", 1948, "Information measured in bits", mapOf("Turing" to "They met in 1943 and discussed machines that think.")),
            Mind("Berners-Lee", 1989, "The World Wide Web", mapOf("Shannon" to "Digital networks use his theory.", "Turing" to "It needs general computers.")),
        )

    // ---- Lost pages: put the argument together again ----
    data class Page(val title: String, val lines: List<String>)

    val PAGES =
        listOf(
            Page("The doctor’s page", listOf("In one ward, many more mothers died than in the other.", "Doctors came to this ward directly from the dissection room.", "So something on their hands could carry the illness.", "The doctors then had to wash their hands in chlorinated lime.", "Deaths fell to a small part, which supports the idea.")),
            Page("The map page", listOf("Many people in one part of London had cholera.", "A map showed that most of the deaths were near one water pump.", "Workers at a brewery nearby drank other water and stayed well.", "So the water, not the air, was the likely cause.", "The parish then took the handle from the pump.")),
            Page("The bridge page", listOf("A bridge deck had thin and solid sides.", "Wind had to go around these sides and pushed the deck.", "A small twist gave the wind more area to push.", "So each twist made the next one larger, until the deck broke.", "Later decks let the wind pass or had a flatter shape.")),
            Page("The forest page", listOf("Wolves had been absent from the park for about 70 years.", "In that time, elk ate many young trees near the rivers.", "Then the wolves came back, and the number of elk fell.", "At some places the young trees grew tall again.", "But weather and hunting also changed, so the wolves explain only a part.")),
            Page("The price page", listOf("A shop lowered the price of bread and sold more loaves.", "The owner said that the low price was the reason.", "But in the same week the other bakery in the street was closed.", "So two changes happened together.", "Only a second week with the open bakery can separate them.")),
        )

    fun mix(n: Int, seed: Int): List<Int> = generateSequence(seed) { it + 1 }.map { (0 until n).shuffled(Random(it)) }.first { it != (0 until n).toList() }

    // ---- Stories with a choice ----
    /** [topic] 0 to 2: which kind of question opens this door. */
    data class Door(val text: String, val to: String)

    data class Room(val text: String, val doors: List<Door> = emptyList(), val lock: Boolean = false)

    data class Story(val title: String, val short: Boolean, val rooms: Map<String, Room>)

    val STORIES =
        listOf(
            Story("The silent observatory", false, mapOf(
                "start" to Room("The telescope on the hill sent the same picture for nine nights. The astronomer is gone, and a cup of tea is still warm. What do you want to find out first?", listOf(Door("Was the picture changed?", "image"), Door("Who was here last?", "people"), Door("Does the telescope still work?", "machine"))),
                "image" to Room("The stars in the picture are right for July. It is now March. Somebody uses an old photo. The archive has a lock.", listOf(Door("Open the archive", "archive")), true),
                "people" to Room("The visitor book has two names. One of them signs with the left hand, and the cup stands left of the keyboard.", listOf(Door("Compare the signatures", "sign")), true),
                "machine" to Room("The motor is warm, so the telescope moves. But the cable to the screen goes into another room.", listOf(Door("Follow the cable", "cable")), true),
                "archive" to Room("One photo is missing: the night of 12 July. A note says: “They will take it from me. Look where it points.”", listOf(Door("Point the telescope at the July field", "end1"), Door("Report the missing photo", "end2")), true),
                "sign" to Room("The left-handed visitor is the astronomer’s sister. She does not answer the phone, but her car is behind the dome.", listOf(Door("Knock at the dome", "end1"), Door("Wait for her at the car", "end3")), true),
                "cable" to Room("In the small room a recorder plays the July picture again and again. The real picture goes to a printer. There are nine pages.", listOf(Door("Put the nine pages in order", "end1"), Door("Stop the recorder", "end2")), true),
                "end1" to Room("A weak point moves through all nine nights: a new comet. The astronomer hid it until the measurement was safe. She sits in the dome with her sister and laughs. “You asked good questions. Do you want to choose its name?”"),
                "end2" to Room("The alarm starts and the astronomer runs in. She was only one night away from a proof. She is not angry, but the comet will have two discoverers now, and the other one is faster."),
                "end3" to Room("The sister comes back at dawn with fresh bread. She tells you about the comet. You saw nothing yourself, but you know which question you will ask next time."))),
            Story("The village without a well", false, mapOf(
                "start" to Room("The water of a village tastes strange since Monday. You can stay for one day. Which question do you follow?", listOf(Door("What changed upstream?", "river"), Door("Who became ill, and where?", "houses"), Door("What is in the water?", "test"))),
                "river" to Room("Two kilometres up, a field got new fertiliser. Next to it, a pipe is broken since the storm.", listOf(Door("Follow the pipe", "pipe")), true),
                "houses" to Room("Eleven houses have a problem. Ten of them use the north tap. One family fetched water from a neighbour.", listOf(Door("Check the north tap", "pipe")), true),
                "test" to Room("The strip shows much nitrate and no metal. The south tap is clean.", listOf(Door("Compare the two taps", "pipe")), true),
                "pipe" to Room("The crack lies between the field and the north tap. It rains tomorrow. What do you tell the village?", listOf(Door("Close the north tap now and repair the pipe", "end1"), Door("Ask the farmer to stop, and leave the tap open", "end2")), true),
                "end1" to Room("The village drinks from the south tap for three days. A second test is clean, and they paint your question on the well house."),
                "end2" to Room("The farmer stops, but the ground is still full. After the rain the taste is stronger. They close the tap on Thursday. The cause was right, but the answer was too slow."))),
            Story("Ten minutes in the clock tower", true, mapOf(
                "start" to Room("The clock stands still at 11:50, and the wedding starts at noon. You are alone in the tower.", listOf(Door("Look at the weights", "weight"), Door("Look at the wheels", "wheel"))),
                "weight" to Room("The rope is free, but the weight lies on the floor. Nobody wound it up.", listOf(Door("Turn the handle", "end1")), true),
                "wheel" to Room("A pigeon built a nest between two wheels. There is one egg.", listOf(Door("Move the nest gently", "end1"), Door("Ring the bell by hand", "end2")), true),
                "end1" to Room("The wheels start, and the bell rings at noon exactly. Nobody will ever know. You do."),
                "end2" to Room("You pull the rope twelve times. It sounds a little crooked, and everybody loves it. The pigeon stays."))),
            Story("Last train to the coast", true, mapOf(
                "start" to Room("The board at the station is broken. Three trains wait, and one of them goes to the coast.", listOf(Door("Ask what the people carry", "bags"), Door("Read the old map", "map"))),
                "bags" to Room("At track 2 people have towels. At track 3 they have skis.", listOf(Door("Take track 2", "end1"), Door("Take track 1", "end2")), true),
                "map" to Room("The line to the coast leaves the station to the south. Only one engine faces south.", listOf(Door("Take the train with this engine", "end1")), true),
                "end1" to Room("After an hour you smell salt. The sea is grey and wide, and the beach is empty."),
                "end2" to Room("The train goes to a museum of maps. It is raining, and you stay until it closes. It was not the plan. It was good."))),
        )

    // ---- Shared expedition ----
    val ROLES = listOf("Route: how do we get there?", "Water and food: what do we need?", "Weather: what can go wrong?", "People: whom do we meet, and how do we speak?", "Discovery: what do we want to measure?")

    /** The team can leave when three people brought three different kinds of knowledge. */
    fun ready(t: Trip) = t.offers.map { it.role }.distinct().size >= 3 && t.offers.map { it.who.trim().lowercase() }.distinct().size >= 2

    fun join(a: Trip, b: Trip) = a.copy(offers = (a.offers + b.offers).distinctBy { it.who.trim().lowercase() to it.role })

    // ---- Workshop: a ball on a grid ----
    data class Level(val w: Int, val h: Int, val start: Int, val goal: Int, val walls: Set<Int>, val say: String)

    val TOOLS = listOf("Ramp →", "Ramp ←", "Fan ↑", "Spring", "Magnet")

    val LEVELS =
        listOf(
            Level(8, 7, 0, 6 * 8 + 3, emptySet(), "The ball falls. Lead it to the flag."),
            Level(8, 7, 1, 6 * 8 + 7, setOf(4 * 8 + 1, 4 * 8 + 2, 4 * 8 + 3), "A shelf is in the way."),
            Level(8, 7, 7, 6 * 8, setOf(3 * 8 + 4, 3 * 8 + 5, 3 * 8 + 6, 3 * 8 + 7), "To the left this time."),
            Level(8, 7, 0, 2 * 8 + 6, setOf(5 * 8, 5 * 8 + 1, 5 * 8 + 2, 5 * 8 + 3, 5 * 8 + 4), "The flag is high. You need a push up."),
            Level(8, 7, 3, 6 * 8 + 5, setOf(2 * 8 + 3, 2 * 8 + 4, 4 * 8 + 5, 4 * 8 + 6, 4 * 8 + 7), "Two shelves, one ball."),
        )

    /** The way of the ball. It falls, rolls over a ramp to the side, and a fan lifts it. */
    fun roll(l: Level, tools: Map<Int, Int>): List<Int> {
        var x = l.start % l.w
        var y = l.start / l.w
        var side = 0
        var up = 0
        val way = mutableListOf(l.start)
        repeat(80) {
            if (y * l.w + x == l.goal) return way
            when (tools[y * l.w + x]) { 0 -> side = 1; 1 -> side = -1; 2 -> up = 4; 3 -> { up = 2; if (side == 0) side = 1 }; 4 -> { side = 0; up = 0 } }
            fun free(a: Int, b: Int) = a in 0 until l.w && b in 0 until l.h && b * l.w + a !in l.walls
            val nx: Int
            val ny: Int
            if (up > 0 && free(x, y - 1)) { up--; nx = x; ny = y - 1 }
            else if (tools[y * l.w + x] !in 0..1 && up == 0 && way.size > 1 && way[way.size - 2] == (y + 1) * l.w + x && side != 0 && free(x + side, y)) { nx = x + side; ny = y }
            else if (tools[y * l.w + x] in 0..1 && free(x + side, y)) { nx = x + side; ny = y }
            else { up = 0; if (free(x, y + 1)) { nx = x; ny = y + 1 } else if (side != 0 && free(x + side, y)) { nx = x + side; ny = y } else return way }
            x = nx
            y = ny
            way += y * l.w + x
        }
        return way
    }

    fun solved(l: Level, tools: Map<Int, Int>) = roll(l, tools).last() == l.goal

    /** A place from facts. A fact needs a sentence that is really in the source. */
    val PARTS = listOf("Columns" to 12, "Floors" to 5, "Towers" to 4, "Doors" to 6, "Arches" to 8, "Dome" to 1)

    fun sentences(text: String) = text.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }.filter { it.length > 12 }

    fun supports(sentence: String, part: String): Boolean {
        val roots = mapOf("Columns" to listOf("column", "pillar"), "Floors" to listOf("floor", "storey", "stories", "level", "tier"), "Towers" to listOf("tower", "minaret", "turret"), "Doors" to listOf("door", "gate", "entrance", "portal"), "Arches" to listOf("arch", "vault"), "Dome" to listOf("dome", "cupola"))
        return roots.getValue(part).any { sentence.contains(it, true) }
    }
}
