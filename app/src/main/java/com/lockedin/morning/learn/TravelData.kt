package com.lockedin.morning.learn

/** A city for the time tools. [std] is the standard UTC offset in minutes (without daylight saving). */
class TravelCity(val name: String, val zone: String, val std: Int, val dst: Boolean) {
    val offsetText: String get() = "UTC" + offsetLabel(std)
    /** "may change with daylight saving" for cities that use it. */
    val note: String get() = if (dst) "Uses daylight saving: the offset may change with daylight saving." else "No daylight saving."
}

/** +5:30 or -8 from minutes. */
fun offsetLabel(minutes: Int): String {
    val sign = if (minutes < 0) "-" else "+"
    val a = kotlin.math.abs(minutes)
    return sign + a / 60 + if (a % 60 != 0) ":" + (a % 60).toString().padStart(2, '0') else ""
}

object TravelCities {
    val ALL: List<TravelCity> = listOf(
        TravelCity("London", "Europe/London", 0, true), TravelCity("Dublin", "Europe/Dublin", 0, true),
        TravelCity("Lisbon", "Europe/Lisbon", 0, true), TravelCity("Reykjavik", "Atlantic/Reykjavik", 0, false),
        TravelCity("Paris", "Europe/Paris", 60, true), TravelCity("Madrid", "Europe/Madrid", 60, true),
        TravelCity("Rome", "Europe/Rome", 60, true), TravelCity("Berlin", "Europe/Berlin", 60, true),
        TravelCity("Amsterdam", "Europe/Amsterdam", 60, true), TravelCity("Brussels", "Europe/Brussels", 60, true),
        TravelCity("Vienna", "Europe/Vienna", 60, true), TravelCity("Zurich", "Europe/Zurich", 60, true),
        TravelCity("Stockholm", "Europe/Stockholm", 60, true), TravelCity("Oslo", "Europe/Oslo", 60, true),
        TravelCity("Copenhagen", "Europe/Copenhagen", 60, true), TravelCity("Warsaw", "Europe/Warsaw", 60, true),
        TravelCity("Prague", "Europe/Prague", 60, true), TravelCity("Lagos", "Africa/Lagos", 60, false),
        TravelCity("Athens", "Europe/Athens", 120, true), TravelCity("Helsinki", "Europe/Helsinki", 120, true),
        TravelCity("Johannesburg", "Africa/Johannesburg", 120, false), TravelCity("Istanbul", "Europe/Istanbul", 180, false),
        TravelCity("Moscow", "Europe/Moscow", 180, false), TravelCity("Nairobi", "Africa/Nairobi", 180, false),
        TravelCity("Dubai", "Asia/Dubai", 240, false), TravelCity("Karachi", "Asia/Karachi", 300, false),
        TravelCity("Mumbai", "Asia/Kolkata", 330, false), TravelCity("Kathmandu", "Asia/Kathmandu", 345, false),
        TravelCity("Bangkok", "Asia/Bangkok", 420, false), TravelCity("Jakarta", "Asia/Jakarta", 420, false),
        TravelCity("Ho Chi Minh City", "Asia/Ho_Chi_Minh", 420, false), TravelCity("Singapore", "Asia/Singapore", 480, false),
        TravelCity("Hong Kong", "Asia/Hong_Kong", 480, false), TravelCity("Beijing", "Asia/Shanghai", 480, false),
        TravelCity("Manila", "Asia/Manila", 480, false), TravelCity("Perth", "Australia/Perth", 480, false),
        TravelCity("Tokyo", "Asia/Tokyo", 540, false), TravelCity("Seoul", "Asia/Seoul", 540, false),
        TravelCity("Sydney", "Australia/Sydney", 600, true), TravelCity("Melbourne", "Australia/Melbourne", 600, true),
        TravelCity("Auckland", "Pacific/Auckland", 720, true), TravelCity("Honolulu", "Pacific/Honolulu", -600, false),
        TravelCity("Anchorage", "America/Anchorage", -540, true), TravelCity("Los Angeles", "America/Los_Angeles", -480, true),
        TravelCity("Vancouver", "America/Vancouver", -480, true), TravelCity("Denver", "America/Denver", -420, true),
        TravelCity("Chicago", "America/Chicago", -360, true), TravelCity("Mexico City", "America/Mexico_City", -360, false),
        TravelCity("New York", "America/New_York", -300, true), TravelCity("Toronto", "America/Toronto", -300, true),
        TravelCity("Bogota", "America/Bogota", -300, false), TravelCity("Lima", "America/Lima", -300, false),
        TravelCity("Santiago", "America/Santiago", -240, true), TravelCity("Sao Paulo", "America/Sao_Paulo", -180, false),
        TravelCity("Buenos Aires", "America/Argentina/Buenos_Aires", -180, false),
    )

