package com.lockedin.morning.learn.puzzle

import kotlin.random.Random

/** One idea in two different places. */
internal object SameIdea {
    /** The first option is the right one. */
    data class Ask(val text: String, val options: List<String>)

    data class Idea(val name: String, val rule: String, val asks: List<Ask>)

    val all =
        listOf(
            Idea("Sunk cost", "Money or time that is gone does not come back. Compare only what comes next.", listOf(
                Ask("You paid $15 for a film. After 30 minutes you do not like it, and a friend invites you out. What decides?", listOf("What you want to do with the next hour", "The $15 that you paid", "The 30 minutes that you watched")),
                Ask("A team worked two years on a tool. A finished tool now costs less than the rest of the work. What decides?", listOf("The cost and value of the rest of the work", "The two years of work", "How proud the team is of its start")))),
            Idea("Small group, big swings", "Small samples give extreme results more often than large ones.", listOf(
                Ask("The schools with the best average mark are mostly small. What must you check first?", listOf("Whether the worst schools are also mostly small", "Which books the small schools use", "How to split every large school")),
                Ask("One player scores with 3 of 3 shots, another with 52 of 100. Who shoots better?", listOf("Three shots are too few to know", "The first player, with 100%", "The second player, with more goals")))),
            Idea("Area and volume", "When a body grows in each direction, its volume grows faster than its surface.", listOf(
                Ask("Which cools faster in the same fridge: one large pot of soup, or the same soup in four small boxes?", listOf("The four small boxes", "The large pot", "Both cool at the same speed")),
                Ask("Why does a mouse need more food for each gram of its body than an elephant?", listOf("It has more skin for each gram and loses heat faster", "It has a smaller stomach", "It is always younger")))),
            Idea("Back to normal", "An extreme result is often followed by a more usual one, with no other cause.", listOf(
                Ask("A runner has her best race ever. The next race is slower. What is the most likely reason?", listOf("The first race was unusually good", "She became lazy", "Praise makes people slow")),
                Ask("You take a new tea on your worst day of a cold. Two days later you feel better. What does this show?", listOf("Little, because most colds get better after the worst day", "The tea works", "The tea works only for strong colds")))),
            Idea("Growth on growth", "When each step grows by the same percentage, the added amount gets larger each time.", listOf(
                Ask("A debt of $1000 grows by 10% each year. You pay nothing. How much is it after two years?", listOf("$1210", "$1200", "$1100")),
                Ask("Pond weed doubles each day and covers the pond on day 30. When was the pond half covered?", listOf("On day 29", "On day 15", "On day 20")))),
            Idea("Feedback that corrects", "A system can stay steady when a change starts an action against that change.", listOf(
                Ask("Which one keeps a steady level by itself?", listOf("A thermostat that starts the heating when it is cold", "A microphone that is too near its own speaker", "A rumour that each listener tells two people")),
                Ask("Your blood sugar rises after a meal. What brings it back?", listOf("Insulin, which rises with it and lowers it", "More sugar, which pushes it down", "Nothing, it can only rise")))),
            Idea("Who is missing", "If you see only the winners, you do not know what made them win.", listOf(
                Ask("Planes return with holes in the wings, but never in the engine. Where do they need more metal?", listOf("At the engine, because planes with holes there did not return", "At the wings, because the holes are there", "Nowhere, because the planes returned")),
                Ask("Five rich founders all left school early. What does this tell you about leaving school?", listOf("Little, because you do not see those who left and failed", "It makes people rich", "School stops good ideas")))),
            Idea("The next one counts", "Decide with the cost and gain of one more, not with the average.", listOf(
                Ask("A bus leaves in one minute with empty seats. A seat costs the company almost nothing now. Is a cheap last ticket sensible?", listOf("Yes, if the price is above the small extra cost", "No, each seat must pay the average cost", "No, empty seats save fuel")),
                Ask("You know 9 of 10 topics very well and one not at all. You have one hour. Where does it help most?", listOf("In the topic that you do not know", "In your best topic", "Equally in all ten")))),
        )
}

/** Worked solutions. One step does not follow. */
internal object WeakStep {
    data class Work(val task: String, val steps: List<String>, val weak: Int, val why: String)

