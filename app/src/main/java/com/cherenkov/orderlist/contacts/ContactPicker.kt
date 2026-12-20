package com.cherenkov.orderlist.contacts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.result.contract.ActivityResultContract

data class PickedContact(val name: String, val phone: String)

/**
 * Выбор номера из телефонной книги (FR-4).
 *
 * Выбирается именно строка с телефоном (`Phone.CONTENT_URI`), а не контакт целиком:
 * возвращённый URI содержит и имя, и номер, и система выдаёт на него временный
 * доступ на чтение. Благодаря этому разрешение `READ_CONTACTS` не нужно (FR-4.2).
 */
class PickPhoneContactContract : ActivityResultContract<Unit, Uri?>() {

    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}

object ContactReader {

    /**
     * Читает имя и номер из URI, полученного от [PickPhoneContactContract].
     * Возвращает null, если прочитать не удалось — тогда пользователь вводит данные руками.
     */
    fun read(context: Context, uri: Uri): PickedContact? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val name = cursor.getString(0).orEmpty()
                val phone = cursor.getString(1).orEmpty()
                if (name.isBlank() && phone.isBlank()) null else PickedContact(name, phone)
            }
        }.getOrNull()
    }
}
