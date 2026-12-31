package com.keesedip.cartsmart.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.keesedip.cartsmart.domain.model.CategoryEdit
import com.keesedip.cartsmart.domain.model.CustomCategory
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.ItemStatus
import com.keesedip.cartsmart.domain.model.ShoppingItem
import com.keesedip.cartsmart.domain.model.ShoppingList

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = DEFAULT_LIST_ICON,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
    val categorizationEnabled: Boolean = true,
    val useDefaultCategories: Boolean = true,
    val syncRoomId: String? = null,
    val syncSecret: String? = null,
    val syncOwnerUid: String? = null,
) {
    fun toDomain(): ShoppingList = ShoppingList(
        id = id,
        name = name,
        icon = icon,
        sortOrder = sortOrder,
        createdAt = createdAt,
        categorizationEnabled = categorizationEnabled,
        useDefaultCategories = useDefaultCategories,
        syncRoomId = syncRoomId,
        syncSecret = syncSecret,
        syncOwnerUid = syncOwnerUid,
    )

    companion object {
        fun fromDomain(list: ShoppingList): ShoppingListEntity = ShoppingListEntity(
            id = list.id,
            name = list.name,
            icon = list.icon,
            sortOrder = list.sortOrder,
            createdAt = list.createdAt,
            categorizationEnabled = list.categorizationEnabled,
            useDefaultCategories = list.useDefaultCategories,
            syncRoomId = list.syncRoomId,
            syncSecret = list.syncSecret,
            syncOwnerUid = list.syncOwnerUid,
        )
    }
}

@Entity(
    tableName = "shopping_items",
    indices = [Index(value = ["listId"])],
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val listId: String = DEFAULT_LIST_ID,
    val summary: String,
    val note: String = "",
    val status: String = ItemStatus.NEEDS_ACTION.name,
    val inCart: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = 0L,
    val categoryId: String? = null,
) {
    fun toDomain(): ShoppingItem = ShoppingItem(
        id = id,
        listId = listId,
        summary = summary,
        note = note,
        status = runCatching { ItemStatus.valueOf(status) }.getOrDefault(ItemStatus.NEEDS_ACTION),
        inCart = inCart,
        sortOrder = sortOrder,
        updatedAt = updatedAt,
        categoryId = categoryId,
    )

    companion object {
        fun fromDomain(item: ShoppingItem): ShoppingItemEntity = ShoppingItemEntity(
            id = item.id,
            listId = item.listId,
            summary = item.summary,
            note = item.note,
            status = item.status.name,
            inCart = item.inCart,
            sortOrder = item.sortOrder,
            updatedAt = item.updatedAt,
            categoryId = item.categoryId,
        )
    }
}

@Entity(
    tableName = "custom_categories",
    primaryKeys = ["listId", "id"],
    indices = [Index(value = ["listId"])],
)
data class CustomCategoryEntity(
    val listId: String = DEFAULT_LIST_ID,
    val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
) {
    fun toDomain(): CustomCategory = CustomCategory(id, name, icon, colorHex)

    companion object {
        fun fromDomain(listId: String, cat: CustomCategory): CustomCategoryEntity =
            CustomCategoryEntity(listId, cat.id, cat.name, cat.icon, cat.colorHex)
    }
}

@Entity(
    tableName = "category_edits",
    primaryKeys = ["listId", "categoryId"],
    indices = [Index(value = ["listId"])],
)
data class CategoryEditEntity(
    val listId: String = DEFAULT_LIST_ID,
    val categoryId: String,
    val name: String? = null,
    val icon: String? = null,
    val colorHex: String? = null,
    val hidden: Boolean = false,
) {
    fun toDomain(): CategoryEdit = CategoryEdit(categoryId, name, icon, colorHex, hidden)

    companion object {
        fun fromDomain(listId: String, edit: CategoryEdit): CategoryEditEntity =
            CategoryEditEntity(listId, edit.categoryId, edit.name, edit.icon, edit.colorHex, edit.hidden)
    }
}

@Entity(
    tableName = "learned_categories",
    primaryKeys = ["listId", "itemKey"],
    indices = [Index(value = ["listId"])],
)
data class LearnedCategoryEntity(
    val listId: String = DEFAULT_LIST_ID,
    val itemKey: String,
    val categoryId: String,
)

@Entity(
    tableName = "category_order",
    primaryKeys = ["listId", "categoryId"],
    indices = [Index(value = ["listId"])],
)
data class CategoryOrderEntity(
    val listId: String = DEFAULT_LIST_ID,
    val categoryId: String,
    val position: Int,
)
