package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.data.entity.CategoryEntity
import com.example.domain.model.BudgetAlertLevel
import com.example.domain.model.CurrencyCode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.BudgetNotificationHelper
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.viewmodel.BudgetItemUi
import com.example.viewmodel.BudgetScreenUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetManagementScreen(
    uiState: BudgetScreenUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveBudget: (id: Long, categoryId: Long?, limitMinor: Long, currency: CurrencyCode, thresholdPercent: Int) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current

    var editingItem by remember { mutableStateOf<BudgetItemUi?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var hasNotifPermission by remember {
        mutableStateOf(BudgetNotificationHelper.hasNotificationPermission(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotifPermission = BudgetNotificationHelper.hasNotificationPermission(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotifPermission = granted }
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.budgets_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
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
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_budget_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.budgets_add)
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("budgets_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        MonthSwitcherBar(
                            monthKey = uiState.monthKey,
                            onPrevMonth = onPrevMonth,
                            onNextMonth = onNextMonth
                        )
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                    item {
                        MyMoneyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.budgets_enable_notifications),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier.testTag("budgets_enable_notifications_button")
                                ) {
                                    Text(stringResource(R.string.action_confirm))
                                }
                            }
                        }
                    }
                }

                if (uiState.items.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Savings,
                            title = stringResource(R.string.budgets_empty_title),
                            description = stringResource(R.string.budgets_empty_desc),
                            actionLabel = stringResource(R.string.budgets_add),
                            onActionClick = { showCreateDialog = true }
                        )
                    }
                } else {
                    items(uiState.items, key = { it.entity.id }) { item ->
                        val statusColor = when (item.alertLevel) {
                            BudgetAlertLevel.EXCEEDED -> moneyColors.expense
                            BudgetAlertLevel.APPROACHING -> moneyColors.warning
                            BudgetAlertLevel.NONE -> moneyColors.income
                        }
                        val statusLabel = when (item.alertLevel) {
                            BudgetAlertLevel.EXCEEDED -> stringResource(R.string.budgets_status_exceeded)
                            BudgetAlertLevel.APPROACHING -> stringResource(R.string.budgets_status_approaching)
                            BudgetAlertLevel.NONE -> stringResource(R.string.budgets_status_safe)
                        }
                        val catColor = CategoryIconMapper.adaptiveColor(item.colorHex, moneyColors.isDark)

                        MyMoneyCard(modifier = Modifier.testTag("budget_card_${item.entity.id}")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(item.iconKey),
                                        contentDescription = item.title,
                                        tint = catColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = statusColor.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = "$statusLabel • ${item.percentage}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { editingItem = item }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.action_edit)
                                    )
                                }
                                IconButton(onClick = { pendingDeleteId = item.entity.id }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = moneyColors.expense
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = statusColor,
                                trackColor = moneyColors.cardBorder.copy(alpha = 0.55f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.budgets_spent_of,
                                        CurrencyUtils.formatMoney(item.spentMinor, item.currency),
                                        CurrencyUtils.formatMoney(item.entity.limitMinor, item.currency)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = moneyColors.textSecondary
                                )
                                Text(
                                    text = if (item.remainingMinor >= 0L) {
                                        stringResource(
                                            R.string.budgets_remaining,
                                            CurrencyUtils.formatMoney(item.remainingMinor, item.currency)
                                        )
                                    } else {
                                        stringResource(
                                            R.string.budgets_over_by,
                                            CurrencyUtils.formatMoney(-item.remainingMinor, item.currency)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (item.remainingMinor >= 0L) moneyColors.income else moneyColors.expense
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingItem != null) {
        val current = editingItem
        BudgetEditorDialog(
            initialCategoryId = current?.entity?.categoryId,
            initialLimitMinor = current?.entity?.limitMinor,
            initialCurrency = current?.currency ?: uiState.preferences.preferredCurrency,
            initialThreshold = current?.entity?.alertThresholdPercent ?: 80,
            isEditing = current != null,
            expenseCategories = uiState.expenseCategories,
            onDismiss = {
                showCreateDialog = false
                editingItem = null
            },
            onSave = { catId, limitMinor, curr, threshold ->
                onSaveBudget(current?.entity?.id ?: 0L, catId, limitMinor, curr, threshold)
                if (uiState.preferences.budgetNotificationsEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !hasNotifPermission
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                showCreateDialog = false
                editingItem = null
            }
        )
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.budgets_delete_confirm_title)) },
            text = { Text(stringResource(R.string.budgets_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBudget(id)
                        pendingDeleteId = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = moneyColors.expense)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetEditorDialog(
    initialCategoryId: Long?,
    initialLimitMinor: Long?,
    initialCurrency: CurrencyCode,
    initialThreshold: Int,
    isEditing: Boolean,
    expenseCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long?, limitMinor: Long, currency: CurrencyCode, thresholdPercent: Int) -> Unit
) {
    val context = LocalContext.current
    var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
    var currency by remember { mutableStateOf(initialCurrency) }
    var limitText by remember {
        mutableStateOf(
            initialLimitMinor?.let { CurrencyUtils.minorToEditableString(it, initialCurrency) } ?: ""
        )
    }
    var thresholdFloat by remember { mutableFloatStateOf(initialThreshold.toFloat()) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(if (isEditing) R.string.budgets_edit else R.string.budgets_add)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                if (currency != code) {
                                    currency = code
                                    limitText = CurrencyUtils.convertInputOnCurrencySwitch(limitText, code)
                                    showError = false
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
                    value = limitText,
                    onValueChange = { input ->
                        limitText = CurrencyUtils.sanitizeAmountInput(input, currency)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.budgets_limit_label)) },
                    prefix = { Text("${currency.symbol} ") },
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.budgets_category_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text(stringResource(R.string.budgets_overall_monthly)) }
                    )
                    expenseCategories.forEach { cat ->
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

                Column {
                    Text(
                        text = "${stringResource(R.string.budgets_threshold_label)}: ${thresholdFloat.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = thresholdFloat,
                        onValueChange = { thresholdFloat = it },
                        valueRange = 50f..95f
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minor = CurrencyUtils.parseAmountToMinor(limitText, currency)
                    if (minor == null || minor <= 0L) {
                        showError = true
                    } else {
                        onSave(selectedCategoryId, minor, currency, thresholdFloat.roundToInt())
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
