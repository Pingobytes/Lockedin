package com.lockedin.morning.guard

/** The YouTube apps that have a Shorts player. */
internal object Shorts {
    /** YouTube Morphe is a changed YouTube app with its own package name, and its screen parts have that name too. */
    val APPS = setOf("com.google.android.youtube", "app.morphe.android.youtube")

    private val PARTS = listOf("reel_recycler", "reel_player_page_container")

    /** The parts of the Shorts player in the app [pkg]. Empty = this app has no Shorts. */
    fun ids(pkg: String): List<String> = if (pkg in APPS) PARTS.map { "$pkg:id/$it" } else emptyList()
}
