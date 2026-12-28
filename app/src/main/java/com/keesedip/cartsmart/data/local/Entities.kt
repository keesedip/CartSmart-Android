package com.keesedip.cartsmart.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val summary: String,
    val note: String = "",
    val status: String = ItemStatus.NEEDS_ACTION.name,
    val inCart: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = 0L,
) {
    fun toDomain(): ShoppingItem = ShoppingItem(
        id = id,
        summary = summary,
        note = note,
        status = runCatching { ItemStatus.valueOf(status) }.getOrDefault(ItemStatus.NEEDS_ACTION),
        inCart = inCart,
        sortOrder = sortOrder,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromDomain(item: ShoppingItem): ShoppingItemEntity = ShoppingItemEntity(
            id = item.id,
            summary = item.summary,
            note = item.note,
            status = item.status.name,
            inCart = item.inCart,
            sortOrder = item.sortOrder,
            updatedAt = item.updatedAt,
        )
    }
}

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
) {
    fun toDomain(): CustomCategory = CustomCategory(id, name, icon, colorHex)

    companion object {
        fun fromDomain(cat: CustomCategory): CustomCategoryEntity =
            CustomCategoryEntity(cat.id, cat.name, cat.icon, cat.colorHex)
    }
}

@Entity(tableName = "category_edits")
data class CategoryEditEntity(
    @PrimaryKey val categoryId: String,
    val name: String? = null,
    val icon: String? = null,
    val colorHex: String? = null,
    val hidden: Boolean = false,
) {
    fun toDomain(): CategoryEdit = CategoryEdit(categoryId, name, icon, colorHex, hidden)

    companion object {
        fun fromDomain(edit: CategoryEdit): CategoryEditEntity =
            CategoryEditEntity(edit.categoryId, edit.name, edit.icon, edit.colorHex, edit.hidden)
    }
}

@Entity(tableName = "learned_categories")
data class LearnedCategoryEntity(
    @PrimaryKey val itemKey: String,
    val categoryId: String,
)

@Entity(tableName = "category_order")
data class CategoryOrderEntity(
    @PrimaryKey val categoryId: String,
    val position: Int,
)
