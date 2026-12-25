package com.lockedin.morning.learn.quiz

import kotlin.math.abs

/** Reads "1.5 km" and compares amounts that use different units. */
internal object Units {
    data class Amount(val value: Double, val unit: String, val kind: String, val base: Double)

    private class U(val kind: String, val k: Double, val plus: Double = 0.0)

    private val table: Map<String, U> = buildMap {
        fun put(kind: String, vararg rows: kotlin.Pair<String, Double>) = rows.forEach { (names, k) -> names.split(' ').forEach { this[it] = U(kind, k) } }
        put("", "" to 1.0, "%" to .01)
        put("length", "nm" to 1e-9, "µm um" to 1e-6, "mm millimetre millimeter" to .001, "cm centimetre centimeter" to .01, "dm" to .1, "m metre meter" to 1.0, "km kilometre kilometer" to 1000.0, "inch in" to .0254, "ft foot feet" to .3048, "yd yard" to .9144, "mi mile" to 1609.344)
        put("mass", "mg milligram" to 1e-6, "g gram gramme" to .001, "kg kilogram kilo" to 1.0, "t tonne" to 1000.0, "oz ounce" to .028349523, "lb pound" to .45359237)
        put("time", "ms millisecond" to .001, "s sec second" to 1.0, "min minute" to 60.0, "h hr hour" to 3600.0, "d day" to 86400.0, "week" to 604800.0)
        put("volume", "ml mL millilitre milliliter cm3 cm³" to 1e-6, "cl cL" to 1e-5, "dl dL" to 1e-4, "l L litre liter dm3 dm³" to .001, "m3 m³" to 1.0)
        put("area", "mm2 mm²" to 1e-6, "cm2 cm²" to 1e-4, "m2 m²" to 1.0, "ha hectare" to 1e4, "km2 km²" to 1e6)
        put("speed", "m/s" to 1.0, "km/h kph" to 1 / 3.6, "mph" to .44704, "cm/s" to .01, "km/s" to 1000.0)
        put("force", "N newton" to 1.0, "kN" to 1000.0)
        put("energy", "J joule" to 1.0, "kJ" to 1000.0, "MJ" to 1e6, "cal" to 4.184, "kcal" to 4184.0, "Wh" to 3600.0, "kWh" to 3.6e6)
        put("power", "mW" to .001, "W watt" to 1.0, "kW" to 1000.0, "MW" to 1e6)
        put("pressure", "Pa pascal" to 1.0, "hPa mbar" to 100.0, "kPa" to 1000.0, "bar" to 1e5, "atm" to 101325.0)
        put("density", "kg/m3 kg/m³" to 1.0, "g/cm3 g/cm³ g/ml g/mL kg/l kg/L" to 1000.0)
        this["K"] = U("temperature", 1.0)
        listOf("°C", "C", "degC").forEach { this[it] = U("temperature", 1.0, 273.15) }
        listOf("°F", "F", "degF").forEach { this[it] = U("temperature", 5 / 9.0, 459.67) }
        put("money", "$" to 1.0)
    }

    private val shape = Regex("""^\s*(\$)?\s*([+-]?(?:\d[\d,. ]*\d|\d))(?:\s*(?:[eE]|[x×*]\s*10\s*\^?)\s*([+-]?\d{1,3}))?\s*(.*?)\s*\.?\s*$""")

    /** "1,500" is one thousand five hundred. "1,5" is one and a half. Null when the parts do not make one number. */
    private fun number(s: String): Double? {
        var t = s.replace(" ", "")
        if (Regex("[+-]?\\d{1,3}(,\\d{3})+(\\.\\d+)?").matches(t)) t = t.replace(",", "")
        else if (t.count { it == ',' } == 1 && '.' !in t) t = t.replace(',', '.')
        return if (',' in t) null else t.toDoubleOrNull()
    }

    fun read(text: String): Amount? {
        val m = shape.matchEntire(text) ?: return null
        val (money, num, power, unit) = m.destructured
        val v = (number(num) ?: return null) * Math.pow(10.0, power.toDoubleOrNull() ?: 0.0)
        val name = if (money.isNotEmpty() && unit.isEmpty()) "$" else unit.replace(Regex("\\s*/\\s*"), "/")
        val u = table[name] ?: table[name.lowercase()] ?: table[name.lowercase().removeSuffix("s")] ?: return null
        return Amount(v, name, u.kind, (v + u.plus) * u.k)
    }

    enum class Fit { Same, Converted, NoUnit, Different }

    /** A converted amount can be 1% off (half a degree for temperature), because people round it. The same unit must match exactly. */
    fun compare(given: Amount, key: Amount): Fit {
        if (given.unit == "" && key.unit != "" && !(key.kind == "" && abs(given.base - key.base) < 1e-9)) return Fit.NoUnit
        if (given.kind != key.kind) return Fit.Different
        val same = given.unit.removeSuffix("s") == key.unit.removeSuffix("s")
        val room = if (same) abs(key.base) * 1e-9 + 1e-15 else if (key.kind == "temperature") .5 else abs(key.base) * .01
        return if (abs(given.base - key.base) > room) Fit.Different else if (same) Fit.Same else Fit.Converted
    }
}
