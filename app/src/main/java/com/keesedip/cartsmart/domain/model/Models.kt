package com.keesedip.cartsmart.domain.model

import kotlinx.serialization.Serializable

const val FALLBACK_CATEGORY = "Sonstiges"

@Serializable
enum class ItemStatus {
    NEEDS_ACTION,
    COMPLETED,
}

@Serializable
data class ShoppingItem(
    val id: String,
    val summary: String,
    val note: String = "",
    val status: ItemStatus = ItemStatus.NEEDS_ACTION,
    val inCart: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = 0L,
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val showHistory: Boolean = true,
    val tapRowToCheck: Boolean = true,
    val compactMode: Boolean = false,
)

@Serializable
data class CartSmartBackup(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val items: List<ShoppingItem> = emptyList(),
    val learned: Map<String, String> = emptyMap(),
    val order: List<String> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val categoryEdits: List<CategoryEdit> = emptyList(),
)

data class ImportSummary(
    val itemCount: Int,
    val learnedCount: Int,
    val customCategoryCount: Int,
    val merged: Boolean,
)
