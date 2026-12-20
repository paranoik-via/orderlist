package com.cherenkov.orderlist.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cherenkov.orderlist.R

/** Значок ☰ в заголовке раздела — открывает бургер-меню. */
@Composable
fun AppMenuButton(onOpenMenu: () -> Unit) {
    IconButton(onClick = onOpenMenu, modifier = Modifier.testTag(TestTags.MENU_BUTTON)) {
        Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu_open))
    }
}

/**
 * Бургер-меню: боковой список разделов. Открытый раздел выделен.
 *
 * @param onSelect вызывается с выбранным разделом; закрывает меню экран [OrderListApp].
 */
@Composable
fun AppDrawer(current: AppSection, onSelect: (AppSection) -> Unit) {
    ModalDrawerSheet {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 28.dp, top = 24.dp, bottom = 16.dp),
        )
        HorizontalDivider()
        AppSection.entries.forEach { section ->
            NavigationDrawerItem(
                icon = section.icon,
                label = { Text(stringResource(section.titleRes)) },
                selected = section == current,
                onClick = { onSelect(section) },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag(section.tag),
            )
        }
    }
}
