package com.cherenkov.orderlist.domain

/**
 * Статус заказа.
 *
 * Процесс: «Новый» → «Собран» → «Ожидает доставку» → «Доставлен». Из любого активного
 * заказа можно перейти в «Отменён».
 *
 * «Ожидает доставку» не хранится в базе: он вычисляется по дате доставки (см. [resolve]).
 * Остальные статусы ставятся вручную кнопками в заказе.
 */
enum class OrderStatus {
    NEW,
    ASSEMBLED,
    AWAITING_DELIVERY,
    DELIVERED,
    CANCELLED;

    /**
     * Ручные переходы из этого статуса. Переход назад («Вернуть») есть на каждом шаге,
     * чтобы ошибочное нажатие можно было исправить без удаления заказа.
     */
    val manualTransitions: List<OrderStatus>
        get() = when (this) {
            NEW -> listOf(ASSEMBLED, CANCELLED)
            ASSEMBLED -> listOf(CANCELLED, NEW)
            AWAITING_DELIVERY -> listOf(DELIVERED, CANCELLED)
            DELIVERED, CANCELLED -> listOf(NEW)
        }

    /** Сохраняется ли статус в базе: «Ожидает доставку» вычисляется и в базу не пишется. */
    val isStored: Boolean
        get() = this != AWAITING_DELIVERY

    /** Как статус лежит в базе: «Ожидает доставку» хранится как «Собран». */
    val stored: OrderStatus
        get() = if (this == AWAITING_DELIVERY) ASSEMBLED else this

    /** Активный заказ ещё не завершён: его нужно собрать и доставить. */
    val isActive: Boolean
        get() = this == NEW || this == ASSEMBLED || this == AWAITING_DELIVERY

    companion object {

        /**
         * Статус, который видит пользователь: «Собран» в дату доставки (и позже)
         * становится «Ожидает доставку». Без даты доставки заказ остаётся «Собран».
         *
         * @param stored статус из базы.
         * @param deliveryDateUtc дата доставки (полночь UTC) или `null`.
         * @param todayUtc сегодняшняя дата (полночь UTC).
         */
        fun resolve(stored: OrderStatus, deliveryDateUtc: Long?, todayUtc: Long): OrderStatus =
            if (stored == ASSEMBLED && deliveryDateUtc != null && deliveryDateUtc <= todayUtc) {
                AWAITING_DELIVERY
            } else {
                stored
            }
    }
}
