package com.lockedin.morning.learn

/** Academic and exam words for the Study word of the day. None of them is in [WordList]. */
object Vocab {
    const val MAX_FAVS = 40

    fun find(word: String) = ALL.firstOrNull { it.word == word }

    val ALL: List<WordList.Word> by lazy {
        RAW.trimIndent().lines().filter { it.isNotBlank() }.map { line -> line.split("|").let { WordList.Word(it[0].trim(), it[1].trim(), it[2].trim()) } }
    }

    private const val RAW = """
        ambiguous|Open to more than one meaning.|The question was ambiguous, so we asked the teacher what it meant.
        analogy|A comparison that shows how two things are alike.|The teacher used an analogy between the heart and a pump.
        arbitrary|Chosen by chance, not by a reason.|The order of the names was arbitrary.
        articulate|To say something clearly. Also: good at saying things clearly.|She could articulate her ideas in a few short lines.
        authentic|Real, and not a copy.|The museum has an authentic Roman coin.
        bias|An unfair leaning for or against something.|A good reporter tries to avoid bias.
        coherent|Clear and well connected, so that it makes sense.|Your essay is coherent from start to end.
        concise|Short and clear.|Write a concise summary of the chapter.
        consensus|A general agreement among a group.|The class reached a consensus about the trip.
        contradict|To say the opposite of something.|The second source seems to contradict the first.
        controversy|A long argument that many people take part in.|The new rule caused a controversy at the school.
        correlation|A link between two things that change together.|There is a correlation between sleep and test scores.
        criterion|A rule or test that you use to judge something. The plural is criteria.|Neatness was one criterion for the prize.
        cynical|Believing that people act only for themselves.|He was cynical about the offer.
        deduce|To reach an answer by thinking about the facts.|From the wet coat, we deduced that it was raining.
        deliberate|Done on purpose. Also: to think about something with care.|The mistake was not deliberate.
        depict|To show in a picture or in words.|The painting depicts a market in winter.
        derive|To get something from a source.|The word "school" derives from a Greek word.
        discrepancy|A difference between things that should be the same.|There was a discrepancy between the two totals.
        distinct|Clearly different, or easy to see.|Each part of the plan has a distinct purpose.
        empirical|Based on tests and what you can see, not on theory.|The study gave empirical proof that plants grow toward light.
        endorse|To say in public that you support something.|The head teacher endorsed the new reading plan.
        evaluate|To decide how good or how useful something is.|Evaluate your sources before you use them.
        evident|Easy to see or to understand.|It was evident that she had practised.
        exaggerate|To make something seem bigger or better than it is.|He tends to exaggerate the size of the fish he catches.
        explicit|Said in a clear and direct way.|The rules gave explicit steps to follow.
        facilitate|To make a process easier.|A good map can facilitate a long walk.
        feasible|Possible to do.|Finishing the project by Friday is feasible.
        fluctuate|To go up and down in an irregular way.|The temperature can fluctuate a lot in spring.
        hypothesis|An idea that you can test to see if it is true.|Our hypothesis was that warm water dissolves salt faster.
        implicit|Not said in words, but understood.|There was an implicit promise to help.
        imply|To suggest something without saying it.|Her smile seemed to imply that she knew the answer.
        incentive|Something that makes you want to act.|A small prize is a good incentive to finish early.
        infer|To reach a conclusion from clues.|We can infer from the footprints that someone came this way.
        inherent|Being a basic part of something.|There is an inherent risk in climbing.
        integrate|To join parts so that they work as one.|The new student soon integrated into the class.
        interpret|To explain what something means.|Interpret the graph and tell us what it shows.
        irrelevant|Not connected to the subject.|The last point in his essay was irrelevant.
        justify|To show that a choice is right or fair.|Justify your answer with two facts from the text.
        legitimate|Allowed by rules or law. Also: fair and reasonable.|She had a legitimate reason to be late.
        negligible|So small that you can ignore it.|The cost of the paper is negligible.
        objective|Based on facts, not on feelings. Also: a goal.|A judge must give an objective view of the case.
        obsolete|No longer used because something better exists.|Film cameras are almost obsolete.
        paradox|A statement that seems false but may be true.|It is a paradox that the more you learn, the more you see you do not know.
        paraphrase|To say something again in other words.|Paraphrase the poem in your own words.
        perspective|A way of thinking about something. Also: how things look by distance.|The story gives the perspective of a young child.
        plausible|Seeming possible or likely to be true.|Her excuse sounded plausible.
        precedent|An earlier case that is used as a guide.|The ruling set a precedent for later cases.
        predominant|Most common or strongest.|Green is the predominant colour in the forest.
        premise|A statement that an argument is built on.|The premise of his essay is that sleep helps memory.
        prevalent|Common at a certain time or place.|Colds are prevalent in winter.
        priority|Something that is more important than the rest.|Finishing homework is my priority tonight.
        rational|Based on clear thinking.|There is a rational reason for the rule.
        reluctant|Not willing, and slow to act.|He was reluctant to speak in front of the class.
        rhetoric|The art of using words to persuade people.|The speech was full of fine rhetoric.
        scrutinise|To look at something very closely.|The editor scrutinised every line.
        sceptical|Doubting that something is true.|Be sceptical of claims that have no proof.
        simulate|To copy how something works.|The program can simulate a flight.
        speculate|To guess about something without all the facts.|We can only speculate about why the bell rang.
        subjective|Based on feelings or opinions.|Which song is best is a subjective choice.
        substantiate|To give proof that something is true.|Can you substantiate your claim with data?
        subtle|Small and hard to notice.|There is a subtle difference between the two colours.
        summarise|To give the main points in a short form.|Summarise the chapter in three sentences.
        supplement|Something added to complete a thing.|The workbook is a supplement to the textbook.
        synthesis|The joining of separate parts into a whole.|The essay is a synthesis of three different studies.
        tentative|Not final, and open to change.|We made a tentative plan for Saturday.
        trivial|Of little value or importance.|Do not lose marks over trivial mistakes.
        undermine|To make something weaker, little by little.|Late nights can undermine your health.
        valid|Based on good reasons, and so acceptable.|That is a valid point.
        vague|Not clear or exact.|His directions were vague.
        viable|Able to work well in practice.|Solar power is a viable choice for this roof.
        vivid|Very clear and bright, in the mind or to the eye.|She gave a vivid description of the storm.
        volatile|Likely to change fast and without warning.|The weather in the hills is volatile.
        advocate|To support an idea in public. Also: a person who does so.|The class advocated a longer lunch break.
        adequate|Enough, or good enough.|Eight hours is adequate sleep for most people.
        alleviate|To make pain or trouble less.|A short walk can alleviate stress.
        allocate|To give out a share for a purpose.|The teacher allocated ten minutes to each topic.
        comprehensive|Covering all or nearly all parts.|The guide gives a comprehensive list of verbs.
        compromise|An agreement where each side gives up something.|We found a compromise and watched half of each film.
        constraint|A limit on what you can do.|Time is the main constraint on this project.
        contemporary|Of the present time. Also: from the same time.|She likes contemporary music.
        contrast|A clear difference between two things.|There is a sharp contrast between day and night temperatures.
        convey|To make an idea or feeling known.|The poem conveys a sense of loss.
        credible|Easy to believe or to trust.|A credible source names its author.
        diminish|To become or to make smaller.|The noise began to diminish.
        dominant|Strongest or most important.|The dominant theme of the book is friendship.
        elaborate|To add more detail. Also: full of detail.|Can you elaborate on your second point?
        eliminate|To remove completely.|Eliminate the wrong answers first.
        emphasise|To give special importance to something.|The teacher emphasised the need to check your work.
        enhance|To make better or greater.|Good lighting can enhance a photo.
        escalate|To grow or to rise fast.|The argument began to escalate.
        fundamental|Basic, and very important.|Reading is a fundamental skill.
        hierarchy|A system that ranks things from high to low.|The food chain is a hierarchy of eaters.
        illustrate|To explain with examples or pictures.|The graph illustrates the rise in sales.
        inevitable|Sure to happen and impossible to stop.|After so much rain, a flood was inevitable.
        inhibit|To slow or to stop something from happening.|Cold weather can inhibit the growth of plants.
        innovative|Using new ideas or methods.|The school has an innovative way of teaching maths.
        mundane|Ordinary and a little dull.|Even a mundane job can teach you something.
    """
}
