@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import kotlinx.coroutines.*
import androidx.compose.animation.core.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
private val destinations = listOf("Kyoto · 🏮", "Cairo · 🐪", "Quito · 🦙", "Reykjavík · 🌋", "Brisbane · 🐨", "Nairobi · 🦒")
private val shades = mapOf("Coral" to 0xFFFF8578, "Orchid" to 0xFFC3A5FF, "Glacier" to 0xFF85CDFB, "Citrus" to 0xFFFFD563)

@Composable
internal fun Rewards(id: String, all: List<Toon.Lesson>, open: (String) -> Unit) {
    val today = Time.todayDate()
    val days by remember { App.db.days().since(Time.daysAgo(400)) }.collectAsState(null)
    val records = days ?: return
    val played = watch { Trail.items("days") }
    val study = (played + records.filter { it.lessons > 0 || it.reviews > 0 || it.focusMin > 0 || it.watchSec >= 60 }.map { it.day }).distinct().sorted()
    val week = Discovery.week(today)
    val season = Discovery.season(today)
    val earned = watch { Trail.items("souvenirs") }
    val skins = watch { Trail.items("skins") }
    val skin = watch { Trail.get("wear") }
    val stage = maxOf(Discovery.stage(study.size), Trail.get("stage").toIntOrNull()?.coerceIn(0,4) ?: 0)
    LaunchedEffect(stage) { Trail.set("stage",stage.toString()) }
    Pip(stage, Color(shades[skin.substringAfter(" · ")] ?: 0xFF62E5C5))
    when (id) {
        "pet" -> {
            val names = listOf("Hatchling", "Sprout", "Glider", "Explorer", "Star keeper")
            Text("Pip  ·  ${names[stage]}", style = MaterialTheme.typography.headlineSmall)
            DText("${study.size} active days. Pip grows at 2, 5, 12 and 25 study days. Take a break whenever you need.")
            Choices(listOf("Mint") + skins, skin.ifBlank { "Mint" }) { Trail.set("wear",it) }
            DLink("Your collection", earned.joinToString("   ").ifEmpty { "Travel on a weekly expedition to find a souvenir." }) { open("discover/world") }
            DLink("Seasonal colours", "Earn a new look for Pip") { open("discover/season") }
        }
        "world" -> {
            val dest = destinations[Math.floorMod(Math.floorDiv(week.toEpochDay(),7).toInt(), destinations.size)]
            val stops = all.shuffled(java.util.Random(week.toEpochDay())).take(3)
            val passed = watch { Trail.items("route.$week") }
            Text(dest, style = MaterialTheme.typography.headlineSmall)
            DText("Finish three stops by ${week.plusDays(6)} to bring home a souvenir.")
            Bar(passed.size / 3f)
            stops.forEachIndexed { i, l ->
                if (l.id in passed) Text("✓  ${l.title}")
                else if (i == passed.size) {
                    DLink("Stop ${i+1}  ·  ${l.title}", "Watch the explainer") { open("explainer/${l.id}") }
                    val q = l.questions.last()
                    var pick by remember(l.id) { mutableStateOf<Int?>(null) }
                    QuizChoices(q,pick) { pick = it }
                    if (pick == q.answer) BigButton("Complete stop") {
                        Trail.add("route.$week", l.id)
                        if (i == 2) { Trail.add("souvenirs",dest); Trail.finish("world",10) }
                    } else if (pick != null) GhostButton("Try again") { pick = null }
                } else DText("Stop ${i+1} · ${l.title}")
            }
            if (passed.size == 3) Text("Souvenir collected · $dest")
        }
        "season" -> {
            val count = study.count { Time.parse(it)?.let(Discovery::season) == season }
            Text(season, style = MaterialTheme.typography.headlineSmall)
            val end = today.withDayOfMonth(1).plusMonths((3 - (today.monthValue-1)%3).toLong()).minusDays(1)
            DText("Study on five days by $end. Once collected, this colour is yours to keep.")
            Bar((count / 5f).coerceAtMost(1f))
            BigButton(when { season in skins -> "Collected ✓"; count >= 5 -> "Collect and wear"; else -> "$count of 5 days" },
                enabled = count >= 5 && season !in skins) { Trail.add("skins",season); Trail.set("wear",season) }
        }
        "return" -> {
            val last = study.lastOrNull { it < today.toString() }?.let(Time::parse)
            val start = watch { Time.parse(Trail.get("restart")) }
            val active = start?.let { from -> study.filter { it >= from.toString() } }.orEmpty()
            val done = active.size >= 3
            Text(if (done) "Welcome back!" else if (Discovery.comeback(last,today)) "Ready for a fresh start?" else "A gentle restart",
                style = MaterialTheme.typography.headlineSmall)
            DText("One activity on each of three study days. Miss a day and you keep your place.")
            if (start == null || done && Discovery.comeback(last,today)) {
                BigButton("Begin three days") { Trail.set("restart",today.toString()) }
            } else {
                Bar(active.size.coerceAtMost(3)/3f)
                if (done) Text("Three days complete ✓")
                else if (today.toString() in active) Text("Day ${active.size} done. Come back tomorrow.")
                else {
                    val task = listOf("mystery","feed","start")[active.size]
                    val tool = Discovery.tools.first { it.id == task }
                    DLink("Day ${active.size+1} · ${tool.title}", "Or complete any study session") { open(Discovery.route(task)) }
                }
            }
        }
    }
}

@Composable
private fun Pip(stage: Int, colour: Color) {
    val float by com.lockedin.morning.ui.ease.steady(0f, 1f, infiniteRepeatable(tween(1700), RepeatMode.Reverse), 0.5f)
    Canvas(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF122043))
        .semantics { contentDescription = "Pip, a floating seed creature, stage ${stage+1}" }) {
        val u = size.minDimension / 190f
        val p = center + Offset(0f, (6 - 10 * float) * u)
        fun at(x: Float, y: Float) = p + Offset(x*u,y*u)
        val ink = Color(0xFF10203D)
        repeat(24) { i ->
            drawCircle(Color.White.copy(alpha = .26f + .2f*float), (1 + i%2)*u, Offset(size.width*((i*71)%101)/101f,size.height*((i*37)%97)/97f))
        }
        drawOval(ink, center + Offset((-40 + float*6)*u,63*u), androidx.compose.ui.geometry.Size((80 - 12*float)*u,11*u))
        if (stage >= 2) for (side in listOf(-1f,1f)) {
            drawLine(colour, at(33*side,8f), at(65*side,-8f+float*14), 19*u, androidx.compose.ui.graphics.StrokeCap.Round)
        }
        drawCircle(colour, (40 + stage*2)*u,p)
        drawCircle(ink,32*u,at(0f,3f))
        for (x in listOf(-12f,12f)) {
            drawCircle(Color.White,6*u,at(x,1f))
            drawCircle(colour,2.5f*u,at(x,2f))
        }
        drawArc(colour,20f,140f,false,at(-7f,7f), androidx.compose.ui.geometry.Size(14*u,10*u), style = androidx.compose.ui.graphics.drawscope.Stroke(2*u))
        if (stage >= 1) {
            drawLine(colour,at(0f,-38f),at(0f,-55f),4*u)
            drawLine(colour,at(0f,-55f),at(13f,-62f),11*u,androidx.compose.ui.graphics.StrokeCap.Round)
        }
        if (stage >= 3) drawLine(Color(0xFFFFC26F),at(-25f,38f),at(25f,38f),8*u,androidx.compose.ui.graphics.StrokeCap.Round)
        if (stage >= 4) drawCircle(Color(0xFFFFDD78),7*u,at(-12f,-61f))
    }
}
