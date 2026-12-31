package com.keesedip.cartsmart.data.repository

import com.keesedip.cartsmart.data.local.CartSmartDao
import com.keesedip.cartsmart.data.local.CategoryEditEntity
import com.keesedip.cartsmart.data.local.CategoryOrderEntity
import com.keesedip.cartsmart.data.local.CustomCategoryEntity
import com.keesedip.cartsmart.data.local.LearnedCategoryEntity
import com.keesedip.cartsmart.data.local.ShoppingItemEntity
import com.keesedip.cartsmart.data.local.ShoppingListEntity
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.ItemStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CartSmartRepositoryTest {

    @Test
    fun allowsDuplicateItemsOnlyInDifferentCategories() = runBlocking {
        val dao = InMemoryCartSmartDao()
        val repo = CartSmartRepository(dao = dao, liveSync = null)
        repo.ensureDefaultListExists()

        // Add Wasser -> auto-resolves to Getränke
        val first = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser")
        assertTrue(first is AddItemOutcome.Added)
        assertEquals("Getränke", (first as AddItemOutcome.Added).categoryId)

        // Adding Wasser again in Getränke is rejected as AlreadyOpen
        val sameCat = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser")
        assertTrue(sameCat is AddItemOutcome.AlreadyOpen)
        assertEquals(1, dao.getItemsForList(DEFAULT_LIST_ID).size)

        // Adding Wasser in Haushalt succeeds and coexists with Getränke
        val diffCat = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt")
        assertTrue(diffCat is AddItemOutcome.Added)
        assertEquals("Haushalt", (diffCat as AddItemOutcome.Added).categoryId)

        val allItems = dao.getItemsForList(DEFAULT_LIST_ID)
        assertEquals(2, allItems.size)
        assertEquals(setOf("Getränke", "Haushalt"), allItems.map { it.categoryId }.toSet())

        // Adding Wasser again in Haushalt is rejected as AlreadyOpen
        val duplicateInHaushalt = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt")
        assertTrue(duplicateInHaushalt is AddItemOutcome.AlreadyOpen)
        assertEquals(2, dao.getItemsForList(DEFAULT_LIST_ID).size)
    }

    @Test
    fun editingItemIntoOccupiedCategoryIsBlockedAndMovingToFreeCategorySucceeds() = runBlocking {
        val dao = InMemoryCartSmartDao()
        val repo = CartSmartRepository(dao = dao, liveSync = null)
        repo.ensureDefaultListExists()

        val first = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser") as AddItemOutcome.Added
        val second = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt") as AddItemOutcome.Added

        // Trying to move Haushalt-Wasser into Getränke (where Wasser already exists) fails cleanly
        val blocked = repo.updateItem(
            itemId = second.itemId,
            newSummary = "Wasser",
            newNote = "",
            selectedCategoryId = "Getränke",
        )
        assertTrue(blocked is UpdateItemOutcome.DuplicateInSameCategory)
        assertEquals("Haushalt", dao.getItemById(second.itemId)?.categoryId)
        assertEquals("Getränke", dao.getItemById(first.itemId)?.categoryId)

        // Moving Haushalt-Wasser into Drogerie (free category) succeeds
        val moved = repo.updateItem(
            itemId = second.itemId,
            newSummary = "Wasser",
            newNote = "destilliert",
            selectedCategoryId = "Drogerie",
        )
        assertTrue(moved is UpdateItemOutcome.Updated)
        assertEquals("Drogerie", dao.getItemById(second.itemId)?.categoryId)
        assertEquals("destilliert", dao.getItemById(second.itemId)?.note)
    }

    @Test
    fun checkoutAndReactivationStayScopedToCategory() = runBlocking {
        val dao = InMemoryCartSmartDao()
        val repo = CartSmartRepository(dao = dao, liveSync = null)
        repo.ensureDefaultListExists()

        val drinks = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser") as AddItemOutcome.Added
        val household = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt") as AddItemOutcome.Added

        // Check off and complete ONLY the Haushalt item
        repo.toggleCart(household.itemId)
        val completedIds = repo.checkoutInCart(DEFAULT_LIST_ID)
        assertEquals(listOf(household.itemId), completedIds)
        assertEquals(ItemStatus.COMPLETED.name, dao.getItemById(household.itemId)?.status)
        assertEquals(ItemStatus.NEEDS_ACTION.name, dao.getItemById(drinks.itemId)?.status)

        // Re-adding Wasser in Haushalt reactivates the completed Haushalt item without touching Getränke
        val reactivated = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt")
        assertTrue(reactivated is AddItemOutcome.Reactivated)
        assertEquals(household.itemId, (reactivated as AddItemOutcome.Reactivated).itemId)
        assertEquals(ItemStatus.NEEDS_ACTION.name, dao.getItemById(household.itemId)?.status)
        assertEquals("Haushalt", dao.getItemById(household.itemId)?.categoryId)
    }

    @Test
    fun flatListStillPreventsDuplicateNames() = runBlocking {
        val dao = InMemoryCartSmartDao()
        val repo = CartSmartRepository(dao = dao, liveSync = null)
        val flatListId = repo.createList("Flach", "📋", categorizationEnabled = false)!!

        val first = repo.addOrUpdateItem(flatListId, "Wasser")
        assertTrue(first is AddItemOutcome.Added)
        assertNull((first as AddItemOutcome.Added).categoryId)

        val second = repo.addOrUpdateItem(flatListId, "Wasser", overrideCategory = "Haushalt")
        assertTrue(second is AddItemOutcome.AlreadyOpen)
        assertEquals(1, dao.getItemsForList(flatListId).size)
    }

    @Test
    fun removingCategoryClearsExplicitCategoryIdOnAffectedItems() = runBlocking {
        val dao = InMemoryCartSmartDao()
        val repo = CartSmartRepository(dao = dao, liveSync = null)
        repo.ensureDefaultListExists()

        val added = repo.addOrUpdateItem(DEFAULT_LIST_ID, "Wasser", overrideCategory = "Haushalt") as AddItemOutcome.Added
        assertEquals("Haushalt", dao.getItemById(added.itemId)?.categoryId)

        repo.removeCategory(DEFAULT_LIST_ID, "Haushalt")
        assertNull(dao.getItemById(added.itemId)?.categoryId)
    }

    private class InMemoryCartSmartDao : CartSmartDao {
        private val lists = LinkedHashMap<String, ShoppingListEntity>()
        private val items = LinkedHashMap<String, ShoppingItemEntity>()
        private val customs = LinkedHashMap<Pair<String, String>, CustomCategoryEntity>()
        private val edits = LinkedHashMap<Pair<String, String>, CategoryEditEntity>()
        private val learned = LinkedHashMap<Pair<String, String>, LearnedCategoryEntity>()
        private val order = mutableListOf<CategoryOrderEntity>()

        override fun observeLists(): Flow<List<ShoppingListEntity>> = MutableStateFlow(lists.values.toList())
        override suspend fun getAllLists(): List<ShoppingListEntity> = lists.values.sortedWith(compareBy({ it.sortOrder }, { it.createdAt }))
        override suspend fun getMaxListSortOrder(): Int = lists.values.maxOfOrNull { it.sortOrder } ?: -1
        override suspend fun upsertList(list: ShoppingListEntity) { lists[list.id] = list }
        override suspend fun upsertLists(lists: List<ShoppingListEntity>) { lists.forEach { this.lists[it.id] = it } }
        override suspend fun deleteList(listId: String) { lists.remove(listId) }
        override suspend fun clearAllLists() { lists.clear() }

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = MutableStateFlow(items.values.toList())
        override suspend fun getAllItems(): List<ShoppingItemEntity> = items.values.sortedWith(compareBy({ it.sortOrder }, { it.updatedAt }))
        override suspend fun getItemsForList(listId: String): List<ShoppingItemEntity> =
            items.values.filter { it.listId == listId }.sortedWith(compareBy({ it.sortOrder }, { it.updatedAt }))
        override suspend fun getItemById(id: String): ShoppingItemEntity? = items[id]
        override suspend fun getMaxSortOrderForList(listId: String): Int =
            items.values.filter { it.listId == listId }.maxOfOrNull { it.sortOrder } ?: -1
        override suspend fun upsertItem(item: ShoppingItemEntity) { items[item.id] = item }
        override suspend fun upsertItems(items: List<ShoppingItemEntity>) { items.forEach { this.items[it.id] = it } }
        override suspend fun deleteItem(id: String) { items.remove(id) }
        override suspend fun deleteItemsByList(listId: String) { items.entries.removeIf { it.value.listId == listId } }
        override suspend fun clearCompletedHistoryForList(listId: String) {
            items.entries.removeIf { it.value.listId == listId && it.value.status == ItemStatus.COMPLETED.name }
        }
        override suspend fun clearAllItems() { items.clear() }

        override fun observeCustomCategories(): Flow<List<CustomCategoryEntity>> = MutableStateFlow(customs.values.toList())
        override suspend fun getAllCustomCategories(): List<CustomCategoryEntity> = customs.values.toList()
        override suspend fun getCustomCategoriesForList(listId: String): List<CustomCategoryEntity> =
            customs.values.filter { it.listId == listId }
        override suspend fun upsertCustomCategory(category: CustomCategoryEntity) { customs[category.listId to category.id] = category }
        override suspend fun upsertCustomCategories(categories: List<CustomCategoryEntity>) {
            categories.forEach { customs[it.listId to it.id] = it }
        }
        override suspend fun deleteCustomCategory(listId: String, id: String) { customs.remove(listId to id) }
        override suspend fun deleteCustomCategoriesByList(listId: String) { customs.entries.removeIf { it.key.first == listId } }
        override suspend fun clearCustomCategories() { customs.clear() }

        override fun observeCategoryEdits(): Flow<List<CategoryEditEntity>> = MutableStateFlow(edits.values.toList())
        override suspend fun getAllCategoryEdits(): List<CategoryEditEntity> = edits.values.toList()
        override suspend fun getCategoryEditsForList(listId: String): List<CategoryEditEntity> =
            edits.values.filter { it.listId == listId }
        override suspend fun getCategoryEdit(listId: String, categoryId: String): CategoryEditEntity? = edits[listId to categoryId]
        override suspend fun upsertCategoryEdit(edit: CategoryEditEntity) { edits[edit.listId to edit.categoryId] = edit }
        override suspend fun upsertCategoryEdits(edits: List<CategoryEditEntity>) {
            edits.forEach { this.edits[it.listId to it.categoryId] = it }
        }
        override suspend fun deleteCategoryEdit(listId: String, categoryId: String) { edits.remove(listId to categoryId) }
        override suspend fun deleteCategoryEditsByList(listId: String) { edits.entries.removeIf { it.key.first == listId } }
        override suspend fun clearCategoryEdits() { edits.clear() }

        override fun observeLearnedCategories(): Flow<List<LearnedCategoryEntity>> = MutableStateFlow(learned.values.toList())
        override suspend fun getAllLearnedCategories(): List<LearnedCategoryEntity> = learned.values.toList()
        override suspend fun getLearnedCategoriesForList(listId: String): List<LearnedCategoryEntity> =
            learned.values.filter { it.listId == listId }
        override suspend fun upsertLearned(entry: LearnedCategoryEntity) { learned[entry.listId to entry.itemKey] = entry }
        override suspend fun upsertLearnedAll(entries: List<LearnedCategoryEntity>) {
            entries.forEach { learned[it.listId to it.itemKey] = it }
        }
        override suspend fun deleteLearned(listId: String, key: String) { learned.remove(listId to key) }
        override suspend fun deleteLearnedByCategory(listId: String, categoryId: String) {
            learned.entries.removeIf { it.key.first == listId && it.value.categoryId == categoryId }
        }
        override suspend fun clearLearnedForList(listId: String) { learned.entries.removeIf { it.key.first == listId } }
        override suspend fun clearLearned() { learned.clear() }

        override fun observeCategoryOrder(): Flow<List<CategoryOrderEntity>> = MutableStateFlow(order.toList())
        override suspend fun getAllCategoryOrder(): List<CategoryOrderEntity> = order.sortedWith(compareBy({ it.listId }, { it.position }))
        override suspend fun getCategoryOrderForList(listId: String): List<CategoryOrderEntity> =
            order.filter { it.listId == listId }.sortedBy { it.position }
        override suspend fun insertCategoryOrder(order: List<CategoryOrderEntity>) {
            order.forEach { entry ->
                this.order.removeIf { it.listId == entry.listId && it.categoryId == entry.categoryId }
                this.order.add(entry)
            }
        }
        override suspend fun deleteCategoryFromOrder(listId: String, categoryId: String) {
            order.removeIf { it.listId == listId && it.categoryId == categoryId }
        }
        override suspend fun clearCategoryOrderForList(listId: String) { order.removeIf { it.listId == listId } }
        override suspend fun clearCategoryOrder() { order.clear() }
    }
}
