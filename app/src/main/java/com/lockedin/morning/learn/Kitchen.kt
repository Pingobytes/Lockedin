package com.lockedin.morning.learn

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** The logic of the "Kitchen and home" tools in the Toolbox. No Android here. */

/** Recipe scaling and tidy fractions. */
object Scaler {
    const val MAX_LINES = 30
    private const val TOL = 0.02
    private val FRACS = listOf(
        1.0 / 8 to "1/8", 1.0 / 4 to "1/4", 1.0 / 3 to "1/3", 3.0 / 8 to "3/8", 1.0 / 2 to "1/2",
        5.0 / 8 to "5/8", 2.0 / 3 to "2/3", 3.0 / 4 to "3/4", 7.0 / 8 to "7/8",
    )

    /** How much to multiply by, or null if a number is not a good one. */
    fun factor(have: Double?, want: Double?): Double? =
        if (have != null && want != null && have > 0 && want > 0) want / have else null

    /** "2", "1.5", "1/2" and "1 1/2" all work. A comma can be the decimal mark. */
    fun parse(text: String): Double? {
        val parts = text.trim().replace(',', '.').split(Regex("\\s+")).filter { it.isNotEmpty() }
        val v = when (parts.size) {
            1 -> one(parts[0])
            2 -> {
                val whole = parts[0].toIntOrNull()
                val part = one(parts[1])
                if (whole == null || whole < 0 || part == null || '/' !in parts[1]) null else whole + part
            }
            else -> null
        }
        return v?.takeIf { it.isFinite() && it >= 0 && it < 1e6 }
    }

    private fun one(s: String): Double? {
        if ('/' !in s) return s.toDoubleOrNull()
        val p = s.split('/')
        if (p.size != 2) return null
        val n = p[0].toDoubleOrNull() ?: return null
        val d = p[1].toDoubleOrNull() ?: return null
        return if (d > 0) n / d else null
    }

    /** "1 1/2", "1/3", "2" or, when no fraction fits, a short decimal. */
    fun tidy(x: Double): String {
        if (!x.isFinite() || x <= 0) return "0"
        if (x >= 100) return x.roundToInt().toString()
        val whole = floor(x).toInt()
        val frac = x - whole
        if (frac < TOL) return if (whole == 0) decimal(x) else "$whole"
        if (frac > 1 - TOL) return "${whole + 1}"
        val best = FRACS.minByOrNull { abs(it.first - frac) }!!
        if (abs(best.first - frac) > TOL) return decimal(x)
        return if (whole == 0) best.second else "$whole ${best.second}"
    }

    private fun decimal(x: Double): String {
        val digits = if (x >= 10) 0 else if (x >= 1) 1 else 2
        val s = String.format(Locale.ROOT, "%.${digits}f", x)
        return if ('.' in s) s.trimEnd('0').trimEnd('.') else s
    }
}

/** Oven temperatures, with fan ovens and UK gas marks. */
object Oven {
    class Gas(val mark: String, val c: Int, val f: Int, val word: String) {
        val fan get() = c - FAN_DROP
    }

    const val FAN_DROP = 20
    const val FROM_C = 0
    const val FROM_F = 1
    const val FROM_FAN = 2

    val GAS = listOf(
        Gas("1/4", 110, 225, "very cool"), Gas("1/2", 120, 250, "very cool"), Gas("1", 140, 275, "cool"),
        Gas("2", 150, 300, "cool"), Gas("3", 160, 325, "warm"), Gas("4", 180, 350, "moderate"),
        Gas("5", 190, 375, "moderately hot"), Gas("6", 200, 400, "hot"), Gas("7", 220, 425, "hot"),
        Gas("8", 230, 450, "very hot"), Gas("9", 240, 475, "very hot"),
    )

    class Temps(val c: Int, val f: Int, val fan: Int, val gas: Gas?)

    fun gasFor(c: Int): Gas? = if (c in 105..245) GAS.minByOrNull { abs(it.c - c) } else null

