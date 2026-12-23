package com.lockedin.morning.tools

import com.lockedin.morning.learn.Py
import java.io.File

/** Runs programs with the small Python of the app: PyCheck <in> <out>. The programs are split by a line "%%%". Compare the result with the real python3 (tools/pycheck.py). */
fun main(a: Array<String>) = File(a[1]).writeText(File(a[0]).readText().split("\n%%%\n").joinToString("\n%%%\n") { p -> val r = Py.run(p); r.out + (r.error?.let { "!${it.kind}" } ?: "") + if (a.size > 2) "\n" + r.steps.joinToString("\n") { "   ${it.line}: ${it.note}  ${it.vars}" } + "\n   ${r.error?.let { "${it.line}: ${it.say}" }}" else "" })
