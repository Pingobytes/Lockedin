package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column

@Composable
internal fun LanguageDesk() {
    val p = Workflows.local
    var tab by rememberSaveable { mutableStateOf("Words") }
    val more = listOf("Sounds", "Pauses", "Gender", "Time line", "Strokes", "Expressions", "Gestures", "Unused grammar")
    val talk = com.lockedin.morning.ui.speech.REGISTER_TABS
    Choices(listOf("Words", "Order", "Translate", "Conversation", "Diary") + talk + more, tab) { tab = it }
    if (tab in talk) { com.lockedin.morning.ui.speech.RegisterDesk(tab); return }
    if (tab in more) {
        com.lockedin.morning.ui.speech.WordsDesk(tab)
        return
    }
    when (tab) {
        "Words" -> {
            val vocab = field("lang.known", "Active vocabulary · type or paste words", 5000)
            val known = FieldStudy.words(vocab)
            val saved = field("lang.sentences", "Sentences · one per line", 6000)
            val ranking = FieldStudy.unlock(PracticeDesk.items(saved), known)
            if (ranking.isNotEmpty())
                DText(
                    "Greatest reach · " +
                        ranking.take(6).joinToString(" · ") { "${it.first} unlocks ${it.second}" }
                )
            if (checklist("lang.hide", "Hide familiar vocabulary")) {
                DText(
                    saved.replace(Regex("""[\p{L}\p{M}’'-]+""")) {
                        if (it.value.lowercase() in known) "___" else it.value
                    }
                )
            }
            val summary = field("lang.summary", "Summarise using only active words", 2200)
            val extra = FieldStudy.words(summary) - known
            if (extra.isNotEmpty()) DText("Outside your list · " + extra.joinToString())
            else if (summary.isNotBlank()) DText("Every word is on your active list.")
            field(
                "lang.friend",
                "False friends · conflicting meanings and contrasting examples",
                1600,
            )
        }
        "Order" -> {
            val source =
                field(
                    "lang.order",
                    "Sentence · put | between phrases",
                    1200,
                    "After school | I usually practise | in the park",
                )
            val parts = source.split('|').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) {
                DText("Add two or more phrases.")
                return
            }
            var stage by remember(source) { mutableIntStateOf(0) }
            val items = if (stage == 0) parts else parts.flatMap { it.split(Regex("\\s+")) }
            val deck =
                remember(items) {
                    items.indices.shuffled().let {
                        if (it == items.indices.toList()) it.reversed() else it
                    }
                }
            val chosen = remember(stage, source) { mutableStateListOf<Int>() }
            DText(if (stage == 0) "Put the phrases in order." else "Now order the words.")
            Text(chosen.joinToString(" ") { items[it] })
            FlowRow {
                deck
                    .filterNot { it in chosen }
                    .forEach { i -> TextButton(onClick = { chosen.add(i) }) { Text(items[i]) } }
            }
            TextButton(
                enabled = chosen.isNotEmpty(),
                onClick = { chosen.removeAt(chosen.lastIndex) },
            ) {
                Text("Undo word or phrase")
            }
            if (chosen.size == items.size) {
                if (chosen.map { items[it] } != items) DText("Check the order against the source.")
                else if (stage == 0) BigButton("Move to words") { stage = 1 }
                else DText("Both orders match.")
            }
            val emphasis = field("lang.emphasis", "Sentence for practising emphasis")
            val words = emphasis.split(' ').filter { it.isNotBlank() }
            var accent by remember(emphasis) { mutableIntStateOf(-1) }
            FlowRow {
                words.forEachIndexed { i, s ->
                    TextButton(onClick = { accent = i }) {
                        Text(if (i == accent) s.uppercase() else s)
                    }
                }
            }
            if (accent >= 0)
                field(
                    "lang.accent.$accent",
                    "How did stressing ${words[accent]} change the meaning?",
                )
            val expression = field("lang.expression", "Expression")
            if (expression.isNotBlank()) {
                field("lang.literal", "Literal example")
                field("lang.figurative", "Figurative example")
            }
        }
        "Translate" -> {
            val original = field("lang.original", "Original meaning")
            val translation = field("lang.translation", "Your translation")
            var test by remember { mutableStateOf(false) }
            if (translation.isNotBlank())
                TextButton(onClick = { test = true }) { Text("Hide source and translate back") }
            if (test) {
                var attempt by remember { mutableStateOf("") }
                var show by remember { mutableStateOf(false) }
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { test = false },
                    title = { Text("Back translation") },
                    text = {
                        Column {
                            DText(translation)
                            DField("Reconstruct the meaning", attempt) { attempt = it }
                            if (show) {
                                DText(original)
                                field("lang.loss", "Which intention, detail or tone changed?")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = attempt.isNotBlank(),
                            onClick = { if (show) test = false else show = true },
                        ) {
                            Text(if (show) "Done" else "Compare")
                        }
                    },
                )
            }
            field("lang.awkward", "Phrase a native speaker would change")
            field("lang.natural", "Suggested replacement and reason")
            val phrases = field("lang.chunks", "Phrases · one chunk per line", 2000)
            val known = FieldStudy.words(p.getString("lang.known", "").orEmpty())
            val order = PracticeDesk.items(phrases).sortedBy { (FieldStudy.words(it) - known).size }
            var n by remember(order) { mutableIntStateOf(0) }
            order.take(n).forEach { DText(it) }
            if (n < order.size)
                TextButton(onClick = { n++ }) { Text("Reveal next · most familiar first") }
        }
        "Conversation" -> {
            var formal by rememberSaveable { mutableStateOf(true) }
            Choices(listOf("Formal", "Casual"), if (formal) "Formal" else "Casual") {
                formal = it == "Formal"
            }
            Text(
                if (formal) "Alex · Good afternoon. How may I help you?"
                else "Alex · Hey! What can I get you?"
            )
            val stock = listOf("apples", "pears", "oranges")
            var target by rememberSaveable { mutableStateOf(stock.random()) }
            var count by rememberSaveable { mutableIntStateOf((2..8).random()) }
            DText("Get $count $target. Alex will mishear the quantity on the first attempt.")
            var mistake by remember(target, count, formal) { mutableStateOf(false) }
            var complete by remember(target, count, formal) { mutableStateOf(false) }
            val limit = Dial("lang.limit", "Distinct words allowed", 12, 3, 25) {}
            var sentence by remember(target, count, formal) { mutableStateOf("") }
            if (mistake)
                DText(
                    if (formal) "Alex · I understood ${count+1} $target. Is that correct?"
                    else "Alex · ${count+1} $target, right?"
                )
            DField(
                if (mistake) "Correct Alex in English" else "Ask in English using digits",
                sentence,
            ) {
                sentence = it
            }
            val words = FieldStudy.words(sentence)
            val fits =
                words.size <= limit &&
                    target in words &&
                    Regex("""\b\d+\b""").findAll(sentence).map { it.value }.toList() ==
                        listOf(count.toString())
            DText("${words.size} / $limit words")
            if (!complete)
                BigButton("Reply", enabled = fits) {
                    if (mistake) complete = true
                    else {
                        mistake = true
                        sentence = ""
                    }
                }
            else {
                Text("Alex · Here are your $count $target.")
                TextButton(
                    onClick = {
                        target = stock.filter { it != target }.random()
                        count = (2..8).random()
                    }
                ) {
                    Text("New order")
                }
            }
            val thought = field("lang.register", "Same request in both registers")
            if (thought.isNotBlank()) {
                val formalRequest = field("lang.formal", "Formal version")
                val casual = field("lang.casual", "Casual version")
                if (casual != "" && formalRequest != "")
                    DText(
                        "Only in the formal version · " +
                            (FieldStudy.words(formalRequest) - FieldStudy.words(casual))
                                .joinToString()
                    )
            }
        }
        else -> {
            val yesterday = p.getString("lang.new." + Time.daysAgo(1), "").orEmpty()
            val diary = field("lang.entry." + Time.today(), "Today’s diary entry", 3000)
            PracticeDesk.items(yesterday).forEach { phrase ->
                DText((if (diary.contains(phrase, true)) "✓ " else "Reuse · ") + phrase)
            }
            field("lang.new." + Time.today(), "New expressions for tomorrow · one per line", 1000)
            val situations =
                field(
                    "lang.context",
                    "Where do you run out of useful phrases? One situation per line",
                    1200,
                )
            PracticeDesk.items(situations).forEach { context ->
                field("lang.need.$context", "Phrases for $context")
            }
        }
    }
}
