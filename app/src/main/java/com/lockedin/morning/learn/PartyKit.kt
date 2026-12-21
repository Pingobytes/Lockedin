package com.lockedin.morning.learn

import kotlin.math.floor
import kotlin.math.pow
import kotlin.random.Random

/** Picks from a list with no repeat until every item is used. [used] is a comma list of indexes ("3,0,7"). */
object NoRepeat {
    /** Returns the new index and the new used list. When all items are used, the round starts again and skips the last one. */
    fun next(size: Int, used: String, rnd: Random): Pair<Int, String> {
        require(size > 0)
        val done = used.split(',').mapNotNull { it.toIntOrNull() }.filter { it in 0 until size }
        var free = (0 until size).filter { it !in done }
        var keep = done
        if (free.isEmpty()) {
            val last = done.lastOrNull()
            keep = emptyList()
            free = (0 until size).filter { size == 1 || it != last }
        }
        val pick = free[rnd.nextInt(free.size)]
        return pick to (keep + pick).joinToString(",")
    }
}

/** Truth or dare: kind, silly and safe. */
object TruthDare {
    val TRUTHS = listOf(
        "What is your favourite smell in the whole world?",
        "What is the silliest thing you have ever been afraid of?",
        "What is the best present you ever got?",
        "Which food would you never eat again?",
        "What was your favourite toy as a child?",
        "If you could have any pet, which one would you choose?",
        "What is your favourite joke?",
        "What song do you sing in the shower?",
        "What is the funniest word you know?",
        "Which cartoon character are you most like?",
        "What is the strangest food you like?",
        "If you could visit any place tomorrow, where would you go?",
        "What is one thing that always makes you laugh?",
        "What would you name a pet dragon?",
        "What is your favourite day of the year, and why?",
        "Which superpower would you pick for one day?",
        "What is the best dream you can remember?",
        "What is the funniest thing you saw this year?",
        "If you were a vegetable, which one would you be?",
        "What is your favourite thing to do on a rainy day?",
        "What is the nicest thing someone did for you?",
        "What is something you are very good at?",
        "What is your favourite sound?",
        "If you could swap lives with an animal for a day, which animal?",
        "What is the most fun place you have ever been?",
        "Which game could you play all day?",
        "What is your best tip for a bad day?",
        "What would you do with a free day and no plans?",
        "What is the silliest nickname you have had?",
        "Which fruit is the funniest to say out loud?",
        "If you could meet any cartoon character, who would it be?",
        "What is your favourite way to spend a Sunday?",
        "What was the funniest thing that happened to you at school or work?",
        "What would you put in a sandwich that nobody has tried?",
        "What is a small thing that makes you happy?",
        "Which animal would be the best at your job?",
        "What is your favourite thing about the people in this room?",
        "What is the best snack in the world?",
        "What is the funniest face you can pull? Describe it.",
        "If you could invent one gadget, what would it do?",
        "What was the last thing that made you smile?",
        "What is your favourite season, and why?",
        "Which movie or show could you watch again and again?",
        "What is a silly thing you believed when you were small?",
        "What would your superhero name be?",
        "Which colour makes you feel happy?",
        "What is the best birthday you have had?",
        "If you ran a zoo, which animal would you add first?",
        "What is the most useless talent you have?",
        "What is your favourite thing to cook or eat for breakfast?",
        "If you could talk to one animal, which one would it be?",
        "What is the best thing about where you live?",
        "Which board game or card game do you like best?",
        "What would you do if you found a treasure map?",
        "What is one thing you want to learn this year?",
        "What is the funniest thing a pet has done?",
        "Which ice cream flavour would you invent?",
        "What is your favourite place to relax?",
        "What would you wish for if a friendly genie gave you one wish?",
        "What is the kindest thing you could do for someone today?",
    )
    val DARES = listOf(
        "Make up a short song about a banana. Sing it.",
        "Walk like a penguin to the other side of the room.",
        "Say the alphabet backwards as far as you can.",
        "Talk like a robot until your next turn.",
        "Do ten jumping jacks.",
        "Pretend to be a cat for 20 seconds.",
        "Balance a spoon on your nose, or try for 10 seconds.",
        "Say a tongue twister three times fast.",
        "Do your best impression of a famous cartoon animal.",
        "Hop on one foot and count to ten.",
        "Give someone in the room a friendly compliment.",
        "Tell a joke. Try not to laugh.",
        "Dance for 15 seconds with no music.",
        "Make the funniest face you can and hold it for 10 seconds.",
        "Speak in a whisper until your next turn.",
        "Draw a picture of the person on your left with your eyes closed.",
        "Act out brushing your teeth in slow motion.",
        "Walk across the room with a book on your head, or an imaginary one.",
        "Make an animal sound. The group guesses the animal.",
        "Pretend to be a news reader and tell a made-up story about a lost sock.",
        "Do a slow-motion victory dance.",
        "Spell your name using only your elbow in the air.",
        "Sing the happy birthday song like an opera singer.",
        "Say the name of three fruits with a very deep voice.",
        "Clap a rhythm and let the group copy it.",
        "Stand like a statue for 15 seconds. The group tries to make you smile.",
        "Pretend you are a chef and describe a made-up soup.",
        "Name five animals that live in the sea in 10 seconds.",
        "Do an impression of a sleepy sloth.",
        "Say hello to everyone in a different silly voice.",
        "Do a cartwheel, or a very small hop if you prefer.",
        "Act like a tree in the wind for 15 seconds.",
        "Make up a new handshake with the person next to you.",
        "Pretend to be a superhero and say your catchphrase.",
        "Tell the group about your day in only three words.",
        "Try to touch your nose with your tongue. Then laugh.",
        "Move like a snail around the room.",
        "Say a sentence with a made-up word. The group guesses what it means.",
        "Pretend to be a pirate for one minute.",
        "Make a paper hat from any paper nearby and wear it for one round.",
        "Hold a plank for 15 seconds, or as long as you comfortably can.",
        "Say the days of the week in a funny accent.",
        "Mime a favourite hobby. The group guesses it.",
        "Pretend to be a bird learning to fly.",
        "Stack five small things on top of each other, as high as you can.",
        "Pat your head and rub your tummy for 10 seconds.",
        "Say something nice about the person on your right.",
        "Tell the group your best animal fact.",
        "Make up a three-line poem about a cloud.",
        "Do a silly walk like a giraffe.",
        "Pretend you are a weather reporter on a very windy day.",
        "Count to twenty while smiling the whole time.",
        "Wave at everyone like a king or a queen.",
        "Give the group a one-minute lesson on how to yawn.",
        "Make a funny shape with your body. Hold it for 10 seconds.",
        "Sing a favourite song, but only hum it. The group guesses the song.",
        "Say 'red leather, yellow leather' five times fast.",
        "Pretend to be a very slow clock.",
        "Tell a tiny made-up story that has a dragon and a sandwich.",
        "Do a happy dance as if you have just won a game.",
    )
}

