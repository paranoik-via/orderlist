package com.cherenkov.orderlist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cherenkov.orderlist.ui.edit.OrderEditScreen
import com.cherenkov.orderlist.ui.export.ExportScreen
import com.cherenkov.orderlist.ui.export.ExportViewModel
import com.cherenkov.orderlist.ui.list.OrderListScreen
import com.cherenkov.orderlist.ui.products.ProductsScreen
import com.cherenkov.orderlist.ui.products.ProductsViewModel
import com.cherenkov.orderlist.ui.statistics.StatisticsScreen
import com.cherenkov.orderlist.ui.statistics.StatisticsViewModel
import kotlinx.coroutines.launch

/**
 * Навигация сделана на обычном состоянии, без `navigation-compose`: экранов немного,
 * и тащить библиотеку ради них нет смысла.
 *
 * Внизу — две главные вкладки («Заказы», «Статистика»), остальные разделы открываются
 * из бургер-меню. С любого раздела, кроме заказов, системный «назад» ведёт к заказам.
 *
 * [NO_SCREEN] — показан раздел ([AppSection]), `0` — создание заказа, положительное
 * значение — редактирование заказа с таким id.
 */
private const val NO_SCREEN = -1L

@Composable
fun OrderListApp() {
    val ordersViewModel: OrdersViewModel = viewModel()
    val productsViewModel: ProductsViewModel = viewModel()
    val statisticsViewModel: StatisticsViewModel = viewModel()
    val exportViewModel: ExportViewModel = viewModel()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableStateOf(AppSection.ORDERS) }
    var editingOrderId by rememberSaveable { mutableLongStateOf(NO_SCREEN) }

    // «Сегодня» нужно для статуса «Ожидает доставку». Приложение может провисеть в памяти
    // через полночь, поэтому день перевычисляется при каждом возврате в приложение.
    LifecycleResumeEffect(Unit) {
        ordersViewModel.refreshToday()
        statisticsViewModel.refreshToday()
        exportViewModel.refreshToday()
        onPauseOrDispose { }
    }

    // Объявлен до меню: когда меню открыто, срабатывает его собственный обработчик «назад»
    // (он добавлен в композицию позже) и закрывает меню, а не раздел.
    BackHandler(enabled = section != AppSection.ORDERS) { section = AppSection.ORDERS }

    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                current = section,
                onSelect = { selected ->
                    section = selected
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
        val bottomBar: @Composable () -> Unit = {
            AppNavigationBar(
                selected = section.takeIf { it in AppSection.bottomSections },
                onSelect = { section = it },
            )
        }

        if (editingOrderId != NO_SCREEN) {
            OrderEditScreen(
                viewModel = ordersViewModel,
                productsViewModel = productsViewModel,
                orderId = editingOrderId,
                onDone = { editingOrderId = NO_SCREEN },
            )
        } else {
            when (section) {
                AppSection.ORDERS -> OrderListScreen(
                    viewModel = ordersViewModel,
                    onOpenMenu = openMenu,
                    bottomBar = bottomBar,
                    onAddOrder = { editingOrderId = 0L },
                    onOpenOrder = { id -> editingOrderId = id },
                )

                AppSection.STATISTICS -> StatisticsScreen(
                    viewModel = statisticsViewModel,
                    onOpenMenu = openMenu,
                    bottomBar = bottomBar,
                )

                AppSection.PRODUCTS -> ProductsScreen(
                    viewModel = productsViewModel,
                    onOpenMenu = openMenu,
                    bottomBar = bottomBar,
                )

                AppSection.EXPORT -> ExportScreen(
                    viewModel = exportViewModel,
                    onOpenMenu = openMenu,
                    bottomBar = bottomBar,
                )
            }
        }
    }
}
