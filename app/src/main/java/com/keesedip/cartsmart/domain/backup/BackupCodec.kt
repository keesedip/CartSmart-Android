package com.keesedip.cartsmart.domain.backup

import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_NAME
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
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
     * Merge an incoming offline backup (v1 or v2) into the current local state without wiping local items.
     * Conflicts on the same (listId, normalizedKey) resolve by newest updatedAt timestamp.
     */
    fun merge(local: CartSmartBackup, incoming: CartSmartBackup): CartSmartBackup {
        val mergedListsById = LinkedHashMap<String, ShoppingList>()
        val ensureDefault = ShoppingList(
            id = DEFAULT_LIST_ID,
            name = DEFAULT_LIST_NAME,
            icon = DEFAULT_LIST_ICON,
            sortOrder = 0,
        )
        (local.lists.ifEmpty { listOf(ensureDefault) }).forEach { mergedListsById[it.id] = it }
        incoming.lists.forEach { list ->
            if (list.id.isNotBlank() && list.name.isNotBlank()) {
                mergedListsById.putIfAbsent(list.id, list)
            }
        }

        val mergedItemsByKey = LinkedHashMap<String, ShoppingItem>()
        for (item in local.items) {
            val norm = ItemClassifier.normalizeKey(item.summary).ifEmpty { item.id }
            val compositeKey = "${item.listId}::$norm"
            mergedItemsByKey[compositeKey] = item
        }
        for (remote in incoming.items) {
            val targetListId = if (remote.listId in mergedListsById) remote.listId else DEFAULT_LIST_ID
            val norm = ItemClassifier.normalizeKey(remote.summary).ifEmpty { remote.id }
            val compositeKey = "$targetListId::$norm"
            val existing = mergedItemsByKey[compositeKey]
            if (existing == null) {
                mergedItemsByKey[compositeKey] = remote.copy(listId = targetListId)
            } else if (remote.updatedAt > existing.updatedAt) {
                mergedItemsByKey[compositeKey] = remote.copy(id = existing.id, listId = targetListId)
            }
        }

        val mergedLearned = LinkedHashMap(local.learned)
        for ((k, v) in incoming.learned) {
            val cleanKey = k.trim().lowercase()
            val cleanVal = v.trim()
            if (cleanKey.isNotEmpty() && cleanVal.isNotEmpty()) {
                mergedLearned[cleanKey] = cleanVal
            }
        }

        val mergedCustomById = LinkedHashMap<String, CustomCategory>()
        local.customCategories.forEach { mergedCustomById[it.id] = it }
        incoming.customCategories.forEach { cat ->
            if (cat.id != FALLBACK_CATEGORY && cat.name.isNotBlank()) {
                mergedCustomById.putIfAbsent(cat.id, cat)
            }
        }

        val mergedEditsById = LinkedHashMap<String, CategoryEdit>()
        local.categoryEdits.forEach { mergedEditsById[it.categoryId] = it }
        incoming.categoryEdits.forEach { edit ->
            mergedEditsById.putIfAbsent(edit.categoryId, edit)
        }

        val mergedOrder = (local.order + incoming.order).distinct()

        return CartSmartBackup(
            version = 2,
            exportedAt = System.currentTimeMillis(),
            lists = mergedListsById.values.toList(),
            items = mergedItemsByKey.values.toList(),
            learned = mergedLearned,
            order = mergedOrder,
            customCategories = mergedCustomById.values.toList(),
            categoryEdits = mergedEditsById.values.toList(),
        )
    }
}
