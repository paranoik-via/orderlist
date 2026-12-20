package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.Order

/**
 * Подписи для экспортируемого файла. Приходят из `strings.xml`, чтобы в коде
 * не было захардкоженных русских текстов (NFR-1) и чтобы класс оставался
 * тестируемым без Android-ресурсов.
 */
data class ExportLabels(
    val sheetName: String,
    val number: String,
    val date: String,
    val customerName: String,
    val customerPhone: String,
    val productInfo: String,
    val amount: String,
    val note: String,
    val createdAt: String,
)

/** Превращает список заказов в готовый файл `.xlsx`. */
object OrdersXlsxExporter {

    fun columns(labels: ExportLabels): List<XlsxColumn> = listOf(
        XlsxColumn(labels.number, 6.0),
        XlsxColumn(labels.date, 12.0),
        XlsxColumn(labels.customerName, 28.0),
        XlsxColumn(labels.customerPhone, 18.0),
        XlsxColumn(labels.productInfo, 50.0),
        XlsxColumn(labels.amount, 14.0),
        XlsxColumn(labels.note, 34.0),
        XlsxColumn(labels.createdAt, 18.0),
    )

    fun rows(orders: List<Order>): List<List<XlsxCell>> = orders.mapIndexed { index, order ->
        listOf(
            XlsxCell.IntValue((index + 1).toLong()),
            XlsxCell.DateValue(order.orderDate),
            XlsxCell.Text(order.customerName),
            XlsxCell.Text(order.customerPhone),
            XlsxCell.Text(order.productInfo),
            order.amount?.let { XlsxCell.Number(it) } ?: XlsxCell.Empty,
            XlsxCell.Text(order.note.orEmpty()),
            XlsxCell.DateTimeValue(order.createdAt),
        )
    }

    fun toBytes(orders: List<Order>, labels: ExportLabels): ByteArray =
        XlsxWriter.writeToBytes(labels.sheetName, columns(labels), rows(orders))
}
