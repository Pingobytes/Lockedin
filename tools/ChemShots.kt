package com.lockedin.morning.tools

import com.lockedin.morning.learn.Chem
import java.io.File

/** Draws the chemistry pictures. ChemShots <out.png> <molecule id | board:id | water=2,1,2:left>… */
fun main(a: Array<String>) = sheet(File(a[0]), a.drop(1)) { s, pen ->
    if (s.startsWith("board:")) Chem.drawBoard(pen, Chem.molecule(s.drop(6))!!.board)
    else if (s.startsWith("part:")) { var b = Chem.Board(); s.drop(5).split(',').forEach { b = b.put(it.substringAfter('@').toInt(), it.substringBefore('@')) }; Chem.drawBoard(pen, b) }
    else if ('=' in s) { val e = Chem.equation(s.substringBefore('='))!!; val n = s.substringAfter('=').substringBefore(':').split(',').map { it.toInt() }; val pairs = e.all.zip(n); Chem.drawSide(pen, if (s.endsWith("left")) pairs.take(e.left.size) else pairs.drop(e.left.size), 56f) }
    else Chem.drawMolecule(pen, Chem.molecule(s)!!)
}