    private fun fahrenheit(c: Int): Int =
        GAS.firstOrNull { it.c == c }?.f ?: (Math.round((c * 9.0 / 5 + 32) / 5.0) * 5).toInt()

    private fun celsius(f: Int): Int =
        GAS.firstOrNull { it.f == f }?.c ?: Math.round((f - 32) * 5.0 / 9).toInt()

    /** All the temperatures from one. [kind] says what [v] is. Null if it is not an oven temperature. */
    fun from(kind: Int, v: Double): Temps? {
        if (!v.isFinite()) return null
        val c = when (kind) {
            FROM_F -> celsius(Math.round(v).toInt())
            FROM_FAN -> Math.round(v).toInt() + FAN_DROP
            else -> Math.round(v).toInt()
        }
        if (c !in 50..320) return null
        return Temps(c, fahrenheit(c), c - FAN_DROP, gasFor(c))
    }
}

/** Boiling times for a medium egg that goes into boiling water. A guide only. */
object Eggs {
    /** [set] is how much of the yolk is firm, from 0 to 1. */
    class Level(val name: String, val look: String, val minutes: Int, val set: Float)

    val LEVELS = listOf(
        Level("Soft", "Runny yolk, set white", 6, 0f),
        Level("Jammy", "Soft, sticky yolk", 7, 0.35f),
        Level("Medium", "Creamy yolk, firm edge", 9, 0.7f),
        Level("Hard", "Firm yolk all through", 11, 1f),
    )
}

/** Common swaps for things that you may not have. */
object Swaps {
    class Swap(val item: String, val use: String)

    val ALL = listOf(
        Swap("Buttermilk, 1 cup", "1 cup milk and 1 tbsp lemon juice or white vinegar. Wait 5 minutes."),
        Swap("Egg in baking, 1 egg", "1 tbsp ground flaxseed and 3 tbsp water. Wait 5 minutes."),
        Swap("Egg in a cake, 1 egg", "1/4 cup (60 g) apple sauce or mashed banana."),
        Swap("Egg as a binder, 1 egg", "1 tbsp chia seeds and 3 tbsp water. Wait 10 minutes."),
        Swap("Heavy cream, 1 cup", "3/4 cup milk and 1/4 cup melted butter. It will not whip."),
        Swap("Half and half, 1 cup", "1/2 cup milk and 1/2 cup cream."),
        Swap("Sour cream", "Plain yogurt, the same amount."),
        Swap("Creme fraiche", "Sour cream, the same amount."),
        Swap("Yogurt", "Sour cream or creme fraiche, the same amount."),
        Swap("Mayonnaise in a dressing", "Plain Greek yogurt, the same amount."),
        Swap("Cream cheese", "Mascarpone, the same amount."),
        Swap("Ricotta", "Cottage cheese, blended smooth."),
        Swap("Parmesan", "Pecorino Romano. It is saltier, so use a little less."),
        Swap("Milk, 1 cup", "1/2 cup evaporated milk and 1/2 cup water."),
        Swap("Cow's milk (no dairy)", "Oat, soy or almond milk, the same amount."),
        Swap("Baking powder, 1 tsp", "1/4 tsp baking soda and 1/2 tsp cream of tartar."),
        Swap("Baking soda, 1 tsp", "About 3 tsp baking powder. The taste may change."),
        Swap("Self-raising flour, 150 g", "150 g plain flour and 2 tsp baking powder."),
        Swap("Cake flour, 1 cup", "1 cup plain flour minus 2 tbsp, then add 2 tbsp cornflour."),
        Swap("Bread flour", "Plain flour. The bread will be a little softer."),
        Swap("Cornflour (cornstarch), 1 tbsp", "2 tbsp plain flour, for thickening."),
        Swap("Arrowroot", "Cornflour, the same amount, for thickening."),
        Swap("Brown sugar, 1 cup", "1 cup white sugar and 1 tbsp molasses."),
        Swap("Caster sugar", "Granulated sugar, blended for a few seconds."),
        Swap("Icing sugar, 1 cup", "1 cup white sugar and 1 tbsp cornflour, blended to a fine powder."),
        Swap("Honey", "Maple syrup or golden syrup, the same amount."),
        Swap("Golden syrup", "Honey or maple syrup, the same amount."),
        Swap("Butter, 1 cup, in baking", "1 cup block margarine, or 3/4 cup oil."),
        Swap("Vegetable oil in baking", "Melted butter, the same amount."),
        Swap("Peanut butter", "Almond or sunflower seed butter, the same amount."),
        Swap("Unsweetened chocolate, 1 oz (28 g)", "3 tbsp cocoa powder and 1 tbsp butter or oil."),
        Swap("Chocolate chips", "A chocolate bar, chopped, the same weight."),
        Swap("Vanilla extract", "Vanilla bean paste, the same amount."),
        Swap("Lemon juice", "Lime juice, the same amount."),
        Swap("Lemon zest", "Orange zest, the same amount."),
        Swap("White wine vinegar", "Apple cider vinegar, the same amount."),
        Swap("White wine in a sauce", "Chicken or vegetable stock and a splash of lemon juice."),
        Swap("Fresh herbs, 1 tbsp", "1 tsp dried herbs."),
        Swap("Fresh garlic, 1 clove", "1/2 tsp garlic from a jar, or 1/8 tsp garlic powder."),
        Swap("Fresh ginger, 1 tbsp grated", "1/4 tsp ground ginger."),
        Swap("Onion", "Shallots or leeks, about the same amount."),
        Swap("Passata", "Tinned chopped tomatoes, blended smooth."),
        Swap("Allspice, 1 tsp", "1/2 tsp cinnamon, 1/4 tsp nutmeg and 1/4 tsp ground cloves."),
        Swap("Chilli flakes", "Cayenne pepper. Use about half as much."),
        Swap("Soy sauce", "Tamari, the same amount."),
        Swap("Breadcrumbs", "Crushed crackers or cornflakes, the same amount."),
        Swap("Fresh yeast, 15 g", "1 sachet (7 g) of dried yeast."),
        Swap("Stock, 500 ml", "1 stock cube in 500 ml of hot water."),
        Swap("Rice", "Couscous or cauliflower rice."),
        Swap("Spaghetti", "Any long pasta, such as linguine."),
        Swap("Egg wash", "Brush with milk or cream for a softer shine."),
    )