/** Charades and Pictionary: simple words, grouped. */
object Charades {
    val CATEGORIES: List<Pair<String, List<String>>> = listOf(
        "Animals" to listOf("Elephant", "Penguin", "Monkey", "Giraffe", "Kangaroo", "Frog", "Snake", "Butterfly", "Dolphin", "Spider",
            "Lion", "Rabbit", "Owl", "Crab", "Horse", "Chicken", "Bear", "Bat", "Duck", "Turtle", "Shark", "Cow", "Snail", "Camel", "Octopus", "Bee"),
        "Actions" to listOf("Brushing teeth", "Swimming", "Dancing", "Riding a bike", "Cooking", "Sleeping", "Painting a wall", "Playing guitar",
            "Climbing a ladder", "Washing a car", "Reading a book", "Fishing", "Sneezing", "Throwing a ball", "Skipping rope", "Digging a hole",
            "Taking a photo", "Walking a dog", "Blowing bubbles", "Mowing the lawn", "Juggling", "Rowing a boat", "Sweeping the floor", "Planting a seed", "Flying a kite"),
        "Things" to listOf("Umbrella", "Clock", "Bicycle", "Telephone", "Ladder", "Toothbrush", "Candle", "Scissors", "Bridge", "Kettle",
            "Camera", "Mirror", "Balloon", "Backpack", "Key", "Lamp", "Rocket", "Boat", "Window", "Chair", "Ball", "Bucket", "Spoon", "Book", "Hat", "Wheel"),
        "Jobs" to listOf("Teacher", "Doctor", "Farmer", "Firefighter", "Chef", "Pilot", "Builder", "Singer", "Painter", "Baker",
            "Bus driver", "Gardener", "Vet", "Dentist", "Postman", "Police officer", "Nurse", "Fisher", "Mechanic", "Dancer", "Clown", "Librarian", "Hairdresser", "Photographer", "Astronaut"),
        "Places" to listOf("Beach", "Library", "Zoo", "Supermarket", "Park", "Airport", "Farm", "Castle", "Museum", "Swimming pool",
            "Playground", "Forest", "Mountain", "Kitchen", "Bakery", "Train station", "Hospital", "School", "Island", "Desert", "Circus", "Campsite", "Cinema", "Bank", "Lighthouse"),
        "Food" to listOf("Pizza", "Banana", "Spaghetti", "Ice cream", "Popcorn", "Sandwich", "Pancakes", "Watermelon", "Cheese", "Carrot",
            "Cake", "Soup", "Egg", "Apple", "Sushi", "Hamburger", "Bread", "Corn", "Lemon", "Pumpkin", "Chocolate", "Grapes", "Noodles", "Potato", "Strawberry"),
    )
    const val SECONDS = 60
}

