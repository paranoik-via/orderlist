package com.cherenkov.orderlist.ui.products

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.domain.AmountParseResult
import com.cherenkov.orderlist.domain.OrderValidator
import com.cherenkov.orderlist.domain.Product
import com.cherenkov.orderlist.domain.ProductValidationError
import com.cherenkov.orderlist.domain.ProductValidationResult
import com.cherenkov.orderlist.domain.ProductValidator
import com.cherenkov.orderlist.domain.ValidationError
import com.cherenkov.orderlist.ui.EmptyState
import com.cherenkov.orderlist.ui.OrdersViewModel
import com.cherenkov.orderlist.ui.SearchField
import com.cherenkov.orderlist.ui.TestTags
import com.cherenkov.orderlist.ui.formatAmount
import com.cherenkov.orderlist.ui.toAmountInput
import kotlinx.coroutines.launch

/**
 * Состояние диалога товара. Хранится в `rememberSaveable`, поэтому переживает поворот экрана
 * и смерть процесса (NFR-4).
 */
private data class ProductFormState(
    val visible: Boolean = false,
    val id: Long = 0L,
    val name: String = "",
    val price: String = "",
) : java.io.Serializable

/**
 * Справочник товаров.
 *
 * В режиме справочника ([pickMode] = false) товары добавляют, правят и удаляют.
 * В режиме выбора экран открыт поверх формы заказа: нажатие на товар возвращает его в заказ
 * через [onPick], кнопка и жест «назад» закрывают экран через [onClose].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    viewModel: OrdersViewModel,
    pickMode: Boolean,
    onPick: (Product) -> Unit = {},
    onClose: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    val state by viewModel.productsUiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Строка поиска живёт в ViewModel и не сбрасывается при уходе с экрана. Поэтому при
    // возвращении с непустым запросом поле поиска должно быть открыто, а не спрятано,
    // иначе список останется отфильтрованным без видимой причины.
    var searchVisible by rememberSaveable {
        mutableStateOf(viewModel.productsUiState.value.query.isNotEmpty())
    }
    var form by rememberSaveable { mutableStateOf(ProductFormState()) }
    var errors by remember { mutableStateOf(ProductValidationResult()) }

    val deletedMessage = stringResource(R.string.products_deleted)
    val undoLabel = stringResource(R.string.orders_undo)
    val searchHint = stringResource(R.string.products_search_hint)

    fun closeSearch() {
        searchVisible = false
        viewModel.setProductQuery("")
    }

    fun openEditor(product: Product? = null) {
        form = ProductFormState(
            visible = true,
            id = product?.id ?: 0L,
            name = product?.name.orEmpty(),
            price = product?.price?.toAmountInput().orEmpty(),
        )
        errors = ProductValidationResult()
    }

    fun saveProduct() {
        val result = ProductValidator.validate(form.name, form.price)
        errors = result
        if (!result.isValid) return
        scope.launch {
            val price = when (val parsed = OrderValidator.parseAmount(form.price)) {
                is AmountParseResult.Value -> OrderValidator.roundAmount(parsed.amount)
                else -> null
            }
            viewModel.saveProduct(Product(id = form.id, name = form.name.trim(), price = price))
            form = ProductFormState()
        }
    }

    // В режиме выбора системный «назад» закрывает экран. Этот обработчик добавлен позже
    // обработчика формы заказа, поэтому срабатывает именно он.
    BackHandler(enabled = pickMode, onBack = onClose)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searchVisible) {
                        SearchField(
                            query = state.query,
                            onValueChange = viewModel::setProductQuery,
                            placeholder = searchHint,
                        )
                    } else {
                        Text(
                            stringResource(
                                if (pickMode) R.string.products_pick_title else R.string.products_title,
                            ),
                        )
                    }
                },
                navigationIcon = {
                    if (pickMode) {
                        IconButton(onClick = onClose) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                stringResource(R.string.order_back),
                            )
                        }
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
                onClick = { openEditor() },
                modifier = Modifier.testTag(TestTags.ADD_PRODUCT),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.products_add)) },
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

            state.products.isEmpty() -> EmptyState(
                title = stringResource(
                    if (state.query.isNotBlank()) R.string.orders_nothing_found else R.string.products_empty_title,
                ),
                subtitle = if (state.query.isBlank()) stringResource(R.string.products_empty_subtitle) else null,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag(TestTags.PRODUCT_LIST),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.products, key = { it.id }) { product ->
                    ProductCard(
                        product = product,
                        onClick = { if (pickMode) onPick(product) else openEditor(product) },
                        // В режиме выбора товары не удаляют: здесь их только выбирают.
                        onDelete = if (pickMode) {
                            null
                        } else {
                            {
                                viewModel.deleteProduct(product)
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = deletedMessage,
                                        actionLabel = undoLabel,
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        viewModel.restoreProduct(product)
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    if (form.visible) {
        ProductEditorDialog(
            form = form,
            errors = errors,
            onNameChange = {
                form = form.copy(name = it)
                errors = errors.copy(nameError = null)
            },
            onPriceChange = {
                form = form.copy(price = it)
                errors = errors.copy(priceError = null)
            },
            onDismiss = { form = ProductFormState() },
            onSave = { saveProduct() },
        )
    }
}

/** Редактор товара: название и необязательная цена, ошибки выводятся под полями. */
@Composable
private fun ProductEditorDialog(
    form: ProductFormState,
    errors: ProductValidationResult,
    onNameChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (form.id == 0L) R.string.product_new_title else R.string.product_edit_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.product_field_name)) },
                    singleLine = true,
                    isError = errors.nameError != null,
                    supportingText = nameErrorText(errors.nameError)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.PRODUCT_NAME),
                )
                OutlinedTextField(
                    value = form.price,
                    onValueChange = onPriceChange,
                    label = { Text(stringResource(R.string.product_field_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errors.priceError != null,
                    supportingText = priceErrorText(errors.priceError)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.PRODUCT_PRICE),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSave,
                modifier = Modifier.testTag(TestTags.SAVE_PRODUCT),
            ) {
                Text(stringResource(R.string.order_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.order_dialog_cancel))
            }
        },
    )
}

@Composable
private fun nameErrorText(error: ProductValidationError?): String? = when (error) {
    null -> null
    ProductValidationError.NAME_EMPTY -> stringResource(R.string.error_product_name_empty)
    ProductValidationError.NAME_TOO_LONG ->
        stringResource(R.string.error_product_name_too_long, ProductValidator.MAX_NAME_LENGTH)
}

@Composable
private fun priceErrorText(error: ValidationError?): String? = when (error) {
    null -> null
    ValidationError.AMOUNT_INVALID -> stringResource(R.string.error_price_invalid)
    ValidationError.AMOUNT_NEGATIVE -> stringResource(R.string.error_price_negative)
    ValidationError.AMOUNT_TOO_BIG -> stringResource(R.string.error_price_too_big)
    else -> null
}

@Composable
private fun ProductCard(product: Product, onClick: () -> Unit, onDelete: (() -> Unit)?) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(
                start = 16.dp,
                end = if (onDelete != null) 4.dp else 16.dp,
                top = 12.dp,
                bottom = 12.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                product.price?.let { price ->
                    Text(
                        text = stringResource(R.string.orders_amount_value, formatAmount(price)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, stringResource(R.string.orders_delete))
                }
            }
        }
    }
}
