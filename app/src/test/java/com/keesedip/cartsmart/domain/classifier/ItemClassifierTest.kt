package com.keesedip.cartsmart.domain.classifier

import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemClassifierTest {

    @Test
    fun noDuplicateKeywordsInsideAnyCategory() {
        for (cat in DefaultCategories.ALL) {
            val seen = HashSet<String>()
            for (kw in cat.keywords) {
                assertTrue("Duplicate keyword '$kw' in '${cat.id}'", seen.add(kw))
            }
        }
    }

    @Test
    fun classifiesGermanGroceryItemsAccurately() {
        val cases = mapOf(
            "kichererbsen" to "Konserven/Vorräte",
            "orangensaft" to "Getränke",
            "apfelmus" to "Konserven/Vorräte",
            "milch" to "Kühltheke",
            "kokosmilch" to "Konserven/Vorräte",
            "reis" to "Nudeln & Soßen",
            "milchreis" to "Nudeln & Soßen",
            "eis" to "Eis",
            "eistee" to "Getränke",
            "eisbergsalat" to "Obst/Gemüse",
            "fleischsalat" to "Aufschnitt",
            "katzenfutter" to "Tierbedarf",
            "waschpulver" to "Haushalt",
            "gelbe säcke" to "Haushalt",
            "tk pizza" to "TK-Waren",
            "tomaten" to "Obst/Gemüse",
            "tomatensoße" to "Nudeln & Soßen",
            "hackfleisch" to "Fleischtheke",
            "sahne 2x" to "Kühltheke",
            "nudeln 2x" to "Nudeln & Soßen",
            "xyz" to FALLBACK_CATEGORY,
            "2 l Milch" to "Kühltheke",
            "500g Hackfleisch" to "Fleischtheke",
            "3 Äpfel" to "Obst/Gemüse",
            "1/2 Vollkornbrot" to "Brot/Backwaren",
            "2 Becher Schmand" to "Kühltheke",
            "TK-Erbsen" to "TK-Waren",
            "Tiefkühlbeeren" to "TK-Waren",
            "Lachs" to "Fleischtheke",
            "Garnelen" to "Fleischtheke",
            "Thunfisch" to "Konserven/Vorräte",
            "Fischstäbchen" to "TK-Waren",
            "Eierlikör" to "Getränke",
            "Erdnussbutter" to "Konserven/Vorräte",
            "Kräuterbutter" to "Kühltheke",
            "Hafermilch" to "Kühltheke",
            "Crème fraîche" to "Kühltheke",
            "Hummus" to "Aufschnitt",
            "Putenaufschnitt" to "Aufschnitt",
            "Kartoffelchips" to "Süßigkeiten",
            "Schokobrötchen" to "Brot/Backwaren",
            "Apfelschorle" to "Getränke",
            "Prosecco" to "Getränke",
            "Küchenpapier" to "Haushalt",
            "Backpapier" to "Haushalt",
            "Toilettenpapier" to "Haushalt",
            "Geschenkpapier" to "Schreibwaren",
            "Spülmaschinentabs" to "Haushalt",
            "WC-Reiniger" to "Haushalt",
            "Handseife" to "Drogerie",
            "Labello" to "Drogerie",
            "Ibuprofen" to "Drogerie",
            "Limetten" to "Obst/Gemüse",
            "Süßkartoffeln" to "Obst/Gemüse",
            "Rote Bete" to "Obst/Gemüse",
            "Rosmarin" to "Obst/Gemüse",
            "Kaffeekapseln" to "Konserven/Vorräte",
            "Balsamico" to "Konserven/Vorräte",
            "Sojasauce" to "Konserven/Vorräte",
            "Kroketten" to "TK-Waren",
            "Sorbet" to "Eis",
            "Lego" to "Spielwaren",
            "Kugelschreiber" to "Schreibwaren",
            "Katzenstreu" to "Tierbedarf",
        )

        for ((raw, expected) in cases) {
            val got = ItemClassifier.guessCategory(ItemClassifier.normalizeKey(raw))
            assertEquals("Classification mismatch for '$raw'", expected, got)
        }
    }

    @Test
    fun parsesLeadingAndTrailingQuantitiesSafely() {
        val cases = listOf(
            Triple("2 l Milch", "2 l", "Milch"),
            Triple("2l Milch", "2l", "Milch"),
            Triple("500g Hackfleisch", "500g", "Hackfleisch"),
            Triple("1,5 kg Kartoffeln", "1,5 kg", "Kartoffeln"),
            Triple("1/2 Brot", "1/2", "Brot"),
            Triple("2 Becher Sahne", "2 Becher", "Sahne"),
            Triple("3x Äpfel", "3x", "Äpfel"),
            Triple("Sahne 2x", "2x", "Sahne"),
            Triple("Milch 2 l", "2 l", "Milch"),
            Triple("7Up", "", "7Up"),
            Triple("3,5% Milch", "", "3,5% Milch"),
            Triple("Mehl Type 405", "", "Mehl Type 405"),
            Triple("2", "", "2"),
        )

        for ((raw, wantQty, wantName) in cases) {
            val parsed = ItemClassifier.parseQuantity(raw)
            assertEquals("qty for '$raw'", wantQty, parsed.quantity)
            assertEquals("name for '$raw'", wantName, parsed.name)
        }
    }

    @Test
    fun computesStoreRouteOrderCorrectly() {
        val order = ItemClassifier.computeOrderedCategories(
            customIds = listOf("c_bio"),
            hiddenIds = setOf("Spielwaren"),
            savedOrder = listOf("Getränke", "Obst/Gemüse"),
        )
        assertEquals("Getränke", order[0])
        assertEquals("Obst/Gemüse", order[1])
        assertTrue(order.contains("c_bio"))
        assertFalse(order.contains("Spielwaren"))
        assertEquals(FALLBACK_CATEGORY, order.last())
    }

    @Test
    fun customOnlyListExcludesSupermarketBuiltinsAndMatchesCustomNames() {
        val customs = listOf(
            com.keesedip.cartsmart.domain.model.CustomCategory("c_tools", "Werkzeug", "🔧", "#2e6da4"),
            com.keesedip.cartsmart.domain.model.CustomCategory("c_paint", "Farbe & Lack", "🎨", "#c75d38"),
            com.keesedip.cartsmart.domain.model.CustomCategory("c_screws", "Schrauben", "🔩", "#7f8c8d"),
        )
        val ordered = ItemClassifier.computeOrderedCategories(
            customIds = customs.map { it.id },
            hiddenIds = emptySet(),
            savedOrder = listOf("c_paint", "c_tools"),
            useDefaultCategories = false,
        )

        assertEquals(listOf("c_paint", "c_tools", "c_screws", FALLBACK_CATEGORY), ordered)
        assertFalse(ordered.contains("Obst/Gemüse"))
        assertFalse(ordered.contains("Kühltheke"))

        // Supermarket items should NOT resolve to supermarket categories in custom-only lists
        assertEquals(
            FALLBACK_CATEGORY,
            ItemClassifier.resolveCategory(
                summary = "2 l Milch",
                learned = emptyMap(),
                orderedCategories = ordered,
                useDefaultCategories = false,
                customCategories = customs,
            ),
        )

        // Matching against custom category names works out of the box
        assertEquals(
            "c_paint",
            ItemClassifier.resolveCategory(
                summary = "Wandfarbe weiß",
                learned = emptyMap(),
                orderedCategories = ordered,
                useDefaultCategories = false,
                customCategories = customs,
            ),
        )
        assertEquals(
            "c_screws",
            ItemClassifier.resolveCategory(
                summary = "20x Holzschrauben",
                learned = emptyMap(),
                orderedCategories = ordered,
                useDefaultCategories = false,
                customCategories = customs,
            ),
        )

        // Learned per-list mapping overrides everything
        assertEquals(
            "c_tools",
            ItemClassifier.resolveCategory(
                summary = "Akkuschrauber",
                learned = mapOf("akkuschrauber" to "c_tools"),
                orderedCategories = ordered,
                useDefaultCategories = false,
                customCategories = customs,
            ),
        )
    }

    @Test
    fun resolveItemCategoryHonorsExplicitCategoryAndFallsBackWhenRemoved() {
        val ordered = listOf("Getränke", "Haushalt", "Kühltheke", FALLBACK_CATEGORY)
        val learned = mapOf("wasser" to "Getränke")

        // Explicit categoryId overrides both learned and auto classification so duplicates coexist
        assertEquals(
            "Haushalt",
            ItemClassifier.resolveItemCategory(
                summary = "Wasser",
                explicitCategoryId = "Haushalt",
                learned = learned,
                orderedCategories = ordered,
            ),
        )

        // Null explicit categoryId falls back to learned / automatic classification
        assertEquals(
            "Getränke",
            ItemClassifier.resolveItemCategory(
                summary = "Wasser",
                explicitCategoryId = null,
                learned = learned,
                orderedCategories = ordered,
            ),
        )

        // Removed/hidden explicit categoryId gracefully falls back to learned/auto
        assertEquals(
            "Getränke",
            ItemClassifier.resolveItemCategory(
                summary = "Wasser",
                explicitCategoryId = "c_deleted",
                learned = learned,
                orderedCategories = ordered,
            ),
        )
    }

    @Test
    fun defaultSupermarketOrderMatchesPreferredRouteAndRespectsSavedOrder() {
        val defaultOrder = ItemClassifier.computeOrderedCategories(
            customIds = emptyList(),
            hiddenIds = emptySet(),
            savedOrder = emptyList(),
            useDefaultCategories = true,
        )
        assertEquals(
            listOf(
                "Drogerie",
                "Haushalt",
                "Brot/Backwaren",
                "Nudeln & Soßen",
                "Obst/Gemüse",
                "Fleischtheke",
                "TK-Waren",
                "Aufschnitt",
                "Kühltheke",
                "Konserven/Vorräte",
                "Getränke",
                "Süßigkeiten",
                "Tierbedarf",
                "Spielwaren",
                "Eis",
                "Schreibwaren",
                FALLBACK_CATEGORY,
            ),
            defaultOrder,
        )

        // Existing saved order from an earlier app version must never be overwritten
        val existingSaved = listOf("Obst/Gemüse", "Kühltheke", "Getränke")
        val preserved = ItemClassifier.computeOrderedCategories(
            customIds = emptyList(),
            hiddenIds = emptySet(),
            savedOrder = existingSaved,
            useDefaultCategories = true,
        )
        assertEquals(existingSaved, preserved.take(3))
    }
}