    fun search(query: String): List<TravelCity> {
        val q = Find.plain(query.trim())
        return if (q.isEmpty()) ALL else ALL.filter { Find.plain(it.name).contains(q) }
    }

    /** The city of the phone's own zone, or null. */
    fun indexOfZone(zone: String): Int? = ALL.indexOfFirst { it.zone == zone }.takeIf { it >= 0 }
}

/** A country with its common plug letters and mains power. */
class PlugCountry(val name: String, val letters: String, val volts: String, val hertz: String) {
    val power: String get() = "$volts V, $hertz Hz"
    val letterList: List<Char> get() = letters.filter { it in 'A'..'N' }.toList()
}

/** One plug letter: a short text, and pins to draw. The pins are null when the drawing is not shown. */
class PlugType(val letter: Char, val text: String, val pins: List<PinShape>?)

/** A pin on a 100 x 100 plan. A flat pin is a line, a round pin a dot. A ring is a hole. */
sealed class PinShape {
    class Flat(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : PinShape()
    class Round(val x: Float, val y: Float, val r: Float) : PinShape()
    class Hole(val x: Float, val y: Float, val r: Float) : PinShape()
}

object Plugs {
    private fun flat(x: Float, y1: Float, y2: Float) = PinShape.Flat(x, y1, x, y2)
    private fun round(x: Float, y: Float, r: Float = 5f) = PinShape.Round(x, y, r)

    val TYPES: List<PlugType> = listOf(
        PlugType('A', "Two flat parallel pins. Used in North America and Japan.", listOf(flat(36f, 38f, 62f), flat(64f, 38f, 62f))),
        PlugType('B', "Two flat parallel pins and a round earth pin. Used in North America.",
            listOf(flat(36f, 30f, 54f), flat(64f, 30f, 54f), round(50f, 74f))),
        PlugType('C', "Two round pins. The Europlug fits in many countries.", listOf(round(38f, 50f), round(62f, 50f))),
        PlugType('D', "Three round pins in a triangle. Used in India.", listOf(round(36f, 36f), round(64f, 36f), round(50f, 70f, 7f))),
        PlugType('E', "Two round pins and a hole for the earth pin. Used in France and Belgium.",
            listOf(round(38f, 40f), round(62f, 40f), PinShape.Hole(50f, 72f, 6f))),
        PlugType('F', "Two round pins and two earth clips at the sides. Used in Germany and Spain.",
            listOf(round(38f, 50f), round(62f, 50f), flat(18f, 40f, 60f), flat(82f, 40f, 60f))),
        PlugType('G', "Three rectangular pins. Used in the UK and Ireland. The plug has a fuse.",
            listOf(flat(50f, 24f, 46f), flat(28f, 56f, 78f), flat(72f, 56f, 78f))),
        PlugType('H', "Three pins in a Y shape. Used in Israel. No drawing here.", null),
        PlugType('I', "Two flat pins in a V shape and a flat earth pin. Used in Australia and New Zealand.",
            listOf(PinShape.Flat(43f, 30f, 32f, 50f), PinShape.Flat(57f, 30f, 68f, 50f), flat(50f, 56f, 78f))),
        PlugType('J', "Three round pins. The earth pin is off centre. Used in Switzerland.",
            listOf(round(36f, 36f), round(64f, 36f), round(46f, 70f))),
        PlugType('K', "Three-pin earthed plug. Used in Denmark and Greenland. No drawing here.", null),
        PlugType('L', "Three round pins in a row. Used in Italy and Chile.", listOf(round(26f, 50f), round(50f, 50f), round(74f, 50f))),
        PlugType('M', "Three large round pins in a triangle. Used in South Africa.", listOf(round(34f, 36f, 8f), round(66f, 36f, 8f), round(50f, 70f, 8f))),
        PlugType('N', "Two round pins and a round earth pin. Used in Brazil.", listOf(round(36f, 38f), round(64f, 38f), round(50f, 70f))),
    )

