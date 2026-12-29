package com.keesedip.cartsmart.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CartSmartDao {

    // Lists
    @Query("SELECT * FROM shopping_lists ORDER BY sortOrder ASC, createdAt ASC")
    fun observeLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllLists(): List<ShoppingListEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM shopping_lists")
    suspend fun getMaxListSortOrder(): Int

    @Upsert
    suspend fun upsertList(list: ShoppingListEntity)

    @Upsert
    suspend fun upsertLists(lists: List<ShoppingListEntity>)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteList(listId: String)

    @Query("DELETE FROM shopping_lists")
    suspend fun clearAllLists()

    // Items
    @Query("SELECT * FROM shopping_items ORDER BY sortOrder ASC, updatedAt ASC")
    fun observeItems(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items ORDER BY sortOrder ASC, updatedAt ASC")
    suspend fun getAllItems(): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY sortOrder ASC, updatedAt ASC")
    suspend fun getItemsForList(listId: String): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): ShoppingItemEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM shopping_items WHERE listId = :listId")
    suspend fun getMaxSortOrderForList(listId: String): Int

    @Upsert
    suspend fun upsertItem(item: ShoppingItemEntity)

    @Upsert
    suspend fun upsertItems(items: List<ShoppingItemEntity>)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteItem(id: String)

    @Query("DELETE FROM shopping_items WHERE listId = :listId")
    suspend fun deleteItemsByList(listId: String)

    @Query("DELETE FROM shopping_items WHERE listId = :listId AND status = 'COMPLETED'")
    suspend fun clearCompletedHistoryForList(listId: String)

    @Query("DELETE FROM shopping_items")
    suspend fun clearAllItems()

    // Custom categories
    @Query("SELECT * FROM custom_categories")
    fun observeCustomCategories(): Flow<List<CustomCategoryEntity>>

    @Query("SELECT * FROM custom_categories")
    suspend fun getAllCustomCategories(): List<CustomCategoryEntity>

    @Upsert
    suspend fun upsertCustomCategory(category: CustomCategoryEntity)

    @Upsert
    suspend fun upsertCustomCategories(categories: List<CustomCategoryEntity>)

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCustomCategory(id: String)

    @Query("DELETE FROM custom_categories")
    suspend fun clearCustomCategories()

    // Built-in category edits
    @Query("SELECT * FROM category_edits")
    fun observeCategoryEdits(): Flow<List<CategoryEditEntity>>

    @Query("SELECT * FROM category_edits")
    suspend fun getAllCategoryEdits(): List<CategoryEditEntity>

    @Query("SELECT * FROM category_edits WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getCategoryEdit(categoryId: String): CategoryEditEntity?

    @Upsert
    suspend fun upsertCategoryEdit(edit: CategoryEditEntity)

    @Upsert
    suspend fun upsertCategoryEdits(edits: List<CategoryEditEntity>)

    @Query("DELETE FROM category_edits WHERE categoryId = :categoryId")
    suspend fun deleteCategoryEdit(categoryId: String)

    @Query("DELETE FROM category_edits")
    suspend fun clearCategoryEdits()

    // Learned mappings
    @Query("SELECT * FROM learned_categories")
    fun observeLearnedCategories(): Flow<List<LearnedCategoryEntity>>

    @Query("SELECT * FROM learned_categories")
    suspend fun getAllLearnedCategories(): List<LearnedCategoryEntity>

    @Upsert
    suspend fun upsertLearned(entry: LearnedCategoryEntity)

    @Upsert
    suspend fun upsertLearnedAll(entries: List<LearnedCategoryEntity>)

    @Query("DELETE FROM learned_categories WHERE itemKey = :key")
    suspend fun deleteLearned(key: String)

    @Query("DELETE FROM learned_categories WHERE categoryId = :categoryId")
    suspend fun deleteLearnedByCategory(categoryId: String)

    @Query("DELETE FROM learned_categories")
    suspend fun clearLearned()

    // Category order
    @Query("SELECT * FROM category_order ORDER BY position ASC")
    fun observeCategoryOrder(): Flow<List<CategoryOrderEntity>>

    @Query("SELECT * FROM category_order ORDER BY position ASC")
    suspend fun getAllCategoryOrder(): List<CategoryOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategoryOrder(order: List<CategoryOrderEntity>)

    @Query("DELETE FROM category_order WHERE categoryId = :categoryId")
    suspend fun deleteCategoryFromOrder(categoryId: String)

    @Query("DELETE FROM category_order")
    suspend fun clearCategoryOrder()

    @Transaction
    suspend fun deleteListWithItems(listId: String) {
        deleteItemsByList(listId)
        deleteList(listId)
    }

    @Transaction
    suspend fun replaceCategoryOrder(order: List<String>) {
        clearCategoryOrder()
        insertCategoryOrder(order.distinct().mapIndexed { idx, id -> CategoryOrderEntity(id, idx) })
    }

    @Transaction
    suspend fun replaceAllData(
        lists: List<ShoppingListEntity>,
        items: List<ShoppingItemEntity>,
        customCategories: List<CustomCategoryEntity>,
        categoryEdits: List<CategoryEditEntity>,
        learned: List<LearnedCategoryEntity>,
        order: List<String>,
    ) {
        clearAllItems()
        clearAllLists()
        clearCustomCategories()
        clearCategoryEdits()
        clearLearned()
        clearCategoryOrder()

        if (lists.isNotEmpty()) upsertLists(lists)
        if (items.isNotEmpty()) upsertItems(items)
        if (customCategories.isNotEmpty()) upsertCustomCategories(customCategories)
        if (categoryEdits.isNotEmpty()) upsertCategoryEdits(categoryEdits)
        if (learned.isNotEmpty()) upsertLearnedAll(learned)
        if (order.isNotEmpty()) {
            insertCategoryOrder(order.distinct().mapIndexed { idx, id -> CategoryOrderEntity(id, idx) })
        }
    }
}
