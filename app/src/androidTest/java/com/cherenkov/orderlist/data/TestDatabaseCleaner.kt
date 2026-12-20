package com.cherenkov.orderlist.data

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Очистка настоящей базы приложения перед UI-тестами: они работают с тем же файлом,
 * что и приложение, и должны начинать с пустыми списками.
 */
object TestDatabaseCleaner {

    fun clear(context: Context) {
        val database = OrderDatabase.get(context)
        val orderDao = database.orderDao()
        val productDao = database.productDao()
        runBlocking {
            orderDao.observeAll().first().forEach { orderDao.deleteById(it.id) }
            productDao.observeAll().first().forEach { productDao.deleteById(it.id) }
        }
    }
}