    val COUNTRIES: List<PlugCountry> = listOf(
        PlugCountry("United Kingdom", "G", "230", "50"), PlugCountry("Ireland", "G", "230", "50"),
        PlugCountry("France", "C/E", "230", "50"), PlugCountry("Germany", "C/F", "230", "50"),
        PlugCountry("Spain", "C/F", "230", "50"), PlugCountry("Italy", "C/F/L", "230", "50"),
        PlugCountry("Portugal", "C/F", "230", "50"), PlugCountry("Netherlands", "C/F", "230", "50"),
        PlugCountry("Belgium", "C/E", "230", "50"), PlugCountry("Switzerland", "C/J", "230", "50"),
        PlugCountry("Austria", "C/F", "230", "50"), PlugCountry("Sweden", "C/F", "230", "50"),
        PlugCountry("Norway", "C/F", "230", "50"), PlugCountry("Denmark", "C/E/F/K", "230", "50"),
        PlugCountry("Finland", "C/F", "230", "50"), PlugCountry("Iceland", "C/F", "230", "50"),
        PlugCountry("Poland", "C/E", "230", "50"), PlugCountry("Czechia", "C/E", "230", "50"),
        PlugCountry("Greece", "C/F", "230", "50"), PlugCountry("Turkey", "C/F", "230", "50"),
        PlugCountry("Hungary", "C/F", "230", "50"), PlugCountry("Croatia", "C/F", "230", "50"),
        PlugCountry("United States", "A/B", "120", "60"), PlugCountry("Canada", "A/B", "120", "60"),
        PlugCountry("Mexico", "A/B", "127", "60"), PlugCountry("Brazil", "C/N", "127 or 220 (varies by region)", "60"),
        PlugCountry("Argentina", "C/I", "220", "50"), PlugCountry("Chile", "C/L", "220", "50"),
        PlugCountry("Colombia", "A/B", "110", "60"), PlugCountry("Peru", "A/B/C", "220", "60"),
        PlugCountry("Japan", "A/B", "100", "50 or 60"), PlugCountry("China", "A/C/I", "220", "50"),
        PlugCountry("India", "C/D/M", "230", "50"), PlugCountry("Hong Kong", "G", "220", "50"),
        PlugCountry("Singapore", "G", "230", "50"), PlugCountry("Thailand", "A/B/C/F", "230", "50"),
        PlugCountry("South Korea", "C/F", "220", "60"), PlugCountry("Vietnam", "A/C", "220", "50"),
        PlugCountry("Indonesia", "C/F", "230", "50"), PlugCountry("Malaysia", "G", "240", "50"),
        PlugCountry("Philippines", "A/B/C", "220", "60"), PlugCountry("Taiwan", "A/B", "110", "60"),
        PlugCountry("Australia", "I", "230", "50"), PlugCountry("New Zealand", "I", "230", "50"),
        PlugCountry("United Arab Emirates", "G", "230", "50"), PlugCountry("Egypt", "C/F", "220", "50"),
        PlugCountry("South Africa", "M/N", "230", "50"), PlugCountry("Israel", "C/H", "230", "50"),
        PlugCountry("Morocco", "C/E", "220", "50"), PlugCountry("Kenya", "G", "240", "50"),
    )

