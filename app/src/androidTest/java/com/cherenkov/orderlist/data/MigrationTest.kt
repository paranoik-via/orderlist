package com.cherenkov.orderlist.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Проверка перехода базы с версии 1 (только заказы) на версию 2 (добавлен справочник товаров).
 *
 * База версии 1 создаётся по настоящей экспортированной схеме
 * `app/schemas/com.cherenkov.orderlist.data.OrderDatabase/1.json`, поэтому тест
 * воспроизводит обновление реального приложения. Затем база открывается так же,
 * как её открывает приложение: Room выполняет миграцию и сверяет получившуюся
 * структуру с описанием сущностей. Расхождение с `MIGRATION_1_2` упадёт здесь,
 * а не у пользователя.
 *
 * `MigrationTestHelper` из `androidx.room:room-testing` здесь не используется:
 * он собран с `kotlinx-serialization` 1.8.1, а приложение через `androidx.savedstate`
 * закрепляет ядро 1.7.3, и AGP жёстко выравнивает тестовый класспас по приложению.
 * На такой паре версий хелпер падает с `AbstractMethodError`, не доходя до миграции.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Схемы собраны в тестовый APK, а не в APK приложения, поэтому читаются из его assets. */
    private val testApkContext: Context = InstrumentationRegistry.getInstrumentation().context

    private var database: OrderDatabase? = null

    @Before
    fun removeTestDatabase() {
        context.deleteDatabase(TEST_DATABASE)
    }

    @After
    fun closeTestDatabase() {
        database?.close()
        context.deleteDatabase(TEST_DATABASE)
    }

    @Test
    fun миграция_1_2_сохраняет_заказы_и_добавляет_таблицу_товаров() = runTest {
        createDatabaseFromSchema(testApkContext, context, TEST_DATABASE, version = 1)
        openRaw(TEST_DATABASE).use { oldDatabase ->
            oldDatabase.execSQL(
                """
                INSERT INTO orders
                    (order_date, customer_name, customer_phone, product_info, amount, note, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any?>(
                    1_760_000_000_000L,
                    "Иванов Иван",
                    "+7 999 111-22-33",
                    "Шкаф-купе 2200x1800, цвет «венге»",
                    15000.5,
                    null,
                    1_760_000_000_000L,
                ),
            )
        }

        val migrated = Room.databaseBuilder(context, OrderDatabase::class.java, TEST_DATABASE)
            .addMigrations(OrderDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
            .also { database = it }

        val order = migrated.orderDao().observeAll().first().single()
        assertEquals("Иванов Иван", order.customerName)
        assertEquals("Шкаф-купе 2200x1800, цвет «венге»", order.productInfo)
        assertEquals(15000.5, order.amount!!, 0.0)
        assertNull(order.note)

        assertTrue(migrated.productDao().observeAll().first().isEmpty())
        // Таблица товаров не просто создана, а пригодна для работы.
        migrated.productDao().insert(ProductEntity(name = "Шкаф-купе", price = 15000.5))
        assertEquals(1, migrated.productDao().observeAll().first().size)

        openRaw(TEST_DATABASE).use { assertEquals(2, it.version) }
    }

    /**
     * Создаёт файл базы заданной версии по схеме из `app/schemas/`.
     *
     * @param assetsContext контекст, в чьих assets лежат схемы (тестовый APK).
     * @param filesContext контекст, в чьих файлах создаётся база.
     */
    private fun createDatabaseFromSchema(
        assetsContext: Context,
        filesContext: Context,
        name: String,
        version: Int,
    ) {
        val schemaAsset = "${OrderDatabase::class.java.name}/$version.json"
        val schema = assetsContext.assets.open(schemaAsset).bufferedReader().use { reader ->
            JSONObject(reader.readText()).getJSONObject("database")
        }

        openRaw(filesContext, name).use { newDatabase ->
            newDatabase.beginTransaction()
            try {
                val entities = schema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    val createSql = entity
                        .getString("createSql")
                        .replace("\${TABLE_NAME}", entity.getString("tableName"))
                    newDatabase.execSQL(createSql)
                }
                val setupQueries = schema.getJSONArray("setupQueries")
                for (index in 0 until setupQueries.length()) {
                    newDatabase.execSQL(setupQueries.getString(index))
                }
                newDatabase.version = schema.getInt("version")
                newDatabase.setTransactionSuccessful()
            } finally {
                newDatabase.endTransaction()
            }
        }
    }

    private fun openRaw(name: String): SQLiteDatabase = openRaw(context, name)

    private fun openRaw(filesContext: Context, name: String): SQLiteDatabase {
        val file = filesContext.getDatabasePath(name)
        file.parentFile?.mkdirs()
        return SQLiteDatabase.openOrCreateDatabase(file, null)
    }

    private companion object {
        const val TEST_DATABASE = "migration-test.db"
    }
}
