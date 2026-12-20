package com.cherenkov.orderlist.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [OrderEntity::class], version = 1, exportSchema = false)
abstract class OrderDatabase : RoomDatabase() {

    abstract fun orderDao(): OrderDao

    companion object {
        private const val DATABASE_NAME = "orders.db"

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
