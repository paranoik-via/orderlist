package com.cherenkov.orderlist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Код ошибки валидации. Текст подставляет UI из `strings.xml`. */
enum class ValidationError {
    DATE_TOO_EARLY,
    DATE_TOO_LATE,
    NAME_EMPTY,
    NAME_TOO_LONG,
    CONTACT_TOO_LONG,
    ITEMS_EMPTY,
    ITEM_NAME_EMPTY,
    ITEM_NAME_TOO_LONG,
    QUANTITY_EMPTY,
    QUANTITY_INVALID,
    QUANTITY_NOT_POSITIVE,
    QUANTITY_TOO_BIG,
    PRICE_EMPTY,
    AMOUNT_INVALID,
    AMOUNT_NEGATIVE,
    AMOUNT_TOO_BIG,
    NOTE_TOO_LONG,
}

/** Сырой ввод одной позиции заказа — ровно то, что пользователь набрал. */
data class OrderLineInput(
    val name: String,
    val quantityRaw: String,
    val priceRaw: String,
    /** Товар справочника, если позиция выбрана оттуда; для своего товара — `null`. */
    val productId: Long? = null,
)

/** Сырой ввод формы заказа. */
data class OrderInput(
    val orderDateUtcMillis: Long,
    val deliveryDateUtcMillis: Long?,
    val name: String,
    val contact: String,
    val lines: List<OrderLineInput>,
    val note: String,
)

data class LineValidationResult(
    val nameError: ValidationError? = null,
    val quantityError: ValidationError? = null,
    val priceError: ValidationError? = null,
)

data class OrderValidationResult(
    val orderDateError: ValidationError? = null,
    val deliveryDateError: ValidationError? = null,
    val nameError: ValidationError? = null,
    val contactError: ValidationError? = null,
    val itemsError: ValidationError? = null,
    val lines: List<LineValidationResult> = emptyList(),
    val noteError: ValidationError? = null,
) {
    val isValid: Boolean
        get() = orderDateError == null &&
            deliveryDateError == null &&
            nameError == null &&
            contactError == null &&
            itemsError == null &&
            noteError == null &&
            lines.isNotEmpty() &&
            lines.all { it.nameError == null && it.quantityError == null && it.priceError == null }
}

/** Результат разбора числа: пустое поле и мусор в поле — разные ситуации. */
sealed interface AmountParseResult {
    data object Empty : AmountParseResult
    data object Invalid : AmountParseResult
    data class Value(val amount: Double) : AmountParseResult
}

/**
 * Валидация формы заказа. Чистая логика без Android-зависимостей, покрывается unit-тестами.
 * Текущий момент передаётся параметром, чтобы тесты не зависели от системных часов.
 */
object OrderValidator {

    const val MAX_NAME_LENGTH = 200
    const val MAX_CONTACT_LENGTH = 200
    const val MAX_ITEM_NAME_LENGTH = 500
    const val MAX_NOTE_LENGTH = 2000
    const val MAX_AMOUNT = 1_000_000_000.0
    const val MAX_QUANTITY = 1_000_000.0
    const val MAX_YEARS_AHEAD = 10L