    val all =
        listOf(
            Work("A price rises by 20%, then falls by 20%. Is it the same again?", listOf("Start with $100.", "20% more makes $120.", "20% of $120 is $24.", "So the fall takes away $20, the same as the rise.", "The price is $100 again."), 3, "Step 3 found $24, and step 4 uses $20. The right end is $96."),
            Work("Solve x² = 5x.", listOf("Write x · x = 5 · x.", "Divide both sides by x.", "This gives x = 5.", "Test it: 25 = 25."), 1, "You cannot divide by x when x can be 0. The second solution, x = 0, disappears."),
            Work("Do more fire engines cause more damage?", listOf("Look at 200 fires.", "Fires with more engines had more damage.", "So the engines cause a part of the damage.", "A city with fewer engines would lose less."), 2, "Large fires cause both: more engines and more damage. The numbers show only a link."),
            Work("What is the average speed: 60 km at 60 km/h, then 60 km at 30 km/h?", listOf("The full distance is 120 km.", "The first part takes 1 hour.", "The second part takes 2 hours.", "The average of 60 and 30 is 45 km/h."), 3, "Average speed is distance ÷ time: 120 km ÷ 3 h = 40 km/h. The slow part takes longer, so it counts more."),
            Work("A test finds 99% of ill people. You test positive. Are you 99% likely to be ill?", listOf("The test finds 99 of 100 ill people.", "It is also wrong for some healthy people.", "You have a positive result.", "So 99 of 100 people with a positive result are ill."), 3, "Step 1 speaks about ill people. Step 4 speaks about positive results. With a rare illness, most positive results can come from healthy people."),
            Work("Is every square number above 1 a product of two equal primes?", listOf("4 = 2 × 2.", "9 = 3 × 3.", "25 = 5 × 5.", "So each square number is a prime times itself."), 3, "Three examples do not prove a rule. 16 = 4 × 4, and 4 is not a prime."),
            Work("Which is larger: 0.45 or 0.5?", listOf("0.45 has two decimals.", "0.5 has one decimal.", "45 is larger than 5.", "So 0.45 is larger than 0.5."), 3, "Step 3 is true for whole numbers. Here you must compare the same places: 0.45 and 0.50."),
            Work("Will the plant grow better with twice the fertiliser?", listOf("One plant got 5 g and grew 10 cm.", "A plant with 0 g grew 4 cm.", "5 g added 6 cm in this test.", "So 10 g will add 12 cm."), 3, "The test did not go above 5 g. Too much fertiliser can damage a plant, so the line can bend."),
            Work("How many people like the new menu?", listOf("The canteen put a box next to the desserts.", "80 people put in a note.", "68 of these 80 notes were positive.", "So 85% of all pupils like the menu."), 3, "68 of 80 is 85% of the notes. The people who eat no dessert or stay away gave no answer."),
            Work("Do heavy things fall faster?", listOf("Drop a stone and a feather.", "The stone lands first.", "The stone is heavier.", "So the weight makes it land first.", "A heavier stone would land earlier than a lighter one."), 3, "The feather also has much more air resistance for its weight. The test changed two things at the same time."),
        )
}

/** Two studies of one question. Only one can show a cause. */
internal object CausePair {
    /** The first option of [other] is the best other reason for the link. */
    data class Case(val question: String, val link: String, val trial: String, val other: List<String>)

