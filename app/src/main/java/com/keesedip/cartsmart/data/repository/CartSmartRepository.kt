package com.keesedip.cartsmart.data.repository

import com.keesedip.cartsmart.data.local.CartSmartDao
import com.keesedip.cartsmart.data.local.CategoryEditEntity
import com.keesedip.cartsmart.data.local.CategoryOrderEntity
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
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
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
    val customCategoriesByList: Map<String, List<CustomCategory>>,
    val categoryEditsByList: Map<String, Map<String, CategoryEdit>>,
    val learnedByList: Map<String, Map<String, String>>,
    val savedOrderByList: Map<String, List<String>>,
)

sealed interface AddItemOutcome {
    data class Added(val itemId: String, val categoryId: String? = null) : AddItemOutcome
    data class Reactivated(val itemId: String, val categoryId: String? = null) : AddItemOutcome
    data class UpdatedExisting(val itemId: String, val summary: String, val categoryId: String? = null) : AddItemOutcome
    data class AlreadyOpen(val itemId: String, val summary: String, val categoryId: String? = null) : AddItemOutcome
}

sealed interface UpdateItemOutcome {
    data class Updated(val itemId: String, val categoryId: String?) : UpdateItemOutcome
    data class DuplicateInSameCategory(
        val existingItemId: String,
        val existingSummary: String,
        val categoryId: String?,
    ) : UpdateItemOutcome
    data object NotFound : UpdateItemOutcome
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
            customCategoriesByList = customs
                .groupBy { it.listId }
                .mapValues { (_, list) -> list.map { it.toDomain() } },
            categoryEditsByList = edits
                .groupBy { it.listId }
                .mapValues { (_, list) -> list.associate { it.categoryId to it.toDomain() } },
            learnedByList = learned
                .groupBy { it.listId }
                .mapValues { (_, list) -> list.associate { it.itemKey to it.categoryId } },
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
            customCategoriesByList = core.customCategoriesByList,
            categoryEditsByList = core.categoryEditsByList,
            learnedByList = core.learnedByList,
            savedOrderByList = order
                .groupBy { it.listId }
                .mapValues { (_, list) -> list.sortedBy { it.position }.map { it.categoryId } },
        )
    }

    private data class CoreData(
        val lists: List<ShoppingList>,
        val items: List<ShoppingItem>,
        val customCategoriesByList: Map<String, List<CustomCategory>>,
        val categoryEditsByList: Map<String, Map<String, CategoryEdit>>,
        val learnedByList: Map<String, Map<String, String>>,
    )

    private suspend fun roomIdForList(listId: String): String? =
        dao.getAllLists().firstOrNull { it.id == listId }?.syncRoomId?.takeIf { it.isNotBlank() }

    private fun nextTimestamp(previous: Long = 0L): Long =
        maxOf(System.currentTimeMillis(), previous + 1L)

    private suspend fun loadListCategoryConfig(listId: String): ListCategoryConfig = ListCategoryConfig(
        customCategories = dao.getCustomCategoriesForList(listId).map { it.toDomain() },
        categoryEdits = dao.getCategoryEditsForList(listId).map { it.toDomain() },
        learned = dao.getLearnedCategoriesForList(listId).associate { it.itemKey to it.categoryId },
        order = dao.getCategoryOrderForList(listId).sortedBy { it.position }.map { it.categoryId },
    )

    private data class ListCategoryResolution(
        val categorizationEnabled: Boolean,
        val useDefaults: Boolean,
        val customs: List<CustomCategory>,
        val orderedIds: List<String>,
        val learned: Map<String, String>,
    ) {
        fun effectiveCategory(item: ShoppingItem): String? =
            if (!categorizationEnabled) {
                null
            } else {
                ItemClassifier.resolveItemCategory(
                    summary = item.summary,
                    explicitCategoryId = item.categoryId,
                    learned = learned,
                    orderedCategories = orderedIds,
                    useDefaultCategories = useDefaults,
                    customCategories = customs,
                )
            }

        fun resolveForNew(summary: String, overrideCategory: String?): String? {
            if (!categorizationEnabled) return null
            val validOverride = overrideCategory?.trim()?.takeIf { it.isNotEmpty() && it in orderedIds }
            return validOverride ?: ItemClassifier.resolveCategory(
                summary = summary,
                learned = learned,
                orderedCategories = orderedIds,
                useDefaultCategories = useDefaults,
                customCategories = customs,
            )
        }
    }

    private suspend fun loadListCategoryResolution(listId: String): ListCategoryResolution {
        val list = dao.getAllLists().firstOrNull { it.id == listId }
        val categorizationEnabled = list?.categorizationEnabled ?: true
        val useDefaults = list?.useDefaultCategories ?: true
        val customs = dao.getCustomCategoriesForList(listId).map { it.toDomain() }
        val hiddenIds = dao.getCategoryEditsForList(listId)
            .filter { it.hidden }
            .map { it.categoryId }
            .toSet()
        val savedOrder = dao.getCategoryOrderForList(listId)
            .sortedBy { it.position }
            .map { it.categoryId }
        val orderedIds = ItemClassifier.computeOrderedCategories(
            customIds = customs.map { it.id },
            hiddenIds = hiddenIds,
            savedOrder = savedOrder,
            useDefaultCategories = useDefaults,
        )
        val learned = dao.getLearnedCategoriesForList(listId).associate { it.itemKey to it.categoryId }
        return ListCategoryResolution(
            categorizationEnabled = categorizationEnabled,
            useDefaults = useDefaults,
            customs = customs,
            orderedIds = orderedIds,
            learned = learned,
        )
    }

    private suspend fun pushCategoryStateIfShared(listId: String) {
        val list = dao.getAllLists().firstOrNull { it.id == listId }?.toDomain() ?: return
        if (!list.isShared) return
        val config = loadListCategoryConfig(listId)
        liveSync?.pushListCategoriesAsync(list, config)
    }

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
        useDefaultCategories: Boolean = true,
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
                useDefaultCategories = useDefaultCategories,
            )
        )
        return newId
    }

    suspend fun updateList(
        listId: String,
        name: String,
        icon: String,
        categorizationEnabled: Boolean? = null,
        useDefaultCategories: Boolean? = null,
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
            useDefaultCategories = useDefaultCategories ?: existing.useDefaultCategories,
        )
        dao.upsertList(updated)
        if (!updated.syncRoomId.isNullOrBlank()) {
            val modeChanged = updated.categorizationEnabled != existing.categorizationEnabled ||
                updated.useDefaultCategories != existing.useDefaultCategories
            if (modeChanged) {
                liveSync?.pushListCategoriesAsync(updated.toDomain(), loadListCategoryConfig(listId))
            } else {
                liveSync?.pushListMetadataAsync(updated.toDomain())
            }
        }
    }

    suspend fun setListCategorizationEnabled(listId: String, enabled: Boolean) {
        ensureDefaultListExists()
        val existing = dao.getAllLists().firstOrNull { it.id == listId } ?: return
        if (existing.categorizationEnabled != enabled) {
            dao.upsertList(existing.copy(categorizationEnabled = enabled))
            pushCategoryStateIfShared(listId)
        }
    }

    suspend fun setListCategorizationMode(
        listId: String,
        categorizationEnabled: Boolean,
        useDefaultCategories: Boolean,
    ) {
        ensureDefaultListExists()
        val existing = dao.getAllLists().firstOrNull { it.id == listId } ?: return
        if (existing.categorizationEnabled != categorizationEnabled ||
            existing.useDefaultCategories != useDefaultCategories
        ) {
            dao.upsertList(
                existing.copy(
                    categorizationEnabled = categorizationEnabled,
                    useDefaultCategories = useDefaultCategories,
                )
            )
            pushCategoryStateIfShared(listId)
        }
    }

    suspend fun copyCategoriesFromList(
        sourceListId: String,
        targetListId: String,
        includeLearned: Boolean = true,
    ) {
        if (sourceListId == targetListId) return
        val allLists = dao.getAllLists()
        val source = allLists.firstOrNull { it.id == sourceListId } ?: return
        val target = allLists.firstOrNull { it.id == targetListId } ?: return
        dao.upsertList(
            target.copy(
                categorizationEnabled = true,
                useDefaultCategories = source.useDefaultCategories,
            )
        )
        dao.copyListCategories(
            sourceListId = sourceListId,
            targetListId = targetListId,
            includeLearned = includeLearned,
        )
        pushCategoryStateIfShared(targetListId)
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
        val roomId = roomIdForList(listId)
        val resolution = loadListCategoryResolution(listId)
        val validOverride = overrideCategory?.trim()?.takeIf {
            resolution.categorizationEnabled && it.isNotEmpty() && it in resolution.orderedIds
        }
        val targetCat = resolution.resolveForNew(text, validOverride)

        val listItems = dao.getItemsForList(listId).map { it.toDomain() }

        val existingOpen = listItems.firstOrNull {
            it.status == ItemStatus.NEEDS_ACTION &&
                ItemClassifier.normalizeKey(it.summary) == key &&
                (!resolution.categorizationEnabled || resolution.effectiveCategory(it) == targetCat)
        }
        if (existingOpen != null) {
            val summaryChanged = existingOpen.summary != text && run {
                val parsedNew = ItemClassifier.parseQuantity(text)
                parsedNew.quantity.isNotEmpty() || !existingOpen.summary.equals(text, ignoreCase = true)
            }
            if (summaryChanged) {
                val updated = existingOpen.copy(
                    summary = text,
                    categoryId = targetCat ?: existingOpen.categoryId,
                    updatedAt = nextTimestamp(existingOpen.updatedAt),
                )
                dao.upsertItem(ShoppingItemEntity.fromDomain(updated))
                roomId?.let { liveSync?.pushItemUpsertAsync(it, updated) }
                return AddItemOutcome.UpdatedExisting(existingOpen.id, text, targetCat)
            }
            return AddItemOutcome.AlreadyOpen(existingOpen.id, existingOpen.summary, targetCat)
        }

        val openInOtherCategories = if (resolution.categorizationEnabled) {
            listItems.filter {
                it.status == ItemStatus.NEEDS_ACTION && ItemClassifier.normalizeKey(it.summary) == key
            }
        } else {
            emptyList()
        }

        // Pin any legacy unpinned open items with the same name to their current category
        // so adding a duplicate in another category can never shift existing items.
        val pinnedOthers = openInOtherCategories.mapNotNull { existing ->
            if (!existing.categoryId.isNullOrBlank()) return@mapNotNull null
            val currentCat = resolution.effectiveCategory(existing) ?: return@mapNotNull null
            existing.copy(
                categoryId = currentCat,
                updatedAt = nextTimestamp(existing.updatedAt),
            )
        }
        if (pinnedOthers.isNotEmpty()) {
            dao.upsertItems(pinnedOthers.map { ShoppingItemEntity.fromDomain(it) })
            roomId?.let { liveSync?.pushItemsUpsertAsync(it, pinnedOthers) }
        }

        // Only update the default learned mapping when no other open duplicate exists in another category
        var learnedChanged = false
        if (validOverride != null && key.isNotEmpty() && openInOtherCategories.isEmpty()) {
            if (resolution.learned[key] != validOverride) {
                dao.upsertLearned(LearnedCategoryEntity(listId = listId, itemKey = key, categoryId = validOverride))
                learnedChanged = true
            }
        }

        val existingCompleted = listItems
            .filter {
                it.status == ItemStatus.COMPLETED &&
                    ItemClassifier.normalizeKey(it.summary) == key &&
                    (!resolution.categorizationEnabled || resolution.effectiveCategory(it) == targetCat)
            }
            .maxByOrNull { it.updatedAt }
        if (existingCompleted != null) {
            val nextSort = dao.getMaxSortOrderForList(listId) + 1
            val reactivated = existingCompleted.copy(
                summary = text,
                status = ItemStatus.NEEDS_ACTION,
                inCart = false,
                sortOrder = nextSort,
                updatedAt = nextTimestamp(existingCompleted.updatedAt),
                categoryId = targetCat,
            )
            dao.upsertItem(ShoppingItemEntity.fromDomain(reactivated))
            if (learnedChanged) pushCategoryStateIfShared(listId)
            roomId?.let { liveSync?.pushItemUpsertAsync(it, reactivated) }
            return AddItemOutcome.Reactivated(existingCompleted.id, targetCat)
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
            updatedAt = nextTimestamp(),
            categoryId = targetCat,
        )
        dao.upsertItem(created)
        if (learnedChanged) pushCategoryStateIfShared(listId)
        roomId?.let { liveSync?.pushItemUpsertAsync(it, created.toDomain()) }
        return AddItemOutcome.Added(newId, targetCat)
    }

    suspend fun toggleCart(itemId: String) {
        val entity = dao.getItemById(itemId) ?: return
        val updated = entity.copy(
            inCart = !entity.inCart,
            updatedAt = nextTimestamp(entity.updatedAt),
        )
        dao.upsertItem(updated)
        roomIdForList(updated.listId)?.let { liveSync?.pushItemUpsertAsync(it, updated.toDomain()) }
    }

    suspend fun checkoutInCart(listId: String): List<String> {
        val targets = dao.getItemsForList(listId).filter {
            it.status == ItemStatus.NEEDS_ACTION.name && it.inCart
        }
        if (targets.isEmpty()) return emptyList()
        val updated = targets.map {
            it.copy(
                status = ItemStatus.COMPLETED.name,
                inCart = false,
                updatedAt = nextTimestamp(it.updatedAt),
            )
        }
        dao.upsertItems(updated)
        roomIdForList(listId)?.let { roomId ->
            liveSync?.pushItemsUpsertAsync(roomId, updated.map { it.toDomain() })
        }
        return targets.map { it.id }
    }

    suspend fun undoCheckout(itemIds: List<String>) {
        val targets = dao.getAllItems().filter { it.id in itemIds }
        if (targets.isEmpty()) return
        val updated = targets.map {
            it.copy(
                status = ItemStatus.NEEDS_ACTION.name,
                inCart = true,
                updatedAt = nextTimestamp(it.updatedAt),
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
        val targets = dao.getItemsForList(listId).filter {
            it.status == ItemStatus.NEEDS_ACTION.name && it.inCart
        }
        if (targets.isEmpty()) return
        val updated = targets.map {
            it.copy(inCart = false, updatedAt = nextTimestamp(it.updatedAt))
        }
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
    ): UpdateItemOutcome {
        val entity = dao.getItemById(itemId) ?: return UpdateItemOutcome.NotFound
        val cleanName = newSummary.trim()
        if (cleanName.isEmpty()) return UpdateItemOutcome.NotFound

        val oldListId = entity.listId
        val nextListId = targetListId?.takeIf { it.isNotBlank() } ?: oldListId
        val targetResolution = loadListCategoryResolution(nextListId)

        val oldKey = ItemClassifier.normalizeKey(entity.summary)
        val newKey = ItemClassifier.normalizeKey(cleanName)
        val autoCat = ItemClassifier.resolveCategory(
            summary = newKey,
            learned = emptyMap(),
            orderedCategories = targetResolution.orderedIds,
            useDefaultCategories = targetResolution.useDefaults,
            customCategories = targetResolution.customs,
        )

        val effectiveTargetCat: String? = when {
            !targetResolution.categorizationEnabled -> null
            resetLearned -> autoCat
            selectedCategoryId in targetResolution.orderedIds -> selectedCategoryId
            else -> targetResolution.effectiveCategory(entity.toDomain().copy(summary = cleanName))
        }

        val targetListItems = dao.getItemsForList(nextListId).map { it.toDomain() }
        if (entity.status == ItemStatus.NEEDS_ACTION.name) {
            val collidingOpen = targetListItems.firstOrNull { other ->
                other.id != itemId &&
                    other.status == ItemStatus.NEEDS_ACTION &&
                    ItemClassifier.normalizeKey(other.summary) == newKey &&
                    (!targetResolution.categorizationEnabled || targetResolution.effectiveCategory(other) == effectiveTargetCat)
            }
            if (collidingOpen != null) {
                return UpdateItemOutcome.DuplicateInSameCategory(
                    existingItemId = collidingOpen.id,
                    existingSummary = collidingOpen.summary,
                    categoryId = effectiveTargetCat,
                )
            }
        }

        val otherOpenSameNewKey = if (targetResolution.categorizationEnabled) {
            targetListItems.filter { other ->
                other.id != itemId &&
                    other.status == ItemStatus.NEEDS_ACTION &&
                    ItemClassifier.normalizeKey(other.summary) == newKey
            }
        } else {
            emptyList()
        }
        val otherOpenSameOldKey = if (targetResolution.categorizationEnabled && oldListId == nextListId && oldKey != newKey) {
            targetListItems.filter { other ->
                other.id != itemId &&
                    other.status == ItemStatus.NEEDS_ACTION &&
                    ItemClassifier.normalizeKey(other.summary) == oldKey
            }
        } else {
            emptyList()
        }

        // Pin any legacy unpinned sibling items with the same key before modifying learned mappings
        val pinnedSiblings = (otherOpenSameNewKey + otherOpenSameOldKey)
            .distinctBy { it.id }
            .mapNotNull { other ->
                if (!other.categoryId.isNullOrBlank()) return@mapNotNull null
                val currentCat = targetResolution.effectiveCategory(other) ?: return@mapNotNull null
                other.copy(
                    categoryId = currentCat,
                    updatedAt = nextTimestamp(other.updatedAt),
                )
            }
        if (pinnedSiblings.isNotEmpty()) {
            dao.upsertItems(pinnedSiblings.map { ShoppingItemEntity.fromDomain(it) })
            roomIdForList(nextListId)?.let { roomId ->
                liveSync?.pushItemsUpsertAsync(roomId, pinnedSiblings)
            }
        }

        var learnedChanged = false
        if (targetResolution.categorizationEnabled) {
            if (resetLearned) {
                if (oldKey.isNotEmpty() && oldListId == nextListId && otherOpenSameOldKey.isEmpty()) {
                    dao.deleteLearned(nextListId, oldKey)
                }
                if (newKey.isNotEmpty() && otherOpenSameNewKey.isEmpty()) {
                    dao.deleteLearned(nextListId, newKey)
                }
                learnedChanged = true
            } else if (otherOpenSameNewKey.isEmpty()) {
                val existingLearned = targetResolution.learned
                val hadLearned = existingLearned.containsKey(newKey) || (oldListId == nextListId && existingLearned.containsKey(oldKey))
                if (effectiveTargetCat != null && (effectiveTargetCat != autoCat || hadLearned)) {
                    if (oldListId == nextListId && oldKey.isNotEmpty() && oldKey != newKey && otherOpenSameOldKey.isEmpty()) {
                        dao.deleteLearned(nextListId, oldKey)
                    }
                    if (newKey.isNotEmpty()) {
                        dao.upsertLearned(
                            LearnedCategoryEntity(
                                listId = nextListId,
                                itemKey = newKey,
                                categoryId = effectiveTargetCat,
                            )
                        )
                        learnedChanged = true
                    }
                }
            }
        }

        val nextSortOrder = if (nextListId != oldListId) {
            dao.getMaxSortOrderForList(nextListId) + 1
        } else {
            entity.sortOrder
        }

        val storedCategoryId = when {
            !targetResolution.categorizationEnabled -> null
            resetLearned && otherOpenSameNewKey.isEmpty() -> null
            else -> effectiveTargetCat
        }

        val updated = entity.copy(
            listId = nextListId,
            summary = cleanName,
            note = newNote.trim(),
            sortOrder = nextSortOrder,
            updatedAt = nextTimestamp(entity.updatedAt),
            categoryId = storedCategoryId,
        )
        dao.upsertItem(updated)

        if (learnedChanged) {
            pushCategoryStateIfShared(nextListId)
        }
        if (nextListId != oldListId) {
            roomIdForList(oldListId)?.let { oldRoomId ->
                liveSync?.pushItemDeleteAsync(oldRoomId, itemId)
            }
        }
        roomIdForList(nextListId)?.let { newRoomId ->
            liveSync?.pushItemUpsertAsync(newRoomId, updated.toDomain())
        }
        return UpdateItemOutcome.Updated(itemId, effectiveTargetCat)
    }

    suspend fun removeLearnedKey(listId: String, itemKey: String) {
        dao.deleteLearned(listId, itemKey)
        val items = dao.getItemsForList(listId).map { it.toDomain() }
        val matchingOpen = items.filter {
            it.status == ItemStatus.NEEDS_ACTION && ItemClassifier.normalizeKey(it.summary) == itemKey
        }
        // Only clear explicit categoryId when there is a single open item for this key (never merge duplicates)
        if (matchingOpen.size == 1 && !matchingOpen.first().categoryId.isNullOrBlank()) {
            val resetItem = matchingOpen.first().copy(
                categoryId = null,
                updatedAt = nextTimestamp(matchingOpen.first().updatedAt),
            )
            dao.upsertItem(ShoppingItemEntity.fromDomain(resetItem))
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemUpsertAsync(roomId, resetItem)
            }
        }
        pushCategoryStateIfShared(listId)
    }

    suspend fun clearAllLearned(listId: String) {
        val clearedKeys = dao.getLearnedCategoriesForList(listId).map { it.itemKey }.toSet()
        dao.clearLearnedForList(listId)
        if (clearedKeys.isNotEmpty()) {
            val openItems = dao.getItemsForList(listId)
                .map { it.toDomain() }
                .filter { it.status == ItemStatus.NEEDS_ACTION }
            val byKey = openItems.groupBy { ItemClassifier.normalizeKey(it.summary) }
            val toReset = byKey.entries.mapNotNull { (key, group) ->
                if (key !in clearedKeys || group.size != 1) return@mapNotNull null
                val single = group.first()
                if (single.categoryId.isNullOrBlank()) return@mapNotNull null
                single.copy(categoryId = null, updatedAt = nextTimestamp(single.updatedAt))
            }
            if (toReset.isNotEmpty()) {
                dao.upsertItems(toReset.map { ShoppingItemEntity.fromDomain(it) })
                roomIdForList(listId)?.let { roomId ->
                    liveSync?.pushItemsUpsertAsync(roomId, toReset)
                }
            }
        }
        pushCategoryStateIfShared(listId)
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

        val slots = com.keesedip.cartsmart.domain.sync.LiveSyncCategoryCodec
            .computeReorderedSortSlots(existing.map { it.sortOrder })
        val nextTs = nextTimestamp(existing.maxOf { it.updatedAt })
        val updated = existing.mapIndexed { idx, entity ->
            entity.copy(sortOrder = slots[idx], updatedAt = nextTs)
        }
        dao.upsertItems(updated)
        updated.groupBy { it.listId }.forEach { (listId, listItems) ->
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemsUpsertAsync(roomId, listItems.map { it.toDomain() })
            }
        }
    }

    suspend fun saveCategoryOrder(listId: String, order: List<String>) {
        dao.replaceCategoryOrder(listId, order)
        pushCategoryStateIfShared(listId)
    }

    suspend fun addCustomCategory(listId: String, name: String, icon: String, colorHex: String) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val cleanIcon = icon.trim().take(8).ifEmpty { "🏷️" }
        val id = "c_${System.currentTimeMillis().toString(36)}"
        dao.upsertCustomCategory(
            CustomCategoryEntity(
                listId = listId,
                id = id,
                name = cleanName,
                icon = cleanIcon,
                colorHex = colorHex.lowercase(),
            )
        )
        pushCategoryStateIfShared(listId)
    }

    suspend fun editCategory(listId: String, id: String, name: String, icon: String, colorHex: String) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val cleanIcon = icon.trim().take(8).ifEmpty { "🏷️" }
        val cleanColor = colorHex.lowercase()

        if (DefaultCategories.BY_ID.containsKey(id)) {
            val existing = dao.getCategoryEdit(listId, id)
            dao.upsertCategoryEdit(
                CategoryEditEntity(
                    listId = listId,
                    categoryId = id,
                    name = cleanName,
                    icon = cleanIcon,
                    colorHex = cleanColor,
                    hidden = existing?.hidden ?: false,
                )
            )
        } else {
            dao.upsertCustomCategory(
                CustomCategoryEntity(
                    listId = listId,
                    id = id,
                    name = cleanName,
                    icon = cleanIcon,
                    colorHex = cleanColor,
                )
            )
        }
        pushCategoryStateIfShared(listId)
    }

    suspend fun resetBuiltinCategory(listId: String, id: String) {
        val existing = dao.getCategoryEdit(listId, id) ?: return
        if (existing.hidden) {
            dao.upsertCategoryEdit(CategoryEditEntity(listId = listId, categoryId = id, hidden = true))
        } else {
            dao.deleteCategoryEdit(listId, id)
        }
        pushCategoryStateIfShared(listId)
    }

    suspend fun removeCategory(listId: String, id: String) {
        if (id == FALLBACK_CATEGORY) return
        if (DefaultCategories.BY_ID.containsKey(id)) {
            val existing = dao.getCategoryEdit(listId, id)
            dao.upsertCategoryEdit(
                (existing ?: CategoryEditEntity(listId = listId, categoryId = id)).copy(hidden = true)
            )
        } else {
            dao.deleteCustomCategory(listId, id)
        }
        dao.deleteCategoryFromOrder(listId, id)
        dao.deleteLearnedByCategory(listId, id)
        val affectedItems = dao.getItemsForList(listId)
            .filter { it.categoryId == id }
            .map { it.copy(categoryId = null, updatedAt = nextTimestamp(it.updatedAt)) }
        if (affectedItems.isNotEmpty()) {
            dao.upsertItems(affectedItems)
            roomIdForList(listId)?.let { roomId ->
                liveSync?.pushItemsUpsertAsync(roomId, affectedItems.map { it.toDomain() })
            }
        }
        pushCategoryStateIfShared(listId)
    }

    suspend fun restoreCategory(listId: String, id: String) {
        val existing = dao.getCategoryEdit(listId, id) ?: return
        if (existing.name == null && existing.icon == null && existing.colorHex == null) {
            dao.deleteCategoryEdit(listId, id)
        } else {
            dao.upsertCategoryEdit(existing.copy(hidden = false))
        }
        pushCategoryStateIfShared(listId)
    }

    suspend fun exportBackup(): CartSmartBackup {
        ensureDefaultListExists()
        val lists = dao.getAllLists().map { it.toDomain() }
        val allCustoms = dao.getAllCustomCategories().groupBy { it.listId }
        val allEdits = dao.getAllCategoryEdits().groupBy { it.listId }
        val allLearned = dao.getAllLearnedCategories().groupBy { it.listId }
        val allOrder = dao.getAllCategoryOrder().groupBy { it.listId }

        val perList = LinkedHashMap<String, ListCategoryConfig>()
        for (list in lists) {
            perList[list.id] = ListCategoryConfig(
                customCategories = allCustoms[list.id].orEmpty().map { it.toDomain() },
                categoryEdits = allEdits[list.id].orEmpty().map { it.toDomain() },
                learned = allLearned[list.id].orEmpty().associate { it.itemKey to it.categoryId },
                order = allOrder[list.id].orEmpty().sortedBy { it.position }.map { it.categoryId },
            )
        }

        val primary = perList[DEFAULT_LIST_ID] ?: perList.values.firstOrNull() ?: ListCategoryConfig()

        return CartSmartBackup(
            version = 3,
            exportedAt = System.currentTimeMillis(),
            lists = lists,
            items = dao.getAllItems().map { it.toDomain() },
            learned = primary.learned,
            order = primary.order,
            customCategories = primary.customCategories,
            categoryEdits = primary.categoryEdits,
            listCategories = perList,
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

        val listIds = target.lists.map { it.id }
        val resolvedPerList = BackupCodec.resolveListCategories(target, listIds)

        val customEntities = resolvedPerList.flatMap { (listId, cfg) ->
            cfg.customCategories.map { CustomCategoryEntity.fromDomain(listId, it) }
        }
        val editEntities = resolvedPerList.flatMap { (listId, cfg) ->
            cfg.categoryEdits.map { CategoryEditEntity.fromDomain(listId, it) }
        }
        val learnedEntities = resolvedPerList.flatMap { (listId, cfg) ->
            cfg.learned.entries.map { LearnedCategoryEntity(listId, it.key, it.value) }
        }
        val orderEntities = resolvedPerList.flatMap { (listId, cfg) ->
            cfg.order.distinct().mapIndexed { idx, catId ->
                CategoryOrderEntity(listId = listId, categoryId = catId, position = idx)
            }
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
            customCategories = customEntities,
            categoryEdits = editEntities,
            learned = learnedEntities,
            order = orderEntities,
        )

        return ImportSummary(
            listCount = target.lists.size,
            itemCount = target.items.size,
            learnedCount = learnedEntities.size,
            customCategoryCount = customEntities.size,
            merged = merge,
        )
    }
}
