package com.cherenkov.orderlist.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.OrderStatus

/** Название статуса для интерфейса. */
@Composable
fun statusLabel(status: OrderStatus): String = stringResource(
    when (status) {
        OrderStatus.NEW -> R.string.status_new
        OrderStatus.ASSEMBLED -> R.string.status_assembled
        OrderStatus.AWAITING_DELIVERY -> R.string.status_awaiting
        OrderStatus.DELIVERED -> R.string.status_delivered
        OrderStatus.CANCELLED -> R.string.status_cancelled
    },
)

/** Цвета статуса: у каждого своя пара «фон — текст», чтобы статус читался с одного взгляда. */
@Composable
fun statusColors(status: OrderStatus): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (status) {
        OrderStatus.NEW -> scheme.secondaryContainer to scheme.onSecondaryContainer
        OrderStatus.ASSEMBLED -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        OrderStatus.AWAITING_DELIVERY -> scheme.primaryContainer to scheme.onPrimaryContainer
        OrderStatus.DELIVERED -> scheme.surfaceVariant to scheme.onSurfaceVariant
        OrderStatus.CANCELLED -> scheme.errorContainer to scheme.onErrorContainer
    }
}

/** Статус в виде цветной метки. */
@Composable
fun StatusLabel(status: OrderStatus, modifier: Modifier = Modifier) {
    val (container, content) = statusColors(status)
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Строка «Статус: …» с цветной меткой. */
@Composable
fun StatusRow(status: OrderStatus, title: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        StatusLabel(status)
    }
}
