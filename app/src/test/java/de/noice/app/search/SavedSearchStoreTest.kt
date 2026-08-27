package de.noice.app.search

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SavedSearchStoreTest {
    @Test fun `saved searches survive reload and remain app local preferences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("saved_searches", Context.MODE_PRIVATE).edit().clear().commit()
        val store = SavedSearchStore(context)
        store.save(listOf(SavedSearch("Ärger", "straße", SearchFacets(favoritesOnly = true))))
        assertEquals("Ärger", SavedSearchStore(context).load().single().name)
        assertEquals("strasse", SearchText.normalize(SavedSearchStore(context).load().single().query))
    }
}