    /** Самая ранняя допустимая дата — 01.01.2000. */
    val minDateUtcMillis: Long = DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))

    /**
     * Разбор числа. Принимает и точку, и запятую как десятичный разделитель,
     * игнорирует пробелы-разделители разрядов, в том числе неразрывные
     * (`\u00A0` и узкий `\u202F` — их вставляет экранная клавиатура).
     */
    fun parseAmount(raw: String): AmountParseResult {
        val normalized = raw
            .replace('\u00A0', ' ')
            .replace('\u202F', ' ')
            .replace(" ", "")
            .replace(',', '.')
            .trim()
        if (normalized.isEmpty()) return AmountParseResult.Empty
        val value = normalized.toDoubleOrNull()
        if (value == null || !value.isFinite()) return AmountParseResult.Invalid
        return AmountParseResult.Value(value)
    }

    /** Округление до копеек, чтобы в суммах не появлялось 1234.5600000000001. */
    fun roundAmount(value: Double): Double = Math.round(value * 100.0) / 100.0

    fun validate(input: OrderInput, nowMillis: Long): OrderValidationResult = OrderValidationResult(
        orderDateError = validateDate(input.orderDateUtcMillis, nowMillis),
        deliveryDateError = input.deliveryDateUtcMillis?.let { validateDate(it, nowMillis) },
        nameError = validateName(input.name),
        contactError = validateContact(input.contact),
        itemsError = if (input.lines.isEmpty()) ValidationError.ITEMS_EMPTY else null,
        lines = input.lines.map { validateLine(it) },
        noteError = validateNote(input.note),
    )

    private fun validateDate(dateUtcMillis: Long, nowMillis: Long): ValidationError? {
        if (dateUtcMillis < minDateUtcMillis) return ValidationError.DATE_TOO_EARLY
        val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val maxDate = DateUtils.fromLocalDate(today.plusYears(MAX_YEARS_AHEAD))
        if (dateUtcMillis > maxDate) return ValidationError.DATE_TOO_LATE
        return null
    }

    private fun validateName(name: String): ValidationError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ValidationError.NAME_EMPTY
            trimmed.length > MAX_NAME_LENGTH -> ValidationError.NAME_TOO_LONG
            else -> null
        }
    }

    /** Контакт может быть телефоном или ссылкой, поэтому проверяется только длина. */
    private fun validateContact(contact: String): ValidationError? =
        if (contact.trim().length > MAX_CONTACT_LENGTH) ValidationError.CONTACT_TOO_LONG else null

    private fun validateLine(line: OrderLineInput): LineValidationResult {
        val trimmedName = line.name.trim()
        return LineValidationResult(
            nameError = when {
                trimmedName.isEmpty() -> ValidationError.ITEM_NAME_EMPTY
                trimmedName.length > MAX_ITEM_NAME_LENGTH -> ValidationError.ITEM_NAME_TOO_LONG
                else -> null
            },
            quantityError = validateQuantity(line.quantityRaw),
            priceError = validatePrice(line.priceRaw),
        )
    }

    /** Количество обязательно и должно быть больше нуля. */
    fun validateQuantity(raw: String): ValidationError? = when (val parsed = parseAmount(raw)) {
        AmountParseResult.Empty -> ValidationError.QUANTITY_EMPTY
        AmountParseResult.Invalid -> ValidationError.QUANTITY_INVALID
        is AmountParseResult.Value -> when {
            parsed.amount <= 0.0 -> ValidationError.QUANTITY_NOT_POSITIVE
            parsed.amount > MAX_QUANTITY -> ValidationError.QUANTITY_TOO_BIG
            else -> null
        }
    }

    /** Цена позиции обязательна и не может быть отрицательной. */
    fun validatePrice(raw: String): ValidationError? =
        if (parseAmount(raw) is AmountParseResult.Empty) ValidationError.PRICE_EMPTY else validateAmount(raw)

    /** Проверка необязательного числового поля: цена товара в справочнике. Пустое поле допустимо. */
    fun validateAmount(raw: String): ValidationError? = when (val parsed = parseAmount(raw)) {
        AmountParseResult.Empty -> null
        AmountParseResult.Invalid -> ValidationError.AMOUNT_INVALID
        is AmountParseResult.Value -> when {
            parsed.amount < 0.0 -> ValidationError.AMOUNT_NEGATIVE
            parsed.amount > MAX_AMOUNT -> ValidationError.AMOUNT_TOO_BIG
            else -> null
        }
    }

    private fun validateNote(note: String): ValidationError? =
        if (note.trim().length > MAX_NOTE_LENGTH) ValidationError.NOTE_TOO_LONG else null
}

/** Превращает проверенный ввод формы в заказ. Вызывать только после успешной [OrderValidator.validate]. */
fun OrderInput.toOrder(id: Long, status: OrderStatus, createdAt: Long): Order {
    fun number(raw: String): Double =
        (OrderValidator.parseAmount(raw) as AmountParseResult.Value).amount
    return Order(
        id = id,
        orderDate = orderDateUtcMillis,
        deliveryDate = deliveryDateUtcMillis,
        customerName = name.trim(),
        customerContact = contact.trim().ifEmpty { null },
        status = status,
        note = note.trim().ifEmpty { null },
        createdAt = createdAt,
        items = lines.map { line ->
            OrderItem(
                productId = line.productId,
                name = line.name.trim(),
                quantity = number(line.quantityRaw),
                price = number(line.priceRaw),
            )
        },
    )
}
