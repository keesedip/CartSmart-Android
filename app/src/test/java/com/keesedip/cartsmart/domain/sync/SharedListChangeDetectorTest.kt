package com.keesedip.cartsmart.domain.sync

import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import com.keesedip.cartsmart.domain.model.ShoppingItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedListChangeDetectorTest {

    @Test
    fun detectsExternalAddedAndReactivatedItemsAndIgnoresOwnWrites() {
        val localCompleted = ShoppingItem(
            id = "old-1",
            summary = "Brot",
            status = ItemStatus.COMPLETED,
            inCart = false,
            sortOrder = 0,
            updatedAt = 100L,
        )
        val localById = mapOf(localCompleted.id to localCompleted)

        val remoteNew = ShoppingItem(id = "new-1", summary = "2 l Milch", status = ItemStatus.NEEDS_ACTION, updatedAt = 200L)
        val remoteReactivated = localCompleted.copy(status = ItemStatus.NEEDS_ACTION, updatedAt = 210L)
        val ownNew = ShoppingItem(id = "own-1", summary = "Eier", status = ItemStatus.NEEDS_ACTION, updatedAt = 220L)

        val events = SharedListChangeDetector.detectItemChanges(
            localById = localById,
            remoteApplied = listOf(
                remoteNew to "uid-partner",
                remoteReactivated to "uid-partner",
                ownNew to "uid-me",
            ),
            localUid = "uid-me",
        )

        assertEquals(1, events.size)
        val added = events.first() as SharedListChangeEvent.ItemsAdded
        assertEquals(listOf("2 l Milch", "Brot"), added.summaries)

        val formatted = SharedListChangeDetector.formatNotification("Einkaufsliste", "🛒", added)
        assertEquals("🛒 Einkaufsliste", formatted.title)
        assertEquals("2 neue Artikel: 2 l Milch, Brot", formatted.body)
    }

    @Test
    fun detectsExternalCheckoutCompletionWithoutTriggeringOnInCartToggleAlone() {
        val milk = ShoppingItem(id = "1", summary = "Milch", status = ItemStatus.NEEDS_ACTION, inCart = false, sortOrder = 0)
        val bread = ShoppingItem(id = "2", summary = "Brot", status = ItemStatus.NEEDS_ACTION, inCart = true, sortOrder = 1)
        val localById = mapOf(milk.id to milk, bread.id to bread)

        // Just toggling inCart (not yet checked out) does NOT trigger checkout or order notification
        val inCartOnly = SharedListChangeDetector.detectItemChanges(
            localById = localById,
            remoteApplied = listOf(milk.copy(inCart = true) to "uid-partner"),
            localUid = "uid-me",
        )
        assertTrue(inCartOnly.isEmpty())

        // Completing checkout (NEEDS_ACTION -> COMPLETED) triggers CheckoutCompleted notification
        val checkoutEvents = SharedListChangeDetector.detectItemChanges(
            localById = localById,
            remoteApplied = listOf(
                milk.copy(status = ItemStatus.COMPLETED, inCart = false) to "uid-partner",
                bread.copy(status = ItemStatus.COMPLETED, inCart = false) to "uid-partner",
            ),
            localUid = "uid-me",
        )
        assertEquals(1, checkoutEvents.size)
        val completed = checkoutEvents.first() as SharedListChangeEvent.CheckoutCompleted
        assertEquals(listOf("Milch", "Brot"), completed.summaries)

        val formatted = SharedListChangeDetector.formatNotification("Wocheneinkauf", "🛒", completed)
        assertEquals("Einkauf abgeschlossen: 2 Artikel abgehakt (Milch, Brot)", formatted.body)
    }

    @Test
    fun detectsExternalItemOrderChange() {
        val a = ShoppingItem(id = "1", summary = "Äpfel", sortOrder = 0)
        val b = ShoppingItem(id = "2", summary = "Bananen", sortOrder = 1)
        val localById = mapOf(a.id to a, b.id to b)

        val events = SharedListChangeDetector.detectItemChanges(
            localById = localById,
            remoteApplied = listOf(
                a.copy(sortOrder = 1) to "uid-partner",
                b.copy(sortOrder = 0) to "uid-partner",
            ),
            localUid = "uid-me",
        )
        assertEquals(listOf(SharedListChangeEvent.ItemOrderChanged), events)

        val formatted = SharedListChangeDetector.formatNotification("Einkaufsliste", "🛒", events.first())
        assertEquals("Artikel-Reihenfolge wurde geändert", formatted.body)
    }

    @Test
    fun distinguishesCategoryStructureChangesFromStoreRouteOrderChanges() {
        val baseConfig = ListCategoryConfig(
            customCategories = listOf(CustomCategory("c_bio", "Bioladen", "🌱", "#1fa368")),
            order = listOf("Obst/Gemüse", "Kühltheke", "c_bio"),
        )

        // Identical config -> null
        assertNull(
            SharedListChangeDetector.detectCategoryChange(
                localCategorizationEnabled = true,
                localUseDefaultCategories = true,
                localConfig = baseConfig,
                remoteCategorizationEnabled = true,
                remoteUseDefaultCategories = true,
                remoteConfig = baseConfig,
            )
        )

        // Order-only change -> CategoriesChanged(orderOnly = true)
        val orderOnly = SharedListChangeDetector.detectCategoryChange(
            localCategorizationEnabled = true,
            localUseDefaultCategories = true,
            localConfig = baseConfig,
            remoteCategorizationEnabled = true,
            remoteUseDefaultCategories = true,
            remoteConfig = baseConfig.copy(order = listOf("c_bio", "Obst/Gemüse", "Kühltheke")),
        )
        assertNotNull(orderOnly)
        assertEquals(true, orderOnly!!.orderOnly)
        assertEquals(
            "Kategorien-Reihenfolge (Ladenweg) wurde geändert",
            SharedListChangeDetector.formatNotification("Rewe", "🛒", orderOnly).body,
        )

        // Custom category added -> CategoriesChanged(orderOnly = false)
        val addedCategory = SharedListChangeDetector.detectCategoryChange(
            localCategorizationEnabled = true,
            localUseDefaultCategories = true,
            localConfig = baseConfig,
            remoteCategorizationEnabled = true,
            remoteUseDefaultCategories = true,
            remoteConfig = baseConfig.copy(
                customCategories = baseConfig.customCategories + CustomCategory("c_wein", "Wein", "🍷", "#8e44ad")
            ),
        )
        assertNotNull(addedCategory)
        assertEquals(false, addedCategory!!.orderOnly)
        assertEquals(
            "Kategorien wurden geändert",
            SharedListChangeDetector.formatNotification("Rewe", "🛒", addedCategory).body,
        )
    }

    @Test
    fun formatsManyItemsWithCompactSummaryAndExpandedBody() {
        val added = SharedListChangeEvent.ItemsAdded(listOf("Milch", "Brot", "Butter", "Eier", "Käse"))
        val formatted = SharedListChangeDetector.formatNotification("Einkaufsliste", "🛒", added)
        assertEquals("5 neue Artikel: Milch, Brot, Butter +2 weitere", formatted.body)
        assertEquals("Neu hinzugefügt (5): Milch, Brot, Butter, Eier, Käse", formatted.expandedBody)

        val completed = SharedListChangeEvent.CheckoutCompleted(listOf("Milch", "Brot", "Butter", "Eier"))
        val completedFmt = SharedListChangeDetector.formatNotification("Einkaufsliste", "🛒", completed)
        assertEquals("Einkauf abgeschlossen: 4 Artikel abgehakt", completedFmt.body)
        assertEquals("Einkauf abgeschlossen (4 Artikel): Milch, Brot, Butter, Eier", completedFmt.expandedBody)
    }
}
