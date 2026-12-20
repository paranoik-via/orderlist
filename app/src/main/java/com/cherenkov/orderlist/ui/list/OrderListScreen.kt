package com.cherenkov.orderlist.ui.list

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.excel.ExportLabels
import com.cherenkov.orderlist.export.ExportFiles
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import com.cherenkov.orderlist.ui.OrdersViewModel
import com.cherenkov.orderlist.ui.TestTags
import com.cherenkov.orderlist.ui.formatAmount
import com.cherenkov.orderlist.ui.rememberExportLabels
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderListScreen(
    viewModel: OrdersViewModel,
    onAddOrder: () -> Unit,
    onOpenOrder: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val labels = rememberExportLabels()
    // Resources берётся в композиции: обращение к LocalContext.current из колбэка
    // не реагирует на смену конфигурации.
    val resources = LocalResources.current

    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val deletedMessage = stringResource(R.string.orders_deleted)
    val undoLabel = stringResource(R.string.orders_undo)
    val emptyExportMessage = stringResource(R.string.export_empty)
    val exportFailedMessage = stringResource(R.string.export_failed)
    val shareTitle = stringResource(R.string.export_share_title)
    val noShareAppMessage = stringResource(R.string.export_no_app)

    // Сохранение файла: место выбирает пользователь, разрешения не нужны (FR-5.10).
    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFiles.MIME_TYPE),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val exported = state.orders.size
            val message = runCatching {
                ExportFiles.writeToUri(context, uri, viewModel.buildExportBytes(labels))
            }.fold(
                onSuccess = { resources.getString(R.string.export_done, exported) },
                onFailure = { exportFailedMessage },
            )
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searchVisible) {
                        SearchField(
                            query = state.query,
                            onQueryChange = viewModel::setQuery,
                        )
                    } else {
                        Text(stringResource(R.string.orders_title))
                    }
                },
                actions = {
                    if (searchVisible) {
                        IconButton(onClick = {
                            searchVisible = false
                            viewModel.setQuery("")
                        }) {
                            Icon(Icons.Default.Close, stringResource(R.string.orders_search_close))
                        }
                    } else {
                        IconButton(onClick = { searchVisible = true }) {
                            Icon(Icons.Default.Search, stringResource(R.string.orders_search_open))
                        }
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, stringResource(R.string.orders_menu))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_save)) },
                            onClick = {
                                menuExpanded = false
                                if (state.orders.isEmpty()) {
                                    scope.launch { snackbarHostState.showSnackbar(emptyExportMessage) }
                                } else {
                                    saveFileLauncher.launch(ExportFiles.defaultFileName())
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_share)) },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    val message = shareOrders(
                                        context = context,
                                        viewModel = viewModel,
                                        labels = labels,
                                        orderCount = state.orders.size,
                                        shareTitle = shareTitle,
                                        emptyMessage = emptyExportMessage,
                                        failedMessage = exportFailedMessage,
                                        noAppMessage = noShareAppMessage,
                                    )
                                    if (message != null) snackbarHostState.showSnackbar(message)
                                }
                            },
                        )
                    }
                },
            )
        },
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
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.orders.isEmpty() -> EmptyState(
                isSearching = state.query.isNotBlank(),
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
                items(state.orders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        onClick = { onOpenOrder(order.id) },
                        onDelete = {
                            viewModel.delete(order)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = deletedMessage,
                                    actionLabel = undoLabel,
                                    duration = SnackbarDuration.Short,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.undoDelete()
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Готовит и отправляет файл. Возвращает текст для Snackbar либо null, если
 * сообщение не нужно (чужое приложение открылось штатно).
 */
private suspend fun shareOrders(
    context: Context,
    viewModel: OrdersViewModel,
    labels: ExportLabels,
    orderCount: Int,
    shareTitle: String,
    emptyMessage: String,
    failedMessage: String,
    noAppMessage: String,
): String? {
    if (orderCount == 0) return emptyMessage
    val uri = runCatching {
        ExportFiles.writeToShareCache(
            context = context,
            fileName = ExportFiles.defaultFileName(),
            bytes = viewModel.buildExportBytes(labels),
        )
    }.getOrElse { return failedMessage }
    return try {
        context.startActivity(ExportFiles.shareIntent(uri, shareTitle))
        null
    } catch (_: ActivityNotFoundException) {
        noAppMessage
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.orders_search_hint)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, stringResource(R.string.orders_search_clear))
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun EmptyState(isSearching: Boolean, modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isSearching) {
                Text(
                    text = stringResource(R.string.orders_nothing_found),
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Text(
                    text = stringResource(R.string.orders_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.orders_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OrderCard(order: Order, onClick: () -> Unit, onDelete: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateUtils.formatDate(order.orderDate),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = order.customerPhone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                order.amount?.let { amount ->
                    Text(
                        text = stringResource(R.string.orders_amount_value, formatAmount(amount)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, stringResource(R.string.orders_delete))
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 0.dp))
            Text(
                text = order.productInfo,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
    }
}
