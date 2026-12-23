package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.BackupPreview
import com.example.domain.model.CurrencyCode
import com.example.domain.model.RestoreConflictMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.BiometricAuthHelper
import com.example.utils.BiometricCapability
import com.example.utils.BudgetNotificationHelper
import com.example.utils.CurrencyUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    isBusy: Boolean,
    pendingRestorePreview: BackupPreview?,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onSaveExchangeRate: (Double) -> Unit,
    onToggleCombineCurrencies: (Boolean) -> Unit,
    onToggleBudgetNotifications: (Boolean) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenSavingsGoals: () -> Unit = {},
    onOpenConverter: () -> Unit = {},
    onOpenWallets: () -> Unit = {},
    onExportJsonBackup: (Uri) -> Unit,
    onInspectJsonRestore: (Uri) -> Unit,
    onExportCsvReport: (Uri) -> Unit,
    onConfirmRestore: (RestoreConflictMode) -> Unit,
    onDismissRestorePreview: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onBeforeExternalPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val moneyColors = LocalMoneyColors.current
    var hasNotifPermission by remember {
        mutableStateOf(BudgetNotificationHelper.hasNotificationPermission(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotifPermission = BudgetNotificationHelper.hasNotificationPermission(context)
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotifPermission = granted }
    )
    var rateText by remember(preferences.khrPerUsdRate) {
        mutableStateOf(
            if (preferences.khrPerUsdRate % 1.0 == 0.0) {
                preferences.khrPerUsdRate.toLong().toString()
            } else {
                preferences.khrPerUsdRate.toString()
            }
        )
    }
    var rateError by remember(preferences.khrPerUsdRate) { mutableStateOf(false) }

    val createJsonBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(onExportJsonBackup) }
    )
    val openJsonRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onInspectJsonRestore) }
    )
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri -> uri?.let(onExportCsvReport) }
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (isBusy) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            // Appearance & Language
            item {
                MyMoneyCard {
                    SectionHeader(stringResource(R.string.settings_section_appearance))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to R.string.settings_theme_dark,
                            ThemeMode.LIGHT to R.string.settings_theme_light,
                            ThemeMode.SYSTEM to R.string.settings_theme_system
                        ).forEach { (mode, resId) ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(stringResource(resId)) },
                                colors = chipColors,
                                modifier = Modifier.testTag("settings_theme_${mode.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.settings_language_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AppLanguage.SYSTEM to R.string.settings_lang_system,
                            AppLanguage.EN to R.string.settings_lang_en,
                            AppLanguage.KM to R.string.settings_lang_km
                        ).forEach { (lang, resId) ->
                            FilterChip(
                                selected = preferences.language == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(stringResource(resId)) },
                                colors = chipColors,
                                modifier = Modifier.testTag("settings_lang_${lang.name}")
                            )
                        }
                    }
                }
            }

            // Currency & Manual Exchange Rate
            item {
                MyMoneyCard {
                    SectionHeader(stringResource(R.string.settings_section_currency))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.settings_preferred_currency),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.preferredCurrency == CurrencyCode.USD,
                            onClick = { onSelectCurrency(CurrencyCode.USD) },
                            label = { Text(stringResource(R.string.label_currency_usd)) },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_currency_usd")
                        )
                        FilterChip(
                            selected = preferences.preferredCurrency == CurrencyCode.KHR,
                            onClick = { onSelectCurrency(CurrencyCode.KHR) },
                            label = { Text(stringResource(R.string.label_currency_khr)) },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_currency_khr")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { raw ->
                                rateText = CurrencyUtils.sanitizeDecimalInput(raw)
                                rateError = false
                            },
                            label = { Text(stringResource(R.string.settings_exchange_rate_label)) },
                            isError = rateError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_exchange_rate_input")
                        )
                        Button(
                            onClick = {
                                val parsed = CurrencyUtils.validateExchangeRate(rateText)
                                if (parsed == null) {
                                    rateError = true
                                } else {
                                    rateError = false
                                    onSaveExchangeRate(parsed)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_combine_currencies),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_combine_currencies_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.combineCurrenciesWithRate,
                            onCheckedChange = onToggleCombineCurrencies,
                            modifier = Modifier.testTag("settings_combine_currencies_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.CurrencyExchange,
                        title = stringResource(R.string.settings_open_converter),
                        testTag = "settings_open_converter",
                        onClick = onOpenConverter
                    )
                }
            }

            // Organization & Automation
            item {
                MyMoneyCard {
                    SectionHeader(stringResource(R.string.settings_section_management))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = stringResource(R.string.settings_manage_wallets),
                        subtitle = stringResource(R.string.settings_manage_wallets_desc),
                        testTag = "settings_manage_wallets",
                        onClick = onOpenWallets
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Category,
                        title = stringResource(R.string.settings_manage_categories),
                        testTag = "settings_manage_categories",
                        onClick = onOpenCategories
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Repeat,
                        title = stringResource(R.string.settings_manage_recurring),
                        testTag = "settings_manage_recurring",
                        onClick = onOpenRecurring
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Savings,
                        title = stringResource(R.string.settings_manage_budgets),
                        testTag = "settings_manage_budgets",
                        onClick = onOpenBudgets
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Flag,
                        title = stringResource(R.string.settings_manage_savings_goals),
                        testTag = "settings_manage_savings_goals",
                        onClick = onOpenSavingsGoals
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = stringResource(R.string.settings_budget_notifications),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_budget_notifications),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_budget_notifications_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.budgetNotificationsEnabled,
                            onCheckedChange = { enabled ->
                                onToggleBudgetNotifications(enabled)
                                if (enabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !hasNotifPermission
                                ) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("settings_budget_notifications_switch")
                        )
                    }
                    if (preferences.budgetNotificationsEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !hasNotifPermission
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 34.dp, end = 4.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.settings_notif_permission_needed),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.warning,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.testTag("settings_grant_notif_permission_button")
                            ) {
                                Text(stringResource(R.string.settings_notif_grant_permission))
                            }
                        }
                    }
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = stringResource(R.string.settings_biometric_lock),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_biometric_lock),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_biometric_lock_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = preferences.biometricLockEnabled,
                            onCheckedChange = { targetEnabled ->
                                when (BiometricAuthHelper.getCapability(context)) {
                                    BiometricCapability.NONE_ENROLLED -> {
                                        onShowMessage(context.getString(R.string.biometric_not_enrolled))
                                    }
                                    BiometricCapability.UNAVAILABLE -> {
                                        onShowMessage(context.getString(R.string.biometric_unavailable))
                                    }
                                    BiometricCapability.AVAILABLE -> {
                                        val activity = context.findFragmentActivity()
                                        if (activity == null) {
                                            onShowMessage(context.getString(R.string.biometric_unavailable))
                                        } else {
                                            onBeforeExternalPicker()
                                            BiometricAuthHelper.authenticate(
                                                activity = activity,
                                                title = context.getString(R.string.biometric_prompt_title),
                                                subtitle = context.getString(
                                                    if (targetEnabled) {
                                                        R.string.biometric_prompt_enable_subtitle
                                                    } else {
                                                        R.string.biometric_prompt_disable_subtitle
                                                    }
                                                ),
                                                negativeButtonText = context.getString(R.string.biometric_prompt_cancel),
                                                onSuccess = { onToggleBiometricLock(targetEnabled) },
                                                onError = { err ->
                                                    onShowMessage(
                                                        err?.takeIf { it.isNotBlank() }
                                                            ?: context.getString(R.string.biometric_auth_failed)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("settings_biometric_lock_switch")
                        )
                    }
                }
            }

            // Backup & Restore
            item {
                MyMoneyCard {
                    SectionHeader(stringResource(R.string.settings_section_data))
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.CloudUpload,
                        title = stringResource(R.string.settings_backup_json),
                        subtitle = stringResource(R.string.settings_backup_json_desc),
                        testTag = "settings_export_json_button",
                        onClick = {
                            onBeforeExternalPicker()
                            createJsonBackupLauncher.launch("my_money_backup.json")
                        }
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.CloudDownload,
                        title = stringResource(R.string.settings_restore_json),
                        subtitle = stringResource(R.string.settings_restore_json_desc),
                        testTag = "settings_restore_json_button",
                        onClick = {
                            onBeforeExternalPicker()
                            openJsonRestoreLauncher.launch(
                                arrayOf("application/json", "text/plain", "*/*")
                            )
                        }
                    )
                    HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                    SettingsActionRow(
                        icon = Icons.Rounded.Description,
                        title = stringResource(R.string.settings_export_csv),
                        subtitle = stringResource(R.string.settings_export_csv_desc),
                        testTag = "settings_export_csv_button",
                        onClick = {
                            onBeforeExternalPicker()
                            createCsvLauncher.launch("my_money_transactions.csv")
                        }
                    )
                }
            }

            // About MY MONEY
            item {
                MyMoneyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.my_money_app_icon),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_section_about),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_about_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onReplayOnboarding,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_replay_onboarding))
                    }
                }
            }
        }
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

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    testTag: String,
    onClick: () -> Unit,
    subtitle: String? = null
) {
    val moneyColors = LocalMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = moneyColors.textSecondary
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = moneyColors.textSecondary
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
