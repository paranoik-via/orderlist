package com.cherenkov.orderlist.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val quantityFormat = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.forLanguageTag("ru")).apply {
    decimalSeparator = ','
    // Неразрывный пробел: «1 234» не разорвётся переносом на «1» и «234».
    groupingSeparator = '\u00A0'
})

/** Количество для отображения: `2`, `1,5`, `2,25`, `1 234,5`. */
fun formatQuantity(value: Double): String = quantityFormat.format(value)

/** Позиция одной строкой: `2 × Шкаф-купе`. */
fun formatLine(quantity: Double, name: String): String = "${formatQuantity(quantity)} × $name"