    /** Swaps where each word of [query] is in the item or in the swap. */
    fun find(query: String): List<Swap> {
        val words = Find.words(query)
        return if (words.isEmpty()) ALL else ALL.filter { s -> val t = Find.plain("${s.item} ${s.use}"); words.all { it in t } }
    }
}

/** Meal ideas. Add new meals at the END: the saved list keeps the number of a meal. */
object Dinner {
    enum class Kind(val label: String) { Quick("Quick"), Veggie("Veggie"), Comfort("Comfort"), Light("Light") }
    class Meal(val name: String, val kind: Kind)

    const val MAX_FAVS = 20

    private fun m(kind: Kind, vararg names: String) = names.map { Meal(it, kind) }

    val MEALS: List<Meal> =
        m(Kind.Quick, "Cheese omelette and salad", "Chicken wraps with crunchy veg", "Egg fried rice", "Spaghetti with garlic and olive oil",
            "Quesadillas with cheese and beans", "Prawn noodle stir-fry", "Pitta pizzas", "Fish finger sandwiches",
            "Scrambled eggs on toast", "Ham and cheese toasties", "Tuna and sweetcorn pasta", "Pesto pasta with peas",
            "Shakshuka with bread", "Tacos with minced beef", "Cheese and tomato flatbreads", "Naan bread pizzas") +
        m(Kind.Veggie, "Vegetable curry with rice", "Chickpea and spinach curry", "Bean chilli with rice", "Mushroom risotto",
            "Tofu and vegetable stir-fry", "Spinach and ricotta pasta", "Lentil dal with flatbread", "Stuffed peppers with rice",
            "Falafel wraps with salad", "Sweet potato and black bean tacos", "Aubergine parmigiana", "Vegetable lasagne",
            "Halloumi and vegetable skewers", "Roast vegetables with couscous", "Gnocchi with tomato sauce", "Veggie burgers with wedges") +
        m(Kind.Comfort, "Shepherd's pie", "Macaroni cheese", "Sausage and mash with gravy", "Beef stew with dumplings",
            "Chicken and leek pie", "Lasagne", "Roast chicken dinner", "Toad in the hole",
            "Spaghetti bolognese", "Chilli con carne with rice", "Fish pie", "Jacket potato with cheese and beans",
            "Chicken and mushroom casserole", "Meatballs in tomato sauce", "Creamy chicken bake", "Pot roast with potatoes") +
        m(Kind.Light, "Greek salad with pitta", "Chicken and avocado salad", "Grilled salmon with green beans", "Prawn and avocado salad",
            "Vegetable soup", "Tomato and basil soup", "Chicken noodle soup", "Tuna salad with egg and beans",
            "Summer rolls with dipping sauce", "Poached fish with steamed veg", "Lemon chicken with salad", "Egg and spinach salad",
            "Cold noodle salad with cucumber", "Courgette fritters with yogurt", "Baked cod with tomatoes", "Lentil salad with feta")

