package com.lockedin.morning.learn

import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The sky for a place and a time. Positions of the Sun, Moon and planets use the low precision method of
 * Paul Schlyter (about 1 degree or better). Angles are in degrees; times are milliseconds since 1970.
 */
object NightSky {
    data class City(val name: String, val lat: Double, val lon: Double, val zone: String)
    /** [ra] in hours, [dec] in degrees (J2000). [type] is the colour class: B, A, F, G, K or M. */
    data class Star(val name: String, val ra: Double, val dec: Double, val mag: Double, val type: Char)
    /** [lines]: each list is one line through these stars. [find] says how to find it. */
    data class Figure(val name: String, val lines: List<List<Star>>, val find: String) {
        val stars get() = lines.flatten().distinct()
    }
    /** Right ascension and declination in degrees. [dist] is in Earth radii for the Moon, else in AU. */
    data class Body(val name: String, val ra: Double, val dec: Double, val dist: Double, val mag: Double = 0.0)
    /** Height above the horizon, and the direction from north through east. */
    data class AltAz(val alt: Double, val az: Double)
    data class Moon(val body: Body, val lit: Double, val waxing: Boolean, val name: String)
    /** The night of one date. A time is null when it does not happen. */
    data class Night(val sunset: Long?, val dark: Long?, val dawn: Long?, val sunrise: Long?)
    data class Seen(val name: String, val from: Long, val to: Long)

    private const val RAD = PI / 180
    private fun sind(a: Double) = sin(a * RAD)
    private fun cosd(a: Double) = cos(a * RAD)
    private fun atan2d(y: Double, x: Double) = atan2(y, x) / RAD
    private fun asind(x: Double) = asin(x.coerceIn(-1.0, 1.0)) / RAD
    private fun acosd(x: Double) = acos(x.coerceIn(-1.0, 1.0)) / RAD
    fun wrap(a: Double) = ((a % 360) + 360) % 360

    // ---------- Time and place

    fun julian(ms: Long) = ms / 86_400_000.0 + 2440587.5
    /** Greenwich sidereal time in degrees. */
    fun sidereal(ms: Long) = wrap(280.46061837 + 360.98564736629 * (julian(ms) - 2451545.0))

    fun altAz(ra: Double, dec: Double, ms: Long, city: City): AltAz {
        val h = sidereal(ms) + city.lon - ra
        val alt = asind(sind(dec) * sind(city.lat) + cosd(dec) * cosd(city.lat) * cosd(h))
        val az = atan2d(-cosd(dec) * sind(h), sind(dec) * cosd(city.lat) - cosd(dec) * sind(city.lat) * cosd(h))
        return AltAz(alt, wrap(az))
    }

    fun star(s: Star, ms: Long, city: City) = altAz(s.ra * 15, s.dec, ms, city)

    /** Like [altAz]; the Moon is near, so from the ground it stands a bit lower. */
    fun place(b: Body, ms: Long, city: City): AltAz {
        val p = altAz(b.ra, b.dec, ms, city)
        return if (b.name == "Moon") AltAz(p.alt - asind(1 / b.dist) * cosd(p.alt), p.az) else p
    }

    /** The angle between two bodies. */
    fun apart(a: Body, b: Body) = acosd(sind(a.dec) * sind(b.dec) + cosd(a.dec) * cosd(b.dec) * cosd(a.ra - b.ra))

    // ---------- Sun, Moon, planets

    private fun day(ms: Long) = julian(ms) - 2451543.5
    private class Vec(val x: Double, val y: Double, val z: Double) {
        val len get() = sqrt(x * x + y * y + z * z)
    }

    /** A place on an orbit, in the plane of the ecliptic. */
    private fun orbit(n: Double, i: Double, w: Double, a: Double, e: Double, m: Double): Vec {
        var ea = m + e / RAD * sind(m) * (1 + e * cosd(m))
        repeat(5) { ea -= (ea - e / RAD * sind(ea) - m) / (1 - e * cosd(ea)) }
        val x = a * (cosd(ea) - e)
        val y = a * sqrt(1 - e * e) * sind(ea)
        val r = sqrt(x * x + y * y)
        val u = atan2d(y, x) + w
        return Vec(r * (cosd(n) * cosd(u) - sind(n) * sind(u) * cosd(i)), r * (sind(n) * cosd(u) + cosd(n) * sind(u) * cosd(i)), r * sind(u) * sind(i))
    }

