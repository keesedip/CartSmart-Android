package com.keesedip.cartsmart.domain.sync

import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Encodes, decodes, and sanitizes per-list category configuration (custom categories,
 * built-in category edits/hidden state, store-route order, and learned item mappings)
 * for atomic real-time syncing inside Firestore room documents, plus computes collision-free
 * strictly increasing sort slots for product reordering.
 */
object LiveSyncCategoryCodec {

    const val MAX_JSON_BYTES = 60_000
    private const val MAX_CUSTOM_CATEGORIES = 100
    private const val MAX_CATEGORY_EDITS = 60
    private const val MAX_ORDER_ENTRIES = 160
    private const val MAX_LEARNED_ENTRIES = 400

    private val compactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun sanitize(config: ListCategoryConfig): ListCategoryConfig {
        val cleanCustoms = config.customCategories
            .asSequence()
            .filter { it.id.isNotBlank() && it.id != FALLBACK_CATEGORY && it.name.isNotBlank() }
            .distinctBy { it.id.trim().take(64) }
            .take(MAX_CUSTOM_CATEGORIES)
            .map { cat ->
                CustomCategory(
                    id = cat.id.trim().take(64),
                    name = cat.name.trim().take(40),
                    icon = cat.icon.trim().take(8).ifEmpty { "🏷️" },
                    colorHex = cat.colorHex.trim().take(16).lowercase().ifEmpty { "#1fa368" },
                )
            }
            .toList()

        val cleanEdits = config.categoryEdits
            .asSequence()
            .filter { it.categoryId.isNotBlank() }
            .distinctBy { it.categoryId.trim().take(64) }
            .take(MAX_CATEGORY_EDITS)
            .map { edit ->
                CategoryEdit(
                    categoryId = edit.categoryId.trim().take(64),
                    name = edit.name?.trim()?.take(40)?.ifEmpty { null },
                    icon = edit.icon?.trim()?.take(8)?.ifEmpty { null },
                    colorHex = edit.colorHex?.trim()?.take(16)?.lowercase()?.ifEmpty { null },
                    hidden = edit.hidden,
                )
            }
            .toList()

        val cleanOrder = config.order
            .asSequence()
            .map { it.trim().take(64) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_ORDER_ENTRIES)
            .toList()

        val cleanLearned = LinkedHashMap<String, String>()
        config.learned.entries
            .sortedBy { it.key }
            .asSequence()
            .take(MAX_LEARNED_ENTRIES)
            .forEach { (k, v) ->
                val ck = k.trim().lowercase().take(100)
                val cv = v.trim().take(64)
                if (ck.isNotEmpty() && cv.isNotEmpty()) {
                    cleanLearned[ck] = cv
                }
            }

        return ListCategoryConfig(
            customCategories = cleanCustoms,
            categoryEdits = cleanEdits,
            learned = cleanLearned,
            order = cleanOrder,
        )
    }

    fun encode(config: ListCategoryConfig): String {
        var current = sanitize(config)
        var encoded = compactJson.encodeToString(current)
        if (encoded.toByteArray(Charsets.UTF_8).size <= MAX_JSON_BYTES) {
            return encoded
        }

        // Progressively trim learned mappings if an unusually large dataset approaches the Firestore field cap
        while (current.learned.isNotEmpty() && encoded.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
            val nextSize = (current.learned.size / 2)
            val trimmedLearned = LinkedHashMap<String, String>()
            current.learned.entries.take(nextSize).forEach { (k, v) -> trimmedLearned[k] = v }
            current = current.copy(learned = trimmedLearned)
            encoded = compactJson.encodeToString(current)
        }

        if (encoded.toByteArray(Charsets.UTF_8).size <= MAX_JSON_BYTES) {
            return encoded
        }

        // Extreme fallback: keep custom categories & order bounded safely under cap
        current = current.copy(
            customCategories = current.customCategories.take(50),
            categoryEdits = current.categoryEdits.take(30),
            learned = emptyMap(),
            order = current.order.take(100),
        )
        return compactJson.encodeToString(current)
    }

    fun decode(raw: String?): ListCategoryConfig? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return runCatching {
            sanitize(compactJson.decodeFromString<ListCategoryConfig>(text))
        }.getOrNull()
    }

    /**
     * Given the current `sortOrder` values of items being reordered within a category (or flat list),
     * returns strictly increasing `sortOrder` slots preserving relative gaps with other categories
     * while resolving any duplicate legacy `sortOrder` values cleanly.
     */
    fun computeReorderedSortSlots(existingSortOrders: List<Int>): List<Int> {
        if (existingSortOrders.isEmpty()) return emptyList()
        val sorted = existingSortOrders.sorted()
        val result = ArrayList<Int>(sorted.size)
        for (slot in sorted) {
            val next = if (result.isEmpty()) slot else maxOf(slot, result.last() + 1)
            result.add(next)
        }
        return result
    }

    /**
     * Decides whether a remote Firestore item snapshot should overwrite the local Room copy.
     *
     * Guarantees that in-flight local writes (`docHasPendingWrites == true`) are never reverted
     * while remote checked-off (`inCart`), completed (`status = COMPLETED`), reordered, or
     * re-categorized updates from other devices always converge once authoritative on the server,
     * even under clock skew.
     */
    fun shouldApplyRemoteItem(
        local: com.keesedip.cartsmart.domain.model.ShoppingItem?,
        remote: com.keesedip.cartsmart.domain.model.ShoppingItem,
        remoteUpdatedBy: String,
        localUid: String,
        snapshotFromServer: Boolean,
        docHasPendingWrites: Boolean,
    ): Boolean {
        if (local == null) return true
        if (docHasPendingWrites) return false
        if (remote.updatedAt > local.updatedAt) return true
        if (snapshotFromServer && remoteUpdatedBy != localUid && local != remote) return true
        if (snapshotFromServer && remoteUpdatedBy == localUid && remote.updatedAt >= local.updatedAt && local != remote) {
            return true
        }
        return false
    }
}
