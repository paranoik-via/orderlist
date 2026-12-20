package com.cherenkov.orderlist.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Правила статусов — ровно процесс, описанный владельцем приложения:
 * «Новый» → «Собран» → «Ожидает доставку» → «Доставлен», из активных — «Отменён».
 */
class OrderStatusTest {

    private val yesterday = DateUtils.fromLocalDate(LocalDate.of(2026, 12, 19))
    private val today = DateUtils.fromLocalDate(LocalDate.of(2026, 12, 20))
    private val tomorrow = DateUtils.fromLocalDate(LocalDate.of(2026, 12, 21))

    // --- Ручные переходы ---

    @Test
    fun `из Нового - Собрать или Отменить`() {
        assertEquals(listOf(OrderStatus.ASSEMBLED, OrderStatus.CANCELLED), OrderStatus.NEW.manualTransitions)
    }

    @Test
    fun `из Собран - Отменить или вернуть в Новые`() {
        assertEquals(listOf(OrderStatus.CANCELLED, OrderStatus.NEW), OrderStatus.ASSEMBLED.manualTransitions)
    }

    @Test
    fun `из Ожидает доставку - Доставлен или Отменить`() {
        assertEquals(
            listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED),
            OrderStatus.AWAITING_DELIVERY.manualTransitions,
        )
    }

    @Test
    fun `из Доставлен и Отменён - только вернуть в работу`() {
        assertEquals(listOf(OrderStatus.NEW), OrderStatus.DELIVERED.manualTransitions)
        assertEquals(listOf(OrderStatus.NEW), OrderStatus.CANCELLED.manualTransitions)
    }

    @Test
    fun `в Ожидает доставку вручную не перейти`() {
        OrderStatus.entries.forEach { status ->
            assertFalse("Из статуса $status", OrderStatus.AWAITING_DELIVERY in status.manualTransitions)
        }
    }

    @Test
    fun `нет перехода в тот же статус`() {
        OrderStatus.entries.forEach { status ->
            assertFalse("Статус $status", status in status.manualTransitions)
        }
    }

    @Test
    fun `Доставлен доступен только из Ожидает доставку`() {
        OrderStatus.entries
            .filter { it != OrderStatus.AWAITING_DELIVERY }
            .forEach { status ->
                assertFalse("Из статуса $status", OrderStatus.DELIVERED in status.manualTransitions)
            }
    }

    // --- Автоматический переход ---

    @Test
    fun `Собран в дату доставки становится Ожидает доставку`() {
        assertEquals(OrderStatus.AWAITING_DELIVERY, OrderStatus.resolve(OrderStatus.ASSEMBLED, today, today))
    }

    @Test
    fun `Собран с прошедшей датой доставки тоже Ожидает доставку`() {
        assertEquals(OrderStatus.AWAITING_DELIVERY, OrderStatus.resolve(OrderStatus.ASSEMBLED, yesterday, today))
    }

    @Test
    fun `Собран до даты доставки остаётся Собран`() {
        assertEquals(OrderStatus.ASSEMBLED, OrderStatus.resolve(OrderStatus.ASSEMBLED, tomorrow, today))
    }

    @Test
    fun `Собран без даты доставки остаётся Собран`() {
        assertEquals(OrderStatus.ASSEMBLED, OrderStatus.resolve(OrderStatus.ASSEMBLED, null, today))
    }

    @Test
    fun `Новый с наступившей датой остаётся Новым`() {
        assertEquals(OrderStatus.NEW, OrderStatus.resolve(OrderStatus.NEW, today, today))
        assertEquals(OrderStatus.NEW, OrderStatus.resolve(OrderStatus.NEW, yesterday, today))
        assertEquals(OrderStatus.NEW, OrderStatus.resolve(OrderStatus.NEW, null, today))
    }

    @Test
    fun `Доставлен и Отменён не зависят от даты`() {
        listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED).forEach { status ->
            assertEquals(status, OrderStatus.resolve(status, yesterday, today))
            assertEquals(status, OrderStatus.resolve(status, tomorrow, today))
            assertEquals(status, OrderStatus.resolve(status, null, today))
        }
    }

    // --- Хранение ---

    @Test
    fun `Ожидает доставку не хранится, а лежит как Собран`() {
        assertFalse(OrderStatus.AWAITING_DELIVERY.isStored)
        assertEquals(OrderStatus.ASSEMBLED, OrderStatus.AWAITING_DELIVERY.stored)
    }

    @Test
    fun `остальные статусы хранятся как есть`() {
        listOf(OrderStatus.NEW, OrderStatus.ASSEMBLED, OrderStatus.DELIVERED, OrderStatus.CANCELLED).forEach {
            assertTrue(it.name, it.isStored)
            assertEquals(it, it.stored)
        }
    }

    @Test
    fun `сохранённый Ожидает доставку читается обратно согласно дате`() {
        val stored = OrderStatus.AWAITING_DELIVERY.stored
        assertEquals(OrderStatus.AWAITING_DELIVERY, OrderStatus.resolve(stored, today, today))
        // Дату доставки убрали — заказ снова просто «Собран».
        assertEquals(OrderStatus.ASSEMBLED, OrderStatus.resolve(stored, null, today))
    }

    // --- Активность ---

    @Test
    fun `активные - Новые, Собран и Ожидающие доставку`() {
        listOf(OrderStatus.NEW, OrderStatus.ASSEMBLED, OrderStatus.AWAITING_DELIVERY).forEach {
            assertTrue(it.name, it.isActive)
        }
        listOf(OrderStatus.DELIVERED, OrderStatus.CANCELLED).forEach {
            assertFalse(it.name, it.isActive)
        }
    }
}