    val all =
        listOf(
            Case("Does breakfast improve marks?", "A school asks 900 pupils. Those who eat breakfast have better marks.", "A school draws lots. Half of 200 pupils get breakfast for eight weeks. Their marks rise more than the marks of the others.", listOf("Homes with more time and money can offer both breakfast and help", "Marks can never change", "Pupils like breakfast")),
            Case("Does a walk help sleep?", "A phone app compares 50,000 users. People who walk more sleep longer.", "120 people walk for 30 minutes in some weeks and rest in others. A coin decides the order. They sleep longer in the walking weeks.", listOf("Healthy people can both walk more and sleep better", "A phone cannot count steps at all", "Walking is free")),
            Case("Does a reminder raise attendance?", "People who switched on reminders miss fewer appointments.", "A clinic sends a reminder to each patient whose random number is even. This group misses fewer appointments.", listOf("Careful people switch on reminders and also keep appointments", "The clinic has a phone", "Appointments are short")),
            Case("Does green space lower stress?", "People near parks report less stress than people far from parks.", "A city draws 40 empty lots at random and makes 20 of them green. Stress falls more near these 20.", listOf("Homes near parks cost more, and money can lower stress", "Parks are green", "Stress has no number")),
            Case("Does music training help memory?", "Children with music lessons remember more words.", "80 families want lessons. Lots decide who starts now and who waits a year. After a year the first group remembers more words.", listOf("Families that pay for lessons may also read more at home", "Words are not music", "Children like songs")),
            Case("Does a new tyre save fuel?", "Drivers who bought the tyre use less fuel than other drivers.", "30 taxis use the new and the old tyre in random order on the same routes. They use less fuel with the new one.", listOf("People who buy such tyres may already drive more gently", "Fuel is expensive", "Tyres are round")),
            Case("Does a second screen speed up work?", "In one company, people with two screens finish more tasks.", "The company draws names. 60 of 120 people get a second screen. After a month they finish more tasks than the rest.", listOf("The company may give extra screens to its fastest people", "A screen shows pictures", "Tasks have names")),
            Case("Does a quiet carriage improve reading?", "Passengers in the quiet carriage read more pages.", "Volunteers get a seat by lot in the quiet or the normal carriage with the same book. The quiet group reads more pages.", listOf("People who plan to read choose the quiet carriage", "Books have pages", "Trains are fast")),
        )

    /** True: study A is the trial. */
    fun first(seed: Int) = Random(seed * 29 + 1).nextBoolean()
}

/** Proof steps with the steps that must come before them. */
internal object Proofs {
    data class Step(val text: String, val after: List<Int> = emptyList())

    /** The last step is the conclusion. [fake] does not belong to the proof. */
    data class Proof(val claim: String, val steps: List<Step>, val fake: String, val why: String)

    val all =
        listOf(
            Proof("The sum of two even numbers is even.", listOf(Step("Let a and b be even numbers."), Step("Then a = 2m for a whole number m.", listOf(0)), Step("Also b = 2n for a whole number n.", listOf(0)), Step("So a + b = 2(m + n).", listOf(1, 2)), Step("A number of the form 2 × whole number is even.", listOf(3))), "For example, 4 + 6 = 10.", "One example does not prove a rule for all numbers."),
            Proof("The square of an odd number is odd.", listOf(Step("Let n be an odd number."), Step("Then n = 2k + 1 for a whole number k.", listOf(0)), Step("So n² = 4k² + 4k + 1.", listOf(1)), Step("This is 2(2k² + 2k) + 1.", listOf(2)), Step("So n² is odd.", listOf(3))), "Because n² is odd, n is odd.", "It uses the claim in the opposite direction."),
            Proof("The angles of a triangle add up to 180°.", listOf(Step("Draw a line through the top corner, parallel to the base."), Step("The left angle at this line equals the left base angle.", listOf(0)), Step("The right angle at this line equals the right base angle.", listOf(0)), Step("These two angles and the top angle make a straight line, which is 180°.", listOf(0)), Step("So the three angles of the triangle add up to 180°.", listOf(1, 2, 3))), "Measure the angles of three triangles.", "A measurement is never exact, and three triangles are not all triangles."),
            Proof("There is no largest prime number.", listOf(Step("Suppose that there are only finitely many primes."), Step("Multiply them all and add 1. Call the result N.", listOf(0)), Step("N leaves the remainder 1 when you divide it by any prime of the list.", listOf(1)), Step("But N has a prime factor, so this factor is not in the list.", listOf(2)), Step("This contradicts the start, so the primes never end.", listOf(3))), "So N is always a prime number.", "This is false: 2·3·5·7·11·13 + 1 = 59 · 509. The proof needs only a new prime factor."),
            Proof("The square root of 2 is not a fraction.", listOf(Step("Suppose √2 = p/q in lowest terms."), Step("Then p² = 2q², so p is even.", listOf(0)), Step("Write p = 2r. Then q² = 2r², so q is even.", listOf(1)), Step("Now 2 divides both p and q, against the lowest terms.", listOf(1, 2)), Step("So √2 is not a fraction.", listOf(3))), "√2 = 1.41421356…, and its decimals show no pattern.", "Some decimals that you can see do not prove that no pattern comes later."),
            Proof("The base angles of a triangle with two equal sides are equal.", listOf(Step("Let AB = AC in triangle ABC."), Step("Draw the line from A to the middle M of BC.", listOf(0)), Step("Triangles ABM and ACM have three equal sides: AB = AC, BM = CM, and AM is in both.", listOf(0, 1)), Step("So the two triangles are congruent.", listOf(2)), Step("So the angles at B and C are equal.", listOf(3))), "Because the angles at B and C are equal, AB = AC.", "It starts with the claim, so the proof runs in a circle."),
        )

