package com.lockedin.morning.learn

/** Care label symbols for the "Laundry symbols" tool. The drawing is in ui/toolbox. No Android here. */
object Laundry {
    enum class Group(val title: String) { Wash("Washing"), Bleach("Bleaching"), Tumble("Tumble drying"), Dry("Drying"), Iron("Ironing"), Clean("Professional cleaning") }

    /** What the picture is made of. */
    enum class Shape { Tub, HandTub, Triangle, TumbleSquare, DrySquare, Iron, Circle }

    /** A mark inside a drying square, or inside a triangle. */
    enum class Mark { None, Line, Drip, Flat, Slashes }

    /**
     * [number] is a wash heat in degrees, [dots] are the heat dots, [bars] are the lines below for a gentle cycle,
     * [letter] is the letter in a cleaning circle, and [cross] means "do not".
     */
    class Symbol(
        val id: String, val group: Group, val name: String, val meaning: String, val shape: Shape,
        val number: Int = 0, val dots: Int = 0, val bars: Int = 0, val letter: String = "", val mark: Mark = Mark.None, val cross: Boolean = false,
    )

    val ALL = listOf(
        Symbol("wash30", Group.Wash, "Wash at 30", "Machine wash at up to 30 °C.", Shape.Tub, number = 30),
        Symbol("wash40", Group.Wash, "Wash at 40", "Machine wash at up to 40 °C.", Shape.Tub, number = 40),
        Symbol("wash60", Group.Wash, "Wash at 60", "Machine wash at up to 60 °C.", Shape.Tub, number = 60),
        Symbol("wash95", Group.Wash, "Wash at 95", "Machine wash at up to 95 °C.", Shape.Tub, number = 95),
        Symbol("gentle", Group.Wash, "Gentle wash", "Gentle wash at up to 40 °C. Use a slower spin.", Shape.Tub, number = 40, bars = 1),
        Symbol("verygentle", Group.Wash, "Very gentle wash", "Very gentle wash at up to 30 °C. Use the slowest spin.", Shape.Tub, number = 30, bars = 2),
        Symbol("hand", Group.Wash, "Hand wash", "Wash by hand in warm water, up to 40 °C.", Shape.HandTub),
        Symbol("nowash", Group.Wash, "Do not wash", "Do not wash this in water.", Shape.Tub, cross = true),
        Symbol("bleach", Group.Bleach, "Bleach allowed", "You can use any bleach.", Shape.Triangle),
        Symbol("o2bleach", Group.Bleach, "Oxygen bleach only", "Use only oxygen bleach. Do not use chlorine bleach.", Shape.Triangle, mark = Mark.Slashes),
        Symbol("nobleach", Group.Bleach, "Do not bleach", "Do not use any bleach.", Shape.Triangle, cross = true),
        Symbol("tumblelow", Group.Tumble, "Tumble dry low", "Tumble dry on low heat.", Shape.TumbleSquare, dots = 1),
        Symbol("tumblenormal", Group.Tumble, "Tumble dry normal", "Tumble dry on normal heat.", Shape.TumbleSquare, dots = 2),
        Symbol("notumble", Group.Tumble, "Do not tumble dry", "Do not put this in a tumble dryer.", Shape.TumbleSquare, cross = true),
        Symbol("linedry", Group.Dry, "Line dry", "Hang it on a line to dry.", Shape.DrySquare, mark = Mark.Line),
        Symbol("dripdry", Group.Dry, "Drip dry", "Hang it wet, with no wringing, and let it drip.", Shape.DrySquare, mark = Mark.Drip),
        Symbol("dryflat", Group.Dry, "Dry flat", "Lay it flat to dry.", Shape.DrySquare, mark = Mark.Flat),
        Symbol("ironlow", Group.Iron, "Iron on low", "Iron on low heat, up to 110 °C. Steam can harm it.", Shape.Iron, dots = 1),
        Symbol("ironmedium", Group.Iron, "Iron on medium", "Iron on medium heat, up to 150 °C.", Shape.Iron, dots = 2),
        Symbol("ironhot", Group.Iron, "Iron on hot", "Iron on high heat, up to 200 °C.", Shape.Iron, dots = 3),
        Symbol("noiron", Group.Iron, "Do not iron", "Do not iron this.", Shape.Iron, cross = true),
        Symbol("dryclean", Group.Clean, "Dry clean", "A dry cleaner can clean this.", Shape.Circle),
        Symbol("dryp", Group.Clean, "Dry clean, P", "Dry clean only, with a standard solvent.", Shape.Circle, letter = "P"),
        Symbol("dryf", Group.Clean, "Dry clean, F", "Dry clean only, with a gentle solvent.", Shape.Circle, letter = "F"),
        Symbol("wetclean", Group.Clean, "Professional wet clean", "A professional can clean this with water.", Shape.Circle, letter = "W"),
        Symbol("nodryclean", Group.Clean, "Do not dry clean", "Do not dry clean this.", Shape.Circle, cross = true),
    )

    /** Symbols where each word of [query] is in the name, the meaning or the group. */
    fun find(query: String): List<Symbol> {
        val words = Find.words(query)
        return if (words.isEmpty()) ALL else ALL.filter { s ->
            val t = Find.plain("${s.name} ${s.meaning} ${s.group.title}")
            words.all { it in t }
        }
    }
}
