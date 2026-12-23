package com.lockedin.morning.tools

import com.lockedin.morning.learn.Lab
import com.lockedin.morning.learn.LabDraw
import java.awt.Font
import java.io.File

/** Draws the experiments of the science lab with some positions of the sliders. LabShots <out.png> <id=value,value,…@seconds>… */
fun main(a: Array<String>) = sheet(File(a[0]), a.drop(1)) { s, pen ->
    val e = Lab.byId(s.substringBefore('=').substringBefore('@'))!!; val v = s.substringAfter('=', "").substringBefore('@').split(',').mapNotNull { it.toFloatOrNull() }.toFloatArray().let { if (it.isEmpty()) e.start() else it }
    LabDraw.draw(e, v, s.substringAfter('@', "0.8").toFloat(), pen)
}