    /** Null: the proof is right. Else what is wrong. Each order that respects the links is fine. */
    fun check(p: Proof, order: List<Int>): String? {
        if (p.steps.size in order) return "One step does not belong in this proof."
        if (order.size < p.steps.size) return "Something is missing between the start and the claim."
        order.forEachIndexed { i, s -> if (p.steps[s].after.any { it !in order.take(i) }) return "Step ${i + 1} uses something that comes later." }
        if (order.last() != p.steps.lastIndex) return "The proof must end with its conclusion."
        return null
    }
}

/** Two answers that each have a part of the explanation. */
internal object TwoHalves {
    /** [idea] is the needed idea of the sentence, or -1 when the sentence is wrong. */
    data class Line(val text: String, val idea: Int)

    data class Case(val question: String, val a: List<Line>, val b: List<Line>, val note: String) {
        val lines get() = a + b
        val ideas get() = lines.map { it.idea }.filter { it >= 0 }.toSet()
    }

    val all =
        listOf(
            Case("Why do we have seasons?", listOf(Line("The axis of the Earth is tilted.", 0), Line("In summer the Sun stands higher, so its light falls on a smaller area.", 1), Line("The Earth is much nearer to the Sun in summer.", -1)), listOf(Line("The Earth’s axis leans to one side.", 0), Line("As the Earth moves around the Sun, each half leans towards it for a part of the year.", 2), Line("Summer days are also longer, so there is more time for heat.", 3)), "The distance is not the reason: the Earth is nearest to the Sun in January."),
            Case("How does a vaccine protect you?", listOf(Line("It shows the body a harmless part of a germ, or the plan for one.", 0), Line("The immune system makes antibodies against it.", 1), Line("The vaccine kills each germ in the blood directly.", -1)), listOf(Line("The body answers with antibodies.", 1), Line("Memory cells stay in the body.", 2), Line("At a real infection the answer is faster and stronger.", 3)), "The immune system fights the germ, not the vaccine itself."),
            Case("Why does a ship made of steel float?", listOf(Line("The hull holds a lot of air.", 0), Line("So the average density of the ship is lower than that of water.", 1), Line("Steel is lighter than water.", -1)), listOf(Line("The ship pushes water away.", 2), Line("The water pushes up with the weight of the water that moved.", 3), Line("On average, the ship is less dense than water.", 1)), "A solid block of steel sinks. The shape makes the difference."),
            Case("Why did cities grow in the Industrial Revolution?", listOf(Line("Machines moved work from homes to factories.", 0), Line("Factories needed many workers in one place.", 1), Line("City life was healthier than life in a village.", -1)), listOf(Line("New farm methods needed fewer people on the land.", 2), Line("People moved to the towns to find work.", 3), Line("The factories needed many people near them.", 1)), "Many early factory towns were less healthy than villages."),
            Case("Why does bread dough rise?", listOf(Line("Yeast feeds on sugar in the dough.", 0), Line("It gives off carbon dioxide.", 1), Line("The flour itself grows in the warm air.", -1)), listOf(Line("The yeast makes a gas.", 1), Line("Gluten forms an elastic net.", 2), Line("The net traps the bubbles, so the dough gets larger.", 3)), "The flour does not grow. The gas bubbles take up the space."),
            Case("Why can prices rise after a bad harvest?", listOf(Line("There is less grain to sell.", 0), Line("Most people still need about the same amount.", 1), Line("Sellers must raise each price by law.", -1)), listOf(Line("The supply is smaller than before.", 0), Line("Buyers compete for the grain that is left.", 2), Line("So sellers can ask for more.", 3)), "No law is necessary. The competition of the buyers is enough."),
        )

    data class Result(val missing: Int, val twice: Int, val wrong: Int) { val ok get() = missing + twice + wrong == 0 }

    fun check(c: Case, chosen: Set<Int>): Result {
        val got = chosen.map { c.lines[it].idea }
        val good = got.filter { it >= 0 }
        return Result(c.ideas.size - good.toSet().size, good.size - good.toSet().size, got.count { it < 0 })
    }
}
