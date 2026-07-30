package de.noice.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DerivedTextPersistencePolicyTest {
    private fun value(
        entryId: String = "entry",
        sourceIds: String = "entry\u001Fother",
        kind: String = "SUMMARY",
        content: String = "Persistierter Inhalt",
    ) = DerivedTextEntity(
        id = "derived",
        entryId = entryId,
        kind = kind,
        content = content,
        sourceEntryIds = sourceIds,
        sourceHash = "a".repeat(64),
        modelHash = "b".repeat(64),
        runtimeVersion = "runtime",
        promptVersion = "prompt",
        createdAt = 42,
    )

    @Test
    fun `valid provenance returns canonical source order`() {
        assertEquals(listOf("entry", "other"), DerivedTextPersistencePolicy.validate(value()))
        assertEquals(
            "entry\u001Fother",
            DerivedTextPersistencePolicy.encodeSourceIds(listOf("entry", "other")),
        )
    }

    @Test
    fun `suggestions are supported persisted derived content`() {
        assertEquals(
            listOf("entry", "other"),
            DerivedTextPersistencePolicy.validate(value(kind = "SUGGESTIONS")),
        )
    }

    @Test
    fun `owner missing from sources is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DerivedTextPersistencePolicy.validate(value(sourceIds = "other"))
        }
    }

    @Test
    fun `duplicate sources are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DerivedTextPersistencePolicy.validate(value(sourceIds = "entry\u001Fentry"))
        }
    }

    @Test
    fun `blank content and unsupported kinds are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            DerivedTextPersistencePolicy.validate(value(content = "  "))
        }
        assertThrows(IllegalArgumentException::class.java) {
            DerivedTextPersistencePolicy.validate(value(kind = "SEARCH_RESULT"))
        }
    }
}
