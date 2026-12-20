package com.cherenkov.orderlist.domain

/**
 * Поиск и сортировка товаров справочника.
 *
 * Оба действия сделаны в Kotlin, а не в SQL, по той же причине, что и в [OrderFilter]:
 * SQLite сравнивает без учёта регистра только ASCII. Сортировка `ORDER BY name` к тому же
 * расставила бы товары по кодам символов — «шкаф» оказался бы после «Ящик».
 */
object ProductFilter {

    fun matches(product: Product, query: String): Boolean {
        val needle = query.trim().searchKey()
        if (needle.isEmpty()) return true
        return product.name.searchKey().contains(needle)
    }

    fun filter(products: List<Product>, query: String): List<Product> {
        val needle = query.trim()
        if (needle.isEmpty()) return products
        return products.filter { matches(it, needle) }
    }

    /** Алфавитный порядок без учёта регистра. */
    fun sort(products: List<Product>): List<Product> =
        products.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
