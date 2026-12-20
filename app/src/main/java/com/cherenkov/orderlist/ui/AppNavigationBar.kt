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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.cherenkov.orderlist.R

/** Верхнеуровневые экраны приложения — вкладки панели внизу экрана. */
enum class AppTab(
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
) {
    ORDERS(R.string.tab_orders, Icons.AutoMirrored.Filled.List, TestTags.TAB_ORDERS),
    PRODUCTS(R.string.tab_products, Icons.Default.ShoppingCart, TestTags.TAB_PRODUCTS),
}

@Composable
fun AppNavigationBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.testTag),
            )
        }
    }
}
