package com.lockedin.morning.tools

import com.lockedin.morning.learn.Sketch
import com.lockedin.morning.learn.Staff
import java.io.File

/** Draws the staff on the PC. StaffShots <out.png> <T or B>:<note,note,…>[:c]… */
fun main(a: Array<String>) = sheet(File(a[0]), a.drop(1)) { s, pen ->
    val p = s.split(':'); Sketch(pen).box(0f, 0f, 160f, 140f, 0xF6F9FE)
    Staff.draw(pen, if (p[0] == "T") Staff.Clef.TREBLE else Staff.Clef.BASS, p[1].split(',').filter { it.isNotEmpty() }.map { it.toInt() }, 0x1C2C5B, { 0x1F4E96 }, p.size > 2, if (p[1].count { it == ',' } > 3) 60f else 88f)
}