    fun search(query: String): List<PlugCountry> {
        val q = Find.plain(query.trim())
        if (q.isEmpty()) return COUNTRIES
        val letter = q.singleOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'N' }
        return COUNTRIES.filter { c -> Find.plain(c.name).contains(q) || (letter != null && letter in c.letterList) }
    }
}

/** A country and its tipping custom. */
class TipCountry(val name: String, val line: String)

object TipGuide {
    val COUNTRIES: List<TipCountry> = listOf(
        TipCountry("United States", "Tip 15-20% in restaurants. Tip taxi drivers and hotel staff too."),
        TipCountry("Canada", "Tip 15-20% in restaurants."),
        TipCountry("Mexico", "Tip about 10-15% in restaurants."),
        TipCountry("United Kingdom", "Tip about 10-12.5% in restaurants if the bill has no service charge."),
        TipCountry("Ireland", "Tip about 10-15% in restaurants if the bill has no service charge."),
        TipCountry("France", "Service is included in the price. A small extra tip is optional."),
        TipCountry("Germany", "Round up the bill, or add about 5-10%."),
        TipCountry("Italy", "Check for a cover charge (coperto). An extra tip is small and optional."),
        TipCountry("Spain", "Tipping is not expected. Round up or leave small change."),
        TipCountry("Portugal", "Round up, or leave about 5-10% in restaurants."),
        TipCountry("Netherlands", "Round up, or leave about 5-10% in restaurants."),
        TipCountry("Switzerland", "Service is included. You can round up for good service."),
        TipCountry("Austria", "Round up, or leave about 5-10% in restaurants."),
        TipCountry("Belgium", "Service is included. Rounding up is common."),
        TipCountry("Sweden", "Tipping is not required. You can round up for good service."),
        TipCountry("Norway", "Tipping is not required. You can round up for good service."),
        TipCountry("Denmark", "Service is included. Tipping is not expected."),
        TipCountry("Finland", "Tipping is not expected."),
        TipCountry("Iceland", "Tipping is not expected."),
        TipCountry("Poland", "Tip about 10% in restaurants."),
        TipCountry("Greece", "Round up, or leave about 10% in restaurants."),
        TipCountry("Turkey", "Tip about 10% in restaurants. Check for a service charge."),
        TipCountry("Japan", "Tipping is not expected."),
        TipCountry("South Korea", "Tipping is not expected."),
        TipCountry("China", "Tipping is not expected in most places."),
        TipCountry("Hong Kong", "Many restaurants add a 10% service charge. Check the bill."),
        TipCountry("Singapore", "Tipping is not expected. Many bills add a 10% service charge."),
        TipCountry("Thailand", "Tipping is not required. A small tip is welcome. Check for a service charge."),
        TipCountry("Vietnam", "Tipping is not required. A small tip is welcome."),
        TipCountry("India", "Tip about 10% in restaurants if the bill has no service charge."),
        TipCountry("Australia", "Tipping is not expected. You can round up for great service."),
        TipCountry("New Zealand", "Tipping is not expected."),
        TipCountry("United Arab Emirates", "Tip about 10-15% in restaurants if the bill has no service charge."),
        TipCountry("Egypt", "Tipping (baksheesh) is common. Tip about 10-15% in restaurants."),
        TipCountry("Morocco", "Tip about 10% in restaurants."),
        TipCountry("South Africa", "Tip about 10-15% in restaurants."),
        TipCountry("Kenya", "Tip about 10% in restaurants if the bill has no service charge."),
        TipCountry("Brazil", "Many bills add a 10% service charge. Check the bill."),
        TipCountry("Argentina", "Tip about 10% in restaurants."),
        TipCountry("Chile", "Tip about 10% in restaurants."),
    )

