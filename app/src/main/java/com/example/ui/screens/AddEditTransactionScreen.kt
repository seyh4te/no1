package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.WalletEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MyMoneyCard
import com.example.ui.components.ReceiptScannerDialog
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.WalletIconMapper
import androidx.compose.material3.minimumInteractiveComponentSize

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTransactionScreen(
    editingTransactionId: Long?,
    initialType: TransactionType,
    defaultCurrency: CurrencyCode,
    categories: List<CategoryEntity>,
    wallets: List<WalletEntity> = emptyList(),
    loadTransaction: suspend (Long) -> TransactionEntity?,
    onSaveTransaction: (
        id: Long,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        type: TransactionType,
        categoryId: Long,
        timestampMillis: Long,
        note: String,
        walletId: Long?
    ) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onCreateCustomCategory: (name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    onNavigateBack: () -> Unit,
    onBeforeExternalPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    val isEditing = editingTransactionId != null && editingTransactionId > 0L

    var txType by rememberSaveable(editingTransactionId) { mutableStateOf(initialType) }
    var currency by rememberSaveable(editingTransactionId) { mutableStateOf(defaultCurrency) }
    var amountText by rememberSaveable(editingTransactionId) { mutableStateOf("") }
    var titleText by rememberSaveable(editingTransactionId) { mutableStateOf("") }
    var noteText by rememberSaveable(editingTransactionId) { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable(editingTransactionId) { mutableLongStateOf(0L) }
    var selectedWalletId by rememberSaveable(editingTransactionId) { mutableLongStateOf(0L) }
    var userPickedWallet by rememberSaveable(editingTransactionId) { mutableStateOf(false) }
    var timestampMillis by rememberSaveable(editingTransactionId) { mutableLongStateOf(System.currentTimeMillis()) }
    var loaded by rememberSaveable(editingTransactionId) { mutableStateOf(!isEditing) }
    var isMissingTransaction by rememberSaveable(editingTransactionId) { mutableStateOf(false) }

    var errorMessage by remember(editingTransactionId) { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showReceiptScanner by remember { mutableStateOf(false) }
    var receiptAppliedBanner by remember { mutableStateOf<String?>(null) }
    var pendingAutoSelectCategory by remember { mutableStateOf<Pair<String, TransactionType>?>(null) }
    var isSubmitting by rememberSaveable(editingTransactionId) { mutableStateOf(false) }

    LaunchedEffect(editingTransactionId) {
        if (isEditing && !loaded) {
            val tx = loadTransaction(editingTransactionId!!)
            if (tx != null) {
                txType = runCatching { TransactionType.valueOf(tx.type) }
                    .getOrDefault(TransactionType.EXPENSE)
                currency = runCatching { CurrencyCode.valueOf(tx.currencyCode) }
                    .getOrDefault(defaultCurrency)
                amountText = CurrencyUtils.minorToEditableString(tx.amountMinor, currency)
                titleText = tx.title
                noteText = tx.note
                selectedCategoryId = tx.categoryId
                selectedWalletId = tx.walletId ?: 0L
                userPickedWallet = tx.walletId != null && tx.walletId > 0L
                timestampMillis = tx.timestampMillis
                isMissingTransaction = false
            } else {
                isMissingTransaction = true
            }
            loaded = true
        }
    }

    val filteredCategories = remember(categories, txType) {
        categories.filter { it.type == txType.name }
    }

    LaunchedEffect(filteredCategories, pendingAutoSelectCategory) {
        val pending = pendingAutoSelectCategory
        if (pending != null && pending.second == txType) {
            val createdMatch = filteredCategories.lastOrNull {
                it.name.equals(pending.first, ignoreCase = true)
            }
            if (createdMatch != null) {
                selectedCategoryId = createdMatch.id
                pendingAutoSelectCategory = null
                return@LaunchedEffect
            }
        }
        if (filteredCategories.isNotEmpty() &&
            filteredCategories.none { it.id == selectedCategoryId }
        ) {
            selectedCategoryId = filteredCategories.first().id
        }
    }

    LaunchedEffect(wallets, currency, userPickedWallet) {
        if (wallets.isEmpty()) return@LaunchedEffect
        val validCurrent = wallets.any { it.id == selectedWalletId }
        if (!userPickedWallet || !validCurrent) {
            val preferredKey = if (currency == CurrencyCode.KHR) "wallet_cash_khr" else "wallet_cash_usd"
            val defaultMatch = wallets.firstOrNull { it.localizationKey == preferredKey }
                ?: wallets.firstOrNull { it.isDefault && it.currencyCode == currency.name }
                ?: wallets.firstOrNull { it.currencyCode == currency.name }
                ?: wallets.first()
            selectedWalletId = defaultMatch.id
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.tx_edit_title else R.string.tx_add_title
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_transaction_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = moneyColors.expense
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (isEditing && loaded && isMissingTransaction) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Category,
                        title = stringResource(R.string.tx_edit_title),
                        description = stringResource(R.string.tx_not_found_error),
                        actionLabel = stringResource(R.string.action_back),
                        onActionClick = onNavigateBack
                    )
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = { showReceiptScanner = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tx_scan_receipt_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, moneyColors.cardBorder)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tx_scan_receipt),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (receiptAppliedBanner != null) {
                    Text(
                        text = receiptAppliedBanner!!,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // Expense / Income Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TypeTogglePill(
                        label = stringResource(R.string.label_expense),
                        selected = txType == TransactionType.EXPENSE,
                        activeColor = moneyColors.expense,
                        testTag = "tx_type_expense",
                        onClick = { txType = TransactionType.EXPENSE },
                        modifier = Modifier.weight(1f)
                    )
                    TypeTogglePill(
                        label = stringResource(R.string.label_income),
                        selected = txType == TransactionType.INCOME,
                        activeColor = moneyColors.income,
                        testTag = "tx_type_income",
                        onClick = { txType = TransactionType.INCOME },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Amount & Currency Card
                MyMoneyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tx_field_amount),
                            style = MaterialTheme.typography.titleSmall,
                            color = moneyColors.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CurrencyCode.entries.forEach { code ->
                                val selected = currency == code
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            if (currency != code) {
                                                currency = code
                                                amountText = CurrencyUtils.convertInputOnCurrencySwitch(amountText, code)
                                                errorMessage = null
                                            }
                                        }
                                        .testTag("tx_currency_${code.name}"),
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) MaterialTheme.colorScheme.primary else moneyColors.cardElevated
                                ) {
                                    Text(
                                        text = "${code.name} (${code.symbol})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input ->
                            amountText = CurrencyUtils.sanitizeAmountInput(input, currency)
                            errorMessage = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_amount_input"),
                        placeholder = { Text(if (currency == CurrencyCode.USD) "0.00" else "0") },
                        prefix = {
                            Text(
                                text = "${currency.symbol} ",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                // Title & Date & Note Card
                MyMoneyCard {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = {
                            titleText = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.tx_field_title)) },
                        placeholder = { Text(stringResource(R.string.tx_field_title_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_title_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Date Picker Row
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showDatePicker = true }
                            .testTag("tx_date_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = moneyColors.cardElevated,
                        border = BorderStroke(1.dp, moneyColors.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = stringResource(R.string.tx_field_date),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.tx_field_date),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = moneyColors.textSecondary
                                )
                            }
                            Text(
                                text = DateUtils.formatDate(timestampMillis),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(stringResource(R.string.tx_field_note)) },
                        placeholder = { Text(stringResource(R.string.tx_field_note_hint)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tx_note_input")
                    )
                }

                // Wallet / Account Selector Card
                if (wallets.isNotEmpty()) {
                    MyMoneyCard {
                        Text(
                            text = stringResource(R.string.tx_field_wallet),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            wallets.forEach { wallet ->
                                val isSelected = wallet.id == selectedWalletId
                                val wColor = CategoryIconMapper.adaptiveColor(wallet.colorHex, moneyColors.isDark)
                                val label = WalletIconMapper.localizedWalletName(
                                    context,
                                    wallet.name,
                                    wallet.localizationKey
                                )
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedWalletId = wallet.id
                                            userPickedWallet = true
                                        }
                                        .testTag("tx_wallet_${wallet.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) wColor.copy(alpha = 0.22f) else moneyColors.cardElevated,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) wColor else moneyColors.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = WalletIconMapper.iconFor(wallet.iconKey),
                                            contentDescription = label,
                                            tint = if (isSelected) wColor else moneyColors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "$label (${wallet.currencyCode})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Category Selector Card
                MyMoneyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tx_field_category),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = { showNewCategoryDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.tx_add_custom_category))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredCategories.forEach { cat ->
                            val isSelected = cat.id == selectedCategoryId
                            val catColor = CategoryIconMapper.adaptiveColor(cat.colorHex, moneyColors.isDark)
                            val label = CategoryIconMapper.localizedCategoryName(
                                context,
                                cat.name,
                                cat.localizationKey
                            )
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        selectedCategoryId = cat.id
                                        errorMessage = null
                                    }
                                    .testTag("tx_category_${cat.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) catColor.copy(alpha = 0.22f) else moneyColors.cardElevated,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) catColor else moneyColors.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(catColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = CategoryIconMapper.iconFor(cat.iconKey),
                                            contentDescription = label,
                                            tint = catColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = moneyColors.expense,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        if (isSubmitting) return@Button
                        val parsedMinor = CurrencyUtils.parseAmountToMinor(amountText, currency)
                        val selectedCat = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                        val resolvedTitle = titleText.trim().ifEmpty {
                            selectedCat?.let {
                                CategoryIconMapper.localizedCategoryName(context, it.name, it.localizationKey)
                            } ?: ""
                        }
                        when {
                            parsedMinor == null || parsedMinor <= 0L -> {
                                errorMessage = context.getString(R.string.tx_error_invalid_amount)
                            }
                            selectedCategoryId <= 0L || selectedCat == null -> {
                                errorMessage = context.getString(R.string.tx_error_missing_category)
                            }
                            resolvedTitle.isBlank() -> {
                                errorMessage = context.getString(R.string.tx_error_missing_title)
                            }
                            else -> {
                                isSubmitting = true
                                onSaveTransaction(
                                    editingTransactionId ?: 0L,
                                    resolvedTitle,
                                    parsedMinor,
                                    currency,
                                    txType,
                                    selectedCategoryId,
                                    timestampMillis,
                                    noteText,
                                    selectedWalletId.takeIf { it > 0L }
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_transaction_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { timestampMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && editingTransactionId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.tx_delete_confirm_title)) },
            text = { Text(stringResource(R.string.tx_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTransaction(editingTransactionId)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = moneyColors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showNewCategoryDialog) {
        QuickCategoryDialog(
            initialType = txType,
            onDismiss = { showNewCategoryDialog = false },
            onSave = { name, type, iconKey, colorHex ->
                pendingAutoSelectCategory = name to type
                onCreateCustomCategory(name, type, iconKey, colorHex)
                showNewCategoryDialog = false
            }
        )
    }

    if (showReceiptScanner) {
        ReceiptScannerDialog(
            defaultCurrency = currency,
            onDismiss = { showReceiptScanner = false },
            onBeforeExternalPicker = onBeforeExternalPicker,
            onApplyReceipt = { parsed ->
                currency = parsed.currency
                parsed.amountMinor?.let { minor ->
                    amountText = CurrencyUtils.minorToEditableString(minor, parsed.currency)
                }
                parsed.dateMillis?.let { ts ->
                    timestampMillis = ts
                }
                if (titleText.isBlank() && !parsed.merchantTitle.isNullOrBlank()) {
                    titleText = parsed.merchantTitle
                }
                errorMessage = null
                receiptAppliedBanner = context.getString(R.string.receipt_applied_msg)
                showReceiptScanner = false
            }
        )
    }
}

@Composable
private fun TypeTogglePill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else moneyColors.cardBorder
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickCategoryDialog(
    initialType: TransactionType,
    onDismiss: () -> Unit,
    onSave: (name: String, type: TransactionType, iconKey: String, colorHex: Long) -> Unit,
    initialName: String = "",
    initialIconKey: String = "other",
    initialColorHex: Long = CategoryIconMapper.availableColorPalette.first()
) {
    var name by remember { mutableStateOf(initialName) }
    var iconKey by remember { mutableStateOf(initialIconKey) }
    var colorHex by remember { mutableLongStateOf(initialColorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.categories_add)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.categories_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.categories_pick_color),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconMapper.availableColorPalette.forEach { hex ->
                        val c = Color(hex)
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.categories_pick_icon),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIconMapper.availableIconKeys.forEach { key ->
                        val selected = iconKey == key
                        val previewTint = CategoryIconMapper.adaptiveColor(colorHex, LocalMoneyColors.current.isDark)
                        Surface(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { iconKey = key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) previewTint.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, previewTint) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CategoryIconMapper.iconFor(key),
                                    contentDescription = key,
                                    tint = if (selected) previewTint else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onSave(name.trim(), initialType, iconKey, colorHex)
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
