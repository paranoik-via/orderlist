package com.cherenkov.orderlist.ui.export

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.excel.ExportLabels
import com.cherenkov.orderlist.export.ExportFiles
import com.cherenkov.orderlist.ui.AppMenuButton
import com.cherenkov.orderlist.ui.PeriodSelector
import com.cherenkov.orderlist.ui.formatAmount
import com.cherenkov.orderlist.ui.rememberExportLabels
import kotlinx.coroutines.launch

/**
 * Раздел «Экспорт»: заказы за период сохраняются в файл Excel или отправляются
 * через «Поделиться». Сохранение — через системный диалог, разрешения не нужны.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    viewModel: ExportViewModel,
    onOpenMenu: () -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val labels = rememberExportLabels()
    // Resources берётся в композиции: обращение к LocalContext.current из колбэка
    // не реагирует на смену конфигурации.
    val resources = LocalResources.current

    val emptyMessage = stringResource(R.string.export_empty)
    val failedMessage = stringResource(R.string.export_failed)
    val shareTitle = stringResource(R.string.export_share_title)
    val noAppMessage = stringResource(R.string.export_no_app)

    // Сохранение файла: место выбирает пользователь.
    val saveFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportFiles.MIME_TYPE),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val exported = state.orderCount
            val message = runCatching {
                ExportFiles.writeToUri(context, uri, viewModel.buildExportBytes(labels))
            }.fold(
                onSuccess = { resources.getString(R.string.export_done, exported) },
                onFailure = { failedMessage },
            )
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { AppMenuButton(onOpenMenu) },
                title = { Text(stringResource(R.string.section_export)) },
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.export_period_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(modifier = Modifier.padding(top = 8.dp)) {
                        PeriodSelector(
                            period = state.period,
                            allowAll = true,
                            onChange = viewModel::setPeriod,
                        )
                    }
                }
            }

            val hasOrders = state.orderCount > 0
            Text(
                text = if (hasOrders) {
                    stringResource(
                        R.string.export_summary,
                        pluralStringResource(R.plurals.orders_count, state.orderCount, state.orderCount),
                        formatAmount(state.total),
                    )
                } else {
                    stringResource(R.string.export_summary_empty)
                },
                style = MaterialTheme.typography.bodyLarge,
            )

            Button(
                onClick = { saveFileLauncher.launch(ExportFiles.defaultFileName()) },
                enabled = hasOrders,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.export_save))
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val message = shareOrders(
                            context = context,
                            viewModel = viewModel,
                            labels = labels,
                            shareTitle = shareTitle,
                            emptyMessage = emptyMessage,
                            failedMessage = failedMessage,
                            noAppMessage = noAppMessage,
                        )
                        if (message != null) snackbarHostState.showSnackbar(message)
                    }
                },
                enabled = hasOrders,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.export_share))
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
    viewModel: ExportViewModel,
    labels: ExportLabels,
    shareTitle: String,
    emptyMessage: String,
    failedMessage: String,
    noAppMessage: String,
): String? {
    if (viewModel.uiState.value.orderCount == 0) return emptyMessage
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