/** 20 questions helper. */
object Twenty {
    const val TOTAL = 20
    val IDEAS = listOf(
        "A bicycle", "A giraffe", "A piano", "A toothbrush", "An umbrella", "A pizza", "A lighthouse", "A penguin", "A kettle", "A rainbow",
        "A football", "A bridge", "A teapot", "A snowman", "A rocket", "A guitar", "A pair of scissors", "A butterfly", "A castle", "A banana",
        "A clock", "An elephant", "A hot air balloon", "A camera", "A bookshelf", "A turtle", "A windmill", "A sandwich", "A tractor", "A mirror",
        "A cactus", "A candle", "A submarine", "A sunflower", "A violin", "A backpack", "A bee", "A train", "A kite", "An ice cream cone",
    )
    /** Questions left after [log] (a string of Y and N, one letter per answer). */
    fun left(log: String): Int = (TOTAL - log.length).coerceIn(0, TOTAL)
}

/** Bingo caller. */
object Bingo {
    val LETTERS = "BINGO"
    /** Every number from 1 to [max] once, in a random order. */
    fun order(max: Int, rnd: Random): List<Int> = (1..max).shuffled(rnd)
    /** The letter for a 75-ball number: B 1-15, I 16-30, N 31-45, G 46-60, O 61-75. Empty for 90-ball games. */
    fun letter(n: Int, max: Int): String = if (max == 75 && n in 1..75) LETTERS[(n - 1) / 15].toString() else ""
}

/** Spin the bottle. 0 degrees is straight up. Angles turn clockwise. */
object Bottle {
    /** The player the bottle points at. Player 0 is at the top. [players] sit evenly round the circle, clockwise. */
    fun player(angle: Double, players: Int): Int {
        require(players >= 1)
        val a = ((angle % 360) + 360) % 360
        val slice = 360.0 / players
        return floor(a / slice + 0.5).toInt() % players
    }
    /** The angle where a bottle that starts at [from] ends: 2 to 5 full turns plus a random part of a turn. */
    fun target(from: Double, rnd: Random): Double = from + 720 + rnd.nextDouble() * 1080 + rnd.nextDouble() * 360
}

