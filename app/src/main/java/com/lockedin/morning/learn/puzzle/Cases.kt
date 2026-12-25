package com.lockedin.morning.learn.puzzle

import kotlin.random.Random

/** Sort claims against a short text while the time for each claim gets shorter. */
internal object ClaimRace {
    enum class Bin(val label: String) {
        YES("Supported"),
        OPEN("Uncertain"),
        NO("Contradicted"),
    }

    class Claim(val text: String, val bin: Bin, val why: String)

    class Source(val title: String, val text: String, val claims: List<Claim>)

    fun seconds(step: Int) = maxOf(7, 15 - step * 2)

    val sources =
        listOf(
            Source(
                "The school garden",
                "Class 8B planted 40 bean seeds on Monday. Half of the seeds got water each day. The other half got water on Monday only. After ten days, 17 of the watered seeds and 6 of the dry seeds had leaves. All pots stood at the same window.",
                listOf(
                    Claim("Each group had 20 seeds.", Bin.YES, "Half of 40 is 20."),
                    Claim("The two groups got different light.", Bin.NO, "All pots stood at the same window."),
                    Claim("Beans need more water than peas.", Bin.OPEN, "The text says nothing about peas."),
                    Claim("Some seeds grew leaves without daily water.", Bin.YES, "Six of the dry seeds had leaves."),
                    Claim("Every watered seed grew leaves.", Bin.NO, "It was 17 of 20."),
                    Claim("All the dry seeds were dead after ten days.", Bin.OPEN, "No leaves after ten days does not show that a seed is dead."),
                ),
            ),
            Source(
                "The night bus",
                "From March, line 9 runs until 1 am on Fridays and Saturdays. Before, the last bus left at 11 pm. In April, 2,300 people used the late buses. The city pays for the test until September and then decides.",
                listOf(
                    Claim("A bus of line 9 runs at midnight on Saturday in April.", Bin.YES, "It runs until 1 am from March."),
                    Claim("The late buses run each night.", Bin.NO, "They run on Fridays and Saturdays."),
                    Claim("The late bus will stop in October.", Bin.OPEN, "The city has not decided yet."),
                    Claim("The late buses made the streets safer.", Bin.OPEN, "The text gives no numbers about safety."),
                    Claim("In February, the last bus left at 11 pm.", Bin.YES, "That was the time before March."),
                    Claim("The passengers pay all costs of the test.", Bin.NO, "The city pays for the test."),
                ),
            ),
            Source(
                "The old bridge",
                "Engineers closed the wooden bridge on 4 May after they found rot in two of its six beams. The beams are from 1987. The deck was new in 2019. A repair needs both beams replaced. The town has asked three companies for a price.",
                listOf(
                    Claim("Four beams had no rot that the engineers found.", Bin.YES, "They found rot in two of six beams."),
                    Claim("The deck is older than the beams.", Bin.NO, "The deck is from 2019, the beams are from 1987."),
                    Claim("The repair starts in June.", Bin.OPEN, "The town has only asked for prices."),
                    Claim("Rain caused the rot.", Bin.OPEN, "The text does not give a cause."),
                    Claim("The bridge was open on 5 May.", Bin.NO, "It closed on 4 May."),
                    Claim("More than one company can offer a price.", Bin.YES, "The town asked three companies."),
                ),
            ),
            Source(
                "The reading test",
                "Sixty adults read the same article. Thirty read it on paper and thirty on a phone. Each person chose the version. The paper group answered 7.1 of 10 questions correctly. The phone group answered 6.4. Reading time was not measured.",
                listOf(
                    Claim("The paper group had the higher average score.", Bin.YES, "7.1 is more than 6.4."),
                    Claim("Paper caused the better score.", Bin.OPEN, "People chose their version, so the groups may differ in other ways."),
                    Claim("The phone group read faster.", Bin.OPEN, "Nobody measured the time."),
                    Claim("The researchers put each person in a group.", Bin.NO, "Each person chose."),
                    Claim("The groups had the same size.", Bin.YES, "Both had thirty people."),
                    Claim("The two groups read different articles.", Bin.NO, "All read the same article."),
                ),
            ),
        )
}

/** Choose the strongest fair version of the other side before you answer it. */
internal object FairDebate {
    class Version(val text: String, val fair: Boolean, val why: String)

    class Round(val topic: String, val said: String, val versions: List<Version>)

