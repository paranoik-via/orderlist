package com.cherenkov.orderlist.ui.edit

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.DateUtils

/**
 * Поле с датой, открывающее календарь. Общее для формы заказа, статистики и экспорта.
 *
 * @param dateUtc выбранная дата (полночь UTC) или `null`.
 * @param onPick вызывается при нажатии на поле или значок календаря.
 * @param onClear убирает дату; значок показывается, только когда дата выбрана.
 *   `null` — дату убирать нельзя.
 */
@Composable
fun DateField(
    label: String,
    dateUtc: Long?,
    emptyText: String,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) onPick()
        }
    }
    OutlinedTextField(
        value = dateUtc?.let(DateUtils::formatDate) ?: emptyText,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        isError = isError,
        supportingText = supportingText,
        trailingIcon = {
            Row {
                if (dateUtc != null && onClear != null) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, stringResource(R.string.order_clear_date))
                    }
                }
                IconButton(onClick = onPick) {
                    Icon(Icons.Default.DateRange, stringResource(R.string.order_pick_date))
                }
            }
        },
        interactionSource = interactionSource,
        modifier = modifier,
    )
}
