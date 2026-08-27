package de.noice.app.data

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class EntryTagNormalizationTest {
    @Test
    fun normalizationDoesNotDependOnTurkishDefaultLocale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals(listOf("istanbul", "arbeit"), normalizeTags(listOf(" ISTANBUL ", "Arbeit", "arbeit")))
        } finally {
            Locale.setDefault(original)
        }
    }
}
