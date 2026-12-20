package com.cherenkov.orderlist.ui.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.formatLine
import com.cherenkov.orderlist.domain.formatQuantity
import com.cherenkov.orderlist.domain.statistics.CustomerStat
import com.cherenkov.orderlist.domain.statistics.DateBasis
import com.cherenkov.orderlist.domain.statistics.DeliveryDay
import com.cherenkov.orderlist.domain.statistics.DeliveryPlan
import com.cherenkov.orderlist.domain.statistics.OrderStatistics
import com.cherenkov.orderlist.domain.statistics.step
import com.cherenkov.orderlist.ui.AppMenuButton
import com.cherenkov.orderlist.ui.PeriodSelector
import com.cherenkov.orderlist.ui.formatAmount

/**
 * Раздел «Статистика»: итоги и график за период, разбивки по товарам и заказчикам
 * и план доставки — что и когда нужно доставить.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    onOpenMenu: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { AppMenuButton(onOpenMenu) },
                title = { Text(stringResource(R.string.section_statistics)) },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "period") {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.statistics_period),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        PeriodSelector(
                            period = state.period,
                            allowAll = false,
                            onChange = viewModel::setPeriod,
                        )
                    }
                }
            }

            item(key = "totals") { Totals(state.statistics) }

            item(key = "chart") { ChartCard(state, viewModel) }

            item(key = "products") {
                StatCard(title = stringResource(R.string.stat_by_product)) {
                    if (state.statistics.byProduct.isEmpty()) {
                        EmptyLine()
                    } else {
                        state.statistics.byProduct.forEach { product ->
                            StatRow(
                                leading = product.name,
                                middle = stringResource(
                                    R.string.stat_quantity_value,
                                    formatQuantity(product.quantity),
                                ),
                                trailing = stringResource(
                                    R.string.orders_amount_value,
                                    formatAmount(product.sum),
                                ),
                            )
                        }
                    }
                }
            }

            item(key = "customers") {
                StatCard(title = stringResource(R.string.stat_by_customer)) {
                    if (state.statistics.byCustomer.isEmpty()) {
                        EmptyLine()
                    } else {
                        state.statistics.byCustomer.forEach { customer -> CustomerRow(customer) }
                    }
                }
            }

            item(key = "plan") { DeliveryPlanCard(state.plan, state.todayUtc) }
        }
    }
}

@Composable
private fun EmptyLine() {
    Text(
        text = stringResource(R.string.stat_no_data),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Четыре итога периода в две строки: заказы, сумма, средний чек, отменённые. */
@Composable
private fun Totals(statistics: OrderStatistics) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = stringResource(R.string.stat_orders),
                value = statistics.totals.orderCount.toString(),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stat_sum),
                value = stringResource(R.string.orders_amount_value, formatAmount(statistics.totals.sum)),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                label = stringResource(R.string.stat_average),
                value = stringResource(R.string.orders_amount_value, formatAmount(statistics.averageCheck)),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stat_cancelled),
                value = statistics.totals.cancelledCount.toString(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    OutlinedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ChartCard(state: StatisticsUiState, viewModel: StatisticsViewModel) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.metric == ChartMetric.SUM,
                    onClick = { viewModel.setMetric(ChartMetric.SUM) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text(stringResource(R.string.stat_metric_sum), maxLines = 1)
                }
                SegmentedButton(
                    selected = state.metric == ChartMetric.COUNT,
                    onClick = { viewModel.setMetric(ChartMetric.COUNT) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text(stringResource(R.string.stat_metric_count), maxLines = 1)
                }
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.basis == DateBasis.ORDER_DATE,
                    onClick = { viewModel.setBasis(DateBasis.ORDER_DATE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text(stringResource(R.string.stat_basis_order), maxLines = 1)
                }
                SegmentedButton(
                    selected = state.basis == DateBasis.DELIVERY_DATE,
                    onClick = { viewModel.setBasis(DateBasis.DELIVERY_DATE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text(stringResource(R.string.stat_basis_delivery), maxLines = 1)
                }
            }

            if (state.statistics.totals.orderCount == 0) {
                EmptyLine()
            } else {
                BarChart(
                    buckets = state.statistics.buckets,
                    metric = state.metric,
                    step = state.period.step(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (state.statistics.totals.undatedCount > 0) {
                val undated = state.statistics.totals.undatedCount
                Text(
                    text = pluralStringResource(R.plurals.undated_note, undated, undated),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            HorizontalDivider()
            content()
        }
    }
}

/** Строка разбивки: название, количество, сумма. Колонки фиксированной ширины, чтобы суммы были друг под другом. */
@Composable
private fun StatRow(leading: String, middle: String, trailing: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = leading,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = middle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(112.dp),
        )
    }
}

/** Заказчик: имя, под ним контакт; справа число заказов и сумма. */
@Composable
private fun CustomerRow(customer: CustomerStat) {
    val name = customer.name
    val contact = customer.contact
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!contact.isNullOrBlank()) {
                Text(
                    text = contact,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = customer.orderCount.toString(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.orders_amount_value, formatAmount(customer.sum)),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(112.dp),
        )
    }
}

/** «К доставке»: активные заказы по датам, от ранних к поздним; без даты — в начале. */
@Composable
private fun DeliveryPlanCard(plan: DeliveryPlan, todayUtc: Long) {
    StatCard(title = stringResource(R.string.stat_delivery_plan)) {
        if (plan.undated == null && plan.days.isEmpty()) {
            EmptyLine()
            return@StatCard
        }
        plan.undated?.let { undated ->
            DeliveryDayRow(
                day = undated,
                todayUtc = todayUtc,
                dateText = stringResource(R.string.stat_delivery_undated),
            )
        }
        plan.days.forEach { day ->
            DeliveryDayRow(
                day = day,
                todayUtc = todayUtc,
                dateText = DateUtils.formatDate(day.dateUtc ?: 0L),
            )
        }
    }
}

/** Один день: дата, сколько заказов и сколько собрано; нажатие разворачивает состав. */
@Composable
private fun DeliveryDayRow(day: DeliveryDay, todayUtc: Long, dateText: String) {
    var expanded by rememberSaveable(day.dateUtc) { mutableStateOf(false) }
    // Дата прошла, а заказы не доставлены — просрочка.
    val overdue = day.dateUtc != null && day.dateUtc < todayUtc
    val assembled = pluralStringResource(R.plurals.assembled_count, day.assembledCount, day.assembledCount)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (overdue) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                Text(
                    text = listOf(
                        pluralStringResource(R.plurals.orders_count, day.orderCount, day.orderCount),
                        assembled,
                        stringResource(R.string.orders_amount_value, formatAmount(day.sum)),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.stat_expand),
            )
        }
        if (expanded) {
            HorizontalDivider()
            day.items.forEach { item ->
                Text(
                    text = formatLine(item.quantity, item.name) + " · " +
                        stringResource(R.string.orders_amount_value, formatAmount(item.sum)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            HorizontalDivider()
            day.entries.forEach { entry ->
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Text(text = entry.customerName, style = MaterialTheme.typography.labelLarge)
                    val contact = entry.customerContact
                    if (!contact.isNullOrBlank()) {
                        Text(
                            text = contact,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = entry.items.joinToString(", ") { formatLine(it.quantity, it.name) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