object IceBreakers {
    val LIGHT = listOf(
        "What is your favourite food?",
        "Which animal would you like as a pet?",
        "What is the best thing you ate this week?",
        "Do you like the morning or the evening more?",
        "What is your favourite colour, and why?",
        "Which season do you like best?",
        "What is a song you like right now?",
        "What is your favourite way to relax?",
        "Which movie can you watch again and again?",
        "Would you rather have a beach day or a forest walk?",
        "What is your favourite ice cream flavour?",
        "What is the best game you have played?",
        "Which hot drink do you like the most?",
        "What do you like to do on a free Saturday?",
        "Which fruit is your favourite?",
        "What was your favourite cartoon as a child?",
        "Would you rather read a book or watch a show?",
        "What is the last thing that made you laugh?",
        "Which sport is fun to watch?",
        "What is your favourite smell?",
        "Which city or town would you like to visit?",
        "Which hobby would you like to try?",
        "What is your favourite thing to do outside?",
        "What is your favourite kind of weather?",
        "Which pizza topping is the best?",
        "What was the last thing you cooked or baked?",
        "What is a small thing that makes your day better?",
        "What is your favourite board game or card game?",
        "What is the best snack for a long trip?",
        "Which famous place would you like to see?",
    )
    val MEDIUM = listOf(
        "What is something you learned recently?",
        "What is a skill you would like to have?",
        "Who taught you something important?",
        "What is the best advice you have got?",
        "What is a place that feels like home to you?",
        "What was your favourite class or subject, and why?",
        "What is a tradition you enjoy?",
        "If you could have dinner with anyone, who would it be?",
        "What is a goal you have for this year?",
        "What do you do when you need to focus?",
        "What is one thing you are proud of?",
        "What job would you try for one week?",
        "What is the best trip you have taken?",
        "What is something you would like to get better at?",
        "What was the best day of your last month?",
        "Which book or story has stayed with you?",
        "What is a habit that helps you?",
        "What is a kind thing someone did for you lately?",
        "What does a good weekend look like for you?",
        "What is a topic you could talk about for an hour?",
        "What is something small you are looking forward to?",
        "Who is someone you admire, and why?",
        "What is a thing you wish more people knew?",
        "Which talent do you wish you had?",
        "What would you do with an extra hour each day?",
        "What is your earliest happy memory?",
        "What do you like about your friends?",
        "If you could live in another time, when would it be?",
        "What is a smell or sound that brings back a memory?",
        "What is a dream you have had for a long time?",
    )
    val DEEP = listOf(
        "What makes you feel most like yourself?",
        "What is a moment that changed how you think?",
        "What would you tell your younger self?",
        "What do you want people to remember about you?",
        "What does a good life mean to you?",
        "When do you feel most calm?",
        "What is something you have forgiven, or want to?",
        "What is a fear you have worked through?",
        "What are you grateful for today?",
        "What do you need more of in your life?",
        "What is a choice you are glad you made?",
        "Who has helped you become who you are?",
        "What matters more to you than things you can buy?",
        "What does being a good friend mean to you?",
        "What would you do if you were not afraid to fail?",
        "What is a lesson that took you a long time to learn?",
        "What is one thing you would change about the world?",
        "What gives your days meaning?",
        "How do you like to be cheered up?",
        "What is a risk that was worth taking?",
    )
    val LEVELS = listOf("Light" to LIGHT, "Medium" to MEDIUM, "Deep" to DEEP)
}

