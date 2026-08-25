package de.noice.app.stt

import de.noice.app.data.SpeechLanguage

/**
 * Gemeinsame Task-Präfixliste (Vereinigung der bisherigen Listen aus
 * [TaskCommandParser] und TitleSuggester): Der Parser erkennt damit Tasks,
 * der TitleSuggester stutzt dieselben Präfixe aus Titeln. Mehrwort-Präfixe
 * stehen vor ihren kürzeren Varianten, damit das längste Präfix zuerst greift.
 */
object TaskPrefixes {
    fun forLanguage(language: SpeechLanguage): List<String> = when (language) {
        SpeechLanguage.GERMAN -> GERMAN
        SpeechLanguage.ENGLISH -> ENGLISH
    }

    private val GERMAN = listOf(
        "erstelle eine aufgabe",
        "erstelle einen task",
        "nicht vergessen",
        "nächster schritt",
        "zu erledigen",
        "neue aufgabe",
        "aktionspunkt",
        "action item",
        "ich sollte",
        "neuer task",
        "ich muss",
        "aufgabe",
        "to-do",
        "task",
        "todo",
    )

    private val ENGLISH = listOf(
        "create a task",
        "add a task",
        "action item",
        "remember to",
        "i need to",
        "next step",
        "new task",
        "i should",
        "i must",
        "to-do",
        "task",
        "todo",
    )
}
