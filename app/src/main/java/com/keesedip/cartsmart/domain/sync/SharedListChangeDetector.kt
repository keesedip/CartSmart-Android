package com.keesedip.cartsmart.domain.sync

import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ListCategoryConfig
import com.keesedip.cartsmart.domain.model.ShoppingItem

sealed interface SharedListChangeEvent {
    data class ItemsAdded(val summaries: List<String>) : SharedListChangeEvent
    data class CheckoutCompleted(val summaries: List<String>) : SharedListChangeEvent
    data class CategoriesChanged(val orderOnly: Boolean) : SharedListChangeEvent
    data object ItemOrderChanged : SharedListChangeEvent
}

data class FormattedNotification(
    val title: String,
    val body: String,
    val expandedBody: String? = null,
    val kindOrdinal: Int,
)

/**
 * Pure-Kotlin detector and formatter for external shared-list changes that should notify the user:
 * - New (or reactivated) items added by another member
 * - Shopping checkout completed (items transitioned from open to COMPLETED) by another member
 * - Categories or category store-route order modified by another member
 * - Product sort order modified by another member
 */
object SharedListChangeDetector {

    fun detectCategoryChange(
        localCategorizationEnabled: Boolean,
        localUseDefaultCategories: Boolean,
        localConfig: ListCategoryConfig,
        remoteCategorizationEnabled: Boolean,
        remoteUseDefaultCategories: Boolean,
        remoteConfig: ListCategoryConfig,
    ): SharedListChangeEvent.CategoriesChanged? {
        val cleanLocal = LiveSyncCategoryCodec.sanitize(localConfig)
        val cleanRemote = LiveSyncCategoryCodec.sanitize(remoteConfig)

        val modeChanged = localCategorizationEnabled != remoteCategorizationEnabled ||
            localUseDefaultCategories != remoteUseDefaultCategories
        val structureChanged = cleanLocal.customCategories != cleanRemote.customCategories ||
            cleanLocal.categoryEdits != cleanRemote.categoryEdits ||
            cleanLocal.learned != cleanRemote.learned
        val orderChanged = cleanLocal.order != cleanRemote.order

        return when {
            modeChanged || structureChanged -> SharedListChangeEvent.CategoriesChanged(orderOnly = false)
            orderChanged -> SharedListChangeEvent.CategoriesChanged(orderOnly = true)
            else -> null
        }
    }

    fun detectItemChanges(
        localById: Map<String, ShoppingItem>,
        remoteApplied: List<Pair<ShoppingItem, String>>,
        localUid: String,
    ): List<SharedListChangeEvent> {
        val addedSummaries = mutableListOf<String>()
        val completedSummaries = mutableListOf<String>()
        var itemOrderChanged = false

        for ((remote, remoteUpdatedBy) in remoteApplied) {
            if (remoteUpdatedBy.isBlank() || remoteUpdatedBy == localUid) continue
            val local = localById[remote.id]

            when {
                remote.status == ItemStatus.NEEDS_ACTION &&
                    (local == null || local.status == ItemStatus.COMPLETED) -> {
                    addedSummaries += remote.summary
                }

                remote.status == ItemStatus.COMPLETED &&
                    local != null &&
                    local.status == ItemStatus.NEEDS_ACTION -> {
                    completedSummaries += remote.summary
                }

                remote.status == ItemStatus.NEEDS_ACTION &&
                    local != null &&
                    local.status == ItemStatus.NEEDS_ACTION &&
                    local.sortOrder != remote.sortOrder -> {
                    itemOrderChanged = true
                }
            }
        }

        val events = mutableListOf<SharedListChangeEvent>()
        if (addedSummaries.isNotEmpty()) {
            events += SharedListChangeEvent.ItemsAdded(addedSummaries)
        }
        if (completedSummaries.isNotEmpty()) {
            events += SharedListChangeEvent.CheckoutCompleted(completedSummaries)
        }
        if (itemOrderChanged) {
            events += SharedListChangeEvent.ItemOrderChanged
        }
        return events
    }

    fun formatNotification(
        listName: String,
        listIcon: String,
        event: SharedListChangeEvent,
    ): FormattedNotification {
        val cleanName = listName.trim().ifEmpty { "Geteilte Liste" }
        val title = if (listIcon.isNotBlank()) "${listIcon.trim()} $cleanName" else cleanName

        return when (event) {
            is SharedListChangeEvent.ItemsAdded -> {
                val items = event.summaries.map { it.trim() }.filter { it.isNotEmpty() }
                val body = when (items.size) {
                    0 -> "Neue Artikel wurden hinzugefügt"
                    1 -> "Neu hinzugefügt: ${items.first()}"
                    2, 3 -> "${items.size} neue Artikel: ${items.joinToString(", ")}"
                    else -> "${items.size} neue Artikel: ${items.take(3).joinToString(", ")} +${items.size - 3} weitere"
                }
                val expanded = if (items.size > 3) {
                    "Neu hinzugefügt (${items.size}): ${items.joinToString(", ")}"
                } else {
                    null
                }
                FormattedNotification(
                    title = title,
                    body = body,
                    expandedBody = expanded,
                    kindOrdinal = 1,
                )
            }

            is SharedListChangeEvent.CheckoutCompleted -> {
                val items = event.summaries.map { it.trim() }.filter { it.isNotEmpty() }
                val body = when (items.size) {
                    0 -> "Einkauf wurde abgeschlossen"
                    1 -> "Einkauf abgeschlossen: ${items.first()} abgehakt"
                    2, 3 -> "Einkauf abgeschlossen: ${items.size} Artikel abgehakt (${items.joinToString(", ")})"
                    else -> "Einkauf abgeschlossen: ${items.size} Artikel abgehakt"
                }
                val expanded = if (items.size > 3) {
                    "Einkauf abgeschlossen (${items.size} Artikel): ${items.joinToString(", ")}"
                } else {
                    null
                }
                FormattedNotification(
                    title = title,
                    body = body,
                    expandedBody = expanded,
                    kindOrdinal = 2,
                )
            }

            is SharedListChangeEvent.CategoriesChanged -> {
                val body = if (event.orderOnly) {
                    "Kategorien-Reihenfolge (Ladenweg) wurde geändert"
                } else {
                    "Kategorien wurden geändert"
                }
                FormattedNotification(
                    title = title,
                    body = body,
                    expandedBody = null,
                    kindOrdinal = 3,
                )
            }

            SharedListChangeEvent.ItemOrderChanged -> FormattedNotification(
                title = title,
                body = "Artikel-Reihenfolge wurde geändert",
                expandedBody = null,
                kindOrdinal = 4,
            )
        }
    }
}
