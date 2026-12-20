package com.cherenkov.orderlist.excel

import com.cherenkov.orderlist.domain.DateUtils
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Колонка листа: заголовок и ширина в «символах» (единица измерения Excel). */
data class XlsxColumn(val title: String, val widthChars: Double)

/** Значение ячейки. */
sealed interface XlsxCell {
    /** Пустая ячейка: стиль сохраняется, значения нет. */
    data object Empty : XlsxCell

    /** Текст. Пишется как inline string, без таблицы общих строк. */
    data class Text(val value: String) : XlsxCell

    /** Целое число без десятичных знаков (например, порядковый номер строки). */
    data class IntValue(val value: Long) : XlsxCell

    /** Число с форматом `#,##0.00`. */
    data class Number(val value: Double) : XlsxCell

    /** Календарная дата (UTC-полночь) с форматом `dd.mm.yyyy`. */
    data class DateValue(val utcMillis: Long) : XlsxCell

    /**
     * Момент времени с форматом `dd.mm.yyyy hh:mm`.
     * Переводится в местное время — иначе пользователь увидит UTC.
     */
    data class DateTimeValue(
        val epochMillis: Long,
        val zone: ZoneId = ZoneId.systemDefault(),
    ) : XlsxCell
}

/**
 * Генератор файлов `.xlsx` (OOXML SpreadsheetML).
 *
 * Файл `.xlsx` — это ZIP-архив с набором XML-частей. Здесь генерируется минимальный,
 * но полностью корректный набор, который открывают Microsoft Excel, LibreOffice Calc
 * и Google Sheets. Зависимостей нет — только `java.io`, `java.util.zip` и `java.time`,
 * поэтому класс работает и в JVM unit-тестах (FR-5.15).
 *
 * Порядок элементов внутри частей не произвольный: схема OOXML требует именно его,
 * иначе Excel считает файл повреждённым.
 */
object XlsxWriter {

    const val MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private const val MAX_SHEET_NAME_LENGTH = 31
    private const val DEFAULT_SHEET_NAME = "Sheet1"

    // Индексы стилей в cellXfs — порядок задаётся в styles.xml ниже.
    private const val STYLE_DEFAULT = 0
    private const val STYLE_HEADER = 1
    private const val STYLE_DATE = 2
    private const val STYLE_NUMBER = 3
    private const val STYLE_DATE_TIME = 4
    private const val STYLE_WRAPPED_TEXT = 5

    private val xmlDeclaration = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
    private const val NS_MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_RELATIONSHIPS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val NS_PACKAGE_RELATIONSHIPS = "http://schemas.openxmlformats.org/package/2006/relationships"

    fun writeToBytes(
        sheetName: String,
        columns: List<XlsxColumn>,
        rows: List<List<XlsxCell>>,
    ): ByteArray = ByteArrayOutputStream().also { write(it, sheetName, columns, rows) }.toByteArray()

    /**
     * Пишет книгу с единственным листом.
     *
     * @param columns заголовки колонок; первая строка листа — закреплённая шапка.
     * @param rows строки данных; длина строки может быть меньше числа колонок.
     */
    fun write(
        out: OutputStream,
        sheetName: String,
        columns: List<XlsxColumn>,
        rows: List<List<XlsxCell>>,
    ) {
        require(columns.isNotEmpty()) { "Лист должен содержать хотя бы одну колонку" }
        ZipOutputStream(out).use { zip ->
            zip.putPart("[Content_Types].xml", contentTypesXml())
            zip.putPart("_rels/.rels", rootRelsXml())
            zip.putPart("xl/workbook.xml", workbookXml(sheetName))
            zip.putPart("xl/_rels/workbook.xml.rels", workbookRelsXml())
            zip.putPart("xl/styles.xml", stylesXml())
            zip.putPart("xl/worksheets/sheet1.xml", sheetXml(columns, rows))
            zip.finish()
        }
    }