    private fun vec(lon: Double, lat: Double, r: Double) = Vec(r * cosd(lon) * cosd(lat), r * sind(lon) * cosd(lat), r * sind(lat))

    /** Ecliptic to equator. */
    private fun body(name: String, v: Vec, d: Double, mag: Double = 0.0): Body {
        val ecl = 23.4393 - 3.563e-7 * d
        val y = v.y * cosd(ecl) - v.z * sind(ecl)
        val z = v.y * sind(ecl) + v.z * cosd(ecl)
        return Body(name, wrap(atan2d(y, v.x)), atan2d(z, sqrt(v.x * v.x + y * y)), v.len, mag)
    }

    private fun sunM(d: Double) = wrap(356.0470 + 0.9856002585 * d)
    private fun sunW(d: Double) = 282.9404 + 4.70935e-5 * d
    private fun sunVec(d: Double) = orbit(0.0, 0.0, sunW(d), 1.0, 0.016709 - 1.151e-9 * d, sunM(d))

    fun sun(ms: Long): Body = day(ms).let { body("Sun", sunVec(it), it, -26.7) }

    private fun moonVec(d: Double): Vec {
        val n = 125.1228 - 0.0529538083 * d
        val w = 318.0634 + 0.1643573223 * d
        val mm = wrap(115.3654 + 13.0649929509 * d)
        val v = orbit(n, 5.1454, w, 60.2666, 0.0549, mm)
        val ms = sunM(d)
        val ls = ms + sunW(d)
        val dd = mm + w + n - ls
        val f = mm + w
        val lon = atan2d(v.y, v.x) - 1.274 * sind(mm - 2 * dd) + 0.658 * sind(2 * dd) - 0.186 * sind(ms) - 0.059 * sind(2 * mm - 2 * dd) -
            0.057 * sind(mm - 2 * dd + ms) + 0.053 * sind(mm + 2 * dd) + 0.046 * sind(2 * dd - ms) + 0.041 * sind(mm - ms) - 0.035 * sind(dd) -
            0.031 * sind(mm + ms) - 0.015 * sind(2 * f - 2 * dd) + 0.011 * sind(mm - 4 * dd)
        val lat = atan2d(v.z, sqrt(v.x * v.x + v.y * v.y)) - 0.173 * sind(f - 2 * dd) - 0.055 * sind(mm - f - 2 * dd) -
            0.046 * sind(mm + f - 2 * dd) + 0.033 * sind(f + 2 * dd) + 0.017 * sind(2 * mm + f)
        return vec(lon, lat, v.len - 0.58 * cosd(mm - 2 * dd) - 0.46 * cosd(2 * dd))
    }

    fun moon(ms: Long): Moon {
        val d = day(ms)
        val m = moonVec(d)
        val s = sunVec(d)
        // How far the Moon is ahead of the Sun along the ecliptic.
        val ahead = wrap(atan2d(m.y, m.x) - atan2d(s.y, s.x))
        val flat = sqrt(m.x * m.x + m.y * m.y) / m.len
        val lit = (1 - cosd(ahead) * flat) / 2
        val name = when {
            ahead < 12 || ahead > 348 -> "New moon"
            ahead < 78 -> "Waxing crescent"
            ahead < 102 -> "First quarter"
            ahead < 168 -> "Waxing gibbous"
            ahead <= 192 -> "Full moon"
            ahead <= 258 -> "Waning gibbous"
            ahead <= 282 -> "Last quarter"
            else -> "Waning crescent"
        }
        return Moon(body("Moon", m, d), lit, ahead < 180, name)
    }

    val PLANETS = listOf("Mercury", "Venus", "Mars", "Jupiter", "Saturn")