    val rounds =
        listOf(
            Round(
                "School should start later",
                "“Later start? Then sport ends in the dark, and my parents cannot drive me.”",
                listOf(
                    Version("You just do not like change.", false, "This attacks the person. It leaves out both reasons."),
                    Version("A later start moves problems to the afternoon and to families with fixed work times, so the gain in sleep must be larger than that cost.", true, "It keeps both reasons and shows what the other side must prove."),
                    Version("Sport matters more than sleep.", false, "Nobody said that. It is easier to attack than the real point."),
                ),
            ),
            Round(
                "The library should remove its fines",
                "“Without fines, the popular books never come back.”",
                listOf(
                    Version("Fines give people a reason to return shared books on time, and other readers lose when that reason is gone.", true, "It names the purpose of the fine and who is hurt without it."),
                    Version("People who return books late are bad people.", false, "It adds a judgement that the speaker did not make."),
                    Version("The library wants to earn money.", false, "It replaces the reason with a different motive."),
                ),
            ),
            Round(
                "Phones should be allowed at lunch",
                "“Then nobody talks to each other any more.”",
                listOf(
                    Version("Phones are evil.", false, "This is far more extreme than the statement."),
                    Version("You think that every student is addicted.", false, "The statement is about talk at lunch, not about addiction."),
                    Version("Lunch is one of the few shared breaks, and phones could replace talks that shy students do not start in another place.", true, "It gives the worry its best reason and stays with the topic."),
                ),
            ),
            Round(
                "The town should close the centre to cars",
                "“My grandmother cannot walk that far.”",
                listOf(
                    Version("One grandmother is not important for a whole town.", false, "It makes an example small and ignores the group behind it."),
                    Version("A ban can shut out people who cannot walk far, so a fair plan needs another way for them to get there.", true, "It sees the general point in the personal example."),
                    Version("You want cars on every street.", false, "The speaker did not ask for that."),
                ),
            ),
            Round(
                "Homework should have no marks",
                "“If it does not count, I will not do it, and most people are like me.”",
                listOf(
                    Version("Marks give many students the push to practise, so without marks the students who need practice most may do less.", true, "It turns a personal confession into the strongest general reason."),
                    Version("You are lazy.", false, "It is about the person, not about the plan."),
                    Version("Students only learn for marks.", false, "The speaker talked about doing homework, not about all learning."),
                ),
            ),
        )
}

/** Name the exact error in an argument, or let it stand. */
internal object Court {
    val errors =
        listOf(
            "Too few examples",
            "After, so because of",
            "Attack on the person",
            "Only two choices",
            "Goes in a circle",
            "Many people think so",
            "No error",
        )

    class Line(val who: String, val text: String, val error: Int, val why: String)

    val lines =
        listOf(
            Line("Prosecutor", "Two students from that school were rude to me. The whole school has no manners.", 0, "Two students cannot stand for a whole school."),
            Line("Defender", "The new guard started on Monday. On Tuesday the bike was gone. The guard is the reason.", 1, "One thing came after the other. That alone does not show a cause."),
            Line("Prosecutor", "Do not believe this map maker. He failed his driving test.", 2, "A driving test says nothing about his maps."),
            Line("Defender", "Either you free my client, or you hate justice.", 3, "There are other choices, for example a small fine."),
            Line("Prosecutor", "The witness tells the truth, because she would never say something false.", 4, "The reason repeats the claim in other words."),
            Line("Defender", "Everybody in town says that the cellar is haunted, so it is.", 5, "The number of believers is not evidence for the claim."),
            Line("Prosecutor", "The door has one key. The accused had it all evening. The lock has no damage. So the accused could open the door.", 6, "The conclusion says only “could”, and the facts support that."),
            Line("Defender", "My uncle smoked and lived to 95. Smoking is not a risk.", 0, "One person says little about a risk for many."),
            Line("Prosecutor", "The letter is real, because it says at the top that it is real.", 4, "The letter is used as proof for itself."),
            Line("Defender", "The camera shows 9:05 and is five minutes fast. So the picture is from 9:00.", 6, "The step from 9:05 to 9:00 is correct."),
            Line("Prosecutor", "Since the café opened, there is more rain. The café must close.", 1, "Two things at the same time do not show that one makes the other."),
            Line("Defender", "We buy the red car or we walk for the rest of our lives.", 3, "A different car, a bike or a bus are also possible."),
            Line("Prosecutor", "Her plan for the budget is wrong. Look at her shoes.", 2, "Her shoes are not a reason against the plan."),
            Line("Defender", "Most viewers voted that the bridge is safe, so no engineer needs to check it.", 5, "A vote cannot show how strong a bridge is."),
        )
}

