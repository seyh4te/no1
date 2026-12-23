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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.entity.WalletEntity
import com.example.domain.model.CurrencyCode
import com.example.domain.model.WalletType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.WalletIconMapper
import com.example.viewmodel.WalletSummaryUi
import com.example.viewmodel.WalletTransferItemUi
import com.example.viewmodel.WalletsUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsScreen(
    uiState: WalletsUiState,
    onSaveWallet: (
        id: Long,
        name: String,
        type: WalletType,
        currency: CurrencyCode,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: Long
    ) -> Unit,
    onDeleteWallet: (WalletEntity) -> Unit,
    onCreateTransfer: (
        fromWalletId: Long,
        toWalletId: Long,
        sourceAmountMinor: Long,
        targetAmountMinor: Long,
        exchangeRateUsed: Double?,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteTransfer: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    var showWalletDialog by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletSummaryUi?>(null) }
    var deletingWallet by remember { mutableStateOf<WalletSummaryUi?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var deletingTransfer by remember { mutableStateOf<WalletTransferItemUi?>(null) }

    val locales = LocalConfiguration.current.locales
    val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.wallets_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("wallets_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showTransferDialog = true },
                        enabled = uiState.wallets.size >= 2,
                        modifier = Modifier.testTag("wallets_transfer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = stringResource(R.string.transfer_action),
                            tint = if (uiState.wallets.size >= 2) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                moneyColors.textSecondary.copy(alpha = 0.45f)
                            }
                        )
                    }
                    IconButton(
                        onClick = {
                            editingWallet = null
                            showWalletDialog = true
                        },
                        modifier = Modifier.testTag("wallets_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.wallets_add)
                        )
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
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("wallets_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.wallets_total_across),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = moneyColors.textSecondary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = moneyColors.cardElevated
                                    ) {
                                        Text(
                                            text = stringResource(R.string.wallets_count_label, uiState.wallets.size),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = CurrencyCode.USD.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = moneyColors.textSecondary
                                        )
                                        Text(
                                            text = CurrencyUtils.formatMoney(uiState.totalUsdMinor, CurrencyCode.USD),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = CurrencyCode.KHR.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = moneyColors.textSecondary
                                        )
                                        Text(
                                            text = CurrencyUtils.formatMoney(uiState.totalKhrMinor, CurrencyCode.KHR),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { showTransferDialog = true },
                                        enabled = uiState.wallets.size >= 2,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wallets_hero_transfer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.transfer_action),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            editingWallet = null
                                            showWalletDialog = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, moneyColors.cardBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wallets_hero_add_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.wallets_add),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Wallet Cards
                if (uiState.wallets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = stringResource(R.string.wallets_empty_title),
                            description = stringResource(R.string.wallets_empty_desc),
                            actionLabel = stringResource(R.string.wallets_add),
                            onActionClick = {
                                editingWallet = null
                                showWalletDialog = true
                            }
                        )
                    }
                } else {
                    items(items = uiState.wallets, key = { "wallet_${it.entity.id}" }) { wallet ->
                        WalletRowCard(
                            wallet = wallet,
                            canDelete = uiState.wallets.size > 1,
                            onEdit = {
                                editingWallet = wallet
                                showWalletDialog = true
                            },
                            onDelete = { deletingWallet = wallet }
                        )
                    }
                }

                // Recent Transfers Header
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.transfer_recent_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (uiState.transfers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.SwapHoriz,
                            title = stringResource(R.string.transfer_empty_title),
                            description = stringResource(R.string.transfer_empty_desc),
                            actionLabel = if (uiState.wallets.size >= 2) {
                                stringResource(R.string.transfer_action)
                            } else null,
                            onActionClick = { showTransferDialog = true }
                        )
                    }
                } else {
                    items(items = uiState.transfers, key = { "transfer_${it.entity.id}" }) { transfer ->
                        TransferRowCard(
                            transfer = transfer,
                            locale = activeLocale,
                            onDelete = { deletingTransfer = transfer }
                        )
                    }
                }
            }
        }
    }

    if (showWalletDialog) {
        AddEditWalletDialog(
            editing = editingWallet,
            defaultCurrency = uiState.preferences.preferredCurrency,
            onDismiss = { showWalletDialog = false },
            onSave = { id, name, type, currency, initialMinor, iconKey, colorHex ->
                onSaveWallet(id, name, type, currency, initialMinor, iconKey, colorHex)
                showWalletDialog = false
            }
        )
    }

    deletingWallet?.let { wallet ->
        AlertDialog(
            onDismissRequest = { deletingWallet = null },
            title = { Text(stringResource(R.string.wallets_delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.wallets_delete_confirm_msg, wallet.displayName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteWallet(wallet.entity)
                        deletingWallet = null
                    },
                    modifier = Modifier.testTag("wallet_delete_confirm_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = moneyColors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingWallet = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showTransferDialog && uiState.wallets.size >= 2) {
        WalletTransferDialog(
            wallets = uiState.wallets,
            defaultRate = uiState.preferences.khrPerUsdRate,
            onDismiss = { showTransferDialog = false },
            onConfirm = { fromId, toId, srcMinor, dstMinor, rateUsed, note ->
                onCreateTransfer(fromId, toId, srcMinor, dstMinor, rateUsed, note) {
                    showTransferDialog = false
                }
            }
        )
    }

    deletingTransfer?.let { transfer ->
        AlertDialog(
            onDismissRequest = { deletingTransfer = null },
            title = { Text(stringResource(R.string.transfer_delete_confirm_title)) },
            text = { Text(stringResource(R.string.transfer_delete_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransfer(transfer.entity.id)
                        deletingTransfer = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = moneyColors.expense
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTransfer = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun WalletRowCard(
    wallet: WalletSummaryUi,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    val iconColor = CategoryIconMapper.adaptiveColor(wallet.entity.colorHex, moneyColors.isDark)
    val balanceColor = when {
        wallet.balanceMinor < 0L -> moneyColors.expense
        else -> MaterialTheme.colorScheme.onSurface
    }

    MyMoneyCard(
        onClick = onEdit,
        modifier = Modifier.testTag("wallet_card_${wallet.entity.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = WalletIconMapper.iconFor(wallet.entity.iconKey),
                    contentDescription = wallet.displayName,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = wallet.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = moneyColors.cardElevated
                    ) {
                        Text(
                            text = wallet.currency.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = moneyColors.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${WalletIconMapper.localizedWalletType(context, wallet.type)} • ${
                        stringResource(R.string.wallets_activity_counts, wallet.transactionCount, wallet.transferCount)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = CurrencyUtils.formatMoney(wallet.balanceMinor, wallet.currency),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = balanceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("wallet_edit_${wallet.entity.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.action_edit),
                    tint = moneyColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("wallet_delete_${wallet.entity.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = moneyColors.expense,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransferRowCard(
    transfer: WalletTransferItemUi,
    locale: Locale,
    onDelete: () -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val isCrossCurrency = transfer.sourceCurrency != transfer.targetCurrency
    MyMoneyCard(modifier = Modifier.testTag("transfer_card_${transfer.entity.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = transfer.fromWalletName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = moneyColors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = transfer.toWalletName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val meta = buildString {
                    append(DateUtils.formatDateShort(transfer.entity.timestampMillis, locale))
                    if (isCrossCurrency && transfer.entity.exchangeRateUsed != null) {
                        append(" • 1 USD = ${CurrencyUtils.formatExchangeRate(transfer.entity.exchangeRateUsed)} ៛")
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (transfer.entity.note.isNotBlank()) {
                    Text(
                        text = transfer.entity.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "-${CurrencyUtils.formatMoney(transfer.entity.sourceAmountMinor, transfer.sourceCurrency)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = moneyColors.expense
                )
                Text(
                    text = "+${CurrencyUtils.formatMoney(transfer.entity.targetAmountMinor, transfer.targetCurrency)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = moneyColors.income
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("transfer_delete_${transfer.entity.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = moneyColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditWalletDialog(
    editing: WalletSummaryUi?,
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        type: WalletType,
        currency: CurrencyCode,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    var name by remember(editing) { mutableStateOf(editing?.displayName ?: "") }
    var type by remember(editing) { mutableStateOf(editing?.type ?: WalletType.CASH) }
    var currency by remember(editing) { mutableStateOf(editing?.currency ?: defaultCurrency) }
    var initialText by remember(editing) {
        mutableStateOf(
            if (editing != null && editing.entity.initialBalanceMinor != 0L) {
                CurrencyUtils.minorToEditableString(editing.entity.initialBalanceMinor, editing.currency)
            } else {
                ""
            }
        )
    }
    var iconKey by remember(editing) { mutableStateOf(editing?.entity?.iconKey ?: WalletType.CASH.iconKey) }
    var colorHex by remember(editing) {
        mutableLongStateOf(editing?.entity?.colorHex ?: WalletIconMapper.availableColorPalette.first())
    }
    var showError by remember { mutableStateOf(false) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(if (editing != null) R.string.wallets_edit else R.string.wallets_add)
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
                    label = { Text(stringResource(R.string.wallets_name_label)) },
                    singleLine = true,
                    isError = showError && name.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_name_input")
                )

                Text(
                    text = stringResource(R.string.wallets_type_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WalletType.entries.forEach { wt ->
                        FilterChip(
                            selected = type == wt,
                            onClick = {
                                type = wt
                                if (editing == null) iconKey = wt.iconKey
                            },
                            label = { Text(WalletIconMapper.localizedWalletType(context, wt)) },
                            colors = chipColors,
                            modifier = Modifier.testTag("wallet_type_${wt.name}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.wallets_currency_label),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = {
                                if (currency != code) {
                                    currency = code
                                    initialText = CurrencyUtils.convertInputOnCurrencySwitch(initialText, code)
                                }
                            },
                            label = { Text("${code.name} (${code.symbol})") },
                            colors = chipColors,
                            modifier = Modifier.testTag("wallet_currency_${code.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = initialText,
                    onValueChange = { initialText = CurrencyUtils.sanitizeAmountInput(it, currency) },
                    label = { Text(stringResource(R.string.wallets_initial_balance_label)) },
                    prefix = { Text("${currency.symbol} ") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_initial_balance_input")
                )

                Text(
                    text = stringResource(R.string.wallets_icon_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WalletIconMapper.availableIconKeys.forEach { key ->
                        val selected = iconKey == key
                        val previewTint = CategoryIconMapper.adaptiveColor(colorHex, moneyColors.isDark)
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { iconKey = key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) previewTint.copy(alpha = 0.25f) else moneyColors.cardElevated,
                            border = if (selected) BorderStroke(1.5.dp, previewTint) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = WalletIconMapper.iconFor(key),
                                    contentDescription = key,
                                    tint = if (selected) previewTint else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WalletIconMapper.availableColorPalette.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black)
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
                    if (name.trim().isEmpty()) {
                        showError = true
                        return@TextButton
                    }
                    val initialMinor = if (initialText.isBlank()) {
                        0L
                    } else {
                        CurrencyUtils.parseAmountToMinor(initialText, currency) ?: 0L
                    }
                    onSave(
                        editing?.entity?.id ?: 0L,
                        name.trim(),
                        type,
                        currency,
                        initialMinor,
                        iconKey,
                        colorHex
                    )
                },
                modifier = Modifier.testTag("wallet_save_button")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletTransferDialog(
    wallets: List<WalletSummaryUi>,
    defaultRate: Double,
    onDismiss: () -> Unit,
    onConfirm: (
        fromWalletId: Long,
        toWalletId: Long,
        sourceAmountMinor: Long,
        targetAmountMinor: Long,
        exchangeRateUsed: Double?,
        note: String
    ) -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    val invalidTransferMsg = stringResource(R.string.transfer_error_invalid)
    var fromId by remember { mutableLongStateOf(wallets.first().entity.id) }
    var toId by remember { mutableLongStateOf(wallets.getOrNull(1)?.entity?.id ?: wallets.first().entity.id) }
    var sourceAmountText by remember { mutableStateOf("") }
    var manualOverride by remember { mutableStateOf(false) }
    var customRateText by remember {
        mutableStateOf(
            if (defaultRate % 1.0 == 0.0) defaultRate.toLong().toString() else defaultRate.toString()
        )
    }
    var customTargetText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val fromWallet = wallets.firstOrNull { it.entity.id == fromId } ?: wallets.first()
    val toWallet = wallets.firstOrNull { it.entity.id == toId } ?: wallets.last()
    val isCrossCurrency = fromWallet.currency != toWallet.currency
    val effectiveRate = CurrencyUtils.validateExchangeRate(customRateText) ?: defaultRate

    val parsedSourceMinor = CurrencyUtils.parseAmountToMinor(sourceAmountText, fromWallet.currency)
    val autoTargetMinor = remember(parsedSourceMinor, fromWallet.currency, toWallet.currency, effectiveRate) {
        if (parsedSourceMinor == null || parsedSourceMinor <= 0L) {
            null
        } else if (!isCrossCurrency) {
            parsedSourceMinor
        } else {
            CurrencyUtils.convertMinor(parsedSourceMinor, fromWallet.currency, toWallet.currency, effectiveRate)
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transfer_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.transfer_from_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    wallets.forEach { w ->
                        FilterChip(
                            selected = fromId == w.entity.id,
                            onClick = {
                                fromId = w.entity.id
                                if (toId == w.entity.id) {
                                    toId = wallets.first { it.entity.id != w.entity.id }.entity.id
                                }
                                sourceAmountText = CurrencyUtils.convertInputOnCurrencySwitch(sourceAmountText, w.currency)
                                errorText = null
                            },
                            label = { Text("${w.displayName} (${w.currency.symbol})") },
                            colors = chipColors,
                            modifier = Modifier.testTag("transfer_from_${w.entity.id}")
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.transfer_to_label),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    wallets.filter { it.entity.id != fromId }.forEach { w ->
                        FilterChip(
                            selected = toId == w.entity.id,
                            onClick = {
                                toId = w.entity.id
                                errorText = null
                            },
                            label = { Text("${w.displayName} (${w.currency.symbol})") },
                            colors = chipColors,
                            modifier = Modifier.testTag("transfer_to_${w.entity.id}")
                        )
                    }
                }

                OutlinedTextField(
                    value = sourceAmountText,
                    onValueChange = {
                        sourceAmountText = CurrencyUtils.sanitizeAmountInput(it, fromWallet.currency)
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.transfer_amount_label)) },
                    prefix = { Text("${fromWallet.currency.symbol} ") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (fromWallet.currency == CurrencyCode.USD) KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_source_amount_input")
                )

                if (isCrossCurrency) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = moneyColors.cardElevated,
                        border = BorderStroke(1.dp, moneyColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.transfer_auto_rate_hint,
                                    CurrencyUtils.formatExchangeRate(effectiveRate)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (autoTargetMinor != null && !manualOverride) {
                                Text(
                                    text = "${stringResource(R.string.transfer_received_label)}: ${
                                        CurrencyUtils.formatMoney(autoTargetMinor, toWallet.currency)
                                    }",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.transfer_manual_override),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = manualOverride,
                                    onCheckedChange = { enabled ->
                                        manualOverride = enabled
                                        if (enabled && customTargetText.isBlank() && autoTargetMinor != null) {
                                            customTargetText = CurrencyUtils.minorToEditableString(
                                                autoTargetMinor,
                                                toWallet.currency
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("transfer_manual_override_switch")
                                )
                            }
                            if (manualOverride) {
                                OutlinedTextField(
                                    value = customRateText,
                                    onValueChange = {
                                        customRateText = CurrencyUtils.sanitizeDecimalInput(it)
                                        val nextRate = CurrencyUtils.validateExchangeRate(customRateText)
                                        if (nextRate != null && parsedSourceMinor != null && parsedSourceMinor > 0L) {
                                            val recalculated = CurrencyUtils.convertMinor(
                                                parsedSourceMinor,
                                                fromWallet.currency,
                                                toWallet.currency,
                                                nextRate
                                            )
                                            customTargetText = CurrencyUtils.minorToEditableString(
                                                recalculated,
                                                toWallet.currency
                                            )
                                        }
                                    },
                                    label = { Text(stringResource(R.string.transfer_rate_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("transfer_custom_rate_input")
                                )
                                OutlinedTextField(
                                    value = customTargetText,
                                    onValueChange = {
                                        customTargetText = CurrencyUtils.sanitizeAmountInput(it, toWallet.currency)
                                        errorText = null
                                    },
                                    label = { Text(stringResource(R.string.transfer_received_label)) },
                                    prefix = { Text("${toWallet.currency.symbol} ") },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (toWallet.currency == CurrencyCode.USD) {
                                            KeyboardType.Decimal
                                        } else KeyboardType.Number
                                    ),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("transfer_target_amount_input")
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(stringResource(R.string.transfer_note_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_note_input")
                )

                errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.expense
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val srcMinor = CurrencyUtils.parseAmountToMinor(sourceAmountText, fromWallet.currency)
                    val dstMinor = when {
                        !isCrossCurrency -> srcMinor
                        manualOverride -> CurrencyUtils.parseAmountToMinor(customTargetText, toWallet.currency)
                        else -> autoTargetMinor
                    }
                    if (fromId == toId || srcMinor == null || srcMinor <= 0L || dstMinor == null || dstMinor <= 0L) {
                        errorText = invalidTransferMsg
                        return@TextButton
                    }
                    val rateUsed = if (isCrossCurrency) effectiveRate else null
                    onConfirm(fromId, toId, srcMinor, dstMinor, rateUsed, noteText)
                },
                modifier = Modifier.testTag("transfer_confirm_button")
            ) {
                Text(stringResource(R.string.transfer_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
