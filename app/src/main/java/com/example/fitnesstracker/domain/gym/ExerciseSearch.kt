package com.example.fitnesstracker.domain.gym

/** Suche in der Übungsliste: Jedes Wort muss vorkommen, egal in welcher Reihenfolge und ohne Bindestriche. */
object ExerciseSearch {
    fun matches(name: String, query: String): Boolean {
        val text = normalize(name)
        return normalize(query).split(' ').all { it in text }
    }

    private fun normalize(text: String) = text.lowercase().replace('-', ' ').trim()
}
