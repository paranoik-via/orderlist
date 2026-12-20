package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderStatus
import com.cherenkov.orderlist.domain.formatLine
import com.cherenkov.orderlist.domain.statistics.Period
import com.cherenkov.orderlist.domain.statistics.contains

/**
 * Подписи для экспортируемого файла. Приходят из `strings.xml`, чтобы в коде
 * не было захардкоженных русских текстов и чтобы класс оставался тестируемым
 * без Android-ресурсов.
 *
 * @param statusLabels названия статусов заказа для колонки «Статус».
 */
data class ExportLabels(
    val sheetName: String,
    val number: String,
    val orderDate: String,
    val deliveryDate: String,
    val customerName: String,
    val contact: String,
    val items: String,
    val total: String,
    val status: String,
    val note: String,
    val createdAt: String,
    val statusLabels: Map<OrderStatus, String>,
)

/** Превращает список заказов в готовый файл `.xlsx`: одна строка — один заказ. */
object OrdersXlsxExporter {

    fun columns(labels: ExportLabels): List<XlsxColumn> = listOf(
        XlsxColumn(labels.number, 6.0),
        XlsxColumn(labels.orderDate, 12.0),
        XlsxColumn(labels.deliveryDate, 12.0),
        XlsxColumn(labels.customerName, 28.0),
        XlsxColumn(labels.contact, 18.0),
        XlsxColumn(labels.items, 50.0),
        XlsxColumn(labels.total, 14.0),
        XlsxColumn(labels.status, 18.0),
        XlsxColumn(labels.note, 34.0),
        XlsxColumn(labels.createdAt, 18.0),
    )

    fun rows(orders: List<Order>, statusLabels: Map<OrderStatus, String>): List<List<XlsxCell>> =
        orders.mapIndexed { index, order ->
            listOf(
                XlsxCell.IntValue((index + 1).toLong()),
                XlsxCell.DateValue(order.orderDate),
                order.deliveryDate?.let { XlsxCell.DateValue(it) } ?: XlsxCell.Empty,
                XlsxCell.Text(order.customerName),
                XlsxCell.Text(order.customerContact.orEmpty()),
                XlsxCell.Text(order.items.joinToString("\n") { formatLine(it.quantity, it.name) }),
                XlsxCell.Number(order.total),
                XlsxCell.Text(statusLabels[order.status].orEmpty()),
                XlsxCell.Text(order.note.orEmpty()),
                XlsxCell.DateTimeValue(order.createdAt),
            )
        }

    fun toBytes(orders: List<Order>, labels: ExportLabels): ByteArray =
        XlsxWriter.writeToBytes(labels.sheetName, columns(labels), rows(orders, labels.statusLabels))

    /**
     * Заказы периода по дате заказа — в исходном порядке. Отменённые тоже попадают в файл:
     * у него есть колонка «Статус».
     */
    fun inPeriod(orders: List<Order>, period: Period): List<Order> =
        orders.filter { period.contains(it.orderDate) }
}
