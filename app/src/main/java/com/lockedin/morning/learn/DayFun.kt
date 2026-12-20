package com.lockedin.morning.learn

private fun rows(text: String) = text.trimIndent().lines().filter { it.isNotBlank() }.map { it.trim() }

/** The riddle of the day. */
object Riddles {
    data class Riddle(val ask: String, val answer: String)

    val ALL: List<Riddle> by lazy { rows(RAW).map { val (q, a) = it.split("|"); Riddle(q.trim(), a.trim()) } }

    private const val RAW = """
        I have hands but I cannot clap. What am I?|A clock
        I have a neck but no head. What am I?|A bottle
        I have teeth but I never bite. What am I?|A comb
        I get wetter the more I dry. What am I?|A towel
        I have keys but open no locks. I have space but no room. What am I?|A keyboard
        I go up and down but never move from my place. What am I?|A staircase
        I have one eye but cannot see. Thread goes through me. What am I?|A needle
        I am full of holes but still hold water. What am I?|A sponge
        The more you take from me, the bigger I get. What am I?|A hole
        I have cities but no houses, and rivers but no water. What am I?|A map
        I follow you all day in the sun but weigh nothing. What am I?|Your shadow
        I am yours, but other people use me more than you do. What am I?|Your name
        I have leaves but I am not a tree. I have a spine but no bones. What am I?|A book
        I have four legs in the morning, at noon and at night, but never take a step. What am I?|A table
        I run all around the garden but never move. What am I?|A fence
        I can be cracked, made, told and played. What am I?|A joke
        I fall but never get hurt, and I fill the puddles. What am I?|Rain
        I have a face with no eyes and a tail with no body. You toss me to choose. What am I?|A coin
        You must break my seal before you can read me. What am I?|A sealed letter
        I am tall when I am young and short when I am old. What am I?|A candle
        I have a bed but never sleep, and a mouth but never eat. What am I?|A river
        I have a ring but no finger. What am I?|A telephone
        I speak without a mouth and answer back in the hills. What am I?|An echo
        I wear a cap but have no head, and I leave a trail when I walk on paper. What am I?|A pen
        The more of me you have, the less you see. What am I?|Darkness
        I have branches but no fruit, trunk or leaves, and I look after money. What am I?|A bank
        I have a thumb and four fingers but I am not alive. What am I?|A glove
        I go through towns and over hills but never move. What am I?|A road
        I am light as a feather, yet nobody can hold me for very long. What am I?|Your breath
        You see me once in June, twice in November, and not at all in May. What am I?|The letter e
        I come once in a minute, twice in a moment, and never in a thousand years. What am I?|The letter m
        What word is spelled wrongly in every dictionary?|The word "wrongly"
        What begins with t, ends with t and is full of tea?|A teapot
        What has thirteen hearts but no other organs?|A deck of playing cards
        What can travel around the world while staying in one corner?|A stamp
        What has many rings but no fingers, and grows older with each one?|A tree trunk
        I am a box with no hinges or lid, yet golden treasure is hidden inside. What am I?|An egg
        What room has no doors and no windows, and grows in the woods?|A mushroom
        What key is too big for any lock and likes bananas?|A monkey
        What can you catch but not throw?|A cold
        What gets bigger when you blow in it and smaller when you let go?|A balloon
        What has a head and a foot but no body in between, and you sleep in it?|A bed
        What kind of band never plays music?|A rubber band
        What has legs but cannot walk, and holds you while you rest?|A chair
        What goes up but never comes down as the years go by?|Your age
        What can you hold in your right hand but never in your left hand?|Your left elbow
        What is always coming but never arrives?|Tomorrow
        What has words but never speaks?|A page
        What has one foot and carries its house?|A snail
        What bites without teeth on a cold morning?|Frost
        I am white when dirty and black when clean. What am I?|A blackboard
        I am bought for supper but never eaten. What am I?|A plate
        I hold your reflection but never keep it. What am I?|A mirror
        I fly without wings and I cry without eyes. What am I?|A cloud
        I have a tongue but cannot taste, and I usually travel in a pair. What am I?|A shoe
        I have two hands and a face, and I wake you up. What am I?|An alarm clock
        I am a seat that carries you, with two wheels and no engine. What am I?|A bicycle
        I am cold, I live in the kitchen, and I have a light that sleeps when you shut me. What am I?|A fridge
        I turn around once and what is out will not get in. What am I?|A key
        I am a house with six sides of little rooms, all full of sweetness. What am I?|A honeycomb
        I am small and brown, and one day I could be as tall as a house. What am I?|An acorn
        I change my shape through the month and shine with borrowed light. What am I?|The moon
        I am a bow with no arrows, painted across the sky. What am I?|A rainbow
        You hear me after a flash. Count the seconds to guess how far I am. What am I?|Thunder
        I melt if you hug me too long, and I often wear a carrot. What am I?|A snowman
        I have a shell and four legs, and I am never in a hurry. What am I?|A tortoise
        I wear my stripes day and night and look like a horse. What am I?|A zebra
        I hang upside down to sleep and find my way with squeaks. What am I?|A bat
        I start as an egg, swim with a tail, then hop on land. What am I?|A frog
        I have eight arms and three hearts. What am I?|An octopus
        I carry my baby in a pouch and bounce where I go. What am I?|A kangaroo
        I am a bird that cannot fly but swims very well in the cold. What am I?|A penguin
        I spin a silk home between two twigs. What am I?|A spider
        I am striped and busy, and my dance tells my friends where the flowers are. What am I?|A honeybee
        I have a long trunk that is not on a tree. What am I?|An elephant
        I am a number. Turn me on my side and I look like two rings or a never-ending path. What am I?|Eight
        I am an odd number. Take away one letter and I become even. What am I?|Seven
        If two is company and three is a crowd, what are four and five?|Nine
        What weighs more, a kilo of feathers or a kilo of stones?|They weigh the same
        A farmer has 17 sheep and all but 9 run off. How many are left?|Nine
        How many months of the year have 28 days?|All twelve
        If you have three apples and take away two, how many do you have?|Two, the ones you took
        What can you put between 7 and 8 to make a number bigger than 7 and smaller than 8?|A decimal point
        I am a five-letter word. Add two letters and I get shorter. What word am I?|Short
        Which five-letter word sounds the same if you take away its last four letters?|Queue
        Which word has three pairs of double letters in a row?|Bookkeeper
        What is at the end of a rainbow?|The letter w
        What starts with e, ends with e and often holds one letter?|An envelope
        I am a word of letters three, add two and fewer there will be. What am I?|Few
        I have a lid and a lash but I am not a jar. What am I?|An eye
        I can be long or short, grown or bought, painted or bitten. What am I?|A fingernail
        I am a drum that you cannot see, and I beat all day inside you. What am I?|Your heart
        I have pages and one is torn off each day. What am I?|A tear-off calendar
        I have a needle that never sews and always points one way. What am I?|A compass
        I have a string and a tail, and I only fly when the wind pulls. What am I?|A kite
        I am a ladder lying down, and trains walk on me. What am I?|A railway track
        I have a mouth, I swallow letters, and I stand in the street. What am I?|A postbox
        I have wheels and flies but I am not an aeroplane. What am I?|A rubbish truck
        I am a tent on a stick that you carry, and I open when the sky cries. What am I?|An umbrella
        I am made of water, but if you put me in water I slowly vanish. What am I?|An ice cube
        I am taken before you see me, and I keep a moment for years. What am I?|A photograph
        I get sharper the more you turn me in a little box, and shorter too. What am I?|A pencil
        I hold two people apart yet let them meet when I swing. What am I?|A door
        I shrink each time I help you get clean. What am I?|A bar of soap
    """
}