object NeverPrompts {
    val ALL = listOf(
        "Never have I ever eaten a whole pizza on my own.",
        "Never have I ever fallen asleep in a car.",
        "Never have I ever sung in the shower.",
        "Never have I ever been on a boat.",
        "Never have I ever missed a bus or a train.",
        "Never have I ever read a whole book in one day.",
        "Never have I ever climbed a tree.",
        "Never have I ever built a sandcastle.",
        "Never have I ever seen a whale.",
        "Never have I ever planted a seed.",
        "Never have I ever baked a cake.",
        "Never have I ever lost a shoe.",
        "Never have I ever ridden a horse.",
        "Never have I ever been to another country.",
        "Never have I ever slept in a tent.",
        "Never have I ever walked in the rain on purpose.",
        "Never have I ever stayed up to see the sunrise.",
        "Never have I ever made a snowman.",
        "Never have I ever eaten something I could not name.",
        "Never have I ever forgotten a friend's birthday.",
        "Never have I ever worn my shirt inside out all day.",
        "Never have I ever laughed so hard that I cried.",
        "Never have I ever learned to play an instrument.",
        "Never have I ever been in a school play or a show.",
        "Never have I ever caught a fish.",
        "Never have I ever flown in a plane.",
        "Never have I ever been lost in a shop.",
        "Never have I ever tried a food from another country.",
        "Never have I ever had a pen friend.",
        "Never have I ever won a prize.",
        "Never have I ever met someone famous.",
        "Never have I ever watched the stars at night.",
        "Never have I ever made up a song.",
        "Never have I ever had a pet with a funny name.",
        "Never have I ever ridden a bike without hands.",
        "Never have I ever fed a duck.",
        "Never have I ever walked up a mountain.",
        "Never have I ever painted a picture.",
        "Never have I ever jumped in a puddle.",
        "Never have I ever visited a castle.",
        "Never have I ever eaten breakfast for dinner.",
        "Never have I ever visited a farm.",
        "Never have I ever tried to speak another language.",
        "Never have I ever picked fruit from a tree.",
        "Never have I ever played a board game for more than three hours.",
        "Never have I ever kept a diary.",
        "Never have I ever watched a film twice in one week.",
        "Never have I ever made a cup of tea for someone else.",
        "Never have I ever slept all day on a holiday.",
        "Never have I ever ridden a train through a tunnel.",
        "Never have I ever danced in the kitchen.",
        "Never have I ever found something shiny on the ground.",
        "Never have I ever visited a museum.",
        "Never have I ever made a paper plane that flew far.",
        "Never have I ever walked a dog.",
        "Never have I ever told a joke that nobody got.",
        "Never have I ever tried to count the stars.",
        "Never have I ever swum in the sea.",
        "Never have I ever had a pet fish.",
        "Never have I ever visited a zoo.",
        "Never have I ever ridden in a taxi.",
        "Never have I ever tried a new hobby and loved it.",
        "Never have I ever sent a postcard.",
        "Never have I ever hiked to find a view.",
        "Never have I ever watched a sunset by the water.",
        "Never have I ever made a new friend on a trip.",
        "Never have I ever stayed awake for a whole film night.",
        "Never have I ever solved a jigsaw with 500 pieces.",
        "Never have I ever helped a neighbour.",
        "Never have I ever watched clouds and seen a shape in them.",
    )
    /** Fingers each player starts with. */
    const val FINGERS = 5
    const val MAX_PLAYERS = 8
}

