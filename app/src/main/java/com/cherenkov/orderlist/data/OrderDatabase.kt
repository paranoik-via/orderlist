package com.cherenkov.orderlist.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [OrderEntity::class, ProductEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class OrderDatabase : RoomDatabase() {

    abstract fun orderDao(): OrderDao

    abstract fun productDao(): ProductDao

    companion object {
        private const val DATABASE_NAME = "orders.db"

        /**
         * Версия 2 добавила таблицу справочника товаров. Заказы миграция не трогает:
         * заказ хранит копию названия товара, а не ссылку на него.
         *
         * SQL обязан совпадать со схемой в
         * `app/schemas/com.cherenkov.orderlist.data.OrderDatabase/2.json`:
         * Room сверяет результат миграции со схемой при открытии базы и падает при расхождении.
         * Совпадение проверяет инструментированный тест `MigrationTest`.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `products` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `price` REAL)",
                )
            }
        }

        @Volatile
        private var instance: OrderDatabase? = null

        fun get(context: Context): OrderDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                OrderDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
