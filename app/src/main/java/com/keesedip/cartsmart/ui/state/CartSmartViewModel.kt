package com.keesedip.cartsmart.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.repository.AddItemOutcome
import com.keesedip.cartsmart.data.repository.CartSmartRepository
import com.keesedip.cartsmart.data.repository.CartSmartSnapshot
import com.keesedip.cartsmart.data.sync.RoomSyncStatus
import com.keesedip.cartsmart.domain.classifier.DefaultCategories
import com.keesedip.cartsmart.domain.classifier.ItemClassifier
import com.keesedip.cartsmart.domain.model.AppSettings
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.FALLBACK_CATEGORY
import com.keesedip.cartsmart.domain.model.FLAT_LIST_CATEGORY_ID
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ThemeMode
import com.keesedip.cartsmart.domain.sync.LiveSyncInviteCodec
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
    val isLiveSyncBusy: Boolean = false,
    val snackbarEvent: SnackbarEvent? = null,
)

class CartSmartViewModel(
    private val repository: CartSmartRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val transient = MutableStateFlow(TransientUiState())

    init {
        viewModelScope.launch { repository.ensureDefaultListExists() }
    }

    val uiState: StateFlow<CartSmartUiState> = combine(
        repository.snapshot,
        settingsRepository.settings,
        repository.roomStatuses,
        transient,
    ) { snap, settings, roomStatuses, ui ->
        buildUiState(snap, settings, roomStatuses, ui)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CartSmartUiState(),
    )

    private fun buildUiState(
        snap: CartSmartSnapshot,
        settings: AppSettings,
        roomStatuses: Map<String, RoomSyncStatus>,
        ui: TransientUiState,
    ): CartSmartUiState {
        val activeList = snap.lists.firstOrNull { it.id == settings.activeListId } ?: snap.lists.first()
        val activeSyncStatus = roomStatuses[activeList.id]
        val currentUid = repository.currentSyncUid()
        val isSyncOwner = activeList.isShared &&
            !activeList.syncOwnerUid.isNullOrBlank() &&
            activeList.syncOwnerUid == currentUid

        val listsUi = snap.lists.map { list ->
            val listOpen = snap.items.filter { it.listId == list.id && it.status == ItemStatus.NEEDS_ACTION }
            ShoppingListUi(
                list = list,
                openCount = listOpen.size,
                inCartCount = listOpen.count { it.inCart },
            )
        }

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

        val activeItems = snap.items.filter { it.listId == activeList.id }
        val openItems = activeItems.filter { it.status == ItemStatus.NEEDS_ACTION }
        val inCartCount = openItems.count { it.inCart }

        val categorizationEnabled = activeList.categorizationEnabled
        val groups = if (categorizationEnabled) {
            val itemsByCategory = openItems.groupBy { item ->
                ItemClassifier.resolveCategory(item.summary, snap.learned, orderedIds)
            }
            orderedInfos.mapNotNull { catInfo ->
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
        } else if (openItems.isNotEmpty()) {
            val sortedOpen = openItems.sortedWith(
                compareBy<ShoppingItem> { it.inCart }.thenBy { it.sortOrder }.thenBy { it.updatedAt }
            )
            listOf(
                CategoryGroupUi(
                    category = CategoryInfo(
                        id = FLAT_LIST_CATEGORY_ID,
                        name = activeList.name,
                        icon = activeList.icon,
                        colorHex = "#1FA368",
                        isBuiltin = true,
                    ),
                    items = sortedOpen,
                    inCartCount = inCartCount,
                    isCollapsed = false,
                )
            )
        } else {
            emptyList()
        }

        val openKeys = openItems.map { ItemClassifier.normalizeKey(it.summary) }.toSet()
        val seenHistory = HashSet<String>()
        val recentHistory = activeItems
            .asReversed()
            .filter { it.status == ItemStatus.COMPLETED }
            .filter { item ->
                val k = ItemClassifier.normalizeKey(item.summary)
                k.isNotEmpty() && k !in openKeys && seenHistory.add(k)
            }

        val trimmedQuery = ui.queryText.trim()
        val previewCategory = if (categorizationEnabled && trimmedQuery.isNotEmpty()) {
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

        val learnedEntries = snap.learned.entries
            .sortedBy { it.key }
            .map { (k, catId) -> LearnedEntryUi(k, resolveCategoryInfo(catId)) }

        return CartSmartUiState(
            destination = ui.destination,
            settings = settings,
            lists = listsUi,
            activeList = activeList,
            activeListSyncStatus = activeSyncStatus,
            isActiveListSyncOwner = isSyncOwner,
            isLiveSyncBusy = ui.isLiveSyncBusy,
            groups = groups,
            orderedCategories = orderedInfos,
            hiddenCategories = hiddenInfos,
            allCategoryNamesLower = allCatNamesLower,
            recentHistory = recentHistory,
            showAllHistory = ui.showAllHistory,
            openCount = openItems.size,
            inCartCount = inCartCount,
            learned = snap.learned,
            learnedEntries = learnedEntries,
            queryText = ui.queryText,
            previewCategory = previewCategory,
            pendingCategoryOverride = if (categorizationEnabled) ui.pendingCategoryOverride else null,
            showQuickCategoryPicker = categorizationEnabled && ui.showQuickCategoryPicker,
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

    // Multi-list management
    fun selectList(listId: String) {
        viewModelScope.launch {
            settingsRepository.setActiveListId(listId)
            transient.update {
                it.copy(
                    queryText = "",
                    pendingCategoryOverride = null,
                    showQuickCategoryPicker = false,
                    showAllHistory = false,
                )
            }
        }
    }

    fun createList(name: String, icon: String, categorizationEnabled: Boolean = true) {
        viewModelScope.launch {
            val newId = repository.createList(name, icon, categorizationEnabled)
            if (newId != null) {
                settingsRepository.setActiveListId(newId)
                showSnackbar("Liste „${name.trim()}“ erstellt")
            }
        }
    }

    fun updateList(listId: String, name: String, icon: String, categorizationEnabled: Boolean? = null) {
        viewModelScope.launch {
            repository.updateList(listId, name, icon, categorizationEnabled)
        }
    }

    fun setListCategorizationEnabled(listId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setListCategorizationEnabled(listId, enabled)
            if (!enabled && uiState.value.activeList.id == listId) {
                transient.update {
                    it.copy(
                        pendingCategoryOverride = null,
                        showQuickCategoryPicker = false,
                    )
                }
            }
        }
    }

    fun deleteList(listId: String) {
        viewModelScope.launch {
            val fallbackId = repository.deleteList(listId)
            if (fallbackId != null && uiState.value.activeList.id == listId) {
                settingsRepository.setActiveListId(fallbackId)
            }
            showSnackbar("Liste gelöscht")
        }
    }

    // Composer & voice input
    fun onQueryChanged(value: String) {
        transient.update {
            it.copy(
                queryText = value,
                pendingCategoryOverride = if (value.isBlank()) null else it.pendingCategoryOverride,
                showQuickCategoryPicker = if (value.isBlank()) false else it.showQuickCategoryPicker,
            )
        }
    }

    fun clearQuery() {
        transient.update {
            it.copy(
                queryText = "",
                pendingCategoryOverride = null,
                showQuickCategoryPicker = false,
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

        val activeListId = uiState.value.activeList.id
        val overrideCat = if (explicitText == null) current.pendingCategoryOverride else null
        transient.update {
            it.copy(
                queryText = "",
                pendingCategoryOverride = null,
                showQuickCategoryPicker = false,
            )
        }

        viewModelScope.launch {
            when (val outcome = repository.addOrUpdateItem(activeListId, text, overrideCat)) {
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

    fun submitSpokenText(spoken: String) {
        val parts = spoken
            .split(Regex("[,;]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        if (parts.size == 1) {
            submitNewItem(parts.first())
            return
        }
        val activeListId = uiState.value.activeList.id
        viewModelScope.launch {
            parts.forEach { part ->
                repository.addOrUpdateItem(activeListId, part)
            }
            showSnackbar("${parts.size} Artikel per Sprache hinzugefügt")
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
        val listId = uiState.value.activeList.id
        viewModelScope.launch {
            val completedIds = repository.checkoutInCart(listId)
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
        val listId = uiState.value.activeList.id
        viewModelScope.launch { repository.clearCart(listId) }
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
        targetListId: String? = null,
        resetLearned: Boolean = false,
    ) {
        closeEditItem()
        viewModelScope.launch {
            repository.updateItem(itemId, newSummary, newNote, selectedCategoryId, targetListId, resetLearned)
        }
    }

    fun deleteItem(itemId: String) {
        closeEditItem()
        viewModelScope.launch { repository.deleteItem(itemId) }
    }

    fun removeFromHistory(item: ShoppingItem) {
        viewModelScope.launch {
            repository.deleteItem(item.id)
            showSnackbar("„${item.summary}“ aus dem Verlauf entfernt")
        }
    }

    fun clearActiveListHistory() {
        val listId = uiState.value.activeList.id
        viewModelScope.launch {
            repository.clearHistoryForList(listId)
            showSnackbar("Verlauf geleert")
        }
    }

    fun reorderItemsInCategory(orderedItemIds: List<String>) {
        viewModelScope.launch {
            repository.reorderItemsInCategory(orderedItemIds)
        }
    }

    fun moveItemInCategory(itemId: String, direction: Int, categoryItemIds: List<String>) {
        val idx = categoryItemIds.indexOf(itemId)
        val target = idx + direction
        if (idx < 0 || target !in categoryItemIds.indices) return
        val reordered = categoryItemIds.toMutableList()
        val moved = reordered.removeAt(idx)
        reordered.add(target, moved)
        reorderItemsInCategory(reordered)
    }

    fun toggleShowAllHistory() {
        transient.update { it.copy(showAllHistory = !it.showAllHistory) }
    }

    // Store route & categories
    fun moveCategory(categoryId: String, direction: Int) {
        val currentOrder = uiState.value.orderedCategories.map { it.id }.toMutableList()
        val idx = currentOrder.indexOf(categoryId)
        val target = idx + direction
        if (idx < 0 || target !in currentOrder.indices) return
        val moved = currentOrder.removeAt(idx)
        currentOrder.add(target, moved)
        viewModelScope.launch { repository.saveCategoryOrder(currentOrder) }
    }

    fun saveCategoryOrder(orderedIds: List<String>) {
        viewModelScope.launch { repository.saveCategoryOrder(orderedIds) }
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

    // Learned overrides management
    fun removeLearnedKey(itemKey: String) {
        viewModelScope.launch { repository.removeLearnedKey(itemKey) }
    }

    fun clearAllLearned() {
        viewModelScope.launch {
            repository.clearAllLearned()
            showSnackbar("Alle gelernten Zuordnungen zurückgesetzt")
        }
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setShowHeaderProgress(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowHeaderProgress(enabled) }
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

    // Live-Sync (Firebase Firestore + Messenger Invite Link/Code)
    fun shareActiveListLive(onShareTextReady: (String) -> Unit) {
        val activeId = uiState.value.activeList.id
        transient.update { it.copy(isLiveSyncBusy = true) }
        viewModelScope.launch {
            runCatching { repository.shareList(activeId) }
                .onSuccess { result ->
                    transient.update { it.copy(isLiveSyncBusy = false) }
                    onShareTextReady(result.shareMessage)
                    if (result.newlyCreated) {
                        showSnackbar("Live-Sync aktiviert – Einladung bereit zum Teilen")
                    }
                }
                .onFailure { err ->
                    transient.update { it.copy(isLiveSyncBusy = false) }
                    showSnackbar("Live-Sync fehlgeschlagen: ${err.message ?: "Bitte Internetverbindung prüfen"}")
                }
        }
    }

    fun joinSharedListFromInput(rawInput: String, onJoined: () -> Unit = {}) {
        val invite = LiveSyncInviteCodec.parse(rawInput)
        if (invite == null) {
            showSnackbar("Ungültiger Einladungscode oder Link")
            return
        }
        transient.update { it.copy(isLiveSyncBusy = true) }
        viewModelScope.launch {
            runCatching { repository.joinSharedList(invite) }
                .onSuccess { joined ->
                    settingsRepository.setActiveListId(joined.listId)
                    transient.update { it.copy(isLiveSyncBusy = false, destination = AppDestination.LIST) }
                    onJoined()
                    if (joined.alreadyJoined) {
                        showSnackbar("Liste „${joined.listName}“ ist bereits verbunden")
                    } else {
                        showSnackbar("Verbunden mit „${joined.listName}“ (Live-Sync aktiv)")
                    }
                }
                .onFailure { err ->
                    transient.update { it.copy(isLiveSyncBusy = false) }
                    showSnackbar("Beitritt fehlgeschlagen: ${err.message ?: "Code ungültig oder offline"}")
                }
        }
    }

    fun stopOrLeaveActiveListSync(deleteRoomIfOwner: Boolean) {
        val list = uiState.value.activeList
        if (!list.isShared) return
        transient.update { it.copy(isLiveSyncBusy = true) }
        viewModelScope.launch {
            runCatching { repository.stopOrLeaveSync(list.id, deleteRoomIfOwner) }
                .onSuccess {
                    transient.update { it.copy(isLiveSyncBusy = false) }
                    showSnackbar(
                        if (deleteRoomIfOwner) {
                            "Live-Sync beendet (lokale Kopie behalten)"
                        } else {
                            "Geteilte Liste getrennt (lokale Kopie behalten)"
                        }
                    )
                }
                .onFailure { err ->
                    transient.update { it.copy(isLiveSyncBusy = false) }
                    showSnackbar("Trennen fehlgeschlagen: ${err.message}")
                }
        }
    }

    // Sharing & Offline Sync
    fun formatActiveListAsPlainText(): String {
        val current = uiState.value
        val sb = StringBuilder()
        sb.append("${current.activeList.icon} ${current.activeList.name}\n")
        if (current.groups.isEmpty()) {
            sb.append("Alles erledigt!")
            return sb.toString()
        }
        val showCategories = current.activeList.categorizationEnabled
        if (!showCategories) sb.append("\n")
        for (group in current.groups) {
            if (showCategories) {
                sb.append("\n${group.category.icon} ${group.category.name}\n")
            }
            for (item in group.items) {
                val mark = if (item.inCart) "☑" else "☐"
                val noteSuffix = if (item.note.isNotBlank()) " (${item.note})" else ""
                sb.append("$mark ${item.summary}$noteSuffix\n")
            }
        }
        return sb.toString().trim()
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String, merge: Boolean) {
        viewModelScope.launch {
            runCatching { repository.importBackupJson(rawJson, merge) }
                .onSuccess { summary ->
                    val modeText = if (summary.merged) "zusammengeführt" else "wiederhergestellt"
                    showSnackbar("Offline-Sync $modeText (${summary.listCount} Listen, ${summary.itemCount} Artikel)")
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
