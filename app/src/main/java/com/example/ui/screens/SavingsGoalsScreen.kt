package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CurrencyCode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.ui.theme.iosBounceClick
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.viewmodel.SavingsGoalItemUi
import com.example.viewmodel.SavingsGoalsUiState

private enum class SavingsGoalFilter {
    ALL,
    ACTIVE,
    COMPLETED
}

private val goalIconOptions = listOf(
    "savings",
    "travel",
    "home",
    "education",
    "shopping",
    "transport",
    "gift",
    "health",
    "freelance",
    "other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsScreen(
    uiState: SavingsGoalsUiState,
    onSaveGoal: (
        id: Long,
        name: String,
        targetAmountMinor: Long,
        currentAmountMinor: Long,
        currency: CurrencyCode,
        targetDateMillis: Long?,
        iconKey: String,
        colorHex: Long,
        note: String
    ) -> Unit,
    onContributeGoal: (goalId: Long, deltaMinor: Long) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    var filter by remember { mutableStateOf(SavingsGoalFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalItemUi?>(null) }
    var adjustingGoal by remember { mutableStateOf<Pair<SavingsGoalItemUi, Boolean>?>(null) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    val visibleGoals = remember(uiState.goals, filter) {
        when (filter) {
            SavingsGoalFilter.ALL -> uiState.goals
            SavingsGoalFilter.ACTIVE -> uiState.goals.filter { !it.isCompleted }
            SavingsGoalFilter.COMPLETED -> uiState.goals.filter { it.isCompleted }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.savings_goals_title)) },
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
                modifier = Modifier.testTag("add_savings_goal_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.savings_goals_add)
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
                    .testTag("savings_goals_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.goals.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.savings_goals_summary_counts,
                                    uiState.activeCount,
                                    uiState.completedCount
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = moneyColors.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = filter == SavingsGoalFilter.ALL,
                                onClick = { filter = SavingsGoalFilter.ALL },
                                label = { Text(stringResource(R.string.savings_goals_filter_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("savings_filter_all")
                            )
                            FilterChip(
                                selected = filter == SavingsGoalFilter.ACTIVE,
                                onClick = { filter = SavingsGoalFilter.ACTIVE },
                                label = { Text(stringResource(R.string.savings_goals_filter_active)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("savings_filter_active")
                            )
                            FilterChip(
                                selected = filter == SavingsGoalFilter.COMPLETED,
                                onClick = { filter = SavingsGoalFilter.COMPLETED },
                                label = { Text(stringResource(R.string.savings_goals_filter_completed)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("savings_filter_completed")
                            )
                        }
                    }
                }

                if (visibleGoals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Flag,
                            title = stringResource(R.string.savings_goals_empty_title),
                            description = stringResource(R.string.savings_goals_empty_desc),
                            actionLabel = stringResource(R.string.savings_goals_add),
                            onActionClick = { showCreateDialog = true }
                        )
                    }
                } else {
                    items(visibleGoals, key = { it.entity.id }) { item ->
                        SavingsGoalDetailCard(
                            item = item,
                            onAddSavings = { adjustingGoal = item to false },
                            onWithdrawSavings = { adjustingGoal = item to true },
                            onEdit = { editingGoal = item },
                            onDelete = { pendingDeleteId = item.entity.id },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(180),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingGoal != null) {
        val current = editingGoal
        SavingsGoalEditorDialog(
            initialGoal = current,
            defaultCurrency = uiState.preferences.preferredCurrency,
            onDismiss = {
                showCreateDialog = false
                editingGoal = null
            },
            onSave = { name, targetMinor, currentMinor, currency, targetDate, iconKey, colorHex, note ->
                onSaveGoal(
                    current?.entity?.id ?: 0L,
                    name,
                    targetMinor,
                    currentMinor,
                    currency,
                    targetDate,
                    iconKey,
                    colorHex,
                    note
                )
                showCreateDialog = false
                editingGoal = null
            }
        )
    }

    adjustingGoal?.let { (goal, initialWithdraw) ->
        ContributeSavingsDialog(
            goal = goal,
            initialIsWithdraw = initialWithdraw,
            onDismiss = { adjustingGoal = null },
            onConfirm = { deltaMinor ->
                onContributeGoal(goal.entity.id, deltaMinor)
                adjustingGoal = null
            }
        )
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.savings_goals_delete_confirm_title)) },
            text = { Text(stringResource(R.string.savings_goals_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGoal(id)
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

@Composable
private fun SavingsGoalDetailCard(
    item: SavingsGoalItemUi,
    onAddSavings: () -> Unit,
    onWithdrawSavings: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val accent = if (item.isCompleted) moneyColors.income else MaterialTheme.colorScheme.primary
    val iconColor = CategoryIconMapper.adaptiveColor(item.entity.colorHex, moneyColors.isDark)
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "goal_progress_${item.entity.id}"
    )

    MyMoneyCard(modifier = modifier.testTag("savings_goal_card_${item.entity.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconMapper.iconFor(item.entity.iconKey),
                    contentDescription = item.entity.name,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.entity.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (item.isCompleted) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = if (item.isCompleted) {
                                    "${stringResource(R.string.savings_goals_completed)} • ${item.percentage}%"
                                } else {
                                    "${stringResource(R.string.savings_goals_active)} • ${item.percentage}%"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                    item.entity.targetDateMillis?.let { due ->
                        Text(
                            text = stringResource(R.string.savings_goals_due_date, DateUtils.formatDateShort(due)),
                            style = MaterialTheme.typography.labelSmall,
                            color = moneyColors.textSecondary
                        )
                    }
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("savings_goal_edit_${item.entity.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("savings_goal_delete_${item.entity.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = moneyColors.expense
                )
            }
        }

        if (item.entity.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.entity.note,
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .testTag("savings_goal_progress_${item.entity.id}"),
            color = accent,
            trackColor = moneyColors.cardBorder.copy(alpha = 0.55f)
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    R.string.savings_goals_progress_of,
                    CurrencyUtils.formatMoney(item.entity.currentAmountMinor, item.currency),
                    CurrencyUtils.formatMoney(item.entity.targetAmountMinor, item.currency)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary
            )
            Text(
                text = if (item.isCompleted) {
                    stringResource(R.string.savings_goals_completed)
                } else {
                    stringResource(
                        R.string.savings_goals_remaining,
                        CurrencyUtils.formatMoney(item.remainingMinor, item.currency)
                    )
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        val addSavingsInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAddSavings,
                interactionSource = addSavingsInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .iosBounceClick(addSavingsInteraction, pressedScale = 0.95f)
                    .testTag("savings_goal_add_btn_${item.entity.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.savings_goals_contribute),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.entity.currentAmountMinor > 0L) {
                OutlinedButton(
                    onClick = onWithdrawSavings,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("savings_goal_withdraw_btn_${item.entity.id}"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, moneyColors.cardBorder),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.savings_goals_withdraw))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SavingsGoalEditorDialog(
    initialGoal: SavingsGoalItemUi?,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        targetAmountMinor: Long,
        currentAmountMinor: Long,
        currency: CurrencyCode,
        targetDateMillis: Long?,
        iconKey: String,
        colorHex: Long,
        note: String
    ) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val initCurrency = initialGoal?.currency ?: defaultCurrency
    var name by remember { mutableStateOf(initialGoal?.entity?.name ?: "") }
    var currency by remember { mutableStateOf(initCurrency) }
    var targetText by remember {
        mutableStateOf(
            initialGoal?.let {
                CurrencyUtils.minorToEditableString(it.entity.targetAmountMinor, initCurrency)
            } ?: ""
        )
    }
    var savedText by remember {
        mutableStateOf(
            initialGoal?.let {
                CurrencyUtils.minorToEditableString(it.entity.currentAmountMinor, initCurrency)
            } ?: ""
        )
    }
    var targetDateMillis by remember { mutableStateOf(initialGoal?.entity?.targetDateMillis) }
    var selectedIconKey by remember { mutableStateOf(initialGoal?.entity?.iconKey ?: "savings") }
    var note by remember { mutableStateOf(initialGoal?.entity?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initialGoal != null) R.string.savings_goals_edit else R.string.savings_goals_add
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showError = false
                    },
                    label = { Text(stringResource(R.string.savings_goals_name_label)) },
                    isError = showError && name.isBlank(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                if (currency != code) {
                                    currency = code
                                    targetText = CurrencyUtils.convertInputOnCurrencySwitch(targetText, code)
                                    savedText = CurrencyUtils.convertInputOnCurrencySwitch(savedText, code)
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
                    value = targetText,
                    onValueChange = { input ->
                        targetText = CurrencyUtils.sanitizeAmountInput(input, currency)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.savings_goals_target_label)) },
                    prefix = { Text("${currency.symbol} ") },
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_target_input")
                )

                OutlinedTextField(
                    value = savedText,
                    onValueChange = { input ->
                        savedText = CurrencyUtils.sanitizeAmountInput(input, currency)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.savings_goals_saved_label)) },
                    prefix = { Text("${currency.symbol} ") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_goal_saved_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.savings_goals_target_date_optional),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = targetDateMillis?.let { DateUtils.formatDate(it) }
                                    ?: stringResource(R.string.savings_goals_set_date),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (targetDateMillis != null) {
                            IconButton(onClick = { targetDateMillis = null }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.savings_goals_clear_date)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.savings_goals_icon_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        goalIconOptions.forEach { key ->
                            val selected = selectedIconKey == key
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { selectedIconKey = key },
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    moneyColors.cardElevated
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else moneyColors.cardBorder
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(key),
                                        contentDescription = key,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.savings_goals_note_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (showError) {
                    Text(
                        text = stringResource(R.string.savings_goals_invalid_input),
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.expense
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val targetMinor = CurrencyUtils.parseAmountToMinor(targetText, currency)
                    val savedMinor = if (savedText.isBlank()) {
                        0L
                    } else {
                        CurrencyUtils.parseAmountToMinor(savedText, currency) ?: -1L
                    }
                    if (name.isBlank() || targetMinor == null || targetMinor <= 0L || savedMinor < 0L) {
                        showError = true
                    } else {
                        onSave(
                            name.trim(),
                            targetMinor,
                            savedMinor,
                            currency,
                            targetDateMillis,
                            selectedIconKey,
                            initialGoal?.entity?.colorHex ?: 0xFFE5E5E5,
                            note.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("savings_goal_save_button")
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
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { targetDateMillis = it }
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
            DatePicker(state = pickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContributeSavingsDialog(
    goal: SavingsGoalItemUi,
    initialIsWithdraw: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (deltaMinor: Long) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    var isWithdraw by remember { mutableStateOf(initialIsWithdraw) }
    var amountText by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val quickAmountsMinor = remember(goal.currency) {
        if (goal.currency == CurrencyCode.USD) {
            listOf(10_00L, 25_00L, 50_00L, 100_00L)
        } else {
            listOf(10_000L, 50_000L, 100_000L, 200_000L)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.savings_goals_adjust_title, goal.entity.name))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(
                        R.string.savings_goals_progress_of,
                        CurrencyUtils.formatMoney(goal.entity.currentAmountMinor, goal.currency),
                        CurrencyUtils.formatMoney(goal.entity.targetAmountMinor, goal.currency)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = moneyColors.textSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isWithdraw,
                        onClick = { isWithdraw = false },
                        label = { Text(stringResource(R.string.savings_goals_contribute)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    if (goal.entity.currentAmountMinor > 0L) {
                        FilterChip(
                            selected = isWithdraw,
                            onClick = { isWithdraw = true },
                            label = { Text(stringResource(R.string.savings_goals_withdraw)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickAmountsMinor.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                amountText = CurrencyUtils.minorToEditableString(preset, goal.currency)
                                showError = false
                            },
                            label = { Text(CurrencyUtils.formatMoney(preset, goal.currency)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = CurrencyUtils.sanitizeAmountInput(input, goal.currency)
                        showError = false
                    },
                    label = { Text(stringResource(R.string.savings_goals_amount_label)) },
                    prefix = { Text("${goal.currency.symbol} ") },
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (goal.currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("savings_contribute_amount_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minor = CurrencyUtils.parseAmountToMinor(amountText, goal.currency)
                    if (minor == null || minor <= 0L) {
                        showError = true
                    } else {
                        onConfirm(if (isWithdraw) -minor else minor)
                    }
                },
                modifier = Modifier.testTag("savings_contribute_confirm_button")
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
