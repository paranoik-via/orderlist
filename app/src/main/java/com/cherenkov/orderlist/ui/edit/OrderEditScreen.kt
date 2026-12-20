package com.cherenkov.orderlist.ui.edit

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.contacts.ContactReader
import com.cherenkov.orderlist.contacts.PickPhoneContactContract
import com.cherenkov.orderlist.domain.AmountParseResult
import com.cherenkov.orderlist.domain.CustomerSuggestions
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.LineValidationResult
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderInput
import com.cherenkov.orderlist.domain.OrderLineInput
import com.cherenkov.orderlist.domain.OrderStatus
import com.cherenkov.orderlist.domain.OrderValidationResult
import com.cherenkov.orderlist.domain.OrderValidator
import com.cherenkov.orderlist.domain.ValidationError
import com.cherenkov.orderlist.domain.toOrder
import com.cherenkov.orderlist.ui.OrdersViewModel
import com.cherenkov.orderlist.ui.StatusLabel
import com.cherenkov.orderlist.ui.TestTags
import com.cherenkov.orderlist.ui.formatAmount
import com.cherenkov.orderlist.ui.products.ProductsViewModel
import com.cherenkov.orderlist.ui.toAmountInput
import kotlinx.coroutines.launch

/** Позиция в форме: ровно то, что пользователь набрал. */
data class LineInput(
    /** Товар справочника, если позиция выбрана из него; для своего товара — `null`. */
    val productId: Long? = null,
    val name: String = "",
    val quantity: String = "1",
    val price: String = "",
) : java.io.Serializable

/**
 * Состояние формы. Хранится в `rememberSaveable`, поэтому переживает поворот экрана
 * и смерть процесса без отдельного ViewModel и `SavedStateHandle`.
 */
data class OrderFormState(
    val orderDateUtc: Long,
    val deliveryDateUtc: Long? = null,
    val name: String = "",
    val contact: String = "",
    val lines: ArrayList<LineInput> = ArrayList(),
    val note: String = "",
    /** Статус существующего заказа; `null` у нового — тот сохраняется со статусом «Новый». */
    val status: OrderStatus? = null,
    val createdAt: Long? = null,
) : java.io.Serializable {

    /** Итог по позициям, где количество и цена уже введены. */
    val total: Double
        get() = OrderValidator.roundAmount(lines.sumOf { line ->
            val quantity = (OrderValidator.parseAmount(line.quantity) as? AmountParseResult.Value)?.amount
            val price = (OrderValidator.parseAmount(line.price) as? AmountParseResult.Value)?.amount
            if (quantity == null || price == null) 0.0 else quantity * price
        })
}

/** Какую дату выбирает открытый календарь. */
private enum class DateTarget { ORDER_DATE, DELIVERY_DATE }

