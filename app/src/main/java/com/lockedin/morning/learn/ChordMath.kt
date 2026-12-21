package com.lockedin.morning.learn

/** Notes of chords and scales, and the guitar shapes for the 12 major and 12 minor chords. Pitch classes: C = 0 ... B = 11. */
object Chords {
    private const val LETTERS = "CDEFGAB"
    private val NATURAL = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    private val SHARP_NAMES = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    private val FLAT_NAMES = listOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")

    /** The names on the root buttons. */
    val ROOT_LABELS = listOf("C", "C♯/D♭", "D", "D♯/E♭", "E", "F", "F♯/G♭", "G", "G♯/A♭", "A", "A♯/B♭", "B")

    // The spelling of the root. Major keys that people write with flats use flats. Minor keys that people write with sharps use sharps.
    private val MAJOR_ROOT = listOf("C", "D♭", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
    private val MINOR_ROOT = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B")

    /** One step of a chord: how many letters up (a third is 2), and how many semitones. */
    class Step(val letters: Int, val semis: Int)

    enum class Type(val symbol: String, val label: String, val minorKey: Boolean, val steps: List<Step>) {
        Major("", "Major", false, listOf(Step(0, 0), Step(2, 4), Step(4, 7))),
        Minor("m", "Minor", true, listOf(Step(0, 0), Step(2, 3), Step(4, 7))),
        Seventh("7", "7", false, listOf(Step(0, 0), Step(2, 4), Step(4, 7), Step(6, 10))),
        Major7("maj7", "maj7", false, listOf(Step(0, 0), Step(2, 4), Step(4, 7), Step(6, 11))),
        Minor7("m7", "m7", true, listOf(Step(0, 0), Step(2, 3), Step(4, 7), Step(6, 10))),
        Sus2("sus2", "sus2", false, listOf(Step(0, 0), Step(1, 2), Step(4, 7))),
        Sus4("sus4", "sus4", false, listOf(Step(0, 0), Step(3, 5), Step(4, 7))),
        Dim("dim", "dim", true, listOf(Step(0, 0), Step(2, 3), Step(4, 6))),
        Aug("aug", "aug", false, listOf(Step(0, 0), Step(2, 4), Step(4, 8))),
    }

    private val MAJOR_SCALE = listOf(Step(0, 0), Step(1, 2), Step(2, 4), Step(3, 5), Step(4, 7), Step(5, 9), Step(6, 11))

    /** The root name for the chord, like "E♭" for pitch class 3. */
    fun rootName(root: Int, minorKey: Boolean): String = (if (minorKey) MINOR_ROOT else MAJOR_ROOT)[Math.floorMod(root, 12)]

    private fun spell(rootName: String, root: Int, steps: List<Step>): List<String> {
        val letter = LETTERS.indexOf(rootName[0])
        return steps.map { s ->
            val pc = Math.floorMod(root + s.semis, 12)
            val li = (letter + s.letters) % 7
            var diff = Math.floorMod(pc - NATURAL[li], 12)
            if (diff > 6) diff -= 12
            when (diff) {
                0 -> LETTERS[li].toString()
                1 -> LETTERS[li] + "♯"
                -1 -> LETTERS[li] + "♭"
                // A double sharp or flat is hard to read. Use the plain name of the same note.
                else -> (if (diff > 0) SHARP_NAMES else FLAT_NAMES)[pc]
            }
        }
    }

    /** The notes of the chord, in order from the root. */
    fun notes(root: Int, type: Type): List<String> = spell(rootName(root, type.minorKey), Math.floorMod(root, 12), type.steps)

    /** The notes of the major scale of [root]. */
    fun majorScale(root: Int): List<String> = spell(rootName(root, false), Math.floorMod(root, 12), MAJOR_SCALE)

    /** The pitch classes of the chord. */
    fun pitchClasses(root: Int, type: Type): Set<Int> = type.steps.map { Math.floorMod(root + it.semis, 12) }.toSet()

    /** "C", "Cm", "C7", "Cmaj7" ... */
    fun title(root: Int, type: Type): String = rootName(root, type.minorKey) + type.symbol

    /** "C major", "F♯ minor", or "G7". */
    fun fullName(root: Int, type: Type): String = when (type) {
        Type.Major -> rootName(root, false) + " major"
        Type.Minor -> rootName(root, true) + " minor"
        else -> title(root, type)
    }

    /**
     * A guitar shape. [frets] has 6 values from the low E string to the high E string: -1 is a muted string, 0 is open,
     * and a number is a fret. [barre] is the fret of a barre (one finger across the strings), or 0 for none.
     */
    class Shape(val frets: List<Int>, val barre: Int = 0)

    /** The open strings, low to high, as pitch classes: E A D G B E. */
    val OPEN_STRINGS = listOf(4, 9, 2, 7, 11, 4)

    private fun shape(text: String, barre: Int = 0) = Shape(text.map { if (it == 'x') -1 else it.digitToInt(16) }, barre)

    // Index = root pitch class. Each of these is a common open or barre shape. The test checks every note against the chord.
    private val MAJOR_SHAPES = listOf(
        shape("x32010"), shape("x46664", 4), shape("xx0232"), shape("x68886", 6), shape("022100"), shape("133211", 1),
        shape("244322", 2), shape("320003"), shape("466544", 4), shape("x02220"), shape("x13331", 1), shape("x24442", 2),
    )
    private val MINOR_SHAPES = listOf(
        shape("x35543", 3), shape("x46654", 4), shape("xx0231"), shape("x68876", 6), shape("022000"), shape("133111", 1),
        shape("244222", 2), shape("355333", 3), shape("466444", 4), shape("x02210"), shape("x13321", 1), shape("x24432", 2),
    )

    /** The guitar shape, only for the 12 major and the 12 minor chords. Other chords give null. */
    fun shapeFor(root: Int, type: Type): Shape? = when (type) {
        Type.Major -> MAJOR_SHAPES[Math.floorMod(root, 12)]
        Type.Minor -> MINOR_SHAPES[Math.floorMod(root, 12)]
        else -> null
    }

    /** The pitch class of each sounded string of [shape]. A muted string gives null. */
    fun soundedClasses(shape: Shape): List<Int?> = shape.frets.mapIndexed { i, f -> if (f < 0) null else Math.floorMod(OPEN_STRINGS[i] + f, 12) }
}
