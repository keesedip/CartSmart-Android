package com.keesedip.cartsmart.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ICON
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_ID
import com.keesedip.cartsmart.domain.model.DEFAULT_LIST_NAME

@Database(
    entities = [
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        CustomCategoryEntity::class,
        CategoryEditEntity::class,
        LearnedCategoryEntity::class,
        CategoryOrderEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CartSmartDatabase : RoomDatabase() {

    abstract fun dao(): CartSmartDao

    companion object {
        @Volatile
        private var INSTANCE: CartSmartDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shopping_lists` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `shopping_lists` (`id`, `name`, `icon`, `sortOrder`, `createdAt`)
                    VALUES ('$DEFAULT_LIST_ID', '$DEFAULT_LIST_NAME', '$DEFAULT_LIST_ICON', 0, ${System.currentTimeMillis()})
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE `shopping_items` ADD COLUMN `listId` TEXT NOT NULL DEFAULT '$DEFAULT_LIST_ID'"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shopping_items_listId` ON `shopping_items` (`listId`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shopping_lists` ADD COLUMN `syncRoomId` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `shopping_lists` ADD COLUMN `syncSecret` TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE `shopping_lists` ADD COLUMN `syncOwnerUid` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `shopping_lists` ADD COLUMN `categorizationEnabled` INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        private val ON_CREATE_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `shopping_lists` (`id`, `name`, `icon`, `sortOrder`, `createdAt`)
                    VALUES ('$DEFAULT_LIST_ID', '$DEFAULT_LIST_NAME', '$DEFAULT_LIST_ICON', 0, ${System.currentTimeMillis()})
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): CartSmartDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CartSmartDatabase::class.java,
                    "cartsmart.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .addCallback(ON_CREATE_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
