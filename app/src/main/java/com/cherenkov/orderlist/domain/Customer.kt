package com.cherenkov.orderlist.domain

/** Заказчик из прошлых заказов: имя и контакт для подсказки при вводе. */
data class Customer(val name: String, val contact: String?)

/** Подсказки заказчиков по начатому имени. */
object CustomerSuggestions {

    /**
     * Те, у кого введённое встречается в имени. Сначала — начинающиеся с введённого,
     * затем — те, у кого оно внутри. Полное совпадение не подсказывается: имя уже введено.
     */
    fun suggest(customers: List<Customer>, typed: String, limit: Int = 4): List<Customer> {
        val needle = typed.trim().searchKey()
        if (needle.isEmpty()) return emptyList()
        val matched = customers.filter {
            val name = it.name.searchKey()
            name.contains(needle) && name != needle
        }
        val (prefix, rest) = matched.partition { it.name.searchKey().startsWith(needle) }
        return (prefix + rest).take(limit)
    }
}