    fun planet(name: String, ms: Long): Body {
        val d = day(ms)
        val mj = wrap(19.8950 + 0.0830853001 * d)
        val st = wrap(316.9670 + 0.0334442282 * d)
        var v = when (name) {
            "Mercury" -> orbit(48.3313 + 3.24587e-5 * d, 7.0047 + 5.0e-8 * d, 29.1241 + 1.01444e-5 * d, 0.387098, 0.205635 + 5.59e-10 * d, wrap(168.6562 + 4.0923344368 * d))
            "Venus" -> orbit(76.6799 + 2.46590e-5 * d, 3.3946 + 2.75e-8 * d, 54.8910 + 1.38374e-5 * d, 0.723330, 0.006773 - 1.302e-9 * d, wrap(48.0052 + 1.6021302244 * d))
            "Mars" -> orbit(49.5574 + 2.11081e-5 * d, 1.8497 - 1.78e-8 * d, 286.5016 + 2.92961e-5 * d, 1.523688, 0.093405 + 2.516e-9 * d, wrap(18.6021 + 0.5240207766 * d))
            "Jupiter" -> orbit(100.4542 + 2.76854e-5 * d, 1.3030 - 1.557e-7 * d, 273.8777 + 1.64505e-5 * d, 5.20256, 0.048498 + 4.469e-9 * d, mj)
            else -> orbit(113.6634 + 2.38980e-5 * d, 2.4886 - 1.081e-7 * d, 339.3939 + 2.97661e-5 * d, 9.55475, 0.055546 - 9.499e-9 * d, st)
        }
        // Jupiter and Saturn pull at each other.
        if (name == "Jupiter" || name == "Saturn") {
            var lon = atan2d(v.y, v.x)
            var lat = atan2d(v.z, sqrt(v.x * v.x + v.y * v.y))
            if (name == "Jupiter") lon += -0.332 * sind(2 * mj - 5 * st - 67.6) - 0.056 * sind(2 * mj - 2 * st + 21) + 0.042 * sind(3 * mj - 5 * st + 21) -
                0.036 * sind(mj - 2 * st) + 0.022 * cosd(mj - st) + 0.023 * sind(2 * mj - 3 * st + 52) - 0.016 * sind(mj - 5 * st - 69)
            else {
                lon += 0.812 * sind(2 * mj - 5 * st - 67.6) - 0.229 * cosd(2 * mj - 4 * st - 2) + 0.119 * sind(mj - 2 * st - 3) +
                    0.046 * sind(2 * mj - 6 * st - 69) + 0.014 * sind(mj - 3 * st + 32)
                lat += -0.020 * cosd(2 * mj - 4 * st - 2) + 0.018 * sind(2 * mj - 6 * st - 49)
            }
            v = vec(lon, lat, v.len)
        }
        val s = sunVec(d)
        val g = Vec(v.x + s.x, v.y + s.y, v.z)
        val r = v.len
        val far = g.len
        val phase = acosd((r * r + far * far - s.len * s.len) / (2 * r * far))
        val base = 5 * log10(r * far)
        val mag = base + when (name) {
            "Mercury" -> -0.36 + 0.027 * phase + 2.2e-13 * phase.pow(6)
            "Venus" -> -4.34 + 0.013 * phase + 4.2e-7 * phase.pow(3)
            "Mars" -> -1.51 + 0.016 * phase
            "Jupiter" -> -9.25 + 0.014 * phase
            else -> -9.0 + 0.044 * phase
        }
        return body(name, g, d, mag)
    }

    // ---------- Sunset, tonight

    private fun sunAlt(ms: Long, city: City) = sun(ms).let { altAz(it.ra, it.dec, ms, city).alt }

    /** The first time in [from]..[from]+24h that the Sun goes through [alt], down or up. Null when it does not. */
    fun sunCrosses(from: Long, city: City, alt: Double, rising: Boolean): Long? {
        val step = 600_000L
        var before = sunAlt(from, city) - alt
        for (k in 1..144) {
            val t = from + k * step
            val now = sunAlt(t, city) - alt
            if (if (rising) before < 0 && now >= 0 else before > 0 && now <= 0) return t - step + (step * abs(before) / (abs(before) + abs(now))).toLong()
            before = now
        }
        return null
    }