    /** A meal number, not [current] if there is a choice. [kind] null means any kind. */
    fun pick(kind: Kind?, current: Int, rnd: Random): Int {
        val ok = MEALS.indices.filter { kind == null || MEALS[it].kind == kind }
        val pool = if (ok.size > 1) ok.filter { it != current } else ok
        return pool[rnd.nextInt(pool.size)]
    }

    fun toggle(favs: Set<Int>, i: Int): Set<Int> = when {
        i in favs -> favs - i
        favs.size >= MAX_FAVS || i !in MEALS.indices -> favs
        else -> favs + i
    }

    fun read(items: Set<String>): Set<Int> = items.mapNotNull { it.toIntOrNull() }.filter { it in MEALS.indices }.toSet()
}

/** Foods in the fridge and the last day to use them. Saved as lines "name;day" (day = days since 1970). */
object Fridge {
    const val MAX = 60
    const val NAME_MAX = 30
    const val SOON = 2

    class Item(val name: String, val day: Long)
    enum class State { Expired, Soon, Ok }

    fun cleanName(s: String) = s.replace(Regex("[;\\n\\r]"), " ").replace(Regex("\\s+"), " ").trim().take(NAME_MAX)

    fun read(text: String): List<Item> = text.split("\n").mapNotNull { line ->
        val at = line.lastIndexOf(';')
        val day = if (at > 0) line.substring(at + 1).trim().toLongOrNull() else null
        val name = if (at > 0) cleanName(line.substring(0, at)) else ""
        if (day == null || name.isEmpty()) null else Item(name, day)
    }.take(MAX)

    fun write(items: List<Item>): String = items.take(MAX).joinToString("\n") { "${cleanName(it.name)};${it.day}" }

    /** The list with one more food, or the same list if the name is empty or the list is full. */
    fun add(items: List<Item>, name: String, day: Long): List<Item> {
        val n = cleanName(name)
        return if (n.isEmpty() || items.size >= MAX) items else items + Item(n, day)
    }

    fun daysLeft(item: Item, today: Long): Long = item.day - today

    fun state(left: Long) = when { left < 0 -> State.Expired; left <= SOON -> State.Soon; else -> State.Ok }

    /** Fewest days left first. Equal days go by name. */
    fun sorted(items: List<Item>, today: Long): List<Item> =
        items.sortedWith(compareBy<Item>({ daysLeft(it, today) }, { it.name.lowercase() }))

    fun label(left: Long): String = when {
        left < -1 -> "Out of date ${-left} days ago"
        left == -1L -> "Out of date yesterday"
        left == 0L -> "Last day is today"
        left == 1L -> "1 day left"
        else -> "$left days left"
    }
}

