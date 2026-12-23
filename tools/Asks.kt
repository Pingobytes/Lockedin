package com.lockedin.morning.tools

import com.lockedin.morning.learn.Atlas
import com.lockedin.morning.learn.Code
import com.lockedin.morning.learn.Staff
import java.io.File
import kotlin.random.Random

/** The questions that the practice phone asks, for the scripts of the mini videos: the numbers of Random are the same as on the pages. */
fun main() {
    val w = Atlas.read(File("app/src/main/assets/atlas.txt").readText())
    for (r in listOf("sa", "eu", "af")) for (way in Atlas.Way.entries) println("atlas/$r/${way.id}: " + Atlas.round(w, r, way, emptyMap(), r = Random(4)).joinToString { it.land.name + if (it.options.isEmpty()) "" else it.options.map { o -> o.name } })
    for (m in Staff.MODES) println("readmusic/${m.id}: " + Staff.round(m, Random(5)).joinToString { it.answer })
    Code.ALL.flatMap { it.puzzles }.filter { it.sort == Code.Sort.ORDER }.forEach { println("${it.id} ${Code.mixed(it, Random(3))}") }
}
