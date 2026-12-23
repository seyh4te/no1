package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.data.entity.RecurringTransactionEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils

private enum class RecurringStatusFilter {
    ALL,
    ACTIVE,
    PAUSED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringTransactionsScreen(
    rules: List<RecurringTransactionEntity>,
    categories: List<CategoryEntity>,
    defaultCurrency: CurrencyCode,
    onSaveRule: (
        id: Long,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        type: TransactionType,
        categoryId: Long,
        frequency: RecurringFrequency,
        intervalDays: Int,
        nextDueDateMillis: Long,
        note: String,
        endDateMillis: Long?
    ) -> Unit,
    onTogglePaused: (RecurringTransactionEntity) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onProcessDueNow: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var pendingDeleteRule by remember { mutableStateOf<RecurringTransactionEntity?>(null) }
    var statusFilter by remember { mutableStateOf(RecurringStatusFilter.ALL) }

    val activeCount = remember(rules) { rules.count { !it.isPaused } }
    val pausedCount = remember(rules) { rules.count { it.isPaused } }
    val filteredRules = remember(rules, statusFilter) {
        when (statusFilter) {
            RecurringStatusFilter.ALL -> rules
            RecurringStatusFilter.ACTIVE -> rules.filter { !it.isPaused }
            RecurringStatusFilter.PAUSED -> rules.filter { it.isPaused }
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recurring_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onProcessDueNow,
                        modifier = Modifier.testTag("process_recurring_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = stringResource(R.string.recurring_run_now)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRule = null
                    showRuleDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_recurring_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.recurring_add)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (rules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .padding(16.dp)
                ) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Repeat,
                        title = stringResource(R.string.recurring_empty_title),
                        description = stringResource(R.string.recurring_empty_desc),
                        actionLabel = stringResource(R.string.recurring_add),
                        onActionClick = {
                            editingRule = null
                            showRuleDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .testTag("recurring_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "recurring_summary_header") {
                        MyMoneyCard {
                            Text(
                                text = stringResource(
                                    R.string.recurring_summary_scheduled,
                                    rules.size,
                                    activeCount,
                                    pausedCount
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = statusFilter == RecurringStatusFilter.ALL,
                                    onClick = { statusFilter = RecurringStatusFilter.ALL },
                                    label = { Text(stringResource(R.string.label_all)) },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("recurring_filter_all")
                                )
                                FilterChip(
                                    selected = statusFilter == RecurringStatusFilter.ACTIVE,
                                    onClick = { statusFilter = RecurringStatusFilter.ACTIVE },
                                    label = { Text(stringResource(R.string.recurring_active)) },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("recurring_filter_active")
                                )
                                FilterChip(
                                    selected = statusFilter == RecurringStatusFilter.PAUSED,
                                    onClick = { statusFilter = RecurringStatusFilter.PAUSED },
                                    label = { Text(stringResource(R.string.recurring_paused)) },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("recurring_filter_paused")
                                )
                            }
                        }
                    }

                    items(filteredRules, key = { it.id }) { rule ->
                        val cat = categoriesById[rule.categoryId]
                        val catColor = CategoryIconMapper.adaptiveColor(
                            cat?.colorHex ?: 0xFFA3A3A3,
                            moneyColors.isDark
                        )
                        val isIncome = rule.type == TransactionType.INCOME.name
                        val currency = runCatching { CurrencyCode.valueOf(rule.currencyCode) }
                            .getOrDefault(CurrencyCode.USD)
                        val freq = runCatching { RecurringFrequency.valueOf(rule.frequency) }
                            .getOrDefault(RecurringFrequency.MONTHLY)
                        val freqLabel = when (freq) {
                            RecurringFrequency.DAILY -> stringResource(R.string.recurring_freq_daily)
                            RecurringFrequency.WEEKLY -> stringResource(R.string.recurring_freq_weekly)
                            RecurringFrequency.MONTHLY -> stringResource(R.string.recurring_freq_monthly)
                            RecurringFrequency.CUSTOM_DAYS ->
                                stringResource(R.string.recurring_every_n_days, rule.intervalDays)
                        }

                        MyMoneyCard(
                            modifier = Modifier
                                .testTag("recurring_card_${rule.id}"),
                            onClick = {
                                editingRule = rule
                                showRuleDialog = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(cat?.iconKey ?: "other"),
                                        contentDescription = rule.title,
                                        tint = catColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (rule.note.isNotBlank()) {
                                        Text(
                                            text = rule.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = moneyColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "$freqLabel • ${stringResource(R.string.recurring_next_due, DateUtils.formatDate(rule.nextDueDateMillis))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = moneyColors.textSecondary
                                    )
                                    Text(
                                        text = buildString {
                                            append(stringResource(R.string.recurring_pattern_label, rule.recurrencePattern))
                                            rule.endDateMillis?.let { endTs ->
                                                append(" • ")
                                                append(stringResource(R.string.recurring_end_date_label, DateUtils.formatDateShort(endTs)))
                                            }
                                            rule.lastGeneratedAtMillis?.let { lastRun ->
                                                append(" • ")
                                                append(stringResource(R.string.recurring_last_generated, DateUtils.formatDateShort(lastRun)))
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = moneyColors.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = (if (isIncome) "+" else "-") +
                                        CurrencyUtils.formatMoney(rule.amountMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isIncome) moneyColors.income else moneyColors.expense
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (rule.isPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (rule.isPaused) moneyColors.warning else moneyColors.income,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (rule.isPaused) R.string.recurring_paused
                                            else R.string.recurring_active
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (rule.isPaused) moneyColors.warning else moneyColors.income
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = !rule.isPaused,
                                        onCheckedChange = { onTogglePaused(rule) },
                                        modifier = Modifier.testTag("toggle_recurring_${rule.id}")
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingRule = rule
                                            showRuleDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_recurring_${rule.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.action_edit),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteRule = rule },
                                        modifier = Modifier.testTag("delete_recurring_${rule.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = moneyColors.expense
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredRules.isEmpty()) {
                        item(key = "recurring_filter_empty") {
                            EmptyStateCard(
                                icon = Icons.Rounded.Repeat,
                                title = stringResource(R.string.recurring_filter_empty_title),
                                description = stringResource(R.string.recurring_filter_empty_desc),
                                actionLabel = stringResource(R.string.label_all),
                                onActionClick = { statusFilter = RecurringStatusFilter.ALL },
                                modifier = Modifier.testTag("recurring_filter_empty_card")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRuleDialog) {
        RecurringRuleDialog(
            categories = categories,
            defaultCurrency = defaultCurrency,
            initialRule = editingRule,
            onDismiss = {
                showRuleDialog = false
                editingRule = null
            },
            onSave = { id, title, amountMinor, currency, type, categoryId, freq, intervalDays, nextDue, note, endDate ->
                onSaveRule(id, title, amountMinor, currency, type, categoryId, freq, intervalDays, nextDue, note, endDate)
                showRuleDialog = false
                editingRule = null
            }
        )
    }

    pendingDeleteRule?.let { targetRule ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRule = null },
            title = { Text(stringResource(R.string.recurring_delete_confirm_title)) },
            text = { Text(stringResource(R.string.recurring_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRule(targetRule.id)
                        pendingDeleteRule = null
                    },
                    modifier = Modifier.testTag("confirm_delete_recurring_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = moneyColors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRule = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecurringRuleDialog(
    categories: List<CategoryEntity>,
    defaultCurrency: CurrencyCode,
    initialRule: RecurringTransactionEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        type: TransactionType,
        categoryId: Long,
        frequency: RecurringFrequency,
        intervalDays: Int,
        nextDueDateMillis: Long,
        note: String,
        endDateMillis: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    val initialType = initialRule?.let {
        runCatching { TransactionType.valueOf(it.type) }.getOrNull()
    } ?: TransactionType.EXPENSE
    val initialCurrency = initialRule?.let {
        runCatching { CurrencyCode.valueOf(it.currencyCode) }.getOrNull()
    } ?: defaultCurrency
    val initialFrequency = initialRule?.let {
        runCatching { RecurringFrequency.valueOf(it.frequency) }.getOrNull()
    } ?: RecurringFrequency.MONTHLY

    var txType by remember(initialRule) { mutableStateOf(initialType) }
    var currency by remember(initialRule) { mutableStateOf(initialCurrency) }
    var title by remember(initialRule) { mutableStateOf(initialRule?.title ?: "") }
    var amountText by remember(initialRule) {
        mutableStateOf(
            initialRule?.let {
                CurrencyUtils.minorToEditableString(it.amountMinor, initialCurrency)
            } ?: ""
        )
    }
    var note by remember(initialRule) { mutableStateOf(initialRule?.note ?: "") }
    var frequency by remember(initialRule) { mutableStateOf(initialFrequency) }
    var intervalDaysText by remember(initialRule) {
        mutableStateOf((initialRule?.intervalDays ?: 14).toString())
    }
    var nextDueMillis by remember(initialRule) {
        mutableLongStateOf(
            initialRule?.nextDueDateMillis ?: DateUtils.startOfDayMillis(System.currentTimeMillis())
        )
    }
    var endDateMillis by remember(initialRule) { mutableStateOf(initialRule?.endDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val matchingCategories = remember(categories, txType) {
        categories.filter { it.type == txType.name }
    }
    var selectedCategoryId by remember(matchingCategories, initialRule) {
        val preferredId = initialRule?.categoryId?.takeIf { id ->
            matchingCategories.any { it.id == id }
        }
        mutableLongStateOf(preferredId ?: matchingCategories.firstOrNull()?.id ?: 0L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initialRule != null) R.string.recurring_edit else R.string.recurring_add
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = txType == t,
                            onClick = {
                                txType = t
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    stringResource(
                                        if (t == TransactionType.EXPENSE) R.string.label_expense
                                        else R.string.label_income
                                    )
                                )
                            }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                if (currency != code) {
                                    currency = code
                                    amountText = CurrencyUtils.convertInputOnCurrencySwitch(amountText, code)
                                    errorMessage = null
                                }
                            },
                            label = { Text("${code.name} (${code.symbol})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMessage = null },
                    label = { Text(stringResource(R.string.tx_field_title)) },
                    isError = errorMessage == stringResource(R.string.recurring_error_missing_title),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = CurrencyUtils.sanitizeAmountInput(raw, currency)
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.tx_field_amount)) },
                    prefix = { Text("${currency.symbol} ") },
                    isError = errorMessage == stringResource(R.string.tx_error_invalid_amount),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_amount_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.tx_field_note)) },
                    placeholder = { Text(stringResource(R.string.tx_field_note_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_note_input")
                )

                Text(
                    text = stringResource(R.string.recurring_frequency),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        RecurringFrequency.DAILY to R.string.recurring_freq_daily,
                        RecurringFrequency.WEEKLY to R.string.recurring_freq_weekly,
                        RecurringFrequency.MONTHLY to R.string.recurring_freq_monthly,
                        RecurringFrequency.CUSTOM_DAYS to R.string.recurring_freq_custom
                    ).forEach { (freq, resId) ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(stringResource(resId)) }
                        )
                    }
                }

                if (frequency == RecurringFrequency.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = intervalDaysText,
                        onValueChange = { raw ->
                            intervalDaysText = raw.filter { it.isDigit() }
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.recurring_interval_days)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = moneyColors.cardElevated,
                    border = BorderStroke(1.dp, moneyColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.recurring_start_date),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = DateUtils.formatDate(nextDueMillis),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showEndDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = moneyColors.cardElevated,
                    border = BorderStroke(1.dp, moneyColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.recurring_end_date_optional),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = endDateMillis?.let { DateUtils.formatDate(it) }
                                ?: stringResource(R.string.recurring_no_end_date),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.tx_field_category),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matchingCategories.forEach { cat ->
                        val label = CategoryIconMapper.localizedCategoryName(
                            context,
                            cat.name,
                            cat.localizationKey
                        )
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(label) }
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.expense
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minor = CurrencyUtils.parseAmountToMinor(amountText, currency)
                    val parsedInterval = intervalDaysText.toIntOrNull()
                    val resolvedTitle = title.trim()
                    val endDate = endDateMillis
                    when {
                        resolvedTitle.isEmpty() -> {
                            errorMessage = context.getString(R.string.recurring_error_missing_title)
                        }
                        minor == null || minor <= 0L -> {
                            errorMessage = context.getString(R.string.tx_error_invalid_amount)
                        }
                        frequency == RecurringFrequency.CUSTOM_DAYS &&
                            (parsedInterval == null || parsedInterval < 1) -> {
                            errorMessage = context.getString(R.string.recurring_error_invalid_interval)
                        }
                        endDate != null && DateUtils.startOfDayMillis(endDate) < DateUtils.startOfDayMillis(nextDueMillis) -> {
                            errorMessage = context.getString(R.string.recurring_error_invalid_end_date)
                        }
                        selectedCategoryId <= 0L -> {
                            errorMessage = context.getString(R.string.tx_error_missing_category)
                        }
                        else -> {
                            onSave(
                                initialRule?.id ?: 0L,
                                resolvedTitle,
                                minor,
                                currency,
                                txType,
                                selectedCategoryId,
                                frequency,
                                (parsedInterval ?: 1).coerceAtLeast(1),
                                nextDueMillis,
                                note,
                                endDateMillis
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("recurring_save_button")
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

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = nextDueMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let {
                            nextDueMillis = DateUtils.startOfDayMillis(it)
                            errorMessage = null
                        }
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
            DatePicker(state = state)
        }
    }

    if (showEndDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endDateMillis ?: nextDueMillis)
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        endDateMillis = state.selectedDateMillis?.let { DateUtils.startOfDayMillis(it) }
                        errorMessage = null
                        showEndDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        endDateMillis = null
                        errorMessage = null
                        showEndDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_clear))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
