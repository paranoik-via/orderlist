package com.cherenkov.orderlist

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cherenkov.orderlist.data.TestDatabaseCleaner
import com.cherenkov.orderlist.ui.TestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Справочник товаров: добавление через вкладку «Товары» и выбор товара в форме заказа.
 * Как и `OrderFlowUiTest`, работает с настоящей базой приложения, поэтому перед прогоном
 * база очищается.
 */
@RunWith(AndroidJUnit4::class)
class ProductFlowUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearDatabase() {
        TestDatabaseCleaner.clear(composeRule.activity)
        composeRule.waitForIdle()
    }

    /** Открывает вкладку «Товары» и диалог нового товара. */
    private fun openProductEditor() {
        composeRule.onNodeWithTag(TestTags.TAB_PRODUCTS).performClick()
        composeRule.onNodeWithTag(TestTags.ADD_PRODUCT).performClick()
    }

    /** Заполняет открытый диалог и нажимает «Сохранить». */
    private fun fillProductEditor(name: String, price: String) {
        composeRule.onNodeWithTag(TestTags.PRODUCT_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TestTags.PRODUCT_PRICE).performTextInput(price)
        composeRule.onNodeWithTag(TestTags.SAVE_PRODUCT).performClick()
    }

    /** Добавляет товар через интерфейс справочника и ждёт, пока он появится в списке. */
    private fun addProduct(name: String, price: String) {
        openProductEditor()
        fillProductEditor(name, price)
        waitUntilTextExists(name)
    }

    /** Открывает форму нового заказа и заполняет заказчика. */
    private fun openNewOrder() {
        composeRule.onNodeWithTag(TestTags.TAB_ORDERS).performClick()
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).performClick()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).performTextInput("Иванов Иван")
        composeRule.onNodeWithTag(TestTags.FIELD_PHONE).performTextInput("89991234567")
    }

    private fun waitUntilTextExists(text: String) {
        composeRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitUntilTextGone(text: String) {
        composeRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun товар_добавляется_в_справочник_через_вкладку() {
        addProduct("Шкаф-купе", "15000,50")

        composeRule.onNodeWithText("Шкаф-купе").assertIsDisplayed()
        composeRule.onNodeWithText("15 000,5 ₽").assertIsDisplayed()
    }

    @Test
    fun пустой_товар_не_сохраняется_и_показывает_ошибку() {
        openProductEditor()
        fillProductEditor("", "")

        val context = composeRule.activity
        composeRule.onNodeWithText(context.getString(R.string.error_product_name_empty)).assertIsDisplayed()
        // Остались в диалоге, а не закрыли его с пустым товаром.
        composeRule.onNodeWithTag(TestTags.PRODUCT_NAME).assertIsDisplayed()
    }

    @Test
    fun выбранный_товар_подставляется_в_заказ() {
        addProduct("Шкаф-купе", "15000,50")

        openNewOrder()
        composeRule.onNodeWithTag(TestTags.PICK_PRODUCT).performScrollTo().performClick()
        composeRule.onNodeWithText("Шкаф-купе").performClick()

        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).assertTextContains("Шкаф-купе")
        composeRule.onNodeWithTag(TestTags.FIELD_AMOUNT).assertTextContains("15000.5")
        // Остальная форма не потерялась при уходе на экран выбора.
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).assertTextContains("Иванов Иван")
    }

    @Test
    fun выбор_товара_не_затирает_введённую_сумму() {
        addProduct("Шкаф-купе", "15000,50")

        openNewOrder()
        composeRule.onNodeWithTag(TestTags.FIELD_AMOUNT).performTextInput("9999")
        composeRule.onNodeWithTag(TestTags.PICK_PRODUCT).performScrollTo().performClick()
        composeRule.onNodeWithText("Шкаф-купе").performClick()

        composeRule.onNodeWithTag(TestTags.FIELD_PRODUCT).assertTextContains("Шкаф-купе")
        composeRule.onNodeWithTag(TestTags.FIELD_AMOUNT).assertTextContains("9999")
    }

    @Test
    fun системный_назад_закрывает_выбор_товара_и_возвращает_к_форме() {
        addProduct("Шкаф-купе", "")

        openNewOrder()
        composeRule.onNodeWithTag(TestTags.PICK_PRODUCT).performScrollTo().performClick()
        composeRule.onNodeWithText("Шкаф-купе").assertIsDisplayed()
        // В режиме выбора удалить товар нельзя, добавить — можно.
        val context = composeRule.activity
        composeRule.onAllNodesWithContentDescription(context.getString(R.string.orders_delete))
            .assertCountEquals(0)
        composeRule.onNodeWithTag(TestTags.ADD_PRODUCT).assertIsDisplayed()

        // Системный «назад» приходит в диспетчер активности. Форма уже с изменениями:
        // «назад» должен закрыть выбор, а не спросить о выходе из формы.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.products_pick_title)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.order_discard_title)).assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.PICK_PRODUCT).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.FIELD_NAME).assertTextContains("Иванов Иван")
    }

    @Test
    fun системный_назад_со_вкладки_товаров_возвращает_к_заказам() {
        composeRule.onNodeWithTag(TestTags.TAB_PRODUCTS).performClick()
        composeRule.onNodeWithTag(TestTags.ADD_PRODUCT).assertIsDisplayed()

        // С системным «назад» вкладка товаров ведёт себя как вложенный экран.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(TestTags.TAB_ORDERS).assertIsSelected()
        composeRule.onNodeWithTag(TestTags.ADD_ORDER).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.ADD_PRODUCT).assertDoesNotExist()
    }

    @Test
    fun удаление_товара_отменяется() {
        addProduct("Шкаф-купе", "")
        val context = composeRule.activity

        composeRule.onAllNodesWithContentDescription(context.getString(R.string.orders_delete))[0].performClick()
        waitUntilTextGone("Шкаф-купе")

        composeRule.onNodeWithText(context.getString(R.string.orders_undo)).performClick()
        waitUntilTextExists("Шкаф-купе")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
