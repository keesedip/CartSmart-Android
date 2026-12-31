package com.keesedip.cartsmart.ui.state

import com.keesedip.cartsmart.data.sync.RoomSyncStatus
import com.keesedip.cartsmart.domain.model.AppSettings
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_NAME
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList

enum class AppDestination {
    LIST,
    STORE_ROUTE,
    SETTINGS,
}

data class ShoppingListUi(
    val list: ShoppingList,
    val openCount: Int,
    val inCartCount: Int,
)

data class CategoryGroupUi(
    val category: CategoryInfo,
    val items: List<ShoppingItem>,
    val inCartCount: Int,
    val isCollapsed: Boolean,
)

data class SuggestionUi(
    val item: ShoppingItem,
    val category: CategoryInfo,
)

data class LearnedEntryUi(
    val itemKey: String,
    val category: CategoryInfo,
)

data class SnackbarEvent(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val undoCheckoutIds: List<String>? = null,
)

data class CartSmartUiState(
    val destination: AppDestination = AppDestination.LIST,
    val settings: AppSettings = AppSettings(),
    val lists: List<ShoppingListUi> = emptyList(),
    val activeList: ShoppingList = ShoppingList(DEFAULT_LIST_ID, DEFAULT_LIST_NAME, DEFAULT_LIST_ICON),
    val activeListSyncStatus: RoomSyncStatus? = null,
    val isActiveListSyncOwner: Boolean = false,
    val isLiveSyncBusy: Boolean = false,
    val groups: List<CategoryGroupUi> = emptyList(),
    val orderedCategories: List<CategoryInfo> = emptyList(),
    val orderedCategoriesByList: Map<String, List<CategoryInfo>> = emptyMap(),
    val customCategoriesByList: Map<String, List<CustomCategory>> = emptyMap(),
    val hiddenCategories: List<CategoryInfo> = emptyList(),
    val allCategoryNamesLower: Map<String, String> = emptyMap(),
    val recentHistory: List<ShoppingItem> = emptyList(),
    val recentHistoryCategories: Map<String, CategoryInfo> = emptyMap(),
    val openItemsByList: Map<String, List<ShoppingItem>> = emptyMap(),
    val showAllHistory: Boolean = false,
    val openCount: Int = 0,
    val inCartCount: Int = 0,
    val learned: Map<String, String> = emptyMap(),
    val learnedByList: Map<String, Map<String, String>> = emptyMap(),
    val learnedEntries: List<LearnedEntryUi> = emptyList(),
    val queryText: String = "",
    val previewCategory: CategoryInfo? = null,
    val previewDuplicateInCategory: Boolean = false,
    val occupiedCategoriesForQuery: Set<String> = emptySet(),
    val pendingCategoryOverride: String? = null,
    val showQuickCategoryPicker: Boolean = false,
    val suggestions: List<SuggestionUi> = emptyList(),
    val editingItem: ShoppingItem? = null,
    val highlightedItemId: String? = null,
    val snackbarEvent: SnackbarEvent? = null,
)
