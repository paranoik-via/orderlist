package com.cherenkov.orderlist.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class ExportFilesNamingTest {

    @Test
    fun `имя файла содержит метку времени и расширение xlsx`() {
        val millis = LocalDateTime.of(2026, 10, 9, 14, 35, 1)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        assertEquals(
            "orders_20261009_143501.xlsx",
            ExportFiles.defaultFileName(millis, ZoneOffset.UTC),
        )
    }

    @Test
    fun `имя файла строится в местном часовом поясе`() {
        val millis = LocalDateTime.of(2026, 10, 9, 21, 30, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
        assertEquals(
            "orders_20261010_003000.xlsx",
            ExportFiles.defaultFileName(millis, ZoneOffset.ofHours(3)),
        )
    }

    @Test
    fun `mime-тип соответствует формату xlsx`() {
        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            ExportFiles.MIME_TYPE,
        )
    }

    @Test
    fun `имя файла не содержит символов, запрещённых в файловых системах`() {
        val name = ExportFiles.defaultFileName()
        assertTrue(name.none { it in "\\/:*?\"<>|" })
    }
}
