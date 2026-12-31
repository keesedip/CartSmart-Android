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
    version = 6,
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

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `shopping_lists` ADD COLUMN `useDefaultCategories` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    """
                    INSERT INTO `shopping_lists` (`id`, `name`, `icon`, `sortOrder`, `createdAt`, `categorizationEnabled`, `useDefaultCategories`)
                    SELECT '$DEFAULT_LIST_ID', '$DEFAULT_LIST_NAME', '$DEFAULT_LIST_ICON', 0, ${System.currentTimeMillis()}, 1, 1
                    WHERE NOT EXISTS (SELECT 1 FROM `shopping_lists`)
                    """.trimIndent()
                )

                // Migrate custom_categories -> scoped per listId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_categories_new` (
                        `listId` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        PRIMARY KEY(`listId`, `id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `custom_categories_new` (`listId`, `id`, `name`, `icon`, `colorHex`)
                    SELECT l.`id`, c.`id`, c.`name`, c.`icon`, c.`colorHex`
                    FROM `custom_categories` c
                    CROSS JOIN `shopping_lists` l
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `custom_categories`")
                db.execSQL("ALTER TABLE `custom_categories_new` RENAME TO `custom_categories`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_custom_categories_listId` ON `custom_categories` (`listId`)"
                )

                // Migrate category_edits -> scoped per listId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `category_edits_new` (
                        `listId` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `name` TEXT,
                        `icon` TEXT,
                        `colorHex` TEXT,
                        `hidden` INTEGER NOT NULL,
                        PRIMARY KEY(`listId`, `categoryId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `category_edits_new` (`listId`, `categoryId`, `name`, `icon`, `colorHex`, `hidden`)
                    SELECT l.`id`, e.`categoryId`, e.`name`, e.`icon`, e.`colorHex`, e.`hidden`
                    FROM `category_edits` e
                    CROSS JOIN `shopping_lists` l
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `category_edits`")
                db.execSQL("ALTER TABLE `category_edits_new` RENAME TO `category_edits`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_category_edits_listId` ON `category_edits` (`listId`)"
                )

                // Migrate learned_categories -> scoped per listId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learned_categories_new` (
                        `listId` TEXT NOT NULL,
                        `itemKey` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        PRIMARY KEY(`listId`, `itemKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `learned_categories_new` (`listId`, `itemKey`, `categoryId`)
                    SELECT l.`id`, m.`itemKey`, m.`categoryId`
                    FROM `learned_categories` m
                    CROSS JOIN `shopping_lists` l
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `learned_categories`")
                db.execSQL("ALTER TABLE `learned_categories_new` RENAME TO `learned_categories`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_learned_categories_listId` ON `learned_categories` (`listId`)"
                )

                // Migrate category_order -> scoped per listId
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `category_order_new` (
                        `listId` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`listId`, `categoryId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `category_order_new` (`listId`, `categoryId`, `position`)
                    SELECT l.`id`, o.`categoryId`, o.`position`
                    FROM `category_order` o
                    CROSS JOIN `shopping_lists` l
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `category_order`")
                db.execSQL("ALTER TABLE `category_order_new` RENAME TO `category_order`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_category_order_listId` ON `category_order` (`listId`)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `shopping_items` ADD COLUMN `categoryId` TEXT DEFAULT NULL")
            }
        }

        private val ON_CREATE_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `shopping_lists` (`id`, `name`, `icon`, `sortOrder`, `createdAt`, `categorizationEnabled`, `useDefaultCategories`)
                    VALUES ('$DEFAULT_LIST_ID', '$DEFAULT_LIST_NAME', '$DEFAULT_LIST_ICON', 0, ${System.currentTimeMillis()}, 1, 1)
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .addCallback(ON_CREATE_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
