package com.lockedin.morning.learn

import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Good questions of a quiz that failed as a whole. The learner decides which ones to keep. */
internal object Rest {
    @Serializable data class Q(val video: String, val title: String, val q: String, val options: List<String>, val answer: Int, val explain: String = "", val at: String = "")
    val shelf = Shelf("quiz.rest", ListSerializer(Q.serializer())) { emptyList() }
}
