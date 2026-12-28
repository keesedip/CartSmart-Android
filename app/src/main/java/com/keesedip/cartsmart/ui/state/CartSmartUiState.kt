package com.keesedip.cartsmart.ui.state

import com.keesedip.cartsmart.domain.model.AppSettings
import com.keesedip.cartsmart.domain.model.CategoryInfo
import com.keesedip.cartsmart.domain.model.ShoppingItem

enum class AppDestination {
    LIST,
    STORE_ROUTE,
    SETTINGS,
}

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

data class SnackbarEvent(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val undoCheckoutIds: List<String>? = null,
)

data class CartSmartUiState(
    val destination: AppDestination = AppDestination.LIST,
    val settings: AppSettings = AppSettings(),
    val groups: List<CategoryGroupUi> = emptyList(),
    val orderedCategories: List<CategoryInfo> = emptyList(),
    val hiddenCategories: List<CategoryInfo> = emptyList(),
    val allCategoryNamesLower: Map<String, String> = emptyMap(),
    val recentHistory: List<ShoppingItem> = emptyList(),
    val showAllHistory: Boolean = false,
    val openCount: Int = 0,
    val inCartCount: Int = 0,
    val learned: Map<String, String> = emptyMap(),
    val queryText: String = "",
    val previewCategory: CategoryInfo? = null,
    val pendingCategoryOverride: String? = null,
    val showQuickCategoryPicker: Boolean = false,
    val suggestions: List<SuggestionUi> = emptyList(),
    val editingItem: ShoppingItem? = null,
    val highlightedItemId: String? = null,
    val snackbarEvent: SnackbarEvent? = null,
)
