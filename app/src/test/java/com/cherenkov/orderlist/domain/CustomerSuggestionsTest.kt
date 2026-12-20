package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerSuggestionsTest {

    private val customers = listOf(
        Customer("Анна Петрова", "+7 900 111-22-33"),
        Customer("Пётр Сидоров", null),
        Customer("Мария Петрова", "t.me/maria"),
        Customer("Иванов Иван", "+7 900 444-55-66"),
    )

    @Test
    fun `пустой ввод не даёт подсказок`() {
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, ""))
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, "   "))
    }

    @Test
    fun `пробелы вокруг ввода не мешают`() {
        assertEquals(listOf(Customer("Пётр Сидоров", null)), CustomerSuggestions.suggest(customers, "  сидоров  "))
    }

    @Test
    fun `сначала те, кто начинается с введённого, потом те, у кого оно внутри`() {
        assertEquals(
            listOf(customers[1], customers[0], customers[2]),
            CustomerSuggestions.suggest(customers, "петр"),
        )
    }

    @Test
    fun `ё и е при поиске не различаются`() {
        // На русской клавиатуре «ё» обычно набирают как «е»: «петр» должно находить «Пётр».
        val typedWithE = CustomerSuggestions.suggest(customers, "петр")
        val typedWithYo = CustomerSuggestions.suggest(customers, "пётр")

        assertEquals(typedWithE, typedWithYo)
        assertEquals(customers[1], typedWithE.first())
    }

    @Test
    fun `имя ищется без учёта регистра`() {
        assertEquals(listOf(customers[3]), CustomerSuggestions.suggest(customers, "иванов"))
        assertEquals(listOf(customers[3]), CustomerSuggestions.suggest(customers, "ИВАНОВ"))
    }

    @Test
    fun `полное совпадение не подсказывается - имя уже введено`() {
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, "анна петрова"))
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, "Пётр Сидоров"))
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, "петр сидоров"))
    }

    @Test
    fun `подсказок не больше лимита`() {
        val limited = CustomerSuggestions.suggest(customers, "петрова", limit = 1)

        assertEquals(listOf(customers[0]), limited)
    }

    @Test
    fun `нет совпадений - пусто`() {
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(customers, "ольга"))
        assertEquals(emptyList<Customer>(), CustomerSuggestions.suggest(emptyList(), "анна"))
    }
}