    fun search(query: String): List<TipCountry> {
        val q = Find.plain(query.trim())
        return if (q.isEmpty()) COUNTRIES else COUNTRIES.filter { Find.plain(it.name).contains(q) }
    }
}

/** A country and its emergency numbers. */
class EmergencyCountry(val name: String, val numbers: String)

object Emergency {
    const val NOTE = "112 works on most mobile phones in many countries."

    val COUNTRIES: List<EmergencyCountry> = listOf(
        EmergencyCountry("United States", "911"), EmergencyCountry("Canada", "911"), EmergencyCountry("Mexico", "911"),
        EmergencyCountry("United Kingdom", "999 (112 also works)"), EmergencyCountry("Ireland", "999 or 112"),
        EmergencyCountry("France", "112 (15 medical, 17 police, 18 fire)"), EmergencyCountry("Germany", "112 (110 police)"),
        EmergencyCountry("Spain", "112"), EmergencyCountry("Italy", "112"), EmergencyCountry("Portugal", "112"),
        EmergencyCountry("Netherlands", "112"), EmergencyCountry("Belgium", "112"),
        EmergencyCountry("Switzerland", "112 (117 police, 118 fire, 144 ambulance)"),
        EmergencyCountry("Austria", "112 (133 police, 122 fire, 144 ambulance)"),
        EmergencyCountry("Sweden", "112"), EmergencyCountry("Norway", "112 police, 110 fire, 113 ambulance"),
        EmergencyCountry("Denmark", "112"), EmergencyCountry("Finland", "112"), EmergencyCountry("Iceland", "112"),
        EmergencyCountry("Poland", "112 (997 police, 998 fire, 999 ambulance)"),
        EmergencyCountry("Czechia", "112 (158 police, 150 fire, 155 ambulance)"),
        EmergencyCountry("Greece", "112 (100 police, 199 fire, 166 ambulance)"),
        EmergencyCountry("Turkey", "112"), EmergencyCountry("Hungary", "112"), EmergencyCountry("Croatia", "112"),
        EmergencyCountry("Romania", "112"),
        EmergencyCountry("Japan", "110 police, 119 fire and ambulance"), EmergencyCountry("South Korea", "112 police, 119 fire and ambulance"),
        EmergencyCountry("China", "110 police, 119 fire, 120 ambulance"), EmergencyCountry("Hong Kong", "999"),
        EmergencyCountry("Singapore", "999 police, 995 fire and ambulance"), EmergencyCountry("Thailand", "191 police, 1669 ambulance"),
        EmergencyCountry("Vietnam", "113 police, 114 fire, 115 ambulance"), EmergencyCountry("India", "112"),
        EmergencyCountry("Indonesia", "112"), EmergencyCountry("Malaysia", "999 (112 from a mobile)"),
        EmergencyCountry("Philippines", "911"), EmergencyCountry("Taiwan", "110 police, 119 fire and ambulance"),
        EmergencyCountry("Australia", "000 (112 from a mobile)"), EmergencyCountry("New Zealand", "111"),
        EmergencyCountry("United Arab Emirates", "999 police, 998 ambulance, 997 fire"),
        EmergencyCountry("Israel", "100 police, 101 ambulance, 102 fire"),
        EmergencyCountry("Egypt", "122 police, 123 ambulance, 180 fire"),
        EmergencyCountry("South Africa", "10111 police, 10177 ambulance (112 from a mobile)"),
        EmergencyCountry("Kenya", "999 or 112"),
        EmergencyCountry("Brazil", "190 police, 192 ambulance, 193 fire"),
        EmergencyCountry("Argentina", "911 police, 107 ambulance, 100 fire"),
        EmergencyCountry("Chile", "133 police, 131 ambulance, 132 fire"), EmergencyCountry("Colombia", "123"),
    )

    fun search(query: String): List<EmergencyCountry> {
        val q = Find.plain(query.trim())
        return if (q.isEmpty()) COUNTRIES else COUNTRIES.filter { Find.plain(it.name).contains(q) }
    }
}
