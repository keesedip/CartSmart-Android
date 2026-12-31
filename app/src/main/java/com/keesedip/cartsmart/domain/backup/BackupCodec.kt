package com.keesedip.cartsmart.domain.backup

import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_NAME
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object BackupCodec {

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: CartSmartBackup): String = json.encodeToString(backup)

    fun decode(raw: String): CartSmartBackup = json.decodeFromString(raw)

    /**
     * Resolves per-list category configs for any backup version (v1, v2, or v3).
     * For legacy v1/v2 backups without `listCategories`, the legacy global fields
     * are projected onto every list in `listIds` so no categories are lost on import.
     */
    fun resolveListCategories(
        backup: CartSmartBackup,
        listIds: Collection<String>,
    ): Map<String, ListCategoryConfig> {
        val hasLegacy = backup.customCategories.isNotEmpty() ||
            backup.categoryEdits.isNotEmpty() ||
            backup.learned.isNotEmpty() ||
            backup.order.isNotEmpty()
        val legacyConfig = ListCategoryConfig(
            customCategories = backup.customCategories,
            categoryEdits = backup.categoryEdits,
            learned = backup.learned,
            order = backup.order,
        )

        val result = LinkedHashMap<String, ListCategoryConfig>()
        for (listId in listIds) {
            val explicit = backup.listCategories[listId]
            result[listId] = when {
                explicit != null -> explicit
                backup.listCategories.isEmpty() && hasLegacy -> legacyConfig
                else -> ListCategoryConfig()
            }
        }
        return result
    }

    /**
     * Merge an incoming offline backup (v1, v2, or v3) into the current local state without wiping local items.
     * Conflicts on the same (listId, normalizedKey) resolve by newest updatedAt timestamp.
     * Categories, edits, learned mappings, and store route order are merged per list.
     */
    fun merge(local: CartSmartBackup, incoming: CartSmartBackup): CartSmartBackup {
        val mergedListsById = LinkedHashMap<String, ShoppingList>()
        val ensureDefault = ShoppingList(
            id = DEFAULT_LIST_ID,
            name = DEFAULT_LIST_NAME,
            icon = DEFAULT_LIST_ICON,
            sortOrder = 0,
        )
        val localLists = local.lists.ifEmpty { listOf(ensureDefault) }
        localLists.forEach { mergedListsById[it.id] = it }
        incoming.lists.forEach { list ->
            if (list.id.isNotBlank() && list.name.isNotBlank()) {
                mergedListsById.putIfAbsent(list.id, list)
            }
        }

        val mergedItemsByKey = LinkedHashMap<String, ShoppingItem>()
        for (item in local.items) {
            val norm = ItemClassifier.normalizeKey(item.summary).ifEmpty { item.id }
            val catPart = item.categoryId?.trim().orEmpty()
            val compositeKey = "${item.listId}::$catPart::$norm"
            mergedItemsByKey[compositeKey] = item
        }
        for (remote in incoming.items) {
            val targetListId = if (remote.listId in mergedListsById) remote.listId else DEFAULT_LIST_ID
            val norm = ItemClassifier.normalizeKey(remote.summary).ifEmpty { remote.id }
            val catPart = remote.categoryId?.trim().orEmpty()
            val compositeKey = "$targetListId::$catPart::$norm"
            val existing = mergedItemsByKey[compositeKey]
            if (existing == null) {
                mergedItemsByKey[compositeKey] = remote.copy(listId = targetListId)
            } else if (remote.updatedAt > existing.updatedAt) {
                mergedItemsByKey[compositeKey] = remote.copy(id = existing.id, listId = targetListId)
            }
        }

        val localListIds = localLists.map { it.id }
        val incomingListIds = incoming.lists.map { it.id }.ifEmpty { listOf(DEFAULT_LIST_ID) }
        val localPerList = resolveListCategories(local, localListIds)
        val incomingPerList = resolveListCategories(incoming, incomingListIds)

        val mergedListCategories = LinkedHashMap<String, ListCategoryConfig>()
        for (listId in mergedListsById.keys) {
            val lCfg = localPerList[listId] ?: ListCategoryConfig()
            val rCfg = incomingPerList[listId] ?: ListCategoryConfig()

            val mergedLearned = LinkedHashMap(lCfg.learned)
            for ((k, v) in rCfg.learned) {
                val cleanKey = k.trim().lowercase()
                val cleanVal = v.trim()
                if (cleanKey.isNotEmpty() && cleanVal.isNotEmpty()) {
                    mergedLearned[cleanKey] = cleanVal
                }
            }

            val mergedCustomById = LinkedHashMap<String, CustomCategory>()
            lCfg.customCategories.forEach { mergedCustomById[it.id] = it }
            rCfg.customCategories.forEach { cat ->
                if (cat.id != FALLBACK_CATEGORY && cat.name.isNotBlank()) {
                    mergedCustomById.putIfAbsent(cat.id, cat)
                }
            }

            val mergedEditsById = LinkedHashMap<String, CategoryEdit>()
            lCfg.categoryEdits.forEach { mergedEditsById[it.categoryId] = it }
            rCfg.categoryEdits.forEach { edit ->
                mergedEditsById.putIfAbsent(edit.categoryId, edit)
            }

            val mergedOrder = (lCfg.order + rCfg.order).distinct()

            mergedListCategories[listId] = ListCategoryConfig(
                customCategories = mergedCustomById.values.toList(),
                categoryEdits = mergedEditsById.values.toList(),
                learned = mergedLearned,
                order = mergedOrder,
            )
        }

        val primaryId = if (DEFAULT_LIST_ID in mergedListCategories) {
            DEFAULT_LIST_ID
        } else {
            mergedListsById.keys.first()
        }
        val primaryConfig = mergedListCategories[primaryId] ?: ListCategoryConfig()

        return CartSmartBackup(
            version = 3,
            exportedAt = System.currentTimeMillis(),
            lists = mergedListsById.values.toList(),
            items = mergedItemsByKey.values.toList(),
            learned = primaryConfig.learned,
            order = primaryConfig.order,
            customCategories = primaryConfig.customCategories,
            categoryEdits = primaryConfig.categoryEdits,
            listCategories = mergedListCategories,
        )
    }
}
