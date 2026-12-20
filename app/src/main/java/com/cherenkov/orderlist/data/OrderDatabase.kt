package com.cherenkov.orderlist.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * База приложения, версия 1.
 *
 * Заказ — это шапка (`orders`) и позиции (`order_items`). Заказ хранит копии названий
 * товаров, поэтому на справочник (`products`) внешних ключей нет.
 *
 * Файл называется `orderlist.db`, а не `orders.db`, как в версиях 1.0 и 1.1: модель заказа
 * в 2.0 переписана, старые данные не переносятся, и старый файл просто не открывается.
 */
@Database(
    entities = [OrderEntity::class, OrderItemEntity::class, ProductEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class OrderDatabase : RoomDatabase() {

    abstract fun orderDao(): OrderDao

    abstract fun productDao(): ProductDao

    companion object {
        private const val DATABASE_NAME = "orderlist.db"

        @Volatile
        private var instance: OrderDatabase? = null

        fun get(context: Context): OrderDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                OrderDatabase::class.java,
                DATABASE_NAME,
            ).build().also { instance = it }
        }
    }
}
