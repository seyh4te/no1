package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BackupPreview
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.DateUtils
import com.example.viewmodel.DateFilterMode
import com.example.viewmodel.HistoryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    uiState: HistoryUiState,
    pendingRestorePreview: BackupPreview?,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TransactionType?) -> Unit,
    onCategoryFilterChange: (Long?) -> Unit,
    onDateFilterChange: (DateFilterMode, Long?) -> Unit,
    onClearFilters: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onExportJsonBackup: (Uri) -> Unit,
    onExportCsvReport: (Uri) -> Unit = {},
    onInspectJsonRestore: (Uri) -> Unit,
    onConfirmRestore: (RestoreConflictMode) -> Unit,
    onDismissRestorePreview: () -> Unit,
    onBeforeExternalPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(onExportJsonBackup) }
    )
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let(onExportCsvReport) }
    )
    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onInspectJsonRestore) }
    )

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.history_count_label, uiState.items.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            modifier = Modifier.testTag("history_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = stringResource(R.string.history_export_data),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.history_export_json),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = stringResource(R.string.history_export_json_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = moneyColors.textSecondary
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudUpload,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showExportMenu = false
                                    onBeforeExternalPicker()
                                    createJsonLauncher.launch("my_money_transactions.json")
                                },
                                modifier = Modifier.testTag("history_export_json_button")
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.history_export_csv),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = stringResource(R.string.history_export_csv_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = moneyColors.textSecondary
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showExportMenu = false
                                    onBeforeExternalPicker()
                                    createCsvLauncher.launch("my_money_transactions.csv")
                                },
                                modifier = Modifier.testTag("history_export_csv_button")
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onBeforeExternalPicker()
                            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.testTag("history_import_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = stringResource(R.string.history_import_json),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Field
            OutlinedTextField(
                value = uiState.filter.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(stringResource(R.string.history_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.history_search_hint)
                    )
                },
                trailingIcon = {
                    if (uiState.filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Type + Date Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.filter.typeFilter == null,
                        onClick = { onTypeFilterChange(null) },
                        label = { Text(stringResource(R.string.label_all)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.filter.typeFilter == TransactionType.EXPENSE,
                        onClick = { onTypeFilterChange(TransactionType.EXPENSE) },
                        label = { Text(stringResource(R.string.label_expense)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.filter.typeFilter == TransactionType.INCOME,
                        onClick = { onTypeFilterChange(TransactionType.INCOME) },
                        label = { Text(stringResource(R.string.label_income)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.filter.dateFilterMode == DateFilterMode.ALL,
                        onClick = { onDateFilterChange(DateFilterMode.ALL, null) },
                        label = { Text(stringResource(R.string.history_filter_all_dates)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.filter.dateFilterMode == DateFilterMode.THIS_MONTH,
                        onClick = { onDateFilterChange(DateFilterMode.THIS_MONTH, null) },
                        label = { Text(stringResource(R.string.history_filter_this_month)) },
                        colors = chipColors
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.filter.dateFilterMode == DateFilterMode.LAST_7_DAYS,
                        onClick = { onDateFilterChange(DateFilterMode.LAST_7_DAYS, null) },
                        label = { Text(stringResource(R.string.history_filter_last_7_days)) },
                        colors = chipColors
                    )
                }
                item {
                    val customLabel = uiState.filter.customDayMillis?.let { DateUtils.formatDateShort(it) }
                        ?: stringResource(R.string.history_filter_custom_date)
                    FilterChip(
                        selected = uiState.filter.dateFilterMode == DateFilterMode.CUSTOM_DAY,
                        onClick = { showDatePicker = true },
                        label = { Text(customLabel) },
                        colors = chipColors
                    )
                }
            }

            // Category Filter Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.filter.categoryIdFilter == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text(stringResource(R.string.history_filter_all_categories)) },
                        colors = chipColors
                    )
                }
                items(uiState.categories, key = { it.id }) { cat ->
                    val label = CategoryIconMapper.localizedCategoryName(
                        context,
                        cat.name,
                        cat.localizationKey
                    )
                    FilterChip(
                        selected = uiState.filter.categoryIdFilter == cat.id,
                        onClick = {
                            onCategoryFilterChange(
                                if (uiState.filter.categoryIdFilter == cat.id) null else cat.id
                            )
                        },
                        label = { Text(label) },
                        colors = chipColors
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (uiState.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.history_empty_title),
                        description = stringResource(R.string.history_empty_desc),
                        actionLabel = stringResource(R.string.action_clear),
                        onActionClick = onClearFilters,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("history_transactions_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(uiState.items, key = { it.entity.id }) { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(180),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        ) {
                            TransactionRowCard(
                                item = item,
                                onClick = { onEditTransaction(item.entity.id) },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { pendingDeleteId = item.entity.id },
                                modifier = Modifier.testTag("history_delete_${item.entity.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = moneyColors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = uiState.filter.customDayMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let {
                            onDateFilterChange(DateFilterMode.CUSTOM_DAY, it)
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

    pendingDeleteId?.let { txId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.tx_delete_confirm_title)) },
            text = { Text(stringResource(R.string.tx_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(txId)
                        pendingDeleteId = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = moneyColors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingRestorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissRestorePreview,
            title = { Text(stringResource(R.string.restore_conflict_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.restore_conflict_summary,
                        preview.transactionCount,
                        preview.categoryCount,
                        preview.budgetCount,
                        preview.recurringCount
                    )
                )
            },
            confirmButton = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onConfirmRestore(RestoreConflictMode.MERGE_SKIP_DUPLICATES) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(stringResource(R.string.restore_mode_merge))
                    }
                    OutlinedButton(
                        onClick = { onConfirmRestore(RestoreConflictMode.REPLACE_ALL) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.restore_mode_replace),
                            color = moneyColors.expense
                        )
                    }
                    TextButton(
                        onClick = onDismissRestorePreview,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        )
    }
}
