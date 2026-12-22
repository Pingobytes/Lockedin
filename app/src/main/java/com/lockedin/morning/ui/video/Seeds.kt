package com.lockedin.morning.ui.video

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Checkin
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.data.Habit
import com.lockedin.morning.data.HabitMark
import com.lockedin.morning.data.ReviewLog
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Bag
import com.lockedin.morning.learn.Books
import com.lockedin.morning.learn.Care
import com.lockedin.morning.learn.Challenges
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Hobbies
import com.lockedin.morning.learn.Homework
import com.lockedin.morning.learn.KeyDates
import com.lockedin.morning.learn.Lessons
import com.lockedin.morning.learn.Meals
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Mistakes
import com.lockedin.morning.learn.Money
import com.lockedin.morning.learn.Plans
import com.lockedin.morning.learn.Subjects
import com.lockedin.morning.learn.Texts
import com.lockedin.morning.learn.Timetable
import com.lockedin.morning.learn.Touch
import com.lockedin.morning.learn.Trips
import com.lockedin.morning.learn.Upkeep
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.learn.YouTube
import com.lockedin.morning.ui.toolbox.Toolbox
import java.time.LocalTime

/** The practice person of the mini videos: some cards, two exams, a week of school. The videos never show your own things. */
internal object Seeds {
    const val BIO = "bio"
    const val HIS = "his"

    /** The video of today's lesson. */
    val LESSON = YouTube.Picked("practiceHeart", "How the heart works", "Short lessons", 360, "")
    private val PACK = Ai.Pack("The heart is a pump with four chambers.", listOf("The right side sends blood to the lungs.", "The left side sends blood to the body.", "Valves stop the blood from going back."),
        listOf(Ai.Mcq("How many chambers does the heart have?", listOf("Four", "Two", "Six"), 0, "Two on each side.", "0:40"), Ai.Mcq("Where does the right side send the blood?", listOf("To the lungs", "To the feet", "To the brain"), 0, "It gets oxygen there.", "2:10"), Ai.Mcq("What do the valves do?", listOf("They stop blood from going back", "They make blood", "They warm the blood"), 0, "Each valve opens one way.", "4:05")),
        listOf(Ai.Flash("The heart sends blood to the lungs from this side", "The right side", "2:10")), "Explain how blood goes through the heart.", "practice")

    /** The apps of a day, for "Where my day went". */
    fun spans(day: java.time.LocalDate): List<com.lockedin.morning.learn.DayUse.Span> {
        val at = day.atStartOfDay(Time.zone()).toInstant().toEpochMilli(); val n = day.dayOfMonth
        return listOf(Triple("com.google.android.apps.messaging", 430, 12), Triple("com.android.chrome", 482, 18), Triple("com.google.android.youtube", 505, 27), Triple("com.instagram.android", 612, 9), Triple("com.google.android.apps.messaging", 735, 14),
            Triple("com.instagram.android", 750, 22), Triple("com.android.chrome", 885, 11), Triple("com.google.android.youtube", 925, 34), Triple("com.instagram.android", 965, 13), Triple("com.google.android.youtube", 1170, 41 + n % 9), Triple("com.instagram.android", 1240, 25), Triple("com.google.android.apps.messaging", 1290, 16))
            .map { (p, m, l) -> com.lockedin.morning.learn.DayUse.Span(p, at + m * 60_000L, at + (m + l) * 60_000L) }.filter { it.to < Time.now() }
    }

    /** Sleep in minutes and steps, for the last 14 days. */
    fun nights(): Pair<Map<String, Int>, Map<String, Int>> = (0..13L).associate { Time.format(Time.todayDate().minusDays(it)) to 380 + (it * 47 % 130).toInt() } to (0..13L).associate { Time.format(Time.todayDate().minusDays(it)) to 5200 + (it * 1733 % 6100).toInt() }

    /** The appointments in the calendar of the practice person. */
    fun events(today: java.time.LocalDate, sport: Boolean) = (0..40L).associate { n ->
        val d = today.plusDays(n)
        d to listOfNotNull(if (sport && d.dayOfWeek.value in setOf(2, 4)) com.lockedin.morning.core.PhoneCalendar.Event("Football", 17 * 60, 18 * 60 + 30, 0xFF2E9E6B.toInt()) else null,
            if (d.dayOfWeek.value == 6) com.lockedin.morning.core.PhoneCalendar.Event("Family dinner", 18 * 60, 20 * 60, 0xFF3F7DD6.toInt()) else null)
    }

