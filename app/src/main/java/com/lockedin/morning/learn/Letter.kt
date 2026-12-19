package com.lockedin.morning.learn

/** A short letter to yourself: why you want this. It shows when you try to open a blocked app. */
object Letter {
    const val MAX = 400
    private const val MAX_LINES = 10

    /** What you can type: the length and the number of lines have a limit. */
    fun limit(text: String): String = text.take(MAX).split("\n").let { l ->
        if (l.size <= MAX_LINES) l.joinToString("\n") else (l.take(MAX_LINES - 1) + l.drop(MAX_LINES - 1).joinToString(" ")).joinToString("\n")
    }

    /** What is saved: no empty space at the ends, and no large gaps. */
    fun clean(text: String): String = limit(text.replace("\r", "").replace(Regex("\n{3,}"), "\n\n").trim()).trim()
}