/**
 * Форма заказа: новый ([orderId] == 0) или существующий.
 *
 * Позиции добавляются из справочника или вписываются вручную («на производство»).
 * У существующего заказа есть блок статуса с кнопками разрешённых переходов.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderEditScreen(
    viewModel: OrdersViewModel,
    productsViewModel: ProductsViewModel,
    orderId: Long,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var form by rememberSaveable { mutableStateOf(OrderFormState(DateUtils.todayUtcMillis())) }
    var initialForm by rememberSaveable { mutableStateOf(form) }
    var isLoading by rememberSaveable { mutableStateOf(orderId != 0L) }
    var errors by remember { mutableStateOf(OrderValidationResult()) }
    var dateTarget by remember { mutableStateOf<DateTarget?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pickingProduct by rememberSaveable { mutableStateOf(false) }
    var nameFocused by remember { mutableStateOf(false) }

    val products by productsViewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()

    val contactsMissingMessage = stringResource(R.string.order_contacts_app_missing)
    val contactReadFailedMessage = stringResource(R.string.order_contact_read_failed)

    val isDirty = form != initialForm

    LaunchedEffect(orderId) {
        if (orderId != 0L && isLoading) {
            viewModel.loadOrder(orderId)?.let { order ->
                val loaded = order.toFormState()
                // Два разных объекта: форма меняется только через copy, и сравнение с initialForm честное.
                form = loaded
                initialForm = loaded.copy()
            }
            isLoading = false
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(PickPhoneContactContract()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val contact = ContactReader.read(context, uri)
        if (contact == null) {
            scope.launch { snackbarHostState.showSnackbar(contactReadFailedMessage) }
        } else {
            form = form.copy(name = contact.name, contact = contact.phone)
            errors = errors.copy(nameError = null, contactError = null)
        }
    }

    fun requestExit() {
        if (isDirty) showDiscardDialog = true else onDone()
    }

    /** Пересобирает список позиций: исходный список не меняется на месте. */
    fun updateLines(transform: (ArrayList<LineInput>) -> List<LineInput>) {
        form = form.copy(lines = ArrayList(transform(ArrayList(form.lines))))
    }

    fun addLine(line: LineInput) {
        updateLines { it.apply { add(line) } }
        errors = errors.copy(itemsError = null)
    }

    fun removeLine(index: Int) {
        updateLines { it.filterIndexed { i, _ -> i != index } }
        // Ошибки показываются после «Сохранить»; после удаления позиции они теряют смысл.
        errors = OrderValidationResult()
    }

    fun changeStatus(target: OrderStatus) {
        scope.launch {
            val changed = viewModel.setStatus(orderId, target)
            if (!changed) return@launch
            // Статус читается из базы: «Собран» мог сразу стать «Ожидает доставку».
            val fresh = viewModel.loadOrder(orderId)?.status ?: target
            form = form.copy(status = fresh)
            initialForm = initialForm.copy(status = fresh)
        }
    }

    BackHandler(enabled = isDirty) { showDiscardDialog = true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (orderId == 0L) R.string.order_new_title else R.string.order_edit_title,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { requestExit() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            stringResource(R.string.order_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (isLoading) {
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
                // Edge-to-edge (enableEdgeToEdge в MainActivity) отключает системное
                // ужимание окна под клавиатуру, поэтому Compose не знает высоту клавиатуры,
                // пока это не указано явно. Без imePadding() поле под клавиатурой не докрутить.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DateField(
                label = stringResource(R.string.order_field_date),
                dateUtc = form.orderDateUtc,
                emptyText = "",
                onPick = { dateTarget = DateTarget.ORDER_DATE },
                onClear = null,
                isError = errors.orderDateError != null,
                supportingText = errorText(errors.orderDateError)?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_DATE),
            )

            DateField(
                label = stringResource(R.string.order_field_delivery_date),
                dateUtc = form.deliveryDateUtc,
                emptyText = stringResource(R.string.order_delivery_empty),
                onPick = { dateTarget = DateTarget.DELIVERY_DATE },
                onClear = {
                    form = form.copy(deliveryDateUtc = null)
                    errors = errors.copy(deliveryDateError = null)
                },
                isError = errors.deliveryDateError != null,
                supportingText = errorText(errors.deliveryDateError)?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_DELIVERY_DATE),
            )

            OutlinedButton(
                onClick = {
                    try {
                        pickContactLauncher.launch(Unit)
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbarHostState.showSnackbar(contactsMissingMessage) }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.PICK_CONTACT),
            ) {
                Icon(Icons.Default.Person, contentDescription = null)
                Text(
                    text = stringResource(R.string.order_pick_contact),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            OutlinedTextField(
                value = form.name,
                onValueChange = {
                    form = form.copy(name = it)
                    errors = errors.copy(nameError = null)
                },
                label = { Text(stringResource(R.string.order_field_name)) },
                singleLine = true,
                isError = errors.nameError != null,
                supportingText = errorText(errors.nameError)?.let { { Text(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { nameFocused = it.isFocused }
                    .testTag(TestTags.FIELD_NAME),
            )

            // Подсказки видны, пока поле имени в фокусе: выбранный вариант заполняет имя и контакт.
            val suggestions = if (nameFocused) {
                CustomerSuggestions.suggest(customers, form.name)
            } else {
                emptyList()
            }
            if (suggestions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.forEach { customer ->
                        AssistChip(
                            onClick = {
                                form = form.copy(
                                    name = customer.name,
                                    contact = customer.contact ?: form.contact,
                                )
                                errors = errors.copy(nameError = null, contactError = null)
                            },
                            label = {
                                val contact = customer.contact
                                Text(if (contact.isNullOrBlank()) customer.name else "${customer.name} · $contact")
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = form.contact,
                onValueChange = {
                    form = form.copy(contact = it)
                    errors = errors.copy(contactError = null)
                },
                label = { Text(stringResource(R.string.order_field_contact)) },
                singleLine = true,
                isError = errors.contactError != null,
                supportingText = errorText(errors.contactError)?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_CONTACT),
            )

            Text(
                text = stringResource(R.string.order_section_items),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp),
            )

            form.lines.forEachIndexed { index, line ->
                LineEditor(
                    index = index,
                    line = line,
                    result = errors.lines.getOrNull(index) ?: LineValidationResult(),
                    onChange = { updated -> updateLines { it.apply { set(index, updated) } } },
                    onRemove = { removeLine(index) },
                )
            }

            errors.itemsError?.let { error ->
                Text(
                    text = errorText(error).orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { pickingProduct = true },
                    modifier = Modifier.weight(1f).testTag(TestTags.ADD_CATALOG_LINE),
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null)
                    Text(
                        text = stringResource(R.string.order_add_catalog_item),
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 2,
                    )
                }
                OutlinedButton(
                    onClick = { addLine(LineInput()) },
                    modifier = Modifier.weight(1f).testTag(TestTags.ADD_CUSTOM_LINE),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(
                        text = stringResource(R.string.order_add_custom_item),
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 2,
                    )
                }
            }

            Text(
                text = stringResource(R.string.order_total, formatAmount(form.total)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = form.note,
                onValueChange = {
                    form = form.copy(note = it)
                    errors = errors.copy(noteError = null)
                },
                label = { Text(stringResource(R.string.order_field_note)) },
                minLines = 2,
                isError = errors.noteError != null,
                supportingText = errorText(errors.noteError)?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_NOTE),
            )

            form.status?.let { status ->
                StatusPanel(status = status, hasDeliveryDate = form.deliveryDateUtc != null, onAction = ::changeStatus)
            }

            Button(
                onClick = {
                    val input = form.toInput()
                    val result = OrderValidator.validate(input, System.currentTimeMillis())
                    errors = result
                    if (!result.isValid) return@Button
                    scope.launch {
                        viewModel.save(
                            input.toOrder(
                                id = orderId,
                                status = form.status ?: OrderStatus.NEW,
                                createdAt = form.createdAt ?: System.currentTimeMillis(),
                            ),
                        )
                        onDone()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp)
                    .testTag(TestTags.SAVE_ORDER),
            ) {
                Text(stringResource(R.string.order_save))
            }
        }
    }

    if (pickingProduct) {
        ProductPickerDialog(
            products = products,
            onPick = { product ->
                addLine(
                    LineInput(
                        productId = product.id,
                        name = product.name,
                        quantity = "1",
                        price = product.price?.toAmountInput().orEmpty(),
                    ),
                )
                pickingProduct = false
            },
            onDismiss = { pickingProduct = false },
        )
    }

    dateTarget?.let { target ->
        val current = when (target) {
            DateTarget.ORDER_DATE -> form.orderDateUtc
            DateTarget.DELIVERY_DATE -> form.deliveryDateUtc ?: form.orderDateUtc
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = current)
        DatePickerDialog(
            onDismissRequest = { dateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            val pickedUtc = DateUtils.normalizeToStartOfDay(picked)
                            form = if (target == DateTarget.ORDER_DATE) {
                                form.copy(orderDateUtc = pickedUtc)
                            } else {
                                form.copy(deliveryDateUtc = pickedUtc)
                            }
                            errors = if (target == DateTarget.ORDER_DATE) {
                                errors.copy(orderDateError = null)
                            } else {
                                errors.copy(deliveryDateError = null)
                            }
                        }
                        dateTarget = null
                    },
                ) {
                    Text(stringResource(R.string.order_dialog_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { dateTarget = null }) {
                    Text(stringResource(R.string.order_dialog_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.order_discard_title)) },
            text = { Text(stringResource(R.string.order_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDone()
                    },
                ) {
                    Text(stringResource(R.string.order_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.order_discard_cancel))
                }
            },
        )
    }
}

/** Одна позиция: название, количество, цена за штуку; справа — итог позиции и кнопка «убрать». */
@Composable
private fun LineEditor(
    index: Int,
    line: LineInput,
    result: LineValidationResult,
    onChange: (LineInput) -> Unit,
    onRemove: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = line.name,
                    onValueChange = { onChange(line.copy(name = it)) },
                    label = { Text(stringResource(R.string.order_line_name)) },
                    singleLine = true,
                    isError = result.nameError != null,
                    supportingText = errorText(result.nameError)?.let { { Text(it) } },
                    modifier = Modifier.weight(1f).testTag(TestTags.LINE_NAME + index),
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Default.Close, stringResource(R.string.order_line_remove))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(end = 12.dp)) {
                OutlinedTextField(
                    value = line.quantity,
                    onValueChange = { onChange(line.copy(quantity = it)) },
                    label = { Text(stringResource(R.string.order_line_quantity)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = result.quantityError != null,
                    supportingText = errorText(result.quantityError)?.let { { Text(it) } },
                    modifier = Modifier.weight(1f).testTag(TestTags.LINE_QUANTITY + index),
                )
                OutlinedTextField(
                    value = line.price,
                    onValueChange = { onChange(line.copy(price = it)) },
                    label = { Text(stringResource(R.string.order_line_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = result.priceError != null,
                    supportingText = errorText(result.priceError)?.let { { Text(it) } },
                    modifier = Modifier.weight(1.4f).testTag(TestTags.LINE_PRICE + index),
                )
            }
        }
    }
}

/**
 * Статус заказа и кнопки разрешённых переходов. «Вернуть» — на случай ошибочного нажатия.
 */
@Composable
private fun StatusPanel(
    status: OrderStatus,
    hasDeliveryDate: Boolean,
    onAction: (OrderStatus) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.order_status_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                StatusLabel(status)
            }
            if (status == OrderStatus.ASSEMBLED) {
                Text(
                    text = stringResource(
                        if (hasDeliveryDate) R.string.order_assembled_hint else R.string.order_assembled_no_date,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            status.manualTransitions.forEach { target ->
                StatusActionButton(from = status, to = target, onClick = { onAction(target) })
            }
        }
    }
}

@Composable
private fun StatusActionButton(from: OrderStatus, to: OrderStatus, onClick: () -> Unit) {
    val label = when (to) {
        OrderStatus.ASSEMBLED -> R.string.order_action_assemble
        OrderStatus.DELIVERED -> R.string.order_action_deliver
        OrderStatus.CANCELLED -> R.string.order_action_cancel
        OrderStatus.NEW -> if (from == OrderStatus.ASSEMBLED) {
            R.string.order_action_return_new
        } else {
            R.string.order_action_restore
        }
        OrderStatus.AWAITING_DELIVERY -> return
    }
    val tag = when (to) {
        OrderStatus.ASSEMBLED -> TestTags.STATUS_ASSEMBLE
        OrderStatus.DELIVERED -> TestTags.STATUS_DELIVER
        OrderStatus.CANCELLED -> TestTags.STATUS_CANCEL
        else -> ""
    }
    when (to) {
        OrderStatus.CANCELLED -> OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().testTag(tag),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Text(stringResource(label))
        }

        OrderStatus.NEW -> TextButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().testTag(tag),
        ) {
            Text(stringResource(label))
        }

        else -> Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().testTag(tag),
        ) {
            Text(stringResource(label))
        }
    }
}

private fun Order.toFormState(): OrderFormState = OrderFormState(
    orderDateUtc = orderDate,
    deliveryDateUtc = deliveryDate,
    name = customerName,
    contact = customerContact.orEmpty(),
    lines = ArrayList(
        items.map { LineInput(it.productId, it.name, it.quantity.toAmountInput(), it.price.toAmountInput()) },
    ),
    note = note.orEmpty(),
    status = status,
    createdAt = createdAt,
)

private fun OrderFormState.toInput(): OrderInput = OrderInput(
    orderDateUtcMillis = orderDateUtc,
    deliveryDateUtcMillis = deliveryDateUtc,
    name = name,
    contact = contact,
    lines = lines.map { OrderLineInput(it.name, it.quantity, it.price, it.productId) },
    note = note,
)

@Composable
private fun errorText(error: ValidationError?): String? = when (error) {
    null -> null
    ValidationError.DATE_TOO_EARLY -> stringResource(R.string.error_date_too_early)
    ValidationError.DATE_TOO_LATE -> stringResource(R.string.error_date_too_late)
    ValidationError.NAME_EMPTY -> stringResource(R.string.error_name_empty)
    ValidationError.NAME_TOO_LONG -> stringResource(R.string.error_name_too_long, OrderValidator.MAX_NAME_LENGTH)
    ValidationError.CONTACT_TOO_LONG -> stringResource(R.string.error_contact_too_long, OrderValidator.MAX_CONTACT_LENGTH)
    ValidationError.ITEMS_EMPTY -> stringResource(R.string.error_items_empty)
    ValidationError.ITEM_NAME_EMPTY -> stringResource(R.string.error_item_name_empty)
    ValidationError.ITEM_NAME_TOO_LONG -> stringResource(R.string.error_item_name_too_long, OrderValidator.MAX_ITEM_NAME_LENGTH)
    ValidationError.QUANTITY_EMPTY -> stringResource(R.string.error_quantity_empty)
    ValidationError.QUANTITY_INVALID -> stringResource(R.string.error_quantity_invalid)
    ValidationError.QUANTITY_NOT_POSITIVE -> stringResource(R.string.error_quantity_not_positive)
    ValidationError.QUANTITY_TOO_BIG -> stringResource(R.string.error_quantity_too_big)
    ValidationError.PRICE_EMPTY -> stringResource(R.string.error_price_empty)
    ValidationError.AMOUNT_INVALID -> stringResource(R.string.error_price_invalid)
    ValidationError.AMOUNT_NEGATIVE -> stringResource(R.string.error_price_negative)
    ValidationError.AMOUNT_TOO_BIG -> stringResource(R.string.error_price_too_big)
    ValidationError.NOTE_TOO_LONG -> stringResource(R.string.error_note_too_long, OrderValidator.MAX_NOTE_LENGTH)
}
