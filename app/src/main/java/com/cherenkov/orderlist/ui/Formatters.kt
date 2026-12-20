package com.cherenkov.orderlist.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.excel.ExportLabels
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val amountSymbols = DecimalFormatSymbols(Locale.forLanguageTag("ru")).apply {
    decimalSeparator = ','
    groupingSeparator = ' '
}

private val amountFormat = DecimalFormat("#,##0.##", amountSymbols)

/** Сумма для отображения в списке: `1 500` или `1 500,5`. */
fun formatAmount(value: Double): String = amountFormat.format(value)

/** Число для подстановки в текстовое поле суммы или цены: без дробной части, если она нулевая. */
internal fun Double.toAmountInput(): String =
    if (this == Math.floor(this) && !isInfinite()) toLong().toString() else toString()

/** Подписи для файла Excel берутся из ресурсов, а не из кода (NFR-1). */
@Composable
fun rememberExportLabels(): ExportLabels = ExportLabels(
    sheetName = stringResource(R.string.export_sheet_name),
    number = stringResource(R.string.export_column_number),
    date = stringResource(R.string.export_column_date),
    customerName = stringResource(R.string.export_column_name),
    customerPhone = stringResource(R.string.export_column_phone),
    productInfo = stringResource(R.string.export_column_product),
    amount = stringResource(R.string.export_column_amount),
    note = stringResource(R.string.export_column_note),
    createdAt = stringResource(R.string.export_column_created),
)
