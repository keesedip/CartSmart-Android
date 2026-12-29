package com.keesedip.cartsmart.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.repository.AddItemOutcome
import com.keesedip.cartsmart.data.repository.CartSmartRepository
import com.keesedip.cartsmart.data.repository.CartSmartSnapshot
import com.keesedip.cartsmart.domain.classifier.DefaultCategories
import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.AppSettings
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class TransientUiState(
    val destination: AppDestination = AppDestination.LIST,
    val queryText: String = "",
    val pendingCategoryOverride: String? = null,
    val showQuickCategoryPicker: Boolean = false,
    val collapsedCategories: Set<String> = emptySet(),
    val showAllHistory: Boolean = false,
    val editingItemId: String? = null,
    val highlightedItemId: String? = null,
    val snackbarEvent: SnackbarEvent? = null,
)

class CartSmartViewModel(
    private val repository: CartSmartRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val transient = MutableStateFlow(TransientUiState())

    val uiState: StateFlow<CartSmartUiState> = combine(
        repository.snapshot,
        settingsRepository.settings,
        transient,
    ) { snap, settings, ui ->
        buildUiState(snap, settings, ui)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CartSmartUiState(),
    )

    private fun buildUiState(
        snap: CartSmartSnapshot,
        settings: AppSettings,
        ui: TransientUiState,
    ): CartSmartUiState {
        val customById = snap.customCategories.associateBy { it.id }
        val hiddenIds = snap.categoryEdits.filterValues { it.hidden }.keys
        val orderedIds = ItemClassifier.computeOrderedCategories(
            customIds = snap.customCategories.map { it.id },
            hiddenIds = hiddenIds,
            savedOrder = snap.savedOrder,
        )

        fun resolveCategoryInfo(id: String): CategoryInfo {
            val builtin = DefaultCategories.BY_ID[id]
            if (builtin != null) {
                val edit = snap.categoryEdits[id]
                return CategoryInfo(
                    id = id,
                    name = edit?.name ?: builtin.id,
                    icon = edit?.icon ?: builtin.icon,
                    colorHex = edit?.colorHex ?: builtin.colorHex,
                    isBuiltin = true,
                    isHidden = edit?.hidden ?: false,
                    hasBuiltinEdits = edit != null && (edit.name != null || edit.icon != null || edit.colorHex != null),
                )
            }
            val custom = customById[id]
            if (custom != null) {
                return CategoryInfo(
                    id = custom.id,
                    name = custom.name,
                    icon = custom.icon,
                    colorHex = custom.colorHex,
                    isBuiltin = false,
                )
            }
            val fallback = DefaultCategories.BY_ID.getValue(FALLBACK_CATEGORY)
            return CategoryInfo(
                id = FALLBACK_CATEGORY,
                name = fallback.id,
                icon = fallback.icon,
                colorHex = fallback.colorHex,
                isBuiltin = true,
            )
        }

        val orderedInfos = orderedIds.map(::resolveCategoryInfo)
        val hiddenInfos = DefaultCategories.ALL
            .map { it.id }
            .filter { it in hiddenIds }
            .map(::resolveCategoryInfo)

        val allCatNamesLower = (orderedInfos + hiddenInfos).associate {
            it.id to it.name.lowercase()
        }

        val openItems = snap.items.filter { it.status == ItemStatus.NEEDS_ACTION }
        val inCartCount = openItems.count { it.inCart }

        val itemsByCategory = openItems.groupBy { item ->
            ItemClassifier.resolveCategory(item.summary, snap.learned, orderedIds)
        }

        val groups = orderedInfos.mapNotNull { catInfo ->
            val rows = itemsByCategory[catInfo.id]
                ?.sortedWith(compareBy<ShoppingItem> { it.inCart }.thenBy { it.sortOrder }.thenBy { it.updatedAt })
                ?: return@mapNotNull null
            CategoryGroupUi(
                category = catInfo,
                items = rows,
                inCartCount = rows.count { it.inCart },
                isCollapsed = catInfo.id in ui.collapsedCategories,
            )
        }

        val openKeys = openItems.map { ItemClassifier.normalizeKey(it.summary) }.toSet()
        val seenHistory = HashSet<String>()
        val recentHistory = snap.items
            .asReversed()
            .filter { it.status == ItemStatus.COMPLETED }
            .filter { item ->
                val k = ItemClassifier.normalizeKey(item.summary)
                k.isNotEmpty() && k !in openKeys && seenHistory.add(k)
            }

        val trimmedQuery = ui.queryText.trim()
        val previewCategory = if (trimmedQuery.isNotEmpty()) {
            val catId = ui.pendingCategoryOverride?.takeIf { it in orderedIds }
                ?: ItemClassifier.resolveCategory(trimmedQuery, snap.learned, orderedIds)
            resolveCategoryInfo(catId)
        } else {
            null
        }

        val suggestions = if (trimmedQuery.length >= 2) {
            val lowerQ = trimmedQuery.lowercase()
            recentHistory
                .filter { item ->
                    item.summary.lowercase().contains(lowerQ) ||
                        ItemClassifier.normalizeKey(item.summary).contains(lowerQ)
                }
                .take(5)
                .map { item ->
                    val catId = ItemClassifier.resolveCategory(item.summary, snap.learned, orderedIds)
                    SuggestionUi(item = item, category = resolveCategoryInfo(catId))
                }
        } else {
            emptyList()
        }

        val editingItem = ui.editingItemId?.let { id -> snap.items.firstOrNull { it.id == id } }

        return CartSmartUiState(
            destination = ui.destination,
            settings = settings,
            groups = groups,
            orderedCategories = orderedInfos,
            hiddenCategories = hiddenInfos,
            allCategoryNamesLower = allCatNamesLower,
            recentHistory = recentHistory,
            showAllHistory = ui.showAllHistory,
            openCount = openItems.size,
            inCartCount = inCartCount,
            learned = snap.learned,
            queryText = ui.queryText,
            previewCategory = previewCategory,
            pendingCategoryOverride = ui.pendingCategoryOverride,
            showQuickCategoryPicker = ui.showQuickCategoryPicker,
            suggestions = suggestions,
            editingItem = editingItem,
            highlightedItemId = ui.highlightedItemId,
            snackbarEvent = ui.snackbarEvent,
        )
    }

    fun navigateTo(destination: AppDestination) {
        transient.update {
            it.copy(
                destination = destination,
                showQuickCategoryPicker = false,
            )
        }
    }

    fun onQueryChanged(value: String) {
        transient.update {
            it.copy(
                queryText = value,
                pendingCategoryOverride = if (value.isBlank()) null else it.pendingCategoryOverride,
                showQuickCategoryPicker = if (value.isBlank()) false else it.showQuickCategoryPicker,
            )
        }
    }

    fun toggleQuickCategoryPicker() {
        transient.update { it.copy(showQuickCategoryPicker = !it.showQuickCategoryPicker) }
    }

    fun selectQuickCategoryOverride(categoryId: String) {
        transient.update {
            it.copy(
                pendingCategoryOverride = categoryId,
                showQuickCategoryPicker = false,
            )
        }
    }

    fun submitNewItem(explicitText: String? = null) {
        val current = transient.value
        val text = (explicitText ?: current.queryText).trim()
        if (text.isEmpty()) return

        val overrideCat = if (explicitText == null) current.pendingCategoryOverride else null
        transient.update {
            it.copy(
                queryText = "",
                pendingCategoryOverride = null,
                showQuickCategoryPicker = false,
            )
        }

        viewModelScope.launch {
            when (val outcome = repository.addOrUpdateItem(text, overrideCat)) {
                is AddItemOutcome.UpdatedExisting -> {
                    flashItem(outcome.itemId)
                    showSnackbar("Aktualisiert: ${outcome.summary}")
                }
                is AddItemOutcome.AlreadyOpen -> {
                    flashItem(outcome.itemId)
                    showSnackbar("„${outcome.summary}“ steht bereits auf der Liste")
                }
                is AddItemOutcome.Added, is AddItemOutcome.Reactivated, null -> Unit
            }
        }
    }

    private fun flashItem(itemId: String) {
        transient.update { it.copy(highlightedItemId = itemId) }
        viewModelScope.launch {
            delay(1_100)
            transient.update {
                if (it.highlightedItemId == itemId) it.copy(highlightedItemId = null) else it
            }
        }
    }

    fun toggleGroupCollapsed(categoryId: String) {
        transient.update { state ->
            val next = state.collapsedCategories.toMutableSet()
            if (!next.add(categoryId)) next.remove(categoryId)
            state.copy(collapsedCategories = next)
        }
    }

    fun toggleCart(itemId: String) {
        viewModelScope.launch { repository.toggleCart(itemId) }
    }

    fun checkoutInCart() {
        viewModelScope.launch {
            val completedIds = repository.checkoutInCart()
            if (completedIds.isNotEmpty()) {
                val label = if (completedIds.size == 1) {
                    "1 Artikel abgehakt"
                } else {
                    "${completedIds.size} Artikel abgehakt"
                }
                showSnackbar(
                    message = label,
                    actionLabel = "Rückgängig",
                    undoCheckoutIds = completedIds,
                )
            }
        }
    }

    fun undoCheckout(itemIds: List<String>) {
        viewModelScope.launch { repository.undoCheckout(itemIds) }
    }

    fun clearCart() {
        viewModelScope.launch { repository.clearCart() }
    }

    fun openEditItem(itemId: String) {
        transient.update { it.copy(editingItemId = itemId) }
    }

    fun closeEditItem() {
        transient.update { it.copy(editingItemId = null) }
    }

    fun saveEditItem(
        itemId: String,
        newSummary: String,
        newNote: String,
        selectedCategoryId: String,
        resetLearned: Boolean = false,
    ) {
        closeEditItem()
        viewModelScope.launch {
            repository.updateItem(itemId, newSummary, newNote, selectedCategoryId, resetLearned)
        }
    }

    fun unlearnItem(summary: String) {
        viewModelScope.launch { repository.unlearnItem(summary) }
    }

    fun deleteItem(itemId: String) {
        closeEditItem()
        viewModelScope.launch { repository.deleteItem(itemId) }
    }

    fun reorderItemsInCategory(orderedItemIds: List<String>) {
        viewModelScope.launch {
            repository.reorderItemsInCategory(orderedItemIds)
        }
    }

    fun moveItemInCategory(itemId: String, direction: Int, categoryItemIds: List<String>) {
        viewModelScope.launch {
            repository.moveItemWithinCategory(itemId, direction, categoryItemIds)
        }
    }

    fun toggleShowAllHistory() {
        transient.update { it.copy(showAllHistory = !it.showAllHistory) }
    }

    fun moveCategory(categoryId: String, direction: Int) {
        val currentOrder = uiState.value.orderedCategories.map { it.id }.toMutableList()
        val idx = currentOrder.indexOf(categoryId)
        val target = idx + direction
        if (idx < 0 || target !in currentOrder.indices) return
        val moved = currentOrder.removeAt(idx)
        currentOrder.add(target, moved)
        viewModelScope.launch { repository.saveCategoryOrder(currentOrder) }
    }

    fun saveCategory(editingId: String?, name: String, icon: String, colorHex: String) {
        viewModelScope.launch {
            if (editingId == null) {
                repository.addCustomCategory(name, icon, colorHex)
            } else {
                repository.editCategory(editingId, name, icon, colorHex)
            }
        }
    }

    fun resetBuiltinCategory(categoryId: String) {
        viewModelScope.launch { repository.resetBuiltinCategory(categoryId) }
    }

    fun removeCategory(categoryId: String) {
        viewModelScope.launch { repository.removeCategory(categoryId) }
    }

    fun restoreCategory(categoryId: String) {
        viewModelScope.launch { repository.restoreCategory(categoryId) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setShowHistory(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowHistory(enabled) }
    }

    fun setTapRowToCheck(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTapRowToCheck(enabled) }
    }

    fun setCompactMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCompactMode(enabled) }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String, merge: Boolean) {
        viewModelScope.launch {
            runCatching { repository.importBackupJson(rawJson, merge) }
                .onSuccess { summary ->
                    val modeText = if (summary.merged) "zusammengeführt" else "wiederhergestellt"
                    showSnackbar("Offline-Sync $modeText (${summary.itemCount} Artikel)")
                }
                .onFailure { err ->
                    showSnackbar("Import fehlgeschlagen: ${err.message ?: "Ungültige Datei"}")
                }
        }
    }

    fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        undoCheckoutIds: List<String>? = null,
    ) {
        transient.update {
            it.copy(
                snackbarEvent = SnackbarEvent(
                    message = message,
                    actionLabel = actionLabel,
                    undoCheckoutIds = undoCheckoutIds,
                )
            )
        }
    }

    fun consumeSnackbar(eventId: Long) {
        transient.update { state ->
            if (state.snackbarEvent?.id == eventId) state.copy(snackbarEvent = null) else state
        }
    }

    class Factory(
        private val repository: CartSmartRepository,
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CartSmartViewModel(repository, settingsRepository) as T
        }
    }
}