/** Team names: an adjective and a plural noun. */
object TeamNames {
    const val MAX_KEPT = 20
    val ADJECTIVES = listOf(
        "Mighty", "Speedy", "Brave", "Clever", "Happy", "Fearless", "Golden", "Silver", "Rapid", "Bold",
        "Cosmic", "Fuzzy", "Jolly", "Lucky", "Noble", "Sunny", "Swift", "Wild", "Wise", "Zesty",
        "Bouncy", "Cheerful", "Daring", "Electric", "Fierce", "Gentle", "Glowing", "Mellow", "Radiant", "Snappy",
        "Stellar", "Thunder", "Turbo", "Ultra", "Vivid", "Wacky", "Epic", "Peppy", "Plucky", "Super",
        "Sparkling", "Dazzling", "Steady", "Marvellous",
    )
    val NOUNS = listOf(
        "Otters", "Falcons", "Dragons", "Pandas", "Comets", "Tigers", "Wizards", "Rockets", "Penguins", "Owls",
        "Dolphins", "Llamas", "Rangers", "Pirates", "Knights", "Foxes", "Eagles", "Wolves", "Sharks", "Unicorns",
        "Robots", "Ninjas", "Meteors", "Hawks", "Badgers", "Cheetahs", "Giants", "Hedgehogs", "Jaguars", "Koalas",
        "Lions", "Mammoths", "Narwhals", "Pumas", "Rhinos", "Stallions", "Turtles", "Vikings", "Whales", "Yetis",
        "Bears", "Bees", "Squirrels", "Phoenixes",
    )

    /** [count] different team names. */
    fun make(rnd: Random, count: Int = 12): List<String> {
        val all = ADJECTIVES.flatMap { a -> NOUNS.map { "$a $it" } }
        return all.shuffled(rnd).take(count)
    }

    fun isValid(name: String): Boolean {
        val p = name.split(' ')
        return p.size == 2 && p[0] in ADJECTIVES && p[1] in NOUNS
    }
}

/** Pass the phone: a hidden fuse that ticks faster. */
object HotPotato {
    const val MIN_MS = 15_000L
    const val MAX_MS = 60_000L
    fun fuse(rnd: Random): Long = MIN_MS + rnd.nextLong(MAX_MS - MIN_MS + 1)
    /** The pause between two ticks, from 900 ms at the start to 120 ms at the end. */
    fun tickGap(elapsed: Long, fuse: Long): Long {
        val f = (elapsed.toDouble() / fuse).coerceIn(0.0, 1.0)
        return (900 - 780 * f.pow(1.4)).toLong()
    }
}

/**
 * Rank it: merge sort that asks you instead of comparing. The answers so far are replayed each time,
 * so Undo is just one answer less.
 */
object Ranker {
    sealed class Step {
        /** Ask which of items [a] and [b] (indexes) is better. */
        data class Ask(val a: Int, val b: Int) : Step()
        /** The indexes of the items, best first. */
        data class Done(val order: List<Int>) : Step()
    }

    private class Need(val a: Int, val b: Int) : RuntimeException(null, null, false, false)

    /** [answers]: true when the first item of the question was better. */
    fun step(n: Int, answers: List<Boolean>): Step {
        var at = 0
        fun prefer(a: Int, b: Int): Boolean {
            if (at < answers.size) return answers[at++]
            throw Need(a, b)
        }
        fun sort(ix: List<Int>): List<Int> {
            if (ix.size <= 1) return ix
            val mid = ix.size / 2
            val l = sort(ix.subList(0, mid)); val r = sort(ix.subList(mid, ix.size))
            val out = ArrayList<Int>(ix.size)
            var i = 0; var j = 0
            while (i < l.size && j < r.size) out += if (prefer(l[i], r[j])) l[i++] else r[j++]
            while (i < l.size) out += l[i++]
            while (j < r.size) out += r[j++]
            return out
        }
        return try { Step.Done(sort((0 until n).toList())) } catch (e: Need) { Step.Ask(e.a, e.b) }
    }

    /** The most questions that [n] items need. */
    fun maxQuestions(n: Int): Int {
        var c = 0; var p = 1
        while (p < n) { p *= 2; c++ }
        return n * c
    }

    /** The items from the text: one per line, blank lines and extra spaces removed, same item once, at most [MAX]. */
    fun parse(text: String): List<String> =
        text.lines().map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX)

    const val MIN = 3
    const val MAX = 10
}
