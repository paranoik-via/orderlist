package com.cherenkov.orderlist.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.cherenkov.orderlist.R

/**
 * Разделы приложения — пункты бургер-меню. Новый раздел добавляется сюда одной строкой:
 * в меню он появится сам, останется добавить его экран в `OrderListApp`.
 *
 * @property tag метка пункта меню (и вкладки, если раздел вынесен вниз).
 */
enum class AppSection(
    @param:StringRes val titleRes: Int,
    val tag: String,
    val icon: @Composable () -> Unit,
) {
    ORDERS(R.string.section_orders, TestTags.SECTION_ORDERS, {
        Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
    }),
    STATISTICS(R.string.section_statistics, TestTags.SECTION_STATISTICS, {
        Icon(painterResource(R.drawable.ic_statistics), contentDescription = null)
    }),
    PRODUCTS(R.string.section_products, TestTags.SECTION_PRODUCTS, {
        Icon(Icons.Default.ShoppingCart, contentDescription = null)
    }),
    EXPORT(R.string.section_export, TestTags.SECTION_EXPORT, {
        Icon(painterResource(R.drawable.ic_export), contentDescription = null)
    });

    companion object {
        /** Главные разделы — вынесены ещё и в панель внизу экрана. */
        val bottomSections: List<AppSection> = listOf(ORDERS, STATISTICS)
    }
}

/**
 * Панель внизу экрана с главными разделами. Остальные разделы открываются из бургер-меню.
 *
 * @param selected выделенная вкладка или `null`, если открыт раздел, которого на панели нет.
 */
@Composable
fun AppNavigationBar(selected: AppSection?, onSelect: (AppSection) -> Unit) {
    val tags = mapOf(AppSection.ORDERS to TestTags.TAB_ORDERS, AppSection.STATISTICS to TestTags.TAB_STATISTICS)
    NavigationBar {
        AppSection.bottomSections.forEach { section ->
            NavigationBarItem(
                selected = section == selected,
                onClick = { onSelect(section) },
                icon = section.icon,
                label = { Text(stringResource(section.titleRes)) },
                modifier = Modifier.testTag(tags.getValue(section)),
            )
        }
    }
}
