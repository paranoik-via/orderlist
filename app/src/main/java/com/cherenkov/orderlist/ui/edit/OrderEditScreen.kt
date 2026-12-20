package com.cherenkov.orderlist.ui.edit

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cherenkov.orderlist.R
import com.cherenkov.orderlist.contacts.ContactReader
import com.cherenkov.orderlist.contacts.PickPhoneContactContract
import com.cherenkov.orderlist.domain.AmountParseResult
import com.cherenkov.orderlist.domain.DateUtils
import com.cherenkov.orderlist.domain.Order
import com.cherenkov.orderlist.domain.OrderInput
import com.cherenkov.orderlist.domain.OrderValidator
import com.cherenkov.orderlist.domain.ValidationError
import com.cherenkov.orderlist.domain.ValidationResult
import androidx.compose.ui.platform.testTag
import com.cherenkov.orderlist.ui.OrdersViewModel
import com.cherenkov.orderlist.ui.TestTags
import com.cherenkov.orderlist.ui.products.ProductsScreen
import com.cherenkov.orderlist.ui.toAmountInput
import kotlinx.coroutines.launch

/**
 * Состояние формы. Хранится в `rememberSaveable`, поэтому переживает поворот экрана
 * и смерть процесса (NFR-4) без отдельного ViewModel и `SavedStateHandle`.
 */
