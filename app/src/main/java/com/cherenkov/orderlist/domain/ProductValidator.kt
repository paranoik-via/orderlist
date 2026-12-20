package com.cherenkov.orderlist.domain

/** Код ошибки названия товара. Текст подставляет UI из `strings.xml`. */
enum class ProductValidationError {
    NAME_EMPTY,
    NAME_TOO_LONG,
}

data class ProductValidationResult(
    val nameError: ProductValidationError? = null,
    /**
     * Ошибка цены — те же коды [ValidationError.AMOUNT_INVALID], [ValidationError.AMOUNT_NEGATIVE]
     * и [ValidationError.AMOUNT_TOO_BIG], что и у суммы заказа: правила совпадают.
     */
    val priceError: ValidationError? = null,
) {
    val isValid: Boolean
        get() = nameError == null && priceError == null
}

/**
 * Валидация товара справочника. Чистая логика без Android-зависимостей.
 * Цена необязательна и разбирается теми же правилами, что и сумма заказа.
 */
object ProductValidator {

    const val MAX_NAME_LENGTH = 200

    fun validate(name: String, priceRaw: String): ProductValidationResult = ProductValidationResult(
        nameError = validateName(name),
        priceError = OrderValidator.validateAmount(priceRaw),
    )

    private fun validateName(name: String): ProductValidationError? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> ProductValidationError.NAME_EMPTY
            trimmed.length > MAX_NAME_LENGTH -> ProductValidationError.NAME_TOO_LONG
            else -> null
        }
    }
}
