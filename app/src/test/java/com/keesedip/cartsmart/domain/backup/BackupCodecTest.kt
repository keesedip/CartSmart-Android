package com.keesedip.cartsmart.domain.backup

import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun roundTripsBackupV2WithMultipleLists() {
        val original = CartSmartBackup(
            version = 2,
            exportedAt = 1_700_000_000_000L,
            lists = listOf(
                ShoppingList(id = DEFAULT_LIST_ID, name = "Einkaufsliste", icon = "🛒", sortOrder = 0),
                ShoppingList(id = "l_drogerie", name = "Drogerie", icon = "🧴", sortOrder = 1),
            ),
            items = listOf(
                ShoppingItem(
                    id = "1",
                    listId = DEFAULT_LIST_ID,
                    summary = "2 l Milch",
                    note = "Bio 3,5 %",
                    status = ItemStatus.NEEDS_ACTION,
                    inCart = true,
                    sortOrder = 0,
                    updatedAt = 100L,
                ),
                ShoppingItem(
                    id = "2",
                    listId = "l_drogerie",
                    summary = "Shampoo",
                    status = ItemStatus.NEEDS_ACTION,
                    inCart = false,
                    sortOrder = 0,
                    updatedAt = 120L,
                ),
            ),
            learned = mapOf("hafermilch" to "Getränke"),
            order = listOf("Obst/Gemüse", "Kühltheke"),
            customCategories = listOf(
                CustomCategory("c_bio", "Bioladen", "🌱", "#2d8659")
            ),
        )

        val encoded = BackupCodec.encode(original)
        val decoded = BackupCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun decodesLegacyV1BackupWithoutListsCleanly() {
        val legacyJson = """
            {
              "version": 1,
              "exportedAt": 1700000000000,
              "items": [
                {"id": "1", "summary": "Milch", "note": "", "status": "NEEDS_ACTION", "inCart": false, "sortOrder": 0, "updatedAt": 100}
              ],
              "learned": {"hafermilch": "Getränke"},
              "order": ["Kühltheke"]
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(legacyJson)
        assertEquals(1, decoded.items.size)
        assertEquals(DEFAULT_LIST_ID, decoded.items.first().listId)
        assertTrue(decoded.lists.isEmpty())
    }

    @Test
    fun mergesOfflineBackupsAcrossListsByNewestTimestamp() {
        val local = CartSmartBackup(
            lists = listOf(ShoppingList(id = DEFAULT_LIST_ID, name = "Einkaufsliste", icon = "🛒")),
            items = listOf(
                ShoppingItem(id = "l1", listId = DEFAULT_LIST_ID, summary = "1 l Milch", inCart = false, updatedAt = 100L),
                ShoppingItem(id = "l2", listId = DEFAULT_LIST_ID, summary = "Brot", inCart = false, updatedAt = 200L),
            ),
            learned = mapOf("hafermilch" to "Getränke"),
            order = listOf("Obst/Gemüse"),
        )
        val incoming = CartSmartBackup(
            lists = listOf(
                ShoppingList(id = DEFAULT_LIST_ID, name = "Einkaufsliste", icon = "🛒"),
                ShoppingList(id = "l_baumarkt", name = "Baumarkt", icon = "🔧"),
            ),
            items = listOf(
                ShoppingItem(id = "r1", listId = DEFAULT_LIST_ID, summary = "2 l Milch", inCart = true, updatedAt = 300L),
                ShoppingItem(id = "r2", listId = "l_baumarkt", summary = "Schrauben", inCart = false, updatedAt = 250L),
            ),
            learned = mapOf("tofu" to "Kühltheke"),
            order = listOf("Kühltheke"),
            customCategories = listOf(CustomCategory("c_asia", "Asia-Markt", "🍜", "#d9825b")),
        )

        val merged = BackupCodec.merge(local, incoming)
        assertEquals(2, merged.lists.size)
        assertEquals(3, merged.items.size)
        val milk = merged.items.first { it.summary.contains("Milch") }
        assertEquals("l1", milk.id)
        assertEquals("2 l Milch", milk.summary)
        assertTrue(milk.inCart)
        val screws = merged.items.first { it.summary == "Schrauben" }
        assertEquals("l_baumarkt", screws.listId)
        assertEquals(mapOf("hafermilch" to "Getränke", "tofu" to "Kühltheke"), merged.learned)
        assertEquals(listOf("Obst/Gemüse", "Kühltheke"), merged.order)
        assertEquals(1, merged.customCategories.size)
    }

    @Test
    fun roundTripsAndMergesBackupV3WithIsolatedPerListCategories() {
        val local = CartSmartBackup(
            version = 3,
            exportedAt = 1_700_000_000_000L,
            lists = listOf(
                ShoppingList(id = DEFAULT_LIST_ID, name = "Supermarkt", icon = "🛒", useDefaultCategories = true),
                ShoppingList(id = "l_baumarkt", name = "Baumarkt", icon = "🔧", useDefaultCategories = false),
            ),
            items = listOf(
                ShoppingItem(id = "1", listId = DEFAULT_LIST_ID, summary = "Milch", updatedAt = 100L),
                ShoppingItem(id = "2", listId = "l_baumarkt", summary = "Holzschrauben", updatedAt = 110L),
            ),
            listCategories = mapOf(
                DEFAULT_LIST_ID to com.keesedip.cartsmart.domain.model.ListCategoryConfig(
                    customCategories = listOf(CustomCategory("c_bio", "Bioladen", "🌱", "#2d8659")),
                    learned = mapOf("hafermilch" to "Getränke"),
                    order = listOf("Obst/Gemüse", "Kühltheke"),
                ),
                "l_baumarkt" to com.keesedip.cartsmart.domain.model.ListCategoryConfig(
                    customCategories = listOf(CustomCategory("c_tools", "Werkzeug", "🔧", "#2e6da4")),
                    learned = mapOf("holzschrauben" to "c_tools"),
                    order = listOf("c_tools"),
                ),
            ),
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(local))
        assertEquals(local, decoded)
        assertEquals(false, decoded.lists.first { it.id == "l_baumarkt" }.useDefaultCategories)

        val incoming = CartSmartBackup(
            version = 3,
            exportedAt = 1_700_000_005_000L,
            lists = listOf(
                ShoppingList(id = "l_baumarkt", name = "Baumarkt", icon = "🔧", useDefaultCategories = false),
            ),
            items = emptyList(),
            listCategories = mapOf(
                "l_baumarkt" to com.keesedip.cartsmart.domain.model.ListCategoryConfig(
                    customCategories = listOf(CustomCategory("c_paint", "Farbe", "🎨", "#c75d38")),
                    learned = mapOf("wandfarbe" to "c_paint"),
                    order = listOf("c_paint"),
                ),
            ),
        )

        val merged = BackupCodec.merge(local, incoming)
        val supermarktCfg = merged.listCategories.getValue(DEFAULT_LIST_ID)
        val baumarktCfg = merged.listCategories.getValue("l_baumarkt")

        // Supermarkt stays untouched by Baumarkt's categories
        assertEquals(listOf("c_bio"), supermarktCfg.customCategories.map { it.id })
        assertEquals(mapOf("hafermilch" to "Getränke"), supermarktCfg.learned)

        // Baumarkt merges both local & incoming custom categories and learned entries
        assertEquals(listOf("c_tools", "c_paint"), baumarktCfg.customCategories.map { it.id })
        assertEquals(mapOf("holzschrauben" to "c_tools", "wandfarbe" to "c_paint"), baumarktCfg.learned)
        assertEquals(listOf("c_tools", "c_paint"), baumarktCfg.order)
    }

    @Test
    fun mergePreservesDuplicateItemNamesInDifferentCategories() {
        val local = CartSmartBackup(
            version = 3,
            lists = listOf(ShoppingList(id = DEFAULT_LIST_ID, name = "Einkaufsliste", icon = "🛒")),
            items = listOf(
                ShoppingItem(
                    id = "1",
                    listId = DEFAULT_LIST_ID,
                    summary = "Wasser",
                    categoryId = "Getränke",
                    updatedAt = 100L,
                ),
            ),
        )
        val incoming = CartSmartBackup(
            version = 3,
            lists = listOf(ShoppingList(id = DEFAULT_LIST_ID, name = "Einkaufsliste", icon = "🛒")),
            items = listOf(
                ShoppingItem(
                    id = "2",
                    listId = DEFAULT_LIST_ID,
                    summary = "2x Wasser",
                    categoryId = "Getränke",
                    updatedAt = 200L,
                ),
                ShoppingItem(
                    id = "3",
                    listId = DEFAULT_LIST_ID,
                    summary = "Wasser",
                    categoryId = "Haushalt",
                    updatedAt = 150L,
                ),
            ),
        )

        val merged = BackupCodec.merge(local, incoming)
        assertEquals(2, merged.items.size)
        val drinksWater = merged.items.first { it.categoryId == "Getränke" }
        val householdWater = merged.items.first { it.categoryId == "Haushalt" }
        assertEquals("2x Wasser", drinksWater.summary)
        assertEquals("Wasser", householdWater.summary)
    }
}
