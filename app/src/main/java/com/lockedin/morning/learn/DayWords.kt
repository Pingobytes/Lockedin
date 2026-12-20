package com.lockedin.morning.learn

/** The word of the day: real English words with a short meaning and an example. */
object WordList {
    data class Word(val word: String, val meaning: String, val example: String)

    val ALL: List<Word> by lazy {
        RAW.trimIndent().lines().filter { it.isNotBlank() }.map { line -> line.split("|").let { Word(it[0].trim(), it[1].trim(), it[2].trim()) } }
    }

    fun find(word: String) = ALL.firstOrNull { it.word == word }

    private const val RAW = """
        petrichor|The pleasant smell of rain on dry ground.|We opened the window to enjoy the petrichor.
        serendipity|Finding something good by happy chance.|Meeting my old friend at the station was pure serendipity.
        mellifluous|Sweet and smooth to hear.|The reader had a mellifluous voice.
        ephemeral|Lasting only a very short time.|The frost patterns were ephemeral.
        ubiquitous|Seeming to be everywhere.|Phones are ubiquitous on the train.
        gregarious|Fond of company.|Our gregarious neighbour knows the whole street.
        laconic|Using very few words.|His laconic reply was just "Fine."
        loquacious|Very talkative.|The loquacious guide kept us entertained.
        sanguine|Cheerful and hopeful about what will happen.|She stayed sanguine about the exam.
        pragmatic|Dealing with things in a practical way.|We took a pragmatic approach and fixed the worst leak first.
        meticulous|Very careful about small details.|He kept meticulous notes.
        tenacious|Holding on firmly and not giving up.|The tenacious puppy would not let go of the rope.
        resilient|Able to recover quickly after trouble.|Children can be very resilient.
        candid|Honest and direct.|Thank you for your candid opinion.
        frugal|Careful with money and food.|A frugal cook wastes very little.
        magnanimous|Generous and forgiving, above all to a rival.|The winner was magnanimous in victory.
        ineffable|Too great to put into words.|The view filled us with ineffable joy.
        quixotic|Hopeful and daring, but not practical.|It was a quixotic plan to walk there in one day.
        halcyon|Calm and happy, said of a past time.|Gran talks about the halcyon days of summer.
        luminous|Giving off light; bright.|The dial is luminous at night.
        susurrus|A soft whispering or rustling sound.|We heard the susurrus of leaves.
        crepuscular|Active or seen at twilight.|Rabbits are crepuscular animals.
        nocturnal|Active at night.|Owls are mostly nocturnal.
        diurnal|Active during the day.|Butterflies are diurnal.
        verdant|Green with healthy plants.|The valley was verdant after spring.
        arboreal|Living in trees.|Sloths are arboreal.
        aestivate|To rest through a hot, dry season.|Some snails aestivate in summer.
        zephyr|A soft, gentle breeze.|A zephyr stirred the curtains.
        penumbra|The partly shaded outer part of a shadow.|The moon passed into the penumbra.
        nebulous|Unclear and vague.|I had only a nebulous idea of the route.
        lucid|Clear and easy to understand.|She gave a lucid explanation.
        succinct|Said briefly and clearly.|Keep your summary succinct.
        verbose|Using more words than needed.|The manual was verbose.
        eloquent|Fluent and persuasive in speech or writing.|He made an eloquent speech.
        garrulous|Talking a lot, often about small things.|The garrulous parrot never stopped.
        taciturn|Saying little by habit.|The taciturn farmer just nodded.
        reticent|Not willing to share thoughts or feelings.|She was reticent about her plans.
        ebullient|Full of cheerful energy.|The team was ebullient after the match.
        effervescent|Lively and enthusiastic; also fizzy.|Her effervescent laugh filled the room.
        phlegmatic|Calm and not easily excited.|The phlegmatic driver waited without fuss.
        stoic|Bearing pain or trouble without complaint.|He was stoic about the long delay.
        placid|Calm and peaceful.|The lake was placid at dawn.
        sedulous|Showing steady care and effort.|A sedulous student reviews a little each day.
        assiduous|Working hard and with care.|Her assiduous practice paid off.
        diligent|Careful and hard-working.|A diligent check found the error.
        indefatigable|Never seeming to get tired.|The indefatigable volunteer stayed all day.
        intrepid|Fearless and adventurous.|The intrepid hikers set off in the mist.
        audacious|Bold and willing to take risks.|It was an audacious move.
        circumspect|Careful to think before acting.|Be circumspect with strangers online.
        prudent|Wise and careful about the future.|It is prudent to save a little.
        astute|Quick to understand a situation.|That was an astute question.
        sagacious|Showing wise judgement.|The sagacious elder gave good advice.
        perspicacious|Quick to notice and understand things.|A perspicacious reader spotted the clue.
        erudite|Having great learning from study.|The erudite librarian knew the answer.
        inquisitive|Eager to find things out.|The inquisitive cat opened the cupboard.
        ingenious|Clever and original.|What an ingenious way to hang the keys.
        ingenuous|Innocent, honest and trusting.|His ingenuous smile won them over.
        nascent|Just beginning to develop.|The nascent club has five members.
        incipient|Starting to happen.|I felt an incipient cold.
        burgeoning|Growing quickly.|The town has a burgeoning market.
        ameliorate|To make something bad better.|Shade can ameliorate the heat.
        mitigate|To make something less severe.|Trees help mitigate flooding.
        assuage|To ease a bad feeling.|A call home assuaged her worry.
        bolster|To support or strengthen.|Praise can bolster confidence.
        galvanise|To shock or excite people into action.|The news galvanised the whole group.
        kindle|To start a fire or a feeling.|The talk kindled my interest in stars.
        cajole|To persuade by gentle praise.|I cajoled my brother into helping.
        placate|To make an angry person calmer.|A warm drink placated the grumpy guest.
        commiserate|To share sympathy about bad luck.|We commiserated over the rained-off game.
        extol|To praise highly.|They extolled the virtues of a short walk.
        lampoon|To mock someone or something in a funny way.|The play lampooned pompous officials.
        ruminate|To think deeply about something for a long time.|He ruminated on the question.
        cogitate|To think hard.|Let me cogitate before I answer.
        peruse|To read something carefully.|Please peruse the rules before you sign.
        elucidate|To make something clear.|The diagram elucidates the process.
        obfuscate|To make something hard to understand on purpose.|Long words can obfuscate a simple idea.
        extemporise|To make up words or music on the spot.|The pianist extemporised for ten minutes.
        meander|To follow a winding path; to wander.|The river meanders through the fields.
        saunter|To walk in a slow, relaxed way.|We sauntered along the pier.
        perambulate|To walk around a place.|They perambulated the gardens after lunch.
        gambol|To jump about playfully.|Lambs gambol in the spring.
        burnish|To polish metal until it shines.|She burnished the old brass bell.
        cultivate|To grow crops, or to develop a quality.|Cultivate patience as you would a garden.
        kerfuffle|A small fuss or commotion.|There was a kerfuffle over the last chair.
        brouhaha|A noisy, excited fuss.|The parking sign caused a brouhaha.
        hullabaloo|A loud noise or uproar.|The geese made a hullabaloo.
        shenanigans|Playful tricks or mischief.|No shenanigans while I am out.
        skulduggery|Secret dishonest behaviour.|The story is full of pirate skulduggery.
        flummox|To confuse someone completely.|The last riddle flummoxed me.
        discombobulate|To confuse or unsettle, in a comic way.|The new bus routes discombobulated him.
        bamboozle|To trick or confuse.|The magician bamboozled us all.
        collywobbles|A nervous feeling in the stomach.|I had the collywobbles before the show.
        lollygag|To spend time in a lazy way.|Do not lollygag or we will miss the train.
        dillydally|To waste time by being slow.|We dillydallied over breakfast.
        widdershins|In a direction against the sun's course; anticlockwise.|They walked widdershins round the old stone.
        gobbledygook|Language that is full of jargon and hard to follow.|The form was pure gobbledygook.
        flibbertigibbet|A silly, chatty person who cannot settle.|The play has a cheerful flibbertigibbet.
        bumbershoot|A playful American word for an umbrella.|Grab your bumbershoot; it is pouring.
        nincompoop|A silly or foolish person, said lightly.|I felt a nincompoop when I found my glasses on my head.
        curmudgeon|A bad-tempered, stubborn person.|The old curmudgeon secretly fed the birds.
        raconteur|A person who tells stories well.|My uncle is a fine raconteur.
        polymath|A person who knows a lot about many subjects.|She is a polymath who paints and builds robots.
        neophyte|A beginner.|Even a neophyte can grow herbs.
        virtuoso|A person with great skill, above all in music.|The violin virtuoso played without notes.
        aficionado|A keen and well-informed fan.|He is a cheese aficionado.
        bibliophile|A person who loves books.|The bibliophile had shelves in every room.
        logophile|A person who loves words.|A logophile will enjoy this list.
        philomath|A person who loves learning.|A philomath is happy with a new subject.
        altruist|A person who cares for others without gain.|The altruist gave her free day to help.
        sojourn|A short stay in a place.|We enjoyed our sojourn by the sea.
        peregrination|A long journey, above all on foot.|His peregrinations took him across the hills.
        hiatus|A pause or break.|The club returned after a short hiatus.
        interlude|A short period between two longer things.|There was a sunny interlude between showers.
        respite|A short rest from something hard.|The shade gave us respite from the heat.
        reverie|A pleasant daydream.|The bell woke me from my reverie.
        solace|Comfort in a time of sadness.|She found solace in music.
        euphoria|A feeling of great joy.|The goal caused euphoria.
        equanimity|Calmness, above all under strain.|He took the news with equanimity.
        nostalgia|A warm and wistful longing for the past.|The smell of chalk gave me nostalgia.
        wistful|Feeling a gentle, sad longing.|She gave a wistful look at the old house.
        sonder|A recent coinage: the sense that each passer-by has a life as full as yours.|On the crowded platform I felt a moment of sonder.
        hygge|A Danish idea of cosy comfort, now used in English.|Candles and soup gave the room some hygge.
        gumption|Sense and the courage to act.|It took gumption to ask.
        moxie|Courage and nerve.|That little goalkeeper has moxie.
        pluck|Brave spirit.|She showed real pluck on the climb.
        fortitude|Courage in pain or difficulty.|They waited with great fortitude.
        verve|Energy and enthusiasm.|The band played with verve.
        panache|A stylish, confident way of doing things.|He flipped the pancake with panache.
        aplomb|Confidence and calm in a hard moment.|She handled the question with aplomb.
        finesse|Skill and delicacy.|It takes finesse to fold the dough.
        acumen|The ability to judge well and quickly.|Her business acumen is strong.
        penchant|A strong liking or habit.|He has a penchant for bright socks.
        predilection|A special preference.|I have a predilection for mystery novels.
        proclivity|A natural tendency.|The dog has a proclivity for digging.
        idiosyncrasy|A habit special to one person.|Humming while cooking is one of her idiosyncrasies.
        foible|A small, harmless weakness.|We all have our foibles.
        quintessential|The most typical example of something.|A picnic is the quintessential summer meal.
        paragon|A perfect example of a good quality.|He is a paragon of patience.
        epitome|A person or thing that shows a quality perfectly.|The cottage is the epitome of charm.
        zenith|The highest point.|The sun reached its zenith.
        nadir|The lowest point.|The rain was the nadir of the trip.
        apogee|The farthest or highest point.|The satellite reached apogee.
        liminal|At a boundary between two states.|Dawn is a liminal time.
        gossamer|Very light and thin; also fine spider threads.|Gossamer shone on the grass.
        diaphanous|Light, fine and almost see-through.|A diaphanous curtain let in the sun.
        iridescent|Showing colours that change with the angle.|The beetle had iridescent wings.
        opalescent|Showing soft, milky rainbow colours.|The shell was opalescent.
        incandescent|Glowing with heat.|The coals were incandescent.
        resplendent|Bright and splendid to look at.|The garden was resplendent in June.
        pulchritude|Physical beauty.|The poet praised the pulchritude of the swan.
        sonorous|Deep, full and rich in sound.|The sonorous bell rang six times.
        cacophony|A harsh mix of loud sounds.|The playground was a cacophony.
        euphony|A pleasing sound, above all of words.|The poet chose words for euphony.
        onomatopoeia|A word that sounds like what it means.|"Buzz" is an example of onomatopoeia.
        palindrome|A word or phrase that reads the same backwards.|"Level" is a palindrome.
        portmanteau|A word made by blending two words.|"Brunch" is a portmanteau.
        aphorism|A short, wise saying.|"Haste makes waste" is an aphorism.
        anecdote|A short story about a real event.|He told an anecdote about his first day.
        conundrum|A hard or puzzling problem.|What to cook is a daily conundrum.
        enigma|Something mysterious and hard to explain.|The locked box was an enigma.
        serpentine|Winding like a snake.|We drove up the serpentine road.
        labyrinthine|Like a maze; very complex.|The old town has labyrinthine lanes.
        bucolic|Relating to pleasant country life.|The farm was a bucolic scene.
        sylvan|Relating to woods.|They rested in a sylvan glade.
        riparian|On the bank of a river.|Riparian plants hold the soil.
        halophyte|A plant that grows in salty ground.|The halophyte thrives on the salt marsh.
        murmuration|A large flock of starlings moving together.|We watched a murmuration at dusk.
        parliament|A group of owls (also a law-making body).|A parliament of owls sat in the barn.
        phosphorescence|Light that lingers after the source has gone.|The stickers glow by phosphorescence.
        syzygy|A straight line-up of three bodies in space.|An eclipse needs a syzygy.
        perihelion|The point in an orbit closest to the Sun.|Earth reaches perihelion in early January.
        solstice|The longest or shortest day of the year.|We lit candles at the winter solstice.
        equinox|A date when day and night are about equal.|The equinox marks the turn of the season.
    """
}