data class OrderFormState(
    val dateUtcMillis: Long,
    val name: String = "",
    val phone: String = "",
    val product: String = "",
    val amount: String = "",
    val note: String = "",
    val createdAt: Long? = null,
) : java.io.Serializable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderEditScreen(
    viewModel: OrdersViewModel,
    orderId: Long,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var form by rememberSaveable { mutableStateOf(OrderFormState(DateUtils.todayUtcMillis())) }
    var initialForm by rememberSaveable { mutableStateOf(form) }
    var isLoading by rememberSaveable { mutableStateOf(orderId != 0L) }
    var errors by remember { mutableStateOf(ValidationResult()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pickingProduct by rememberSaveable { mutableStateOf(false) }

    val contactsMissingMessage = stringResource(R.string.order_contacts_app_missing)
    val contactReadFailedMessage = stringResource(R.string.order_contact_read_failed)

    val isDirty = form != initialForm

    androidx.compose.runtime.LaunchedEffect(orderId) {
        if (orderId != 0L && isLoading) {
            viewModel.loadOrder(orderId)?.let { order ->
                val loaded = OrderFormState(
                    dateUtcMillis = order.orderDate,
                    name = order.customerName,
                    phone = order.customerPhone,
                    product = order.productInfo,
                    amount = order.amount?.toAmountInput().orEmpty(),
                    note = order.note.orEmpty(),
                    createdAt = order.createdAt,
                )
                form = loaded
                initialForm = loaded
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
            form = form.copy(name = contact.name, phone = contact.phone)
            errors = errors.copy(nameError = null, phoneError = null)
        }
    }

    fun requestExit() {
        if (isDirty) showDiscardDialog = true else onDone()
    }

    BackHandler(enabled = isDirty) { showDiscardDialog = true }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    // ужимание окна под клавиатуру (adjustResize из манифеста перестаёт
                    // действовать), поэтому Compose не знает высоту клавиатуры, пока это
                    // не указано явно. imePadding() добавляет нижний отступ по высоте
                    // клавиатуры — без него скролл не может докрутить до поля, скрытого
                    // под клавиатурой, и автоскролл к сфокусированному полю не срабатывает.
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = DateUtils.formatDate(form.dateUtcMillis),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.order_field_date)) },
                    isError = errors.dateError != null,
                    supportingText = errorText(errors.dateError)?.let { { Text(it) } },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.DateRange, stringResource(R.string.order_pick_date))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_DATE),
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
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_NAME),
                )

                OutlinedTextField(
                    value = form.phone,
                    onValueChange = {
                        form = form.copy(phone = it)
                        errors = errors.copy(phoneError = null)
                    },
                    label = { Text(stringResource(R.string.order_field_phone)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                    ),
                    isError = errors.phoneError != null,
                    supportingText = errorText(errors.phoneError)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_PHONE),
                )

                OutlinedTextField(
                    value = form.product,
                    onValueChange = {
                        form = form.copy(product = it)
                        errors = errors.copy(productError = null)
                    },
                    label = { Text(stringResource(R.string.order_field_product)) },
                    minLines = 3,
                    isError = errors.productError != null,
                    supportingText = errorText(errors.productError)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_PRODUCT),
                )

                OutlinedButton(
                    onClick = {
                        // Снять фокус с полей формы: иначе клавиатура остаётся открытой
                        // поверх экрана выбора — форма-то остаётся в композиции.
                        focusManager.clearFocus()
                        pickingProduct = true
                    },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.PICK_PRODUCT),
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null)
                    Text(
                        text = stringResource(R.string.order_pick_product),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                OutlinedTextField(
                    value = form.amount,
                    onValueChange = {
                        form = form.copy(amount = it)
                        errors = errors.copy(amountError = null)
                    },
                    label = { Text(stringResource(R.string.order_field_amount)) },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                    ),
                    isError = errors.amountError != null,
                    supportingText = errorText(errors.amountError)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth().testTag(TestTags.FIELD_AMOUNT),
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

                Button(
                    onClick = {
                        val input = OrderInput(
                            dateUtcMillis = form.dateUtcMillis,
                            name = form.name,
                            phone = form.phone,
                            product = form.product,
                            amountRaw = form.amount,
                            note = form.note,
                        )
                        val result = OrderValidator.validate(input, System.currentTimeMillis())
                        errors = result
                        if (!result.isValid) return@Button
                        scope.launch {
                            viewModel.save(form.toOrder(orderId))
                            onDone()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag(TestTags.SAVE_ORDER),
                ) {
                    Text(stringResource(R.string.order_save))
                }
            }
        }

        // Экран выбора товара рисуется поверх формы, а не заменяет её: форма остаётся
        // в композиции и не теряет введённое.
        if (pickingProduct) {
            ProductsScreen(
                viewModel = viewModel,
                pickMode = true,
                onPick = { product ->
                    // Цена подставляется только в пустую сумму: введённое вручную не затирается.
                    form = form.copy(
                        product = product.name,
                        amount = form.amount.ifBlank { product.price?.toAmountInput().orEmpty() },
                    )
                    errors = errors.copy(productError = null, amountError = null)
                    pickingProduct = false
                },
                onClose = { pickingProduct = false },
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = form.dateUtcMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { selected ->
                        form = form.copy(dateUtcMillis = DateUtils.normalizeToStartOfDay(selected))
                        errors = errors.copy(dateError = null)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.order_dialog_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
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
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDone()
                }) {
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

private fun OrderFormState.toOrder(orderId: Long): Order {
    val parsedAmount = when (val parsed = OrderValidator.parseAmount(amount)) {
        is AmountParseResult.Value -> OrderValidator.roundAmount(parsed.amount)
        else -> null
    }
    return Order(
        id = orderId,
        orderDate = DateUtils.normalizeToStartOfDay(dateUtcMillis),
        customerName = name.trim(),
        customerPhone = phone.trim(),
        productInfo = product.trim(),
        amount = parsedAmount,
        note = note.trim().ifEmpty { null },
        createdAt = createdAt ?: System.currentTimeMillis(),
    )
}

@Composable
private fun errorText(error: ValidationError?): String? = when (error) {
    null -> null
    ValidationError.NAME_EMPTY -> stringResource(R.string.error_name_empty)
    ValidationError.NAME_TOO_LONG ->
        stringResource(R.string.error_name_too_long, OrderValidator.MAX_NAME_LENGTH)

    ValidationError.PHONE_EMPTY -> stringResource(R.string.error_phone_empty)
    ValidationError.PHONE_TOO_FEW_DIGITS ->
        stringResource(R.string.error_phone_too_few_digits, OrderValidator.MIN_PHONE_DIGITS)

    ValidationError.PHONE_BAD_CHARS -> stringResource(R.string.error_phone_bad_chars)
    ValidationError.PHONE_TOO_LONG ->
        stringResource(R.string.error_phone_too_long, OrderValidator.MAX_PHONE_LENGTH)

    ValidationError.PRODUCT_EMPTY -> stringResource(R.string.error_product_empty)
    ValidationError.PRODUCT_TOO_LONG ->
        stringResource(R.string.error_product_too_long, OrderValidator.MAX_PRODUCT_LENGTH)

    ValidationError.AMOUNT_INVALID -> stringResource(R.string.error_amount_invalid)
    ValidationError.AMOUNT_NEGATIVE -> stringResource(R.string.error_amount_negative)
    ValidationError.AMOUNT_TOO_BIG -> stringResource(R.string.error_amount_too_big)
    ValidationError.NOTE_TOO_LONG ->
        stringResource(R.string.error_note_too_long, OrderValidator.MAX_NOTE_LENGTH)

    ValidationError.DATE_TOO_EARLY -> stringResource(R.string.error_date_too_early)
    ValidationError.DATE_TOO_LATE -> stringResource(R.string.error_date_too_late)
}
