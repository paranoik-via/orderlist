package com.cherenkov.orderlist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Код ошибки валидации. Текст подставляет UI из `strings.xml`. */
enum class ValidationError {
    NAME_EMPTY,
    NAME_TOO_LONG,
    PHONE_EMPTY,
    PHONE_TOO_FEW_DIGITS,
    PHONE_BAD_CHARS,
    PHONE_TOO_LONG,
    PRODUCT_EMPTY,
    PRODUCT_TOO_LONG,
    AMOUNT_INVALID,
    AMOUNT_NEGATIVE,
    AMOUNT_TOO_BIG,
    NOTE_TOO_LONG,
    DATE_TOO_EARLY,
    DATE_TOO_LATE,
}

/** Сырой ввод формы — ровно то, что пользователь набрал. */
data class OrderInput(
    val dateUtcMillis: Long,
    val name: String,
    val phone: String,
    val product: String,
    val amountRaw: String,
    val note: String,
)

data class ValidationResult(
    val dateError: ValidationError? = null,
    val nameError: ValidationError? = null,
    val phoneError: ValidationError? = null,
    val productError: ValidationError? = null,
    val amountError: ValidationError? = null,
    val noteError: ValidationError? = null,
) {
    val isValid: Boolean
        get() = dateError == null &&
            nameError == null &&
            phoneError == null &&
            productError == null &&
            amountError == null &&
            noteError == null
}

/** Результат разбора суммы: пустое поле и мусор в поле — разные ситуации. */
sealed interface AmountParseResult {
    data object Empty : AmountParseResult
    data object Invalid : AmountParseResult
    data class Value(val amount: Double) : AmountParseResult
}

/**
 * Валидация формы заказа. Чистая логика без Android-зависимостей (FR-3.7).
 * Текущий момент передаётся параметром, чтобы тесты не зависели от системных часов.
 */
object OrderValidator {

    const val MAX_NAME_LENGTH = 200
    const val MAX_PHONE_LENGTH = 32
    const val MIN_PHONE_DIGITS = 5
    const val MAX_PRODUCT_LENGTH = 2000
    const val MAX_NOTE_LENGTH = 2000
    const val MAX_AMOUNT = 1_000_000_000.0
    const val MAX_YEARS_AHEAD = 10L

    /** Самая ранняя допустимая дата заказа — 01.01.2000. */
    val minDateUtcMillis: Long = DateUtils.fromLocalDate(LocalDate.of(2000, 1, 1))

    private val allowedPhoneChars = Regex("""^[0-9+\-() ]+$""")

    /**
     * Разбор суммы. Принимает и точку, и запятую как десятичный разделитель,
     * игнорирует пробелы-разделители разрядов (в том числе неразрывные).
     */
    fun parseAmount(raw: String): AmountParseResult {
        val normalized = raw
            .replace(' ', ' ')
            .replace(' ', ' ')
            .replace(" ", "")
            .replace(',', '.')
            .trim()
        if (normalized.isEmpty()) return AmountParseResult.Empty
        val value = normalized.toDoubleOrNull()
        if (value == null || !value.isFinite()) return AmountParseResult.Invalid
        return AmountParseResult.Value(value)
    }

    /** Округление до копеек, чтобы в Excel не появлялось 1234.5600000000001. */
    fun roundAmount(value: Double): Double = Math.round(value * 100.0) / 100.0

    fun validate(input: OrderInput, nowMillis: Long): ValidationResult = ValidationResult(
        dateError = validateDate(input.dateUtcMillis, nowMillis),
        nameError = validateName(input.name),
        phoneError = validatePhone(input.phone),
        productError = validateProduct(input.product),
        amountError = validateAmount(input.amountRaw),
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

    private fun validatePhone(phone: String): ValidationError? {
        val trimmed = phone.trim()
        return when {
            trimmed.isEmpty() -> ValidationError.PHONE_EMPTY
            trimmed.length > MAX_PHONE_LENGTH -> ValidationError.PHONE_TOO_LONG
            !allowedPhoneChars.matches(trimmed) -> ValidationError.PHONE_BAD_CHARS
            trimmed.count { it.isDigit() } < MIN_PHONE_DIGITS -> ValidationError.PHONE_TOO_FEW_DIGITS
            else -> null
        }
    }

    private fun validateProduct(product: String): ValidationError? {
        val trimmed = product.trim()
        return when {
            trimmed.isEmpty() -> ValidationError.PRODUCT_EMPTY
            trimmed.length > MAX_PRODUCT_LENGTH -> ValidationError.PRODUCT_TOO_LONG
            else -> null
        }
    }

    /** Проверка необязательного числового поля: сумма заказа, цена товара. Пустое поле — допустимо. */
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