/** A damaged poster: the shape of each block shows what stood there. */
internal object Poster {
    enum class Role(val cue: String) {
        TITLE("The largest letters are for the name of the event."),
        TEASE("The line right below the title explains it."),
        WHEN("The bold block with a calendar mark holds the date and the place."),
        ACTION("The filled button asks you to do something."),
        SMALL("The smallest letters are for conditions."),
    }

    /** Position and size as parts of the sheet. */
    class Block(val role: Role, val x: Float, val y: Float, val w: Float, val h: Float)

    val texts =
        listOf(
            listOf("Repair Café", "Bring it broken, take it home fixed", "Sat 14 March · 10:00 · Old Mill", "Book a table", "Children need an adult. No gas devices."),
            listOf("Night of Stars", "See Saturn with your own eyes", "Fri 9 October · 21:00 · Hill Park", "Reserve a telescope", "Moves to Saturday if there are clouds."),
            listOf("Loud Library", "One evening when nobody says “shh”", "Thu 5 June · 18:30 · Main hall", "Join a band", "Ear plugs are free at the desk."),
            listOf("Soup Swap", "Cook one pot, taste twelve", "Sun 2 November · 12:00 · School kitchen", "Add your recipe", "Write all allergens on your pot."),
        )
    private val layouts =
        listOf(
            listOf(Block(Role.TITLE, .08f, .1f, .84f, .2f), Block(Role.TEASE, .08f, .34f, .66f, .06f), Block(Role.WHEN, .08f, .55f, .6f, .11f), Block(Role.ACTION, .08f, .74f, .44f, .1f), Block(Role.SMALL, .08f, .91f, .7f, .03f)),
            listOf(Block(Role.WHEN, .1f, .07f, .6f, .1f), Block(Role.TITLE, .1f, .36f, .8f, .22f), Block(Role.TEASE, .1f, .61f, .7f, .06f), Block(Role.SMALL, .1f, .73f, .62f, .03f), Block(Role.ACTION, .1f, .83f, .8f, .1f)),
            listOf(Block(Role.ACTION, .5f, .06f, .42f, .09f), Block(Role.SMALL, .3f, .19f, .62f, .03f), Block(Role.WHEN, .32f, .42f, .6f, .11f), Block(Role.TITLE, .08f, .62f, .84f, .2f), Block(Role.TEASE, .24f, .86f, .68f, .06f)),
        )

    class Level(val blocks: List<Block>, val texts: List<String>, val order: List<Int>)

    fun make(seed: Int): Level {
        val r = Random(seed)
        return Level(layouts.random(r), texts[Math.floorMod(seed, texts.size)], (0..4).shuffled(r))
    }
}

/** A control panel that speaks another language. */
internal object Panel {
    enum class Tongue(val label: String) {
        ES("Spanish"),
        FR("French"),
        DE("German"),
    }

    /** What a tap does: red, blue, green, light, door, or a volume from 1 to 5. */
    data class Act(val what: String, val level: Int = 0)

    class Step(val text: String, val english: String, val acts: List<Act>)

    val labels =
        mapOf(
            Tongue.ES to mapOf("red" to "Rojo", "blue" to "Azul", "green" to "Verde", "light" to "Luz", "door" to "Puerta", "volume" to "Volumen"),
            Tongue.FR to mapOf("red" to "Rouge", "blue" to "Bleu", "green" to "Vert", "light" to "Lumière", "door" to "Porte", "volume" to "Volume"),
            Tongue.DE to mapOf("red" to "Rot", "blue" to "Blau", "green" to "Grün", "light" to "Licht", "door" to "Tür", "volume" to "Lautstärke"),
        )

    private fun colour(t: Tongue, c: String) =
        when (t) {
            Tongue.ES -> mapOf("red" to "rojo", "blue" to "azul", "green" to "verde")
            Tongue.FR -> mapOf("red" to "rouge", "blue" to "bleu", "green" to "vert")
            Tongue.DE -> mapOf("red" to "roten", "blue" to "blauen", "green" to "grünen")
        }.getValue(c)

    private fun number(t: Tongue, n: Int) =
        when (t) {
            Tongue.ES -> listOf("uno", "dos", "tres", "cuatro", "cinco")
            Tongue.FR -> listOf("un", "deux", "trois", "quatre", "cinq")
            Tongue.DE -> listOf("eins", "zwei", "drei", "vier", "fünf")
        }[n - 1]

    private fun press(t: Tongue, c: String, twice: Boolean): Step {
        val k = colour(t, c)
        val text =
            when (t) {
                Tongue.ES -> if (twice) "Pulsa dos veces el botón $k." else "Pulsa el botón $k."
                Tongue.FR -> if (twice) "Appuie deux fois sur le bouton $k." else "Appuie sur le bouton $k."
                Tongue.DE -> if (twice) "Drücke zweimal den $k Knopf." else "Drücke den $k Knopf."
            }
        return Step(text, "Press the $c button" + (if (twice) " twice." else "."), List(if (twice) 2 else 1) { Act(c) })
    }

