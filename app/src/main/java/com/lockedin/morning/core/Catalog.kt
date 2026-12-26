package com.lockedin.morning.core

/** Bundled UTF-8 tables. Keep the same reader for Android and the JVM tests. */
internal fun catalogRows(name: String): List<List<String>> =
    checkNotNull(com.lockedin.morning.App::class.java.getResourceAsStream("/lockedin/$name.tsv")) {
        "Missing bundled table $name"
    }.bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() }.map { it.split('\t') }.toList()
    }
