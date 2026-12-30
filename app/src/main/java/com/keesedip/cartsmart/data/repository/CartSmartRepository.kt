package com.keesedip.cartsmart.data.repository

import com.keesedip.cartsmart.data.local.CartSmartDao
import com.keesedip.cartsmart.data.local.CategoryEditEntity
import com.keesedip.cartsmart.data.local.CustomCategoryEntity
import com.keesedip.cartsmart.data.local.LearnedCategoryEntity
import com.keesedip.cartsmart.data.local.ShoppingItemEntity
import com.keesedip.cartsmart.data.local.ShoppingListEntity
import com.keesedip.cartsmart.data.sync.FirebaseLiveSyncManager
import com.keesedip.cartsmart.data.sync.JoinRoomResult
import com.keesedip.cartsmart.data.sync.RoomSyncStatus
import com.keesedip.cartsmart.data.sync.ShareRoomResult
import com.keesedip.cartsmart.domain.backup.BackupCodec
import com.keesedip.cartsmart.domain.classifier.DefaultCategories
import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_NAME
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ImportSummary
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList
import com.keesedip.cartsmart.domain.sync.LiveSyncInvite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.util.UUID

data class CartSmartSnapshot(
    val lists: List<ShoppingList>,
    val items: List<ShoppingItem>,
    val customCategories: List<CustomCategory>,
    val categoryEdits: Map<String, CategoryEdit>,
    val learned: Map<String, String>,
    val savedOrder: List<String>,
)

sealed interface AddItemOutcome {
    data class Added(val itemId: String) : AddItemOutcome
    data class Reactivated(val itemId: String) : AddItemOutcome
    data class UpdatedExisting(val itemId: String, val summary: String) : AddItemOutcome
    data class AlreadyOpen(val itemId: String, val summary: String) : AddItemOutcome
}