    private fun light(t: Tongue, on: Boolean) =
        Step(
            when (t) {
                Tongue.ES -> if (on) "Enciende la luz." else "Apaga la luz."
                Tongue.FR -> if (on) "Allume la lumière." else "Éteins la lumière."
                Tongue.DE -> if (on) "Schalte das Licht ein." else "Schalte das Licht aus."
            },
            if (on) "Switch the light on." else "Switch the light off.",
            listOf(Act("light", if (on) 1 else 0)),
        )

    private fun door(t: Tongue, open: Boolean) =
        Step(
            when (t) {
                Tongue.ES -> if (open) "Abre la puerta." else "Cierra la puerta."
                Tongue.FR -> if (open) "Ouvre la porte." else "Ferme la porte."
                Tongue.DE -> if (open) "Öffne die Tür." else "Schließe die Tür."
            },
            if (open) "Open the door." else "Close the door.",
            listOf(Act("door", if (open) 1 else 0)),
        )

    private fun volume(t: Tongue, n: Int) =
        Step(
            when (t) {
                Tongue.ES -> "Pon el volumen en ${number(t, n)}."
                Tongue.FR -> "Mets le volume à ${number(t, n)}."
                Tongue.DE -> "Stelle die Lautstärke auf ${number(t, n)}."
            },
            "Set the volume to $n.",
            listOf(Act("volume", n)),
        )

    /** The light starts off, the door starts closed and the volume starts at 0. Each step changes something. */
    fun make(t: Tongue, seed: Int): List<Step> {
        val r = Random(seed)
        val colours = listOf("red", "blue", "green").shuffled(r)
        val pool =
            listOf(
                listOf(light(t, true), light(t, false)),
                listOf(door(t, true), door(t, false)),
                listOf(press(t, colours[0], r.nextBoolean())),
                listOf(press(t, colours[1], r.nextBoolean())),
                listOf(volume(t, r.nextInt(1, 6))),
            )
        val queues = pool.map { it.toMutableList() }
        return List(6) { queues.filter { it.isNotEmpty() }.random(r).removeAt(0) }
    }
}

/** One person describes shapes in words. The other person builds them. */
internal object Words {
    const val SIDE = 4
    val shapes = listOf("circle", "square", "triangle", "star")

    /** Cell to shape. */
    fun make(seed: Int): Map<Int, Int> {
        val r = Random(seed)
        return (0 until SIDE * SIDE).shuffled(r).take(4).zip(shapes.indices.shuffled(r)).toMap()
    }

    private val rowNames = listOf("top row", "second row", "third row", "bottom row")

    /** A description for one player: the first shape has a place, each other shape hangs on the one before. */
    fun describe(board: Map<Int, Int>): String {
        val items = board.entries.toList()
        fun steps(n: Int, less: String, more: String) =
            if (n == 0) null else "${kotlin.math.abs(n)} ${if (kotlin.math.abs(n) == 1) "step" else "steps"} ${if (n < 0) less else more}"
        val first = items.first()
        val side = listOf("at the left edge", "one step from the left edge", "one step from the right edge", "at the right edge")[first.key % SIDE]
        return items
            .mapIndexed { i, (cell, shape) ->
                if (i == 0) "Put the ${shapes[shape]} in the ${rowNames[cell / SIDE]}, $side."
                else {
                    val (old, oldShape) = items[i - 1]
                    val way = listOfNotNull(steps(cell / SIDE - old / SIDE, "up", "down"), steps(cell % SIDE - old % SIDE, "left", "right"))
                    "From the ${shapes[oldShape]}, go ${way.joinToString(" and ")}. Put the ${shapes[shape]} there."
                }
            }
            .joinToString("\n")
    }

    /** Shapes on the right cell. */
    fun score(goal: Map<Int, Int>, built: Map<Int, Int>) = goal.count { (c, s) -> built[c] == s }

    /** The same picture, but moved as one block. */
    fun moved(goal: Map<Int, Int>, built: Map<Int, Int>): Boolean {
        if (built.size != goal.size || built == goal) return false
        val at = built.entries.associate { it.value to it.key }
        val moves = goal.map { (c, s) -> val b = at[s] ?: return false; (b / SIDE - c / SIDE) to (b % SIDE - c % SIDE) }
        return moves.distinct().size == 1
    }
}
