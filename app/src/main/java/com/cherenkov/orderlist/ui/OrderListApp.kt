package com.cherenkov.orderlist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cherenkov.orderlist.ui.edit.OrderEditScreen
import com.cherenkov.orderlist.ui.list.OrderListScreen
import com.cherenkov.orderlist.ui.products.ProductsScreen

/**
 * Навигация сделана на обычном состоянии, без `navigation-compose`:
 * экранов немного, и тащить библиотеку ради них нет смысла (NFR-7).
 *
 * [NO_SCREEN] — показана вкладка ([AppTab]), `0` — создание заказа, положительное
 * значение — редактирование заказа с таким id.
 */
private const val NO_SCREEN = -1L

@Composable
fun OrderListApp() {
    val viewModel: OrdersViewModel = viewModel()
    var tab by rememberSaveable { mutableStateOf(AppTab.ORDERS) }
    var editingOrderId by rememberSaveable { mutableLongStateOf(NO_SCREEN) }

    if (editingOrderId == NO_SCREEN) {
        // Со вкладки «Товары» системный «назад» возвращает к заказам, а не закрывает приложение.
        BackHandler(enabled = tab == AppTab.PRODUCTS) { tab = AppTab.ORDERS }

        val navigationBar: @Composable () -> Unit = {
            AppNavigationBar(selected = tab, onSelect = { tab = it })
        }

        when (tab) {
            AppTab.ORDERS -> OrderListScreen(
                viewModel = viewModel,
                bottomBar = navigationBar,
                onAddOrder = { editingOrderId = 0L },
                onOpenOrder = { id -> editingOrderId = id },
            )

            AppTab.PRODUCTS -> ProductsScreen(
                viewModel = viewModel,
                pickMode = false,
                bottomBar = navigationBar,
            )
        }
    } else {
        OrderEditScreen(
            viewModel = viewModel,
            orderId = editingOrderId,
            onDone = { editingOrderId = NO_SCREEN },
        )
    }
}
