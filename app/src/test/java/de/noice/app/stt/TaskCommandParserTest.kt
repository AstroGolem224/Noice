package de.noice.app.stt

import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCommandParserTest {
    @Test
    fun `recognizes strict German task prefixes`() {
        listOf(
            "Aufgabe: Steuerunterlagen suchen",
            "Ich muss den Brief abschicken.",
            "Nicht vergessen, Milch kaufen.",
            "Nächster Schritt Prototyp testen",
            "Zu erledigen: Rechnung prüfen",
        ).forEach {
            assertTrue(it, TaskCommandParser.isTask(it, SpeechLanguage.GERMAN))
        }
    }

    @Test
    fun `recognizes strict English task prefixes`() {
        listOf(
            "Task: send the invoice",
            "I need to call Alex",
            "Remember to buy milk",
            "Action item: test the prototype",
        ).forEach {
            assertTrue(it, TaskCommandParser.isTask(it, SpeechLanguage.ENGLISH))
        }
    }

    @Test
    fun `does not classify mentions inside ordinary notes`() {
        assertFalse(
            TaskCommandParser.isTask(
                "Die Aufgabe war überraschend einfach.",
                SpeechLanguage.GERMAN,
            ),
        )
        assertFalse(
            TaskCommandParser.isTask(
                "Yesterday I finished the task.",
                SpeechLanguage.ENGLISH,
            ),
        )
    }

    @Test
    fun `recognizes prefixes from the shared list in both directions`() {
        // Bisher nur im TitleSuggester bekannte Präfixe werden jetzt erkannt.
        assertTrue(
            TaskCommandParser.isTask(
                "Erstelle eine Aufgabe: Fahrrad aufpumpen",
                SpeechLanguage.GERMAN,
            ),
        )
        // Klassisches Parser-Präfix (Grundlage des TitleSuggester-Cross-Tests).
        assertTrue(TaskCommandParser.isTask("todo milch kaufen", SpeechLanguage.GERMAN))
    }
}
