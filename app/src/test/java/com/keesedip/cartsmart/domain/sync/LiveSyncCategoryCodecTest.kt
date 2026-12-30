package com.keesedip.cartsmart.domain.sync

import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSyncCategoryCodecTest {

    @Test
    fun roundTripsCategoryConfigWithCustomEditsOrderAndLearned() {
        val original = ListCategoryConfig(
            customCategories = listOf(
                CustomCategory("c_tools", "Werkzeug", "🔧", "#2e6da4"),
                CustomCategory("c_paint", "Farbe & Lack", "🎨", "#c75d38"),
            ),
            categoryEdits = listOf(
                CategoryEdit("Obst/Gemüse", name = "Frisches", icon = "🥗", colorHex = "#1fa368", hidden = false),
                CategoryEdit("Spielwaren", hidden = true),
            ),
            learned = mapOf(
                "akkuschrauber" to "c_tools",
                "wandfarbe" to "c_paint",
            ),
            order = listOf("c_paint", "c_tools", "Obst/Gemüse", FALLBACK_CATEGORY),
        )

        val encoded = LiveSyncCategoryCodec.encode(original)
        assertTrue(encoded.toByteArray(Charsets.UTF_8).size <= LiveSyncCategoryCodec.MAX_JSON_BYTES)

        val decoded = LiveSyncCategoryCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun sanitizesInvalidEntriesAndEnforcesSizeCap() {
        val hugeLearned = (1..600).associate { idx ->
            "produkt_sehr_langer_bezeichner_nummer_$idx" to "c_tools"
        }
        val messy = ListCategoryConfig(
            customCategories = listOf(
                CustomCategory(FALLBACK_CATEGORY, "Illegal", "🚫", "#000000"),
                CustomCategory("c_ok", "  Bioladen  ", "🌱", "#2D8659"),
                CustomCategory("c_blank", "   ", "🏷️", "#ffffff"),
            ),
            learned = hugeLearned,
            order = listOf("c_ok", "c_ok", "", "Obst/Gemüse"),
        )

        val encoded = LiveSyncCategoryCodec.encode(messy)
        assertTrue(
            "Encoded JSON must stay <= ${LiveSyncCategoryCodec.MAX_JSON_BYTES} bytes",
            encoded.toByteArray(Charsets.UTF_8).size <= LiveSyncCategoryCodec.MAX_JSON_BYTES,
        )

        val decoded = LiveSyncCategoryCodec.decode(encoded)!!
        assertEquals(1, decoded.customCategories.size)
        assertEquals("Bioladen", decoded.customCategories.first().name)
        assertEquals("#2d8659", decoded.customCategories.first().colorHex)
        assertEquals(listOf("c_ok", "Obst/Gemüse"), decoded.order)
        assertNull(LiveSyncCategoryCodec.decode("not valid json {{{"))
        assertNull(LiveSyncCategoryCodec.decode("   "))
    }

    @Test
    fun computesStrictlyIncreasingReorderedSlotsWithoutCollisions() {
        // Preserves gaps with other categories
        assertEquals(
            listOf(2, 7, 14),
            LiveSyncCategoryCodec.computeReorderedSortSlots(listOf(14, 2, 7)),
        )
        // Resolves duplicate legacy sort orders cleanly
        assertEquals(
            listOf(0, 1, 2),
            LiveSyncCategoryCodec.computeReorderedSortSlots(listOf(0, 0, 0)),
        )
        // Handles mixed duplicates and gaps
        assertEquals(
            listOf(3, 4, 10),
            LiveSyncCategoryCodec.computeReorderedSortSlots(listOf(10, 3, 3)),
        )
    }
}
