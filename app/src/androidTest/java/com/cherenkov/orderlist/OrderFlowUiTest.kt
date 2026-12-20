package com.cherenkov.orderlist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cherenkov.orderlist.data.OrderDatabase
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.ui.TestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Сквозной путь: создание заказа через форму -> появление в списке -> редактирование.
 * Тест работает с настоящей базой приложения, поэтому перед прогоном она очищается.
 */
@RunWith(AndroidJUnit4::class)
class OrderFlowUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val uniqueName = "Тестовый Заказчик ${System.currentTimeMillis()}"

    @Before
    fun clearDatabase() {
        val dao = OrderDatabase.get(composeRule.activity).orderDao()
        runBlocking {
            dao.observeAll().first().forEach { dao.deleteById(it.id) }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun созданный_заказ_появляется_в_списке() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()

        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput(uniqueName)
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("+7 999 123-45-67")
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Шкаф-купе «венге»")
        composeRule.onNodeWithTag(TestTags.FIELD_AMOUNT).performTextInput("15000,50")

        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(uniqueName).assertIsDisplayed()
        composeRule.onNodeWithText("Шкаф-купе «венге»").assertIsDisplayed()
    }

    @Test
    fun дата_по_умолчанию_равна_сегодняшней() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        val today = DateUtils.formatDate(DateUtils.todayUtcMillis())
        composeRule.onNodeWithText(today).assertIsDisplayed()
    }

    @Test
    fun пустая_форма_не_сохраняется_и_показывает_ошибки() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        val context = composeRule.activity
        composeRule.onNodeWithText(context.getString(R.string.error_name_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.error_phone_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.error_product_empty)).assertIsDisplayed()
        // Остались на форме, а не вернулись в список.
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).assertIsDisplayed()
    }

    @Test
    fun некорректная_сумма_блокирует_сохранение() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput(uniqueName)
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("89991234567")
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Стол")
        composeRule.onNodeWithTag(TestTags.FIELD_AMOUNT).performTextInput("дорого")

        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.error_amount_invalid))
            .assertIsDisplayed()
    }

    @Test
    fun заказ_открывается_на_редактирование_и_изменения_сохраняются() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput(uniqueName)
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("89991234567")
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Стол обеденный")
        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(uniqueName).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextClearance()
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Стол письменный")
        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Стол письменный").assertIsDisplayed()
    }

    @Test
    fun поиск_по_кириллице_фильтрует_список() {
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput("Иванов Иван")
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("89991234567")
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Шкаф")
        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput("Петров Пётр")
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("89997654321")
        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).performTextInput("Стол")
        composeRule.onNodeWithTag(TestTags.SAVE_ORDER).performScrollTo().performClick()
        composeRule.waitForIdle()

        val context = composeRule.activity
        composeRule.onNodeWithContentDescription(context.getString(R.string.orders_search_open))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.orders_search_hint))
            .performTextInput("ИВАНОВ")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Иванов Иван").assertIsDisplayed()
        composeRule.onAllNodesWithText("Петров Пётр").assertCountEquals(0)
    }
}
