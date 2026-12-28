package com.keesedip.cartsmart.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ShoppingItemEntity::class,
        CustomCategoryEntity::class,
        CategoryEditEntity::class,
        LearnedCategoryEntity::class,
        CategoryOrderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CartSmartDatabase : RoomDatabase() {

    abstract fun dao(): CartSmartDao

    companion object {
        @Volatile
        private var INSTANCE: CartSmartDatabase? = null

        fun getInstance(context: Context): CartSmartDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CartSmartDatabase::class.java,
                    "cartsmart.db",
                ).build().also { INSTANCE = it }
            }
    }
}
