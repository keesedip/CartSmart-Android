package com.keesedip.cartsmart.domain.backup

import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.CartSmartBackup
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ShoppingItem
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
     * Merge an incoming offline backup into the current local state without wiping local items.
     * Conflicts on the same normalized item key resolve by newest updatedAt timestamp.
     */
    fun merge(local: CartSmartBackup, incoming: CartSmartBackup): CartSmartBackup {
        val mergedItemsByKey = LinkedHashMap<String, ShoppingItem>()
        for (item in local.items) {
            val key = ItemClassifier.normalizeKey(item.summary).ifEmpty { item.id }
            mergedItemsByKey[key] = item
        }
        for (remote in incoming.items) {
            val key = ItemClassifier.normalizeKey(remote.summary).ifEmpty { remote.id }
            val existing = mergedItemsByKey[key]
            if (existing == null) {
                mergedItemsByKey[key] = remote
            } else if (remote.updatedAt > existing.updatedAt) {
                mergedItemsByKey[key] = remote.copy(id = existing.id)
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
            version = 1,
            exportedAt = System.currentTimeMillis(),
            items = mergedItemsByKey.values.toList(),
            learned = mergedLearned,
            order = mergedOrder,
            customCategories = mergedCustomById.values.toList(),
            categoryEdits = mergedEditsById.values.toList(),
        )
    }
}