    private fun ZipOutputStream.putPart(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun contentTypesXml(): String = buildString {
        append(xmlDeclaration)
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        append("</Types>")
    }

    private fun rootRelsXml(): String = buildString {
        append(xmlDeclaration)
        append("""<Relationships xmlns="$NS_PACKAGE_RELATIONSHIPS">""")
        append("""<Relationship Id="rId1" Type="$NS_RELATIONSHIPS/officeDocument" Target="xl/workbook.xml"/>""")
        append("</Relationships>")
    }

    private fun workbookRelsXml(): String = buildString {
        append(xmlDeclaration)
        append("""<Relationships xmlns="$NS_PACKAGE_RELATIONSHIPS">""")
        append("""<Relationship Id="rId1" Type="$NS_RELATIONSHIPS/worksheet" Target="worksheets/sheet1.xml"/>""")
        append("""<Relationship Id="rId2" Type="$NS_RELATIONSHIPS/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun workbookXml(sheetName: String): String = buildString {
        append(xmlDeclaration)
        append("""<workbook xmlns="$NS_MAIN" xmlns:r="$NS_RELATIONSHIPS">""")
        append("""<sheets><sheet name="${escapeXml(sanitizeSheetName(sheetName))}" sheetId="1" r:id="rId1"/></sheets>""")
        append("</workbook>")
    }

    /**
     * Таблица стилей. Пользовательские номера форматов начинаются с 164 —
     * номера 0..163 зарезервированы Excel. Блок `fills` обязан содержать как минимум
     * `none` и `gray125`, иначе Excel жалуется на файл.
     */
    private fun stylesXml(): String = buildString {
        append(xmlDeclaration)
        append("""<styleSheet xmlns="$NS_MAIN">""")
        append("""<numFmts count="3">""")
        append("""<numFmt numFmtId="164" formatCode="dd.mm.yyyy"/>""")
        append("""<numFmt numFmtId="165" formatCode="#,##0.00"/>""")
        append("""<numFmt numFmtId="166" formatCode="dd.mm.yyyy hh:mm"/>""")
        append("</numFmts>")
        append("""<fonts count="2">""")
        append("""<font><sz val="11"/><color theme="1"/><name val="Calibri"/><family val="2"/></font>""")
        append("""<font><b/><sz val="11"/><color theme="1"/><name val="Calibri"/><family val="2"/></font>""")
        append("</fonts>")
        append("""<fills count="2">""")
        append("""<fill><patternFill patternType="none"/></fill>""")
        append("""<fill><patternFill patternType="gray125"/></fill>""")
        append("</fills>")
        append("""<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""")
        append("""<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""")
        append("""<cellXfs count="6">""")
        // 0 — обычная ячейка
        append("""<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""")
        // 1 — шапка: жирная, по центру, с переносом
        append("""<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>""")
        // 2 — дата
        append("""<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""")
        // 3 — число (сумма)
        append("""<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""")
        // 4 — дата и время
        append("""<xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""")
        // 5 — длинный текст с переносом по словам
        append("""<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>""")
        append("</cellXfs>")
        append("""<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""")
        append("""<dxfs count="0"/>""")
        append("</styleSheet>")
    }

    /**
     * Лист. Порядок элементов задан схемой: `dimension` -> `sheetViews` ->
     * `sheetFormatPr` -> `cols` -> `sheetData` -> `autoFilter`.
     */
    private fun sheetXml(columns: List<XlsxColumn>, rows: List<List<XlsxCell>>): String = buildString {
        val lastColumn = columnName(columns.size)
        val lastRow = rows.size + 1
        append(xmlDeclaration)
        append("""<worksheet xmlns="$NS_MAIN" xmlns:r="$NS_RELATIONSHIPS">""")
        append("""<dimension ref="A1:$lastColumn$lastRow"/>""")
        // Закрепление шапки (FR-5.3).
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        append("""<sheetFormatPr defaultRowHeight="15"/>""")
        append("<cols>")
        columns.forEachIndexed { index, column ->
            val position = index + 1
            append("""<col min="$position" max="$position" width="${formatNumber(column.widthChars)}" customWidth="1"/>""")
        }
        append("</cols>")
        append("<sheetData>")
        append("""<row r="1">""")
        columns.forEachIndexed { index, column ->
            append(cellXml(columnName(index + 1), 1, XlsxCell.Text(column.title), STYLE_HEADER))
        }
        append("</row>")
        rows.forEachIndexed { rowIndex, row ->
            val rowNumber = rowIndex + 2
            append("""<row r="$rowNumber">""")
            columns.indices.forEach { columnIndex ->
                val cell = row.getOrElse(columnIndex) { XlsxCell.Empty }
                append(cellXml(columnName(columnIndex + 1), rowNumber, cell, styleFor(cell)))
            }
            append("</row>")
        }
        append("</sheetData>")
        append("""<autoFilter ref="A1:$lastColumn$lastRow"/>""")
        append("</worksheet>")
    }

    private fun styleFor(cell: XlsxCell): Int = when (cell) {
        is XlsxCell.Text -> STYLE_WRAPPED_TEXT
        is XlsxCell.IntValue -> STYLE_DEFAULT
        is XlsxCell.Number -> STYLE_NUMBER
        is XlsxCell.DateValue -> STYLE_DATE
        is XlsxCell.DateTimeValue -> STYLE_DATE_TIME
        XlsxCell.Empty -> STYLE_DEFAULT
    }

    private fun cellXml(column: String, row: Int, cell: XlsxCell, style: Int): String {
        val reference = """r="$column$row" s="$style""""
        return when (cell) {
            XlsxCell.Empty -> "<c $reference/>"
            is XlsxCell.Text ->
                if (cell.value.isEmpty()) {
                    "<c $reference/>"
                } else {
                    """<c $reference t="inlineStr"><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>"""
                }

            is XlsxCell.IntValue -> "<c $reference><v>${cell.value}</v></c>"
            is XlsxCell.Number -> "<c $reference><v>${formatNumber(cell.value)}</v></c>"
            is XlsxCell.DateValue ->
                "<c $reference><v>${formatNumber(DateUtils.toExcelDateSerial(cell.utcMillis))}</v></c>"

            is XlsxCell.DateTimeValue ->
                "<c $reference><v>${formatNumber(DateUtils.toExcelDateTimeSerial(cell.epochMillis, cell.zone))}</v></c>"
        }
    }

    /** 1 -> A, 26 -> Z, 27 -> AA. */
    fun columnName(position: Int): String {
        require(position >= 1) { "Номер колонки начинается с 1" }
        var remaining = position
        val name = StringBuilder()
        while (remaining > 0) {
            val index = (remaining - 1) % 26
            name.append(('A' + index))
            remaining = (remaining - 1) / 26
        }
        return name.reverse().toString()
    }

    /**
     * Excel запрещает в именах листов `: \ / ? * [ ]` и ограничивает длину 31 символом.
     * Имя приходит извне, поэтому чистится здесь, а не на стороне вызывающего кода.
     */
    fun sanitizeSheetName(name: String): String {
        val cleaned = name.map { if (it in ":\\/?*[]") ' ' else it }
            .joinToString("")
            .trim()
            .take(MAX_SHEET_NAME_LENGTH)
        return cleaned.ifEmpty { DEFAULT_SHEET_NAME }
    }

    /** Числа пишутся с точкой как разделителем, независимо от локали устройства. */
    private fun formatNumber(value: Double): String {
        if (value == value.toLong().toDouble()) return value.toLong().toString()
        return java.math.BigDecimal(value)
            .setScale(10, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    /**
     * Экранирование XML и вырезание символов, недопустимых в XML 1.0.
     * Управляющие символы (кроме табуляции и переводов строки) приходят из буфера
     * обмена и из импортированных контактов — без чистки файл не откроется (NFR-6).
     */
    fun escapeXml(value: String): String {
        val result = StringBuilder(value.length + 16)
        for (character in value) {
            when {
                character == '&' -> result.append("&amp;")
                character == '<' -> result.append("&lt;")
                character == '>' -> result.append("&gt;")
                character == '"' -> result.append("&quot;")
                character == '\'' -> result.append("&apos;")
                character == '\t' || character == '\n' || character == '\r' -> result.append(character)
                character.code < 0x20 -> Unit
                character.code == 0xFFFE || character.code == 0xFFFF -> Unit
                else -> result.append(character)
            }
        }
        return result.toString()
    }
}
