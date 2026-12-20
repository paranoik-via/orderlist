package com.cherenkov.orderlist.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.cherenkov.orderlist.excel.XlsxWriter
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Сохранение и отправка готового файла.
 *
 * Разрешения на хранилище не нужны: для сохранения используется выбор места
 * пользователем (Storage Access Framework, FR-5.10), для отправки — [FileProvider]
 * поверх каталога в кэше приложения (FR-5.11).
 */
object ExportFiles {

    const val MIME_TYPE = XlsxWriter.MIME_TYPE

    private const val SHARE_DIRECTORY = "export"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"

    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    /** Имя файла по умолчанию: `orders_20261009_143501.xlsx` (FR-5.9). */
    fun defaultFileName(
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val stamp = fileNameFormatter.format(Instant.ofEpochMilli(nowMillis).atZone(zone))
        return "orders_$stamp.xlsx"
    }

    /** Пишет файл в выбранное пользователем место. */
    fun writeToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri, "wt")
            ?.use { it.write(bytes) }
            ?: error("Не удалось открыть файл для записи: $uri")
    }

    /**
     * Готовит файл для отправки в другое приложение.
     * Каталог предварительно очищается, иначе кэш растёт с каждым «Поделиться».
     */
    fun writeToShareCache(context: Context, fileName: String, bytes: ByteArray): Uri {
        val directory = File(context.cacheDir, SHARE_DIRECTORY)
        if (directory.exists()) {
            directory.listFiles()?.forEach { it.delete() }
        } else {
            directory.mkdirs()
        }
        val file = File(directory, fileName)
        file.writeBytes(bytes)
        return FileProvider.getUriForFile(
            context,
            context.packageName + FILE_PROVIDER_SUFFIX,
            file,
        )
    }

    fun shareIntent(uri: Uri, chooserTitle: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
