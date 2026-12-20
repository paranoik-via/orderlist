package com.cherenkov.orderlist.excel

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Разобранный в память архив `.xlsx`: имя части -> её содержимое. */
class XlsxArchive(bytes: ByteArray) {

    val parts: Map<String, String> = buildMap {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                put(entry.name, zip.readBytes().toString(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    operator fun get(partName: String): String =
        parts[partName] ?: error("В архиве нет части '$partName'. Есть: ${parts.keys}")

    /** Разбор части настоящим XML-парсером: невалидный XML уронит тест здесь. */
    fun parse(partName: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return factory.newDocumentBuilder()
            .parse(ByteArrayInputStream(get(partName).toByteArray(Charsets.UTF_8)))
    }

    /** Строки листа в виде списка элементов `<row>`. */
    fun sheetRows(): List<Element> {
        val document = parse(SHEET_PART)
        val rows = document.getElementsByTagName("row")
        return (0 until rows.length).map { rows.item(it) as Element }
    }

    /** Ячейки строки по ссылке (`A1`, `B2`, ...). */
    fun cellsOf(row: Element): Map<String, Element> {
        val cells = row.getElementsByTagName("c")
        return (0 until cells.length).associate { index ->
            val cell = cells.item(index) as Element
            cell.getAttribute("r") to cell
        }
    }

    companion object {
        const val SHEET_PART = "xl/worksheets/sheet1.xml"

        val REQUIRED_PARTS = listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/styles.xml",
            SHEET_PART,
        )
    }
}

/** Текст ячейки с inline-строкой. */
fun Element.inlineText(): String {
    val texts = getElementsByTagName("t")
    require(texts.length > 0) { "Ячейка ${getAttribute("r")} не содержит inline-строки" }
    return texts.item(0).textContent
}

/** Числовое значение ячейки. */
fun Element.numericValue(): Double {
    val values = getElementsByTagName("v")
    require(values.length > 0) { "Ячейка ${getAttribute("r")} не содержит значения" }
    return values.item(0).textContent.toDouble()
}

fun Element.hasValue(): Boolean = getElementsByTagName("v").length > 0

fun Element.styleIndex(): String = getAttribute("s")