/** The boredom button: things to do with no screen. */
object Bored {
    data class Idea(val minutes: Int, val outdoors: Boolean, val text: String)

    fun fit(minutes: Int, outdoors: Boolean) = ALL.filter { it.minutes == minutes && it.outdoors == outdoors }

    private fun set(minutes: Int, outdoors: Boolean, text: String) = rows(text).map { Idea(minutes, outdoors, it) }

    val ALL: List<Idea> by lazy {
        set(5, false, """
            Stretch from your head to your toes.
            Draw your own hand without looking at the paper.
            Name one thing for each letter from A to J.
            Fold a paper aeroplane and test how far it flies.
            Tidy one small drawer.
            Stand on one foot, then the other. Count how long.
            Drink a glass of water by a window and watch the sky.
            Write a list of five things you like.
            Build the tallest tower you can from what is on the table.
            Learn to say hello in a new way, from a book or a person.
            Sort your coins by size or year.
            Hum a tune and make up new words.
            Balance a soft toy on your head and walk across the room.
            Sketch the nearest mug.
            Write your name with your other hand.
            Close your eyes and count every sound you hear.
            Give a plant some water and check its leaves.
            Invent a secret handshake.
        """) + set(5, true, """
            Step outside and take ten slow breaths.
            Find three different leaf shapes.
            Look for a cloud that looks like an animal.
            Count how many birds you can see.
            Walk to the end of the street and back.
            Find something red, something round and something rough.
            Throw and catch a ball twenty times.
            Look closely at one square of ground for tiny creatures.
            Skip with a rope, or without one.
            Balance along a line on the pavement.
            Feel the wind and work out which way it blows.
            Do ten star jumps.
            Find the oldest looking thing in view.
            Trace your shadow with a stick.
            Smell a flower or herb, if you know it is safe.
            Hop to the nearest tree or post.
            Spot five different colours on front doors.
            Stand barefoot on safe grass for a minute.
        """) + set(15, false, """
            Write a short letter to someone you like.
            Make a sandwich with a face on it.
            Draw a map of your room from above.
            Play noughts and crosses or dots and boxes with someone.
            Read a few pages of a book.
            Choose five things to give away.
            Make a bookmark from scrap card.
            Learn a card trick from a book or a person.
            Write a six-line poem about your day.
            Dance to two or three songs on the radio.
            Make a den with a blanket and two chairs.
            Practise a magic coin vanish until it looks smooth.
            Build a marble run from cardboard tubes.
            Look through old photos in an album and tell their stories.
            Design a flag for your home.
            Do a round of gentle floor exercises.
            Invent a board game on the back of a box.
            Polish your shoes.
        """) + set(15, true, """
            Walk a loop that you have never walked.
            Collect fallen leaves and arrange them by colour.
            Draw a tree from life.
            Draw chalk shapes and make up a hopping game.
            Pick up litter near your home with gloves.
            Set out a treasure hunt with five clues.
            Sit still and list every living thing you notice.
            Practise keeping a ball off the ground.
            Weed a small patch.
            Wash a bicycle.
            Make a face on the ground with stones and sticks.
            Find a bench and watch the world for a while.
            Visit a neighbour you know and say hello.
            Race a friend to a marker and back, three times.
            Make bark or leaf rubbings with paper and a pencil.
            Sweep the path or balcony.
            Play catch and add a clap each throw.
            Measure how many steps long your street or garden is.
        """) + set(60, false, """
            Cook or bake something new with a grown-up if you need one.
            Start a jigsaw puzzle.
            Rearrange one corner of your room.
            Write a short story with a surprising ending.
            Sew on a button or mend a small tear.
            Make a birthday card stock for the year.
            Build something big from building blocks or boxes.
            Play a long board game with others.
            Learn three chords or a tune on an instrument.
            Paint a picture of a place you love.
            Sort your clothes and fold them neatly.
            Make a family tree, asking relatives for names.
            Learn to fold five origami shapes.
            Plan an imaginary trip with an atlas and paper.
            Make playdough from flour, salt and water and shape it.
            Knit, crochet or braid a simple band.
            Write down family recipes in one notebook.
            Put on a puppet show with socks.
        """) + set(60, true, """
            Visit the library on foot and pick a book.
            Have a picnic on a rug.
            Plant seeds in a pot or bed.
            Go for a long walk and find the highest view.
            Take a bicycle ride on a safe route.
            Visit a park you do not know well.
            Play a ball game with friends.
            Build a stick shelter and take it apart after.
            Sketch a building from across the street.
            Visit a market and look for a fruit you have never tried.
            Fly a kite on a windy day.
            Help in a community garden.
            Follow a waymarked trail.
            Go bird watching and draw what you see.
            Set up an obstacle course and time each turn.
            Walk to a friend's home and invite them out.
            Visit a free museum or gallery, then walk home.
            Look at the stars from a safe spot and find one pattern.
        """)
    }
}
