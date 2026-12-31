package com.keesedip.cartsmart.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.repository.AddItemOutcome
import com.keesedip.cartsmart.data.repository.CartSmartRepository
import com.keesedip.cartsmart.data.repository.CartSmartSnapshot
import com.keesedip.cartsmart.data.repository.UpdateItemOutcome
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

    private data class ResolvedListCategories(
        val orderedIds: List<String>,
        val orderedInfos: List<CategoryInfo>,
        val hiddenInfos: List<CategoryInfo>,
        val allNamesLower: Map<String, String>,
        val customCategories: List<com.keesedip.cartsmart.domain.model.CustomCategory>,
        val learned: Map<String, String>,
        val infoById: Map<String, CategoryInfo>,
    )

    private fun resolveCategoriesForList(
        list: com.keesedip.cartsmart.domain.model.ShoppingList,
        snap: CartSmartSnapshot,
    ): ResolvedListCategories {
        val customs = snap.customCategoriesByList[list.id].orEmpty()
        val edits = snap.categoryEditsByList[list.id].orEmpty()
        val savedOrder = snap.savedOrderByList[list.id].orEmpty()
        val learned = snap.learnedByList[list.id].orEmpty()
        val customById = customs.associateBy { it.id }
        val hiddenIds = edits.filterValues { it.hidden }.keys

        val orderedIds = ItemClassifier.computeOrderedCategories(
            customIds = customs.map { it.id },
            hiddenIds = hiddenIds,
            savedOrder = savedOrder,
            useDefaultCategories = list.useDefaultCategories,
        )

        fun resolveCategoryInfo(id: String): CategoryInfo {
            val builtin = DefaultCategories.BY_ID[id]
            if (builtin != null) {
                val edit = edits[id]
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
        val hiddenInfos = if (list.useDefaultCategories) {
            DefaultCategories.ALL
                .map { it.id }
                .filter { it in hiddenIds }
                .map(::resolveCategoryInfo)
        } else {
            emptyList()
        }
        val allNamesLower = (orderedInfos + hiddenInfos).associate {
            it.id to it.name.lowercase()
        }
        val infoById = (orderedInfos + hiddenInfos).associateBy { it.id }

        return ResolvedListCategories(
            orderedIds = orderedIds,
            orderedInfos = orderedInfos,
            hiddenInfos = hiddenInfos,
            allNamesLower = allNamesLower,
            customCategories = customs,
            learned = learned,
            infoById = infoById,
        )
    }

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

        val resolvedByList = snap.lists.associate { list ->
            list.id to resolveCategoriesForList(list, snap)
        }
        val activeCatData = resolvedByList.getValue(activeList.id)
        val orderedIds = activeCatData.orderedIds
        val orderedInfos = activeCatData.orderedInfos
        val hiddenInfos = activeCatData.hiddenInfos
        val activeLearned = activeCatData.learned
        val activeCustoms = activeCatData.customCategories
        val useDefaultCategories = activeList.useDefaultCategories

        val fallbackInfo = orderedInfos.firstOrNull { it.id == FALLBACK_CATEGORY }
            ?: run {
                val fb = DefaultCategories.BY_ID.getValue(FALLBACK_CATEGORY)
                CategoryInfo(FALLBACK_CATEGORY, fb.id, fb.icon, fb.colorHex, isBuiltin = true)
            }
        fun activeInfo(id: String): CategoryInfo = activeCatData.infoById[id] ?: fallbackInfo

        val activeItems = snap.items.filter { it.listId == activeList.id }
        val openItems = activeItems.filter { it.status == ItemStatus.NEEDS_ACTION }
        val openItemsByList = snap.items
            .filter { it.status == ItemStatus.NEEDS_ACTION }
            .groupBy { it.listId }
        val inCartCount = openItems.count { it.inCart }

        fun resolveActiveItemCat(item: ShoppingItem): String = ItemClassifier.resolveItemCategory(
            summary = item.summary,
            explicitCategoryId = item.categoryId,
            learned = activeLearned,
            orderedCategories = orderedIds,
            useDefaultCategories = useDefaultCategories,
            customCategories = activeCustoms,
        )

        val categorizationEnabled = activeList.categorizationEnabled
        val groups = if (categorizationEnabled) {
            val itemsByCategory = openItems.groupBy(::resolveActiveItemCat)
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

        // Order completed items by most recently checked off so synced check-offs immediately appear first
        val completedSorted = activeItems
            .filter { it.status == ItemStatus.COMPLETED }
            .sortedByDescending { it.updatedAt }

        val recentHistory = if (categorizationEnabled) {
            val openKeyCats = openItems.map {
                ItemClassifier.normalizeKey(it.summary) to resolveActiveItemCat(it)
            }.toSet()
            val seenHistory = HashSet<Pair<String, String>>()
            completedSorted.filter { item ->
                val k = ItemClassifier.normalizeKey(item.summary)
                val c = resolveActiveItemCat(item)
                k.isNotEmpty() && (k to c) !in openKeyCats && seenHistory.add(k to c)
            }
        } else {
            val openKeys = openItems.map { ItemClassifier.normalizeKey(it.summary) }.toSet()
            val seenHistory = HashSet<String>()
            completedSorted.filter { item ->
                val k = ItemClassifier.normalizeKey(item.summary)
                k.isNotEmpty() && k !in openKeys && seenHistory.add(k)
            }
        }

        val recentHistoryCategories = if (categorizationEnabled) {
            recentHistory.associate { item -> item.id to activeInfo(resolveActiveItemCat(item)) }
        } else {
            emptyMap()
        }

        val trimmedQuery = ui.queryText.trim()
        val queryKey = ItemClassifier.normalizeKey(trimmedQuery)
        val previewCategory = if (categorizationEnabled && trimmedQuery.isNotEmpty()) {
            val catId = ui.pendingCategoryOverride?.takeIf { it in orderedIds }
                ?: ItemClassifier.resolveCategory(
                    summary = trimmedQuery,
                    learned = activeLearned,
                    orderedCategories = orderedIds,
                    useDefaultCategories = useDefaultCategories,
                    customCategories = activeCustoms,
                )
            activeInfo(catId)
        } else {
            null
        }

        val occupiedCategoriesForQuery = if (categorizationEnabled && queryKey.isNotEmpty()) {
            openItems
                .filter { ItemClassifier.normalizeKey(it.summary) == queryKey }
                .map(::resolveActiveItemCat)
                .toSet()
        } else {
            emptySet()
        }

        val previewDuplicateInCategory = when {
            queryKey.isEmpty() -> false
            categorizationEnabled -> previewCategory?.id in occupiedCategoriesForQuery
            else -> openItems.any { ItemClassifier.normalizeKey(it.summary) == queryKey }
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
                    val catInfo = recentHistoryCategories[item.id] ?: activeInfo(resolveActiveItemCat(item))
                    SuggestionUi(item = item, category = catInfo)
                }
        } else {
            emptyList()
        }

        val editingItem = ui.editingItemId?.let { id -> snap.items.firstOrNull { it.id == id } }

        val learnedEntries = activeLearned.entries
            .sortedBy { it.key }
            .map { (k, catId) -> LearnedEntryUi(k, activeInfo(catId)) }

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
            orderedCategoriesByList = resolvedByList.mapValues { it.value.orderedInfos },
            customCategoriesByList = resolvedByList.mapValues { it.value.customCategories },
            hiddenCategories = hiddenInfos,
            allCategoryNamesLower = activeCatData.allNamesLower,
            recentHistory = recentHistory,
            recentHistoryCategories = recentHistoryCategories,
            openItemsByList = openItemsByList,
            showAllHistory = ui.showAllHistory,
            openCount = openItems.size,
            inCartCount = inCartCount,
            learned = activeLearned,
            learnedByList = resolvedByList.mapValues { it.value.learned },
            learnedEntries = learnedEntries,
            queryText = ui.queryText,
            previewCategory = previewCategory,
            previewDuplicateInCategory = previewDuplicateInCategory,
            occupiedCategoriesForQuery = occupiedCategoriesForQuery,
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
        val currentId = uiState.value.activeList.id
        val targetList = uiState.value.lists.firstOrNull { it.list.id == listId }?.list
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
            if (targetList != null && targetList.id != currentId) {
                showSnackbar("Aktive Liste: ${targetList.icon} ${targetList.name}")
            }
        }
    }

    fun createList(
        name: String,
        icon: String,
        categorizationEnabled: Boolean = true,
        useDefaultCategories: Boolean = true,
    ) {
        viewModelScope.launch {
            val newId = repository.createList(name, icon, categorizationEnabled, useDefaultCategories)
            if (newId != null) {
                settingsRepository.setActiveListId(newId)
                showSnackbar("Liste „${name.trim()}“ erstellt")
            }
        }
    }

    fun updateList(
        listId: String,
        name: String,
        icon: String,
        categorizationEnabled: Boolean? = null,
        useDefaultCategories: Boolean? = null,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            repository.updateList(listId, cleanName, icon, categorizationEnabled, useDefaultCategories)
            showSnackbar("Liste „$cleanName“ gespeichert")
        }
    }

    fun setListCategorizationEnabled(listId: String, enabled: Boolean) {
        val listName = uiState.value.lists.firstOrNull { it.list.id == listId }?.list?.name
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
            if (listName != null) {
                val stateLabel = if (enabled) "aktiviert" else "deaktiviert (flache Liste)"
                showSnackbar("Kategorisierung für „$listName“ $stateLabel")
            }
        }
    }

    fun setListCategorizationMode(
        listId: String,
        categorizationEnabled: Boolean,
        useDefaultCategories: Boolean,
    ) {
        val listName = uiState.value.lists.firstOrNull { it.list.id == listId }?.list?.name
        viewModelScope.launch {
            repository.setListCategorizationMode(listId, categorizationEnabled, useDefaultCategories)
            if (uiState.value.activeList.id == listId) {
                transient.update {
                    it.copy(
                        pendingCategoryOverride = null,
                        showQuickCategoryPicker = false,
                    )
                }
            }
            if (listName != null) {
                val modeLabel = when {
                    !categorizationEnabled -> "Ohne Kategorien (flach)"
                    useDefaultCategories -> "Supermarkt (Standard + eigene)"
                    else -> "Nur eigene Kategorien"
                }
                showSnackbar("„$listName“: $modeLabel")
            }
        }
    }

    fun copyCategoriesFromList(sourceListId: String, includeLearned: Boolean = true) {
        val targetList = uiState.value.activeList
        val sourceList = uiState.value.lists.firstOrNull { it.list.id == sourceListId }?.list ?: return
        if (sourceListId == targetList.id) return
        viewModelScope.launch {
            repository.copyCategoriesFromList(
                sourceListId = sourceListId,
                targetListId = targetList.id,
                includeLearned = includeLearned,
            )
            showSnackbar("Kategorien von „${sourceList.name}“ übernommen")
        }
    }

    fun deleteList(listId: String) {
        val targetName = uiState.value.lists.firstOrNull { it.list.id == listId }?.list?.name
        viewModelScope.launch {
            val fallbackId = repository.deleteList(listId)
            if (fallbackId != null && uiState.value.activeList.id == listId) {
                settingsRepository.setActiveListId(fallbackId)
            }
            showSnackbar(
                if (targetName != null) "Liste „$targetName“ gelöscht" else "Liste gelöscht"
            )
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

    private fun expandCategoryIfCollapsed(categoryId: String) {
        transient.update { state ->
            if (categoryId in state.collapsedCategories) {
                state.copy(collapsedCategories = state.collapsedCategories - categoryId)
            } else {
                state
            }
        }
    }

    fun submitNewItem(
        explicitText: String? = null,
        explicitCategoryId: String? = null,
    ) {
        val current = transient.value
        val text = (explicitText ?: current.queryText).trim()
        if (text.isEmpty()) return

        val snapshotState = uiState.value
        val activeList = snapshotState.activeList
        val activeListId = activeList.id
        val overrideCat = explicitCategoryId ?: if (explicitText == null) current.pendingCategoryOverride else null
        val orderedIds = snapshotState.orderedCategories.map { it.id }
        val resolvedCatId = if (activeList.categorizationEnabled) {
            overrideCat?.takeIf { it in orderedIds } ?: ItemClassifier.resolveCategory(
                summary = text,
                learned = snapshotState.learned,
                orderedCategories = orderedIds,
                useDefaultCategories = activeList.useDefaultCategories,
                customCategories = snapshotState.customCategoriesByList[activeListId].orEmpty(),
            )
        } else {
            null
        }
        fun catInfoFor(id: String?) = id?.let { target ->
            snapshotState.orderedCategories.firstOrNull { it.id == target }
        }

        transient.update {
            it.copy(
                queryText = "",
                pendingCategoryOverride = null,
                showQuickCategoryPicker = false,
            )
        }

        viewModelScope.launch {
            when (val outcome = repository.addOrUpdateItem(activeListId, text, overrideCat)) {
                is AddItemOutcome.Added -> {
                    val effectiveCat = outcome.categoryId ?: resolvedCatId
                    val catInfo = catInfoFor(effectiveCat)
                    effectiveCat?.let(::expandCategoryIfCollapsed)
                    flashItem(outcome.itemId)
                    val msg = if (catInfo != null) {
                        "„$text“ in ${catInfo.icon} ${catInfo.name} hinzugefügt"
                    } else {
                        "„$text“ hinzugefügt"
                    }
                    showSnackbar(msg)
                }
                is AddItemOutcome.Reactivated -> {
                    val effectiveCat = outcome.categoryId ?: resolvedCatId
                    val catInfo = catInfoFor(effectiveCat)
                    effectiveCat?.let(::expandCategoryIfCollapsed)
                    flashItem(outcome.itemId)
                    val msg = if (catInfo != null) {
                        "„$text“ wieder in ${catInfo.icon} ${catInfo.name}"
                    } else {
                        "„$text“ wieder hinzugefügt"
                    }
                    showSnackbar(msg)
                }
                is AddItemOutcome.UpdatedExisting -> {
                    val effectiveCat = outcome.categoryId ?: resolvedCatId
                    effectiveCat?.let(::expandCategoryIfCollapsed)
                    flashItem(outcome.itemId)
                    showSnackbar("Aktualisiert: ${outcome.summary}")
                }
                is AddItemOutcome.AlreadyOpen -> {
                    val effectiveCat = outcome.categoryId ?: resolvedCatId
                    val catInfo = catInfoFor(effectiveCat)
                    effectiveCat?.let(::expandCategoryIfCollapsed)
                    flashItem(outcome.itemId)
                    val msg = if (catInfo != null) {
                        "„${outcome.summary}“ steht bereits in ${catInfo.icon} ${catInfo.name} – für doppelt andere Kategorie wählen"
                    } else {
                        "„${outcome.summary}“ steht bereits auf der Liste"
                    }
                    showSnackbar(msg)
                }
                null -> Unit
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
            delay(1_400)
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
        viewModelScope.launch {
            repository.undoCheckout(itemIds)
            showSnackbar("Abhaken rückgängig gemacht")
        }
    }

    fun clearCart() {
        val listId = uiState.value.activeList.id
        viewModelScope.launch {
            repository.clearCart(listId)
            showSnackbar("Einkaufswagen geleert")
        }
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
        val currentState = uiState.value
        val previousItem = currentState.editingItem
        val cleanName = newSummary.trim()
        val effectiveTargetListId = targetListId?.takeIf { it.isNotBlank() } ?: previousItem?.listId
        val movedToOtherList = !targetListId.isNullOrBlank() && previousItem != null && targetListId != previousItem.listId
        val targetList = targetListId?.let { id -> currentState.lists.firstOrNull { it.list.id == id }?.list }

        closeEditItem()
        viewModelScope.launch {
            when (
                val outcome = repository.updateItem(
                    itemId = itemId,
                    newSummary = newSummary,
                    newNote = newNote,
                    selectedCategoryId = selectedCategoryId,
                    targetListId = targetListId,
                    resetLearned = resetLearned,
                )
            ) {
                is UpdateItemOutcome.Updated -> {
                    if (movedToOtherList && targetList != null) {
                        showSnackbar("„$cleanName“ nach ${targetList.icon} „${targetList.name}“ verschoben")
                    } else {
                        (outcome.categoryId ?: selectedCategoryId).let(::expandCategoryIfCollapsed)
                        flashItem(itemId)
                        showSnackbar("„$cleanName“ gespeichert")
                    }
                }
                is UpdateItemOutcome.DuplicateInSameCategory -> {
                    val catInfo = effectiveTargetListId?.let { listId ->
                        currentState.orderedCategoriesByList[listId]?.firstOrNull { it.id == outcome.categoryId }
                    }
                    if (!movedToOtherList) {
                        outcome.categoryId?.let(::expandCategoryIfCollapsed)
                        flashItem(outcome.existingItemId)
                    }
                    val msg = if (catInfo != null) {
                        "„${outcome.existingSummary}“ gibt es bereits in ${catInfo.icon} ${catInfo.name}"
                    } else {
                        "„${outcome.existingSummary}“ steht bereits auf dieser Liste"
                    }
                    showSnackbar(msg)
                }
                UpdateItemOutcome.NotFound -> Unit
            }
        }
    }

    fun deleteItem(itemId: String) {
        val itemName = uiState.value.editingItem?.takeIf { it.id == itemId }?.summary
        closeEditItem()
        viewModelScope.launch {
            repository.deleteItem(itemId)
            showSnackbar(
                if (!itemName.isNullOrBlank()) "„$itemName“ gelöscht" else "Artikel gelöscht"
            )
        }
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
            showSnackbar("Reihenfolge gespeichert")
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

    // Store route & categories (per active list)
    fun moveCategory(categoryId: String, direction: Int) {
        val listId = uiState.value.activeList.id
        val currentOrder = uiState.value.orderedCategories.map { it.id }.toMutableList()
        val idx = currentOrder.indexOf(categoryId)
        val target = idx + direction
        if (idx < 0 || target !in currentOrder.indices) return
        val moved = currentOrder.removeAt(idx)
        currentOrder.add(target, moved)
        viewModelScope.launch {
            repository.saveCategoryOrder(listId, currentOrder)
            showSnackbar("Reihenfolge gespeichert")
        }
    }

    fun saveCategoryOrder(orderedIds: List<String>) {
        val currentIds = uiState.value.orderedCategories.map { it.id }
        val listId = uiState.value.activeList.id
        viewModelScope.launch {
            repository.saveCategoryOrder(listId, orderedIds)
            if (orderedIds != currentIds) {
                showSnackbar("Kategorien-Reihenfolge gespeichert")
            }
        }
    }

    fun saveCategory(editingId: String?, name: String, icon: String, colorHex: String) {
        val listId = uiState.value.activeList.id
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            if (editingId == null) {
                repository.addCustomCategory(listId, cleanName, icon, colorHex)
                showSnackbar("Kategorie „$cleanName“ angelegt")
            } else {
                repository.editCategory(listId, editingId, cleanName, icon, colorHex)
                showSnackbar("Kategorie „$cleanName“ gespeichert")
            }
        }
    }

    fun resetBuiltinCategory(categoryId: String) {
        val listId = uiState.value.activeList.id
        val catName = uiState.value.orderedCategories.firstOrNull { it.id == categoryId }?.name ?: categoryId
        viewModelScope.launch {
            repository.resetBuiltinCategory(listId, categoryId)
            showSnackbar("Standard für „$catName“ wiederhergestellt")
        }
    }

    fun removeCategory(categoryId: String) {
        val listId = uiState.value.activeList.id
        val catName = uiState.value.orderedCategories.firstOrNull { it.id == categoryId }?.name ?: categoryId
        viewModelScope.launch {
            repository.removeCategory(listId, categoryId)
            showSnackbar("Kategorie „$catName“ entfernt")
        }
    }

    fun restoreCategory(categoryId: String) {
        val listId = uiState.value.activeList.id
        val catName = uiState.value.hiddenCategories.firstOrNull { it.id == categoryId }?.name ?: categoryId
        viewModelScope.launch {
            repository.restoreCategory(listId, categoryId)
            showSnackbar("Kategorie „$catName“ wiederhergestellt")
        }
    }

    // Learned overrides management (per active list)
    fun removeLearnedKey(itemKey: String) {
        val listId = uiState.value.activeList.id
        val label = itemKey.replaceFirstChar { it.uppercase() }
        viewModelScope.launch {
            repository.removeLearnedKey(listId, itemKey)
            showSnackbar("Zuordnung für „$label“ entfernt")
        }
    }

    fun clearAllLearned() {
        val list = uiState.value.activeList
        viewModelScope.launch {
            repository.clearAllLearned(list.id)
            showSnackbar("Gelernte Zuordnungen für „${list.name}“ zurückgesetzt")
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

    fun setSharedListNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSharedListNotificationsEnabled(enabled)
            showSnackbar(
                if (enabled) "Benachrichtigungen für geteilte Listen aktiviert"
                else "Benachrichtigungen für geteilte Listen deaktiviert"
            )
        }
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