/** How much coffee for how much water. */
object Coffee {
    class Brew(val name: String, val water: Int, val grind: String, val note: String)

    const val CUP_ML = 240.0
    const val GOLDEN_G_PER_LITRE = 55.0

    val BREWS = listOf(
        Brew("Pour over", 16, "Medium grind", ""),
        Brew("French press", 15, "Coarse grind", ""),
        Brew("Espresso", 2, "Fine grind", "For espresso, the water number is the weight of the drink in the cup."),
        Brew("Cold brew", 8, "Coarse grind", "Cold brew is strong. Add water or milk to taste."),
        Brew("Moka pot", 10, "Fine to medium grind", ""),
    )

    fun waterFromCups(cups: Double) = cups * CUP_ML

    /** Grams of coffee for [water] grams of water at 1 : [parts]. */
    fun grams(water: Double, parts: Int) = if (water > 0 && parts > 0) water / parts else 0.0

    /** The Golden Cup guide: 55 g of coffee for each litre of water, about 1 : 18. */
    fun golden(water: Double) = if (water > 0) water * GOLDEN_G_PER_LITRE / 1000 else 0.0
}

/** Baking pan sizes. Sizes are in inches. */
object Pans {
    enum class Shape { Round, Square, Rectangle }

    class Pan(val shape: Shape, val a: Double, val b: Double = a) {
        val area: Double get() = if (shape == Shape.Round) PI * (a / 2) * (a / 2) else a * b
        private fun cm(x: Double) = (x * 2.54).roundToInt()
        private fun inch(x: Double) = if (x == floor(x)) x.toInt().toString() else x.toString()
        val label: String get() = when (shape) {
            Shape.Round -> "Round ${inch(a)} in (${cm(a)} cm)"
            Shape.Square -> "Square ${inch(a)} in (${cm(a)} cm)"
            Shape.Rectangle -> "Rectangle ${inch(a)} x ${inch(b)} in (${cm(a)} x ${cm(b)} cm)"
        }
    }

    val ALL = listOf(
        Pan(Shape.Round, 6.0), Pan(Shape.Round, 8.0), Pan(Shape.Round, 9.0), Pan(Shape.Round, 10.0), Pan(Shape.Round, 12.0),
        Pan(Shape.Square, 8.0), Pan(Shape.Square, 9.0),
        Pan(Shape.Rectangle, 7.0, 11.0), Pan(Shape.Rectangle, 9.0, 13.0),
    )

    /** How much to multiply a recipe by, to go from pan [from] to pan [to]. */
    fun scale(from: Pan, to: Pan) = to.area / from.area
}

/** Paint for walls, and tiles for a floor. */
object Room {
    const val DOOR_M2 = 1.9
    const val WINDOW_M2 = 1.4
    const val COVERAGE = 10.0
    const val COATS = 2
    const val SPARE = 10

    fun wallArea(length: Double, width: Double, height: Double, doors: Int, windows: Int): Double =
        (2 * (length + width) * height - doors * DOOR_M2 - windows * WINDOW_M2).coerceAtLeast(0.0)

    fun litres(area: Double, coats: Int, coverage: Double): Double = if (coverage > 0 && area > 0) area * coats / coverage else 0.0

    /** Round up to the next half litre. */
    fun toBuy(litres: Double): Double = ceil(litres * 2 - 1e-9) / 2

    fun floorArea(length: Double, width: Double) = if (length > 0 && width > 0) length * width else 0.0

    /** Tiles for [area] m2 with tiles of [tileW] x [tileH] cm and [sparePct] percent extra. Null if the tile size is not good. */
    fun tiles(area: Double, tileW: Double, tileH: Double, sparePct: Int): Int? {
        if (tileW <= 0 || tileH <= 0 || area <= 0) return null
        val tileArea = tileW * tileH / 10_000.0
        return ceil(area * (100 + sparePct) / 100 / tileArea - 1e-9).toInt()
    }

    fun tilesNoSpare(area: Double, tileW: Double, tileH: Double): Int? = tiles(area, tileW, tileH, 0)
}
