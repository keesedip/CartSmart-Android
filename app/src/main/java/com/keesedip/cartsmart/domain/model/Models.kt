package com.keesedip.cartsmart.domain.model

import kotlinx.serialization.Serializable

const val FALLBACK_CATEGORY = "Sonstiges"
const val FLAT_LIST_CATEGORY_ID = "__flat__"
const val DEFAULT_LIST_ID = "default"
const val DEFAULT_LIST_NAME = "Einkaufsliste"
const val DEFAULT_LIST_ICON = "🛒"

@Serializable
enum class ItemStatus {
    NEEDS_ACTION,
    COMPLETED,
}

@Serializable
data class ShoppingList(
    val id: String = DEFAULT_LIST_ID,
    val name: String = DEFAULT_LIST_NAME,
    val icon: String = DEFAULT_LIST_ICON,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
    val categorizationEnabled: Boolean = true,
    val useDefaultCategories: Boolean = true,
    val syncRoomId: String? = null,
    val syncSecret: String? = null,
    val syncOwnerUid: String? = null,
) {
    val isShared: Boolean
        get() = !syncRoomId.isNullOrBlank() && !syncSecret.isNullOrBlank()
}

@Serializable
data class ShoppingItem(
    val id: String,
    val listId: String = DEFAULT_LIST_ID,
    val summary: String,
    val note: String = "",
    val status: ItemStatus = ItemStatus.NEEDS_ACTION,
    val inCart: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = 0L,
    val categoryId: String? = null,
)

data class CategoryDefinition(
    val id: String,
    val icon: String,
    val colorHex: String,
    val keywords: List<String>,
)

data class CategoryInfo(
    val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
    val isBuiltin: Boolean,
    val isHidden: Boolean = false,
    val hasBuiltinEdits: Boolean = false,
)

@Serializable
data class CustomCategory(
    val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
)

@Serializable
data class CategoryEdit(
    val categoryId: String,
    val name: String? = null,
    val icon: String? = null,
    val colorHex: String? = null,
    val hidden: Boolean = false,
)

@Serializable
data class ListCategoryConfig(
    val customCategories: List<CustomCategory> = emptyList(),
    val categoryEdits: List<CategoryEdit> = emptyList(),
    val learned: Map<String, String> = emptyMap(),
    val order: List<String> = emptyList(),
)

data class ParsedItem(
    val quantity: String,
    val name: String,
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class AppSettings(
    val activeListId: String = DEFAULT_LIST_ID,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val showHeaderProgress: Boolean = true,
    val showHistory: Boolean = true,
    val tapRowToCheck: Boolean = true,
    val compactMode: Boolean = false,
    val sharedListNotificationsEnabled: Boolean = true,
)

@Serializable
data class CartSmartBackup(
    val version: Int = 3,
    val exportedAt: Long = System.currentTimeMillis(),
    val lists: List<ShoppingList> = emptyList(),
    val items: List<ShoppingItem> = emptyList(),
    val learned: Map<String, String> = emptyMap(),
    val order: List<String> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val categoryEdits: List<CategoryEdit> = emptyList(),
    val listCategories: Map<String, ListCategoryConfig> = emptyMap(),
)

data class ImportSummary(
    val listCount: Int,
    val itemCount: Int,
    val learnedCount: Int,
    val customCategoryCount: Int,
    val merged: Boolean,
)
