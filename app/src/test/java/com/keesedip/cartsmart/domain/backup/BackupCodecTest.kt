package com.keesedip.cartsmart.domain.backup

import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun roundTripsBackupJsonCleanly() {
        val original = CartSmartBackup(
            version = 1,
            exportedAt = 1_700_000_000_000L,
            items = listOf(
                ShoppingItem(
                    id = "1",
                    summary = "2 l Milch",
                    note = "Bio 3,5 %",
                    status = ItemStatus.NEEDS_ACTION,
                    inCart = true,
                    sortOrder = 0,
                    updatedAt = 100L,
                )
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
    fun mergesOfflineBackupsByNewestTimestamp() {
        val local = CartSmartBackup(
            items = listOf(
                ShoppingItem(id = "l1", summary = "1 l Milch", inCart = false, updatedAt = 100L),
                ShoppingItem(id = "l2", summary = "Brot", inCart = false, updatedAt = 200L),
            ),
            learned = mapOf("hafermilch" to "Getränke"),
            order = listOf("Obst/Gemüse"),
        )
        val incoming = CartSmartBackup(
            items = listOf(
                ShoppingItem(id = "r1", summary = "2 l Milch", inCart = true, updatedAt = 300L),
                ShoppingItem(id = "r2", summary = "Kaffee", inCart = false, updatedAt = 250L),
            ),
            learned = mapOf("tofu" to "Kühltheke"),
            order = listOf("Kühltheke"),
            customCategories = listOf(CustomCategory("c_asia", "Asia-Markt", "🍜", "#d9825b")),
        )

        val merged = BackupCodec.merge(local, incoming)
        assertEquals(3, merged.items.size)
        val milk = merged.items.first { it.summary.contains("Milch") }
        assertEquals("l1", milk.id)
        assertEquals("2 l Milch", milk.summary)
        assertTrue(milk.inCart)
        assertEquals(mapOf("hafermilch" to "Getränke", "tofu" to "Kühltheke"), merged.learned)
        assertEquals(listOf("Obst/Gemüse", "Kühltheke"), merged.order)
        assertEquals(1, merged.customCategories.size)
    }
}