    /** The clock of the small phone starts at [at] ("16:20"), today. */
    fun clock(at: String) {
        val t = try { LocalTime.parse(at) } catch (_: Exception) { LocalTime.of(16, 20) }
        Time.shift = java.time.LocalDate.now().atTime(t).atZone(Time.zone()).toInstant().toEpochMilli() - System.currentTimeMillis()
    }

    /** What waited while you studied. */
    fun held() = listOf(Triple("com.instagram.android", "Mia", "Look at this video!"), Triple("com.zhiliaoapp.musically", "TikTok", "3 new videos for you"), Triple("com.instagram.android", "Leo", "Are you coming on Saturday?"))
        .mapIndexed { i, (p, who, what) -> com.lockedin.morning.guard.Inbox.Held("held$i", p, com.lockedin.morning.guard.Guard.appName(App.ctx, p), who, what, Time.now() - (i * 7 + 3) * 60_000L, null) }

    suspend fun fill() {
        val s = App.settings; val day = Time.todayDate(); val now = Time.now()
        fun ago(n: Long) = Time.format(day.minusDays(n))
        s.onboarded = true
        s.seenBuild = Int.MAX_VALUE
        s.toolSeen = Toolbox.ALL.mapTo(mutableSetOf()) { it.id }
        s.name = "Alex"
        s.nanoOn = false

        Lessons.savePack(LESSON.id, PACK)

        // ---- study
        s.exams = Exams.write(listOf(
            Exams.Exam(BIO, "Biology", Time.format(day.plusDays(12)), listOf(Exams.Chapter("Cells", ago(6)), Exams.Chapter("Genes", ago(3)), Exams.Chapter("Evolution", ago(1)), Exams.Chapter("The heart"), Exams.Chapter("The brain"), Exams.Chapter("Plants")), ago(14)),
            Exams.Exam(HIS, "History", Time.format(day.plusDays(26)), listOf(Exams.Chapter("The Romans", ago(5)), Exams.Chapter("The Vikings"), Exams.Chapter("The Tudors"), Exams.Chapter("The First World War")), ago(10)),
            Exams.Exam("old1", "Chemistry", ago(30), listOf(Exams.Chapter("Atoms", ago(40))), ago(60), mood = 3, mark = 78),
            Exams.Exam("old2", "French", ago(52), listOf(Exams.Chapter("Verbs", ago(60))), ago(80), mood = 2, mark = 64),
            Exams.Exam("old3", "Maths", ago(75), listOf(Exams.Chapter("Algebra", ago(80))), ago(99), mood = 1, mark = 55),
        ))
        s.classes = Timetable.write(listOf(
            Timetable.Lesson("c1", "Maths", 0b0010101, 9 * 60, 10 * 60), Timetable.Lesson("c2", "Biology", 0b0001011, 10 * 60 + 15, 11 * 60 + 15),
            Timetable.Lesson("c3", "History", 0b0010110, 11 * 60 + 30, 12 * 60 + 30), Timetable.Lesson("c4", "English", 0b0011010, 13 * 60 + 30, 14 * 60 + 30),
            Timetable.Lesson("c5", "Sport", 0b0000100, 14 * 60 + 45, 15 * 60 + 45),
        ))
        s.homework = Homework.write(listOf(Homework.Task("h1", "Maths page 42", "✏️ Maths", Time.format(day.plusDays(2)), 40), Homework.Task("h2", "Read chapter 3", "", Time.format(day.plusDays(4)), 30)))
        s.studyPlans = Plans.write(listOf(Plans.Plan("p1", "The Hobbit", "book", 1, 310, 15, 90, ago(6))))
        s.studySubjects = "🧪 Chemistry"
        Subjects.setGoal("✏️ Maths", 120)
        s.bossWon = "old1=${ago(33)}"
        s.texts = Texts.write(listOf(Texts.Text("t1", "The road not taken", "Two roads diverged in a yellow wood,\nAnd sorry I could not travel both\nAnd be one traveler, long I stood\nAnd looked down one as far as I could", 3)))
        Mistakes.add(BIO, "Mitosis or meiosis", "Mitosis makes two equal cells", Mistakes.Why.entries.first(), ago(4))

        // ---- cards
        val bio = Exams.byId(BIO)!!; val his = Exams.byId(HIS)!!
        val rows = mutableListOf<Card>()
        suspend fun cards(exam: Exams.Exam?, from: Int, vararg qa: Pair<String, String>) {
            val id = Mine.id(exam)
            App.db.videos().upsert(Video(id, if (exam == null) "My cards" else "My cards: ${exam.title}", "Study", status = VideoStatus.DONE, addedAt = now, completedAt = now))
            if (exam != null) Exams.addNote(exam.id, id)
            qa.forEachIndexed { i, (q, a) ->
                val n = from + i; val due = n % 3 == 0
                rows += Card(videoId = id, kind = CardKind.FLASH, front = q, back = a, createdAt = now - 12 * DAY + n, due = if (due) now - 3_600_000L - n * 1000 else now + (1 + n % 11) * DAY,
                    stability = 2.0 + n % 9, difficulty = 4.0 + n % 5, reps = 4, lapses = if (n % 5 == 0) 4 else 0, state = 2, lastReview = now - (1 + n % 4) * DAY)
            }
        }
        cards(bio, 0, "The powerhouse of the cell" to "Mitochondria", "The largest organ of the body" to "The skin", "The process plants use to make sugar" to "Photosynthesis", "The part of the cell with the DNA" to "The nucleus",
            "The gas that plants take in" to "Carbon dioxide", "The blood cells that fight illness" to "White blood cells", "The bone that protects the brain" to "The skull", "The number of chambers in the heart" to "Four",
            "The study of living things" to "Biology", "The shape of DNA" to "A double helix")
        cards(his, 10, "The first Roman emperor" to "Augustus", "The year of the Battle of Hastings" to "1066", "The ship of the Vikings" to "Longship", "The king with six wives" to "Henry VIII", "The year the First World War began" to "1914")
        cards(null, 15, "The capital of Australia" to "Canberra", "The author of Hamlet" to "Shakespeare", "The planet with rings" to "Saturn", "The metal with the symbol Fe" to "Iron", "le chat" to "the cat", "la maison" to "the house", "le pain" to "the bread", "l'eau" to "the water")
        App.db.cards().insertAll(rows)

        App.db.videos().upsert(Video("practiceSleep", "Why sleep helps you learn", "Short lessons", 540, "health", VideoStatus.DONE, addedAt = now - 2 * DAY, completedAt = now - DAY,
            takeaways = "Put your phone in another room before you go to bed.\nGet up at the same time each day, also at the weekend."))

        // ---- the last weeks
        for (n in 1..60L) {
            App.db.days().upsert(DayStat(ago(n), xp = 30 + (n * 17 % 60).toInt(), watchSec = (n % 4).toInt() * 500, lessons = if (n % 5 == 4L) 0 else 1, reviews = 8 + (n * 5 % 22).toInt(), reviewsRight = 6 + (n * 5 % 18).toInt(), gateOpens = 3, backOuts = (n % 4).toInt(),
                distractSec = 1500 + (n * 311 % 2400).toInt(), focusMin = (n * 5 % 50).toInt(), earnedSec = 1800, spentSec = 900))
            if (n % 7 != 6L) App.db.study().insert(StudySession(day = ago(n), t = now - n * DAY + (n % 5) * 1_800_000L, subject = listOf("🎓 Biology: Cells", "✏️ Maths", "🎓 History: The Romans", "🧪 Chemistry")[(n % 4).toInt()], kind = "silent", sec = 1200 + (n * 97 % 1500).toInt(), stops = 0, reached = true))
        }
        // The hours for the exams that are over: more hours, better marks.
        for ((what, min, on) in listOf(Triple("🎓 Chemistry: Atoms", 90, listOf(33L, 37L, 41L, 46L, 52L)), Triple("🎓 French: Verbs", 70, listOf(55L, 60L, 66L, 72L)), Triple("🎓 Maths: Algebra", 50, listOf(78L, 84L, 92L))))
            on.forEach { n -> App.db.study().insert(StudySession(day = ago(n), t = now - n * DAY, subject = what, kind = "silent", sec = min * 60, stops = 0, reached = true)) }
        App.db.days().upsert(DayStat(ago(0), xp = 35, watchSec = 900, lessons = 1, reviews = 6, reviewsRight = 5, gateOpens = 2, backOuts = 1, distractSec = 1260, earnedSec = 1800))
        repeat(80) { i -> val t = now - (i / 6) * DAY - (i % 6) * 1_500_000L; App.db.reviews().insert(ReviewLog(cardId = 1L + i % 20, day = Time.dayOf(t), t = t, rating = if (i % 7 == 0) 1 else 3, elapsedDays = 2.0, stabilityAfter = 5.0)) }

        // ---- grow
        App.db.grow().upsert(Habit(name = "Drink water", emoji = "💧", cue = "I wake up", createdDay = ago(40)))
        App.db.grow().upsert(Habit(name = "Read 10 pages", emoji = "📚", cue = "dinner", createdDay = ago(40)))
        App.db.grow().upsert(Habit(name = "Walk", emoji = "🚶", cue = "school", createdDay = ago(20)))
        for (n in 1..20L) { App.db.grow().mark(HabitMark(ago(n), 1, true)); if (n % 3 != 0L) App.db.grow().mark(HabitMark(ago(n), 2, true)); if (n % 2 == 0L) App.db.grow().mark(HabitMark(ago(n), 3, true)) }
        for (n in 1..14L) App.db.grow().checkin(Checkin(ago(n), mood = 2 + (n % 4).toInt(), energy = 2 + (n % 3).toInt(), sleep = 2 + ((n + 1) % 4).toInt()))

        // ---- life
        Money.addGoal("New bike", 45_000); Money.addBill("Phone", 1500, 5); Money.addBill("Music", 1099, 18)
        Money.spend(1250, "Food", "Lunch"); Money.spend(480, "Travel", "Bus"); Money.spend(2400, "Fun", "Cinema")
        s.money = Money.write(Money.budget(Money.budget(Money.state(), "Food", 12_000), "Fun", 5_000).let { m -> Money.save(m, m.goals.first().id, 18_000) })
        Meals.saveMeal(0, "Pasta", listOf("Pasta", "Tomatoes", "Cheese")); Meals.saveMeal(0, "Tacos", listOf("Tortillas", "Beans", "Avocado"))
        Meals.plan(day, "Pasta"); Meals.plan(day.plusDays(2), "Tacos"); Meals.addShop(listOf("Milk", "Bread"))
        s.chores = Chores.write(listOf(Chores.Chore(1, "Dishes", 1, ago(1)), Chores.Chore(2, "Vacuum", 7, ago(8)), Chores.Chore(3, "Change sheets", 14, ago(5))))
        s.care = Care.write(Care.add(Care.add(emptyList(), "Milo", Care.Kind.Dog, 11), "Fern", Care.Kind.Plant, 12))
        s.books = Books.write(Books.setGoal(Books.State(), 12).let { b -> Books.add(b, "The Hobbit", "J. R. R. Tolkien", 310, Books.Shelf.Reading, day.minusDays(6), 21, 90) }.let { b -> Books.add(b, "Dune", "Frank Herbert", 412, Books.Shelf.Want, day, 22) })
        s.trips = Trips.write(Trips.add(emptyList(), "Lake camp", day.plusDays(9), 3, Trips.Type.Camping, 31))
        s.keyDates = KeyDates.write(KeyDates.add(KeyDates.add(emptyList(), "Mum", KeyDates.Kind.Birthday, day.plusDays(5).minusYears(48), 0, 41), "Passport", KeyDates.Kind.Passport, day.plusDays(200), 0, 42))
        s.upkeep = Upkeep.write(listOf(Upkeep.Job(51, "Smoke alarm test", 1, true, Upkeep.Pic.Tool, listOf(ago(33))), Upkeep.Job(52, "Bike oil", 2, true, Upkeep.Pic.Tool, listOf(ago(20)))))
        s.waitBuy = WaitBuy.add("", "Headphones", 8900, 48, now - 50 * 3_600_000L).let { WaitBuy.add(it, "Trainers", 7500, 7 * 24, now - 2 * DAY) }
        s.keepTouch = Touch.add("", "Grandma", Touch.Every.Week, day.minusDays(9)).let { Touch.add(it, "Sam", Touch.Every.TwoWeeks, day.minusDays(4)) }
        val tomorrow = day.plusDays(1).dayOfWeek
        s.bag = listOf("Maths book", "Lunch", "Charger").fold("") { b, x -> Bag.add(b, tomorrow, x) }
        Hobbies.add("Guitar", Hobbies.Kind.Music, 60)
        s.challenges = Challenges.write(listOf(Challenges.Challenge(61, "Read 10 pages", 14, ago(5), setOf(ago(5), ago(4), ago(3), ago(1)))))
    }

    private const val DAY = 86_400_000L
}