    /** Local noon that starts the night of [ms]. Before noon it is still the night of yesterday, until the Sun is up. */
    fun noon(ms: Long, city: City): Long {
        val zone = ZoneId.of(city.zone)
        val local = Instant.ofEpochMilli(ms).atZone(zone)
        val early = local.hour < 12 && sunAlt(ms, city) < -0.833
        val date = if (early) local.toLocalDate().minusDays(1) else local.toLocalDate()
        return date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /** "Dark" means the Sun is 18 degrees below the horizon. */
    fun night(noon: Long, city: City): Night {
        val set = sunCrosses(noon, city, -0.833, false)
        val from = set ?: noon
        val dark = sunCrosses(from, city, -18.0, false)?.takeIf { it < noon + 86_400_000L }
        return Night(set, dark, dark?.let { sunCrosses(it, city, -18.0, true) }, sunCrosses(from, city, -0.833, true))
    }

    /** The planets that stand well above the horizon in a dark enough sky, with the first and last time. */
    fun planetsOf(n: Night, noon: Long, city: City): List<Seen> {
        val start = n.sunset ?: (noon + 6 * 3_600_000L)
        val end = n.sunrise?.takeIf { it > start } ?: (start + 12 * 3_600_000L)
        val times = (start..end step 600_000L).filter { sunAlt(it, city) < -6 }
        return PLANETS.mapNotNull { p ->
            val good = times.filter { place(planet(p, it), it, city).alt > if (p == "Mercury") 5 else 8 }
            if (good.isEmpty()) null else Seen(p, good.first(), good.last())
        }
    }

    /** The figure that is easiest to find now: all of it up, bright and high. */
    fun best(ms: Long, city: City): Pair<Figure, AltAz>? = FIGURES.mapNotNull { f ->
        val at = f.stars.map { star(it, ms, city) }
        if (at.any { it.alt < 8 }) null else {
            val alt = at.sumOf { it.alt } / at.size
            // The middle direction, also when it lies around north.
            val az = wrap(atan2d(at.sumOf { sind(it.az) }, at.sumOf { cosd(it.az) }))
            val score = minOf(alt, 55.0) - 15 * f.stars.minOf { it.mag }
            Triple(f, AltAz(alt, az), score)
        }
    }.maxByOrNull { it.third }?.let { it.first to it.second }

    // ---------- Words

    private val DIRS = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
    fun direction(az: Double) = DIRS[((wrap(az) + 22.5) / 45).toInt() % 8]

    fun height(alt: Double) = when {
        alt < 0 -> "below the horizon"
        alt < 10 -> "just above the horizon"
        alt < 22 -> "low in the sky"
        alt < 38 -> "one third of the way up"
        alt < 53 -> "halfway up"
        alt < 75 -> "two thirds of the way up"
        else -> "almost straight above you"
    }

    fun where(p: AltAz) = when {
        p.alt < 0 -> "It is below the horizon now."
        p.alt >= 75 -> "Look almost straight up."
        else -> "Look ${direction(p.az)}, ${height(p.alt)}."
    }

    // ---------- Cities

    val CITIES: List<City> = ("Sydney,-33.87,151.21,Australia/Sydney;Melbourne,-37.81,144.96,Australia/Melbourne;Brisbane,-27.47,153.03,Australia/Brisbane;" +
        "Perth,-31.95,115.86,Australia/Perth;Adelaide,-34.93,138.60,Australia/Adelaide;Canberra,-35.28,149.13,Australia/Sydney;" +
        "Hobart,-42.88,147.33,Australia/Hobart;Darwin,-12.46,130.84,Australia/Darwin;Auckland,-36.85,174.76,Pacific/Auckland;Honolulu,21.31,-157.86,Pacific/Honolulu;" +
        "London,51.51,-0.13,Europe/London;Dublin,53.35,-6.26,Europe/Dublin;Paris,48.86,2.35,Europe/Paris;Berlin,52.52,13.41,Europe/Berlin;" +
        "Madrid,40.42,-3.70,Europe/Madrid;Rome,41.90,12.50,Europe/Rome;Stockholm,59.33,18.07,Europe/Stockholm;Athens,37.98,23.73,Europe/Athens;" +
        "Moscow,55.76,37.62,Europe/Moscow;Istanbul,41.01,28.98,Europe/Istanbul;Cairo,30.04,31.24,Africa/Cairo;Lagos,6.52,3.38,Africa/Lagos;" +
        "Nairobi,-1.29,36.82,Africa/Nairobi;Johannesburg,-26.20,28.05,Africa/Johannesburg;Dubai,25.20,55.27,Asia/Dubai;Mumbai,19.08,72.88,Asia/Kolkata;" +
        "Delhi,28.61,77.21,Asia/Kolkata;Bangkok,13.76,100.50,Asia/Bangkok;Singapore,1.35,103.82,Asia/Singapore;Jakarta,-6.21,106.85,Asia/Jakarta;" +
        "Hong Kong,22.32,114.17,Asia/Hong_Kong;Shanghai,31.23,121.47,Asia/Shanghai;Manila,14.60,120.98,Asia/Manila;Tokyo,35.68,139.69,Asia/Tokyo;" +
        "Seoul,37.57,126.98,Asia/Seoul;New York,40.71,-74.01,America/New_York;Toronto,43.65,-79.38,America/Toronto;Chicago,41.88,-87.63,America/Chicago;" +
        "Denver,39.74,-104.99,America/Denver;Los Angeles,34.05,-118.24,America/Los_Angeles;Vancouver,49.28,-123.12,America/Vancouver;" +
        "Anchorage,61.22,-149.90,America/Anchorage;Mexico City,19.43,-99.13,America/Mexico_City;Bogotá,4.71,-74.07,America/Bogota;" +
        "Lima,-12.05,-77.04,America/Lima;Santiago,-33.45,-70.67,America/Santiago;São Paulo,-23.55,-46.63,America/Sao_Paulo;" +
        "Buenos Aires,-34.60,-58.38,America/Argentina/Buenos_Aires")
        .split(';').map { it.split(',').let { p -> City(p[0], p[1].toDouble(), p[2].toDouble(), p[3]) } }

    /** The saved city, else the city of the phone's time zone, else one with the same clock. */
    fun city(saved: String, zone: ZoneId, now: Instant = Instant.now()): City {
        CITIES.firstOrNull { it.name == saved }?.let { return it }
        CITIES.firstOrNull { it.zone == zone.id }?.let { return it }
        val offset = zone.rules.getOffset(now)
        return CITIES.firstOrNull { ZoneId.of(it.zone).rules.getOffset(now) == offset } ?: CITIES.first { it.name == "London" }
    }

    // ---------- Stars: name, RA in hours, declination, magnitude, colour class

    val STARS: List<Star> = ("Sirius,6.752,-16.72,-1.46,A;Canopus,6.399,-52.70,-0.74,F;Rigil Kentaurus,14.660,-60.83,-0.27,G;Arcturus,14.261,19.18,-0.05,K;" +
        "Vega,18.616,38.78,0.03,A;Capella,5.278,46.00,0.08,G;Rigel,5.242,-8.20,0.13,B;Procyon,7.655,5.22,0.34,F;Achernar,1.629,-57.24,0.46,B;" +
        "Betelgeuse,5.919,7.41,0.50,M;Hadar,14.064,-60.37,0.61,B;Altair,19.846,8.87,0.77,A;Acrux,12.443,-63.10,0.77,B;Aldebaran,4.599,16.51,0.85,K;" +
        "Spica,13.420,-11.16,0.97,B;Antares,16.490,-26.43,1.06,M;Pollux,7.755,28.03,1.14,K;Fomalhaut,22.961,-29.62,1.16,A;Deneb,20.690,45.28,1.25,A;" +
        "Mimosa,12.795,-59.69,1.25,B;Regulus,10.139,11.97,1.35,B;Adhara,6.977,-28.97,1.50,B;Castor,7.577,31.89,1.58,A;Shaula,17.560,-37.10,1.62,B;" +
        "Gacrux,12.519,-57.11,1.63,M;Bellatrix,5.418,6.35,1.64,B;Elnath,5.438,28.61,1.65,B;Miaplacidus,9.220,-69.72,1.68,A;Alnilam,5.604,-1.20,1.69,B;" +
        "Alnair,22.137,-46.96,1.74,B;Alioth,12.900,55.96,1.77,A;Alnitak,5.679,-1.94,1.77,B;Dubhe,11.062,61.75,1.79,K;Mirfak,3.405,49.86,1.80,F;" +
        "Wezen,7.140,-26.39,1.83,F;Kaus Australis,18.403,-34.38,1.85,B;Sargas,17.622,-43.00,1.86,F;Avior,8.375,-59.51,1.86,K;Alkaid,13.792,49.31,1.86,B;" +
        "Menkalinan,5.992,44.95,1.90,A;Atria,16.811,-69.03,1.92,K;Alhena,6.629,16.40,1.93,A;Peacock,20.427,-56.74,1.94,B;Mirzam,6.378,-17.96,1.98,B;" +
        "Alphard,9.460,-8.66,1.98,K;Polaris,2.530,89.26,1.98,F;Hamal,2.120,23.46,2.00,K;Diphda,0.726,-17.99,2.04,K;Mizar,13.399,54.93,2.04,A;" +
        "Nunki,18.921,-26.30,2.05,B;Mirach,1.162,35.62,2.05,M;Alpheratz,0.140,29.09,2.06,B;Rasalhague,17.582,12.56,2.08,A;Kochab,14.845,74.16,2.08,K;" +
        "Saiph,5.796,-9.67,2.09,B;Algol,3.136,40.96,2.12,B;Denebola,11.818,14.57,2.14,A;Almach,2.065,42.33,2.17,K;Alphecca,15.578,26.71,2.23,A;" +
        "Sadr,20.371,40.26,2.23,F;Mintaka,5.533,-0.30,2.23,B;Schedar,0.675,56.54,2.23,K;Caph,0.153,59.15,2.27,F;Larawag,16.836,-34.29,2.29,K;" +
        "Dschubba,16.006,-22.62,2.32,B;Algieba,10.333,19.84,2.08,K;Merak,11.031,56.38,2.37,A;Izar,14.750,27.07,2.37,K;Enif,21.736,9.88,2.39,K;" +
        "Kappa Scorpii,17.708,-39.03,2.41,B;Scheat,23.063,28.08,2.42,M;Phecda,11.897,53.69,2.44,A;Aludra,7.402,-29.30,2.45,B;Navi,0.945,60.72,2.47,B;" +
        "Markab,23.079,15.21,2.48,B;Gienah,20.770,33.97,2.48,K;Zosma,11.235,20.52,2.56,A;Ascella,19.044,-29.88,2.60,A;Acrab,16.091,-19.81,2.62,B;" +
        "Ruchbah,1.430,60.24,2.68,A;Muphrid,13.911,18.40,2.68,G;Kaus Media,18.350,-29.83,2.70,K;Lesath,17.513,-37.30,2.70,B;Tarazed,19.771,10.61,2.72,K;" +
        "Imai,12.253,-58.75,2.79,B;Kaus Borealis,18.466,-25.42,2.81,K;Tau Scorpii,16.598,-28.22,2.82,B;Algenib,0.220,15.18,2.84,B;Alcyone,3.791,24.11,2.87,B;" +
        "Tejat,6.383,22.51,2.87,M;Fawaris,19.750,45.13,2.87,B;Alniyat,16.353,-25.59,2.89,B;Pi Scorpii,15.981,-26.11,2.89,B;Epsilon Leonis,9.764,23.77,2.97,G;" +
        "Alnasl,18.097,-30.42,2.99,K;Okab,19.090,13.86,2.99,A;Zeta Tauri,5.627,21.14,3.00,B;Iota Scorpii,17.793,-40.13,3.03,F;Seginus,14.535,38.31,3.03,A;" +
        "Mu Scorpii,16.864,-38.05,3.04,B;Mebsuta,6.732,25.13,3.06,G;Albireo,19.512,27.96,3.08,K;Phi Sagittarii,18.761,-26.99,3.17,B;Theta Aquilae,20.188,-0.82,3.23,B;" +
        "Sulafat,18.982,32.69,3.24,B;Megrez,12.257,57.03,3.31,A;Propus,6.248,22.51,3.31,M;Tau Sagittarii,19.116,-27.67,3.32,K;Chertan,11.237,15.43,3.33,A;" +
        "Meissa,5.586,9.93,3.33,B;Eta Scorpii,17.203,-43.24,3.33,F;Delta Aquilae,19.425,3.11,3.36,F;Segin,1.907,63.67,3.37,B;Theta Tauri,4.478,15.87,3.40,A;" +
        "Adhafera,10.278,23.42,3.43,F;Lambda Aquilae,19.104,-4.88,3.44,B;Sheliak,18.835,33.36,3.50,B;Delta Boötis,15.258,33.31,3.47,G;Eta Leonis,10.122,16.76,3.49,A;" +
        "Nekkar,15.032,40.39,3.50,G;Wasat,7.335,21.98,3.53,F;Ain,4.477,19.18,3.53,K;Rho Boötis,14.531,30.37,3.58,K;Alshain,19.922,6.41,3.71,G;" +
        "Gamma Tauri,4.330,15.63,3.65,G;Mekbuda,7.068,20.57,3.90,G;Rasalas,9.879,26.01,3.88,K;Zeta Lyrae,18.746,37.61,4.34,A;Delta Lyrae,18.908,36.90,4.30,M")
        .split(';').map { it.split(',').let { p -> Star(p[0], p[1].toDouble(), p[2].toDouble(), p[3].toDouble(), p[4][0]) } }

    private val byName = STARS.associateBy { it.name }

    private fun figure(name: String, lines: String, find: String) =
        Figure(name, lines.split('/').map { l -> l.split('-').map { byName.getValue(it) } }, find)

    val FIGURES: List<Figure> = listOf(
        figure("Orion", "Betelgeuse-Meissa-Bellatrix-Mintaka-Alnilam-Alnitak-Saiph-Rigel-Mintaka/Alnitak-Betelgeuse-Bellatrix", "Find three stars close together in a straight line: the belt."),
        figure("The Plough", "Alkaid-Mizar-Alioth-Megrez-Dubhe-Merak-Phecda-Megrez", "Find a saucepan of seven stars with a bent handle."),
        figure("Cassiopeia", "Caph-Schedar-Navi-Ruchbah-Segin", "Find five stars in the shape of a W."),
        figure("Cygnus", "Deneb-Sadr-Albireo/Fawaris-Sadr-Gienah", "Find a large cross. Bright Deneb is at its top."),
        figure("Lyra", "Vega-Zeta Lyrae-Sheliak-Sulafat-Delta Lyrae-Zeta Lyrae", "Find very bright Vega, with a small slanted box next to it."),
        figure("Aquila", "Tarazed-Altair-Alshain/Altair-Delta Aquilae-Lambda Aquilae/Okab-Delta Aquilae/Altair-Theta Aquilae", "Find bright Altair between two fainter stars."),
        figure("Scorpius", "Acrab-Dschubba-Pi Scorpii/Dschubba-Alniyat-Antares-Tau Scorpii-Larawag-Mu Scorpii-Eta Scorpii-Sargas-Iota Scorpii-Kappa Scorpii-Shaula-Lesath",
            "Find red Antares, then follow the hooked tail."),
        figure("Crux", "Acrux-Gacrux/Mimosa-Imai", "Find a small bright cross next to two bright pointer stars."),
        figure("Centaurus pointers", "Rigil Kentaurus-Hadar", "Find two bright stars side by side. They point to the Southern Cross."),
        figure("Leo", "Regulus-Eta Leonis-Algieba-Adhafera-Rasalas-Epsilon Leonis/Algieba-Zosma-Denebola-Chertan-Regulus/Zosma-Chertan", "Find a backwards question mark with Regulus at the bottom."),
        figure("Gemini", "Castor-Mebsuta-Tejat-Propus/Pollux-Wasat-Mekbuda-Alhena/Castor-Pollux", "Find two bright stars close together: the heads of the twins."),
        figure("Taurus", "Elnath-Ain-Gamma Tauri-Theta Tauri-Aldebaran-Zeta Tauri", "Find orange Aldebaran at the tip of a small V."),
        figure("Canis Major", "Mirzam-Sirius-Wezen-Adhara/Wezen-Aludra", "Find Sirius, the brightest star of the night."),
        figure("Pegasus", "Alpheratz-Scheat-Markab-Algenib-Alpheratz/Markab-Enif", "Find a large, almost empty square of four stars."),
        figure("Boötes", "Muphrid-Arcturus-Izar-Delta Boötis-Nekkar-Seginus-Rho Boötis-Arcturus", "Find orange Arcturus at the bottom of a kite shape."),
        figure("Sagittarius teapot", "Alnasl-Kaus Australis-Ascella-Tau Sagittarii-Nunki-Phi Sagittarii-Kaus Borealis-Kaus Media-Alnasl/Kaus Media-Kaus Australis/Kaus Media-Phi Sagittarii-Ascella",
            "Find a teapot with a lid, a handle and a spout."),
    )
}