class CartSmartRepository(
    private val dao: CartSmartDao,
    private val liveSync: FirebaseLiveSyncManager? = null,
) {
    private val emptyStatuses = MutableStateFlow<Map<String, RoomSyncStatus>>(emptyMap())
    val roomStatuses: StateFlow<Map<String, RoomSyncStatus>>
        get() = liveSync?.roomStatuses ?: emptyStatuses

    private val coreFlows = combine(
        dao.observeLists(),
        dao.observeItems(),
        dao.observeCustomCategories(),
        dao.observeCategoryEdits(),
        dao.observeLearnedCategories(),
    ) { lists, items, customs, edits, learned ->
        CoreData(
            lists = lists.map { it.toDomain() },
            items = items.map { it.toDomain() },
            customCategories = customs.map { it.toDomain() },
            categoryEdits = edits.associate { it.categoryId to it.toDomain() },
            learned = learned.associate { it.itemKey to it.categoryId },
        )
    }

    val snapshot: Flow<CartSmartSnapshot> = combine(
        coreFlows,
        dao.observeCategoryOrder(),
    ) { core, order ->
        val safeLists = core.lists.ifEmpty {
            listOf(
                ShoppingList(
                    id = DEFAULT_LIST_ID,
                    name = DEFAULT_LIST_NAME,
                    icon = DEFAULT_LIST_ICON,
                    sortOrder = 0,
                )
            )
        }
        CartSmartSnapshot(
            lists = safeLists,
            items = core.items,
            customCategories = core.customCategories,
            categoryEdits = core.categoryEdits,
            learned = core.learned,
            savedOrder = order.map { it.categoryId },
        )
    }

    private data class CoreData(
        val lists: List<ShoppingList>,
        val items: List<ShoppingItem>,
        val customCategories: List<CustomCategory>,
        val categoryEdits: Map<String, CategoryEdit>,
        val learned: Map<String, String>,
    )

    private suspend fun roomIdForList(listId: String): String? =
        dao.getAllLists().firstOrNull { it.id == listId }?.syncRoomId?.takeIf { it.isNotBlank() }

    fun currentSyncUid(): String? = liveSync?.currentUidOrNull()

    suspend fun shareList(listId: String): ShareRoomResult {
        ensureDefaultListExists()
        val sync = liveSync ?: throw IllegalStateException("Live-Sync ist nicht initialisiert.")
        val list = dao.getAllLists().firstOrNull { it.id == listId }?.toDomain()
            ?: throw IllegalStateException("Liste nicht gefunden.")
        return sync.shareList(list)
    }

    suspend fun joinSharedList(invite: LiveSyncInvite): JoinRoomResult {
        ensureDefaultListExists()
        val sync = liveSync ?: throw IllegalStateException("Live-Sync ist nicht initialisiert.")
        return sync.joinRoom(invite)
    }

    suspend fun stopOrLeaveSync(listId: String, deleteRoomIfOwner: Boolean) {
        val sync = liveSync ?: return
        val list = dao.getAllLists().firstOrNull { it.id == listId }?.toDomain() ?: return
        sync.stopOrLeaveSync(list, deleteRoomIfOwner)
    }

    suspend fun ensureDefaultListExists() {
        if (dao.getAllLists().isEmpty()) {
            dao.upsertList(
                ShoppingListEntity(
                    id = DEFAULT_LIST_ID,
                    name = DEFAULT_LIST_NAME,
                    icon = DEFAULT_LIST_ICON,
                    sortOrder = 0,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun createList(
        name: String,
        icon: String,
        categorizationEnabled: Boolean = true,
    ): String? {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return null
        ensureDefaultListExists()
        val cleanIcon = icon.trim().take(8).ifEmpty { DEFAULT_LIST_ICON }
        val newId = "l_${System.currentTimeMillis().toString(36)}"
        val nextSort = dao.getMaxListSortOrder() + 1
        dao.upsertList(
            ShoppingListEntity(
                id = newId,
                name = cleanName,
                icon = cleanIcon,
                sortOrder = nextSort,
                createdAt = System.currentTimeMillis(),
                categorizationEnabled = categorizationEnabled,
            )
        )
        return newId
    }

    suspend fun updateList(
        listId: String,
        name: String,
        icon: String,
        categorizationEnabled: Boolean? = null,
    ) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val existing = dao.getAllLists().firstOrNull { it.id == listId }
            ?: ShoppingListEntity(
                id = listId,
                name = cleanName,
                icon = DEFAULT_LIST_ICON,
                sortOrder = 0,
                createdAt = System.currentTimeMillis(),
            )
        val cleanIcon = icon.trim().take(8).ifEmpty { DEFAULT_LIST_ICON }
        val updated = existing.copy(
            name = cleanName,
            icon = cleanIcon,
            categorizationEnabled = categorizationEnabled ?: existing.categorizationEnabled,
        )
        dao.upsertList(updated)
        if (!updated.syncRoomId.isNullOrBlank()) {
            liveSync?.pushListMetadataAsync(updated.toDomain())
        }
    }

    suspend fun setListCategorizationEnabled(listId: String, enabled: Boolean) {
        ensureDefaultListExists()
        val existing = dao.getAllLists().firstOrNull { it.id == listId } ?: return
        if (existing.categorizationEnabled != enabled) {
            dao.upsertList(existing.copy(categorizationEnabled = enabled))
        }
    }

    suspend fun deleteList(listId: String): String? {
        val all = dao.getAllLists()
        if (all.size <= 1) return null
        val target = all.firstOrNull { it.id == listId }
        if (target != null && !target.syncRoomId.isNullOrBlank()) {
            liveSync?.stopOrLeaveSync(target.toDomain(), deleteRoomIfOwner = false)
        }
        dao.deleteListWithItems(listId)
        return all.firstOrNull { it.id != listId }?.id ?: DEFAULT_LIST_ID
    }

    suspend fun addOrUpdateItem(
        listId: String,
        rawText: String,
        overrideCategory: String? = null,
    ): AddItemOutcome? {
        val text = rawText.trim()
        if (text.isEmpty()) return null
        ensureDefaultListExists()

        val key = ItemClassifier.normalizeKey(text)
        val now = System.currentTimeMillis()
        val roomId = roomIdForList(listId)

        if (!overrideCategory.isNullOrBlank() && key.isNotEmpty()) {
            dao.upsertLearned(LearnedCategoryEntity(key, overrideCategory.trim()))
        }

        val listItems = dao.getItemsForList(listId).map { it.toDomain() }

        val existingOpen = listItems.firstOrNull {
            it.status == ItemStatus.NEEDS_ACTION && ItemClassifier.normalizeKey(it.summary) == key
        }
        if (existingOpen != null) {
            if (existingOpen.summary != text) {
                val parsedNew = ItemClassifier.parseQuantity(text)
                if (parsedNew.quantity.isNotEmpty() || !existingOpen.summary.equals(text, ignoreCase = true)) {
                    val updated = existingOpen.copy(summary = text, updatedAt = now)
                    dao.upsertItem(ShoppingItemEntity.fromDomain(updated))
                    roomId?.let { liveSync?.pushItemUpsertAsync(it, updated) }
                    return AddItemOutcome.UpdatedExisting(existingOpen.id, text)
                }
            }
            return AddItemOutcome.AlreadyOpen(existingOpen.id, existingOpen.summary)
        }

        val existingCompleted = listItems.firstOrNull {
            it.status == ItemStatus.COMPLETED && ItemClassifier.normalizeKey(it.summary) == key
        }
        if (existingCompleted != null) {
            val nextSort = dao.getMaxSortOrderForList(listId) + 1
            val reactivated = existingCompleted.copy(
                summary = text,
                status = ItemStatus.NEEDS_ACTION,
                inCart = false,
                sortOrder = nextSort,
                updatedAt = now,
            )
            dao.upsertItem(ShoppingItemEntity.fromDomain(reactivated))
            roomId?.let { liveSync?.pushItemUpsertAsync(it, reactivated) }
            return AddItemOutcome.Reactivated(existingCompleted.id)
        }

        val newId = UUID.randomUUID().toString()
        val nextSort = dao.getMaxSortOrderForList(listId) + 1
        val created = ShoppingItemEntity(
            id = newId,
            listId = listId,
            summary = text,
            note = "",
            status = ItemStatus.NEEDS_ACTION.name,
            inCart = false,
            sortOrder = nextSort,
            updatedAt = now,
        )
        dao.upsertItem(created)
        roomId?.let { liveSync?.pushItemUpsertAsync(it, created.toDomain()) }
        return AddItemOutcome.Added(newId)
    }

    suspend fun toggleCart(itemId: String) {
        val entity = dao.getItemById(itemId) ?: return
        val updated = entity.copy(inCart = !entity.inCart, updatedAt = System.currentTimeMillis())
        dao.upsertItem(updated)
        roomIdForList(updated.listId)?.let { liveSync?.pushItemUpsertAsync(it, updated.toDomain()) }
    }

    suspend fun checkoutInCart(listId: String): List<String> {
        val now = System.currentTimeMillis()
        val targets = dao.getItemsForList(listId).filter {
            it.status == ItemStatus.NEEDS_ACTION.name && it.inCart
        }
        if (targets.isEmpty()) return emptyList()
        val updated = targets.map {
            it.copy(
                status = ItemStatus.COMPLETED.name,
                inCart = false,
                updatedAt = now,
            )
        }
        dao.upsertItems(updated)
        roomIdForList(listId)?.let { roomId ->
            liveSync?.pushItemsUpsertAsync(roomId, updated.map { it.toDomain() })
        }
        return targets.map { it.id }
    }

    suspend fun undoCheckout(itemIds: List<String>) {
        val now = System.currentTimeMillis()
        val targets = dao.getAllItems().filter { it.id in itemIds }
        if (targets.isEmpty()) return
        val updated = targets.map {
            it.copy(
                status = ItemStatus.NEEDS_ACTION.name,
                inCart = true,
                updatedAt = now,
            )
        }
        dao.upsertItems(updated)
        updated.groupBy { it.listId }.forEach { (listId, listItems) ->
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemsUpsertAsync(roomId, listItems.map { it.toDomain() })
            }
        }
    }

    suspend fun clearCart(listId: String) {
        val now = System.currentTimeMillis()
        val targets = dao.getItemsForList(listId).filter {
            it.status == ItemStatus.NEEDS_ACTION.name && it.inCart
        }
        if (targets.isEmpty()) return
        val updated = targets.map { it.copy(inCart = false, updatedAt = now) }
        dao.upsertItems(updated)
        roomIdForList(listId)?.let { roomId ->
            liveSync?.pushItemsUpsertAsync(roomId, updated.map { it.toDomain() })
        }
    }

    suspend fun clearHistoryForList(listId: String) {
        val completedIds = dao.getItemsForList(listId)
            .filter { it.status == ItemStatus.COMPLETED.name }
            .map { it.id }
        dao.clearCompletedHistoryForList(listId)
        if (completedIds.isNotEmpty()) {
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemsDeleteAsync(roomId, completedIds)
            }
        }
    }

    suspend fun updateItem(
        itemId: String,
        newSummary: String,
        newNote: String,
        selectedCategoryId: String,
        targetListId: String? = null,
        resetLearned: Boolean = false,
    ) {
        val entity = dao.getItemById(itemId) ?: return
        val cleanName = newSummary.trim()
        if (cleanName.isEmpty()) return

        val oldKey = ItemClassifier.normalizeKey(entity.summary)
        val newKey = ItemClassifier.normalizeKey(cleanName)
        val autoCat = ItemClassifier.guessCategory(newKey)

        if (resetLearned) {
            if (oldKey.isNotEmpty()) dao.deleteLearned(oldKey)
            if (newKey.isNotEmpty()) dao.deleteLearned(newKey)
        } else {
            val existingLearned = dao.getAllLearnedCategories().associate { it.itemKey to it.categoryId }
            val hadLearned = existingLearned.containsKey(newKey) || existingLearned.containsKey(oldKey)
            if (selectedCategoryId != autoCat || hadLearned) {
                if (oldKey.isNotEmpty() && oldKey != newKey) {
                    dao.deleteLearned(oldKey)
                }
                if (newKey.isNotEmpty()) {
                    dao.upsertLearned(LearnedCategoryEntity(newKey, selectedCategoryId))
                }
            }
        }

        val oldListId = entity.listId
        val nextListId = targetListId?.takeIf { it.isNotBlank() } ?: oldListId
        val nextSortOrder = if (nextListId != oldListId) {
            dao.getMaxSortOrderForList(nextListId) + 1
        } else {
            entity.sortOrder
        }

        val updated = entity.copy(
            listId = nextListId,
            summary = cleanName,
            note = newNote.trim(),
            sortOrder = nextSortOrder,
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertItem(updated)

        if (nextListId != oldListId) {
            roomIdForList(oldListId)?.let { oldRoomId ->
                liveSync?.pushItemDeleteAsync(oldRoomId, itemId)
            }
        }
        roomIdForList(nextListId)?.let { newRoomId ->
            liveSync?.pushItemUpsertAsync(newRoomId, updated.toDomain())
        }
    }

    suspend fun removeLearnedKey(itemKey: String) {
        dao.deleteLearned(itemKey)
    }

    suspend fun clearAllLearned() {
        dao.clearLearned()
    }

    suspend fun deleteItem(itemId: String) {
        val existing = dao.getItemById(itemId)
        dao.deleteItem(itemId)
        if (existing != null) {
            roomIdForList(existing.listId)?.let { roomId ->
                liveSync?.pushItemDeleteAsync(roomId, itemId)
            }
        }
    }

    suspend fun reorderItemsInCategory(orderedItemIds: List<String>) {
        if (orderedItemIds.size < 2) return
        val allEntities = dao.getAllItems().associateBy { it.id }
        val existing = orderedItemIds.mapNotNull { allEntities[it] }
        if (existing.size < 2) return

        val now = System.currentTimeMillis()
        val baseOrder = existing.minOf { it.sortOrder }
        val updated = existing.mapIndexed { idx, entity ->
            entity.copy(sortOrder = baseOrder + idx, updatedAt = now)
        }
        dao.upsertItems(updated)
        updated.groupBy { it.listId }.forEach { (listId, listItems) ->
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemsUpsertAsync(roomId, listItems.map { it.toDomain() })
            }
        }
    }

    suspend fun saveCategoryOrder(order: List<String>) {
        dao.replaceCategoryOrder(order)
    }

    suspend fun addCustomCategory(name: String, icon: String, colorHex: String) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val cleanIcon = icon.trim().take(8).ifEmpty { "🏷️" }
        val id = "c_${System.currentTimeMillis().toString(36)}"
        dao.upsertCustomCategory(CustomCategoryEntity(id, cleanName, cleanIcon, colorHex.lowercase()))
    }

    suspend fun editCategory(id: String, name: String, icon: String, colorHex: String) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val cleanIcon = icon.trim().take(8).ifEmpty { "🏷️" }
        val cleanColor = colorHex.lowercase()

        if (DefaultCategories.BY_ID.containsKey(id)) {
            val existing = dao.getCategoryEdit(id)
            dao.upsertCategoryEdit(
                CategoryEditEntity(
                    categoryId = id,
                    name = cleanName,
                    icon = cleanIcon,
                    colorHex = cleanColor,
                    hidden = existing?.hidden ?: false,
                )
            )
        } else {
            dao.upsertCustomCategory(CustomCategoryEntity(id, cleanName, cleanIcon, cleanColor))
        }
    }

    suspend fun resetBuiltinCategory(id: String) {
        val existing = dao.getCategoryEdit(id) ?: return
        if (existing.hidden) {
            dao.upsertCategoryEdit(CategoryEditEntity(categoryId = id, hidden = true))
        } else {
            dao.deleteCategoryEdit(id)
        }
    }

    suspend fun removeCategory(id: String) {
        if (id == FALLBACK_CATEGORY) return
        if (DefaultCategories.BY_ID.containsKey(id)) {
            val existing = dao.getCategoryEdit(id)
            dao.upsertCategoryEdit(
                (existing ?: CategoryEditEntity(categoryId = id)).copy(hidden = true)
            )
        } else {
            dao.deleteCustomCategory(id)
        }
        dao.deleteCategoryFromOrder(id)
        dao.deleteLearnedByCategory(id)
    }

    suspend fun restoreCategory(id: String) {
        val existing = dao.getCategoryEdit(id) ?: return
        if (existing.name == null && existing.icon == null && existing.colorHex == null) {
            dao.deleteCategoryEdit(id)
        } else {
            dao.upsertCategoryEdit(existing.copy(hidden = false))
        }
    }

    suspend fun exportBackup(): CartSmartBackup {
        ensureDefaultListExists()
        return CartSmartBackup(
            version = 2,
            exportedAt = System.currentTimeMillis(),
            lists = dao.getAllLists().map { it.toDomain() },
            items = dao.getAllItems().map { it.toDomain() },
            learned = dao.getAllLearnedCategories().associate { it.itemKey to it.categoryId },
            order = dao.getAllCategoryOrder().map { it.categoryId },
            customCategories = dao.getAllCustomCategories().map { it.toDomain() },
            categoryEdits = dao.getAllCategoryEdits().map { it.toDomain() },
        )
    }

    suspend fun exportBackupJson(): String = BackupCodec.encode(exportBackup())

    suspend fun importBackupJson(rawJson: String, merge: Boolean): ImportSummary {
        val incoming = BackupCodec.decode(rawJson)
        val target = if (merge) {
            BackupCodec.merge(exportBackup(), incoming)
        } else {
            val safeLists = incoming.lists.ifEmpty {
                listOf(
                    ShoppingList(
                        id = DEFAULT_LIST_ID,
                        name = DEFAULT_LIST_NAME,
                        icon = DEFAULT_LIST_ICON,
                        sortOrder = 0,
                        createdAt = System.currentTimeMillis(),
                    )
                )
            }
            val validListIds = safeLists.map { it.id }.toSet()
            incoming.copy(
                lists = safeLists,
                items = incoming.items.map { item ->
                    if (item.listId in validListIds) item else item.copy(listId = safeLists.first().id)
                },
            )
        }

        dao.replaceAllData(
            lists = target.lists.mapIndexed { idx, list ->
                ShoppingListEntity.fromDomain(list.copy(sortOrder = idx))
            },
            items = target.items.mapIndexed { idx, item ->
                ShoppingItemEntity.fromDomain(
                    item.copy(sortOrder = if (item.sortOrder == 0 && idx > 0) idx else item.sortOrder)
                )
            },
            customCategories = target.customCategories.map { CustomCategoryEntity.fromDomain(it) },
            categoryEdits = target.categoryEdits.map { CategoryEditEntity.fromDomain(it) },
            learned = target.learned.entries.map { LearnedCategoryEntity(it.key, it.value) },
            order = target.order,
        )

        return ImportSummary(
            listCount = target.lists.size,
            itemCount = target.items.size,
            learnedCount = target.learned.size,
            customCategoryCount = target.customCategories.size,
            merged = merge,
        )
    }
}
