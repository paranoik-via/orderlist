package com.cherenkov.orderlist.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cherenkov.orderlist.ui.edit.OrderEditScreen
import com.cherenkov.orderlist.ui.list.OrderListScreen

/**
 * Навигация на двух экранах сделана на обычном состоянии, без `navigation-compose`:
 * экранов всего два, и тащить библиотеку ради них нет смысла (NFR-7).
 *
 * [NO_SCREEN] — показан список, `0` — создание заказа, положительное значение —
 * редактирование заказа с таким id.
 */
private const val NO_SCREEN = -1L

@Composable
fun OrderListApp() {
    val viewModel: OrdersViewModel = viewModel()
    var editingOrderId by rememberSaveable { mutableLongStateOf(NO_SCREEN) }

    if (editingOrderId == NO_SCREEN) {
        OrderListScreen(
            viewModel = viewModel,
            onAddOrder = { editingOrderId = 0L },
            onOpenOrder = { id -> editingOrderId = id },
        )
    } else {
        OrderEditScreen(
            viewModel = viewModel,
            orderId = editingOrderId,
            onDone = { editingOrderId = NO_SCREEN },
        )
    }
}
