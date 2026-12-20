package com.cherenkov.orderlist.ui.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderGroup
import com.cherenkov.orderlist.domain.formatLine
import com.cherenkov.orderlist.ui.AppMenuButton
import com.cherenkov.orderlist.ui.EmptyState
import com.cherenkov.orderlist.ui.OrdersViewModel
import com.cherenkov.orderlist.ui.SearchField
import com.cherenkov.orderlist.ui.StatusLabel
import com.cherenkov.orderlist.ui.TestTags
import com.cherenkov.orderlist.ui.formatAmount
import kotlinx.coroutines.launch

/** Раздел «Заказы»: список по группам статусов, с поиском. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderListScreen(
    viewModel: OrdersViewModel,
    onOpenMenu: () -> Unit,
    bottomBar: @Composable () -> Unit,
    onAddOrder: () -> Unit,
    onOpenOrder: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchVisible by rememberSaveable { mutableStateOf(false) }

    val deletedMessage = stringResource(R.string.orders_deleted)
    val undoLabel = stringResource(R.string.orders_undo)

    fun deleteOrder(order: Order) {
        viewModel.delete(order)
        // У каждого сообщения «Отменить» своя корутина со своим заказом, поэтому два
        // удаления подряд не путают заказы.
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(order)
        }
    }

    fun closeSearch() {
        searchVisible = false
        viewModel.setQuery("")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { AppMenuButton(onOpenMenu) },
                title = {
                    if (searchVisible) {
                        SearchField(
                            query = state.query,
                            onValueChange = viewModel::setQuery,
                            placeholder = stringResource(R.string.orders_search_hint),
                        )
                    } else {
                        Text(stringResource(R.string.section_orders))
                    }
                },
                actions = {
                    if (searchVisible) {
                        IconButton(onClick = { closeSearch() }) {
                            Icon(Icons.Default.Close, stringResource(R.string.orders_search_close))
                        }
                    } else {
                        IconButton(onClick = { searchVisible = true }) {
                            Icon(Icons.Default.Search, stringResource(R.string.orders_search_open))
                        }
                    }
                },
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddOrder,
                modifier = Modifier.testTag(TestTags.ADD_ORDER),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.orders_add)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val totallyEmpty = state.counts.values.sum() == 0
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            totallyEmpty && state.query.isBlank() -> EmptyState(
                title = stringResource(R.string.orders_empty_title),
                subtitle = stringResource(R.string.orders_empty_subtitle),
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag(TestTags.ORDER_LIST),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "groups") {
                    GroupChips(
                        selected = state.group,
                        counts = state.counts,
                        onSelect = viewModel::setGroup,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }

                if (state.orders.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            title = stringResource(
                                if (state.query.isNotBlank()) {
                                    R.string.orders_nothing_found
                                } else {
                                    R.string.orders_group_empty
                                },
                            ),
                            subtitle = null,
                            modifier = Modifier.fillMaxWidth().height(240.dp),
                        )
                    }
                }

                items(state.orders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        todayUtc = state.todayUtc,
                        onClick = { onOpenOrder(order.id) },
                        onDelete = { deleteOrder(order) },
                    )
                }
            }
        }
    }
}

/** Переключатель групп заказов: Активные · Доставленные · Отменённые · Все. */
@Composable
private fun GroupChips(
    selected: OrderGroup,
    counts: Map<OrderGroup, Int>,
    onSelect: (OrderGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OrderGroup.entries.forEach { group ->
            FilterChip(
                selected = group == selected,
                onClick = { onSelect(group) },
                label = { Text(stringResource(group.titleRes(), counts[group] ?: 0)) },
                modifier = Modifier.testTag(group.testTag()),
            )
        }
    }
}

private fun OrderGroup.titleRes(): Int = when (this) {
    OrderGroup.ACTIVE -> R.string.group_active
    OrderGroup.DELIVERED -> R.string.group_delivered
    OrderGroup.CANCELLED -> R.string.group_cancelled
    OrderGroup.ALL -> R.string.group_all
}

private fun OrderGroup.testTag(): String = when (this) {
    OrderGroup.ACTIVE -> TestTags.GROUP_ACTIVE
    OrderGroup.DELIVERED -> TestTags.GROUP_DELIVERED
    OrderGroup.CANCELLED -> TestTags.GROUP_CANCELLED
    OrderGroup.ALL -> TestTags.GROUP_ALL
}

/** Первые две позиции одной строкой; об остальных — сколько их. */
@Composable
private fun itemsSummary(order: Order): String {
    val shown = order.items.take(2).joinToString(", ") { formatLine(it.quantity, it.name) }
    val rest = order.items.size - 2
    return if (rest <= 0) {
        shown
    } else {
        stringResource(R.string.orders_items_more, shown, pluralStringResource(R.plurals.items_count, rest, rest))
    }
}

@Composable
private fun OrderCard(
    order: Order,
    todayUtc: Long,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Дата наступила, а заказ ещё активен: подсветить, чтобы не потерять.
    val dateDue = order.deliveryDate != null && order.deliveryDate <= todayUtc
    val dateColor = when {
        !order.status.isActive -> scheme.onSurfaceVariant
        dateDue -> scheme.error
        else -> scheme.primary
    }
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusLabel(order.status)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = order.deliveryDate
                        ?.let { stringResource(R.string.delivery_on, DateUtils.formatDate(it)) }
                        ?: stringResource(R.string.delivery_none),
                    style = MaterialTheme.typography.labelLarge,
                    color = dateColor,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.orders_amount_value, formatAmount(order.total)),
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, stringResource(R.string.orders_delete))
                }
            }
            Text(
                text = order.customerName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, end = 12.dp),
            )
            Text(
                text = itemsSummary(order),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, end = 12.dp),
            )
        }
    }
}
