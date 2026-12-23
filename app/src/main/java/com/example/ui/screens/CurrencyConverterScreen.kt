package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencySymbolStyle
import com.example.domain.model.ExchangeRateSource
import com.example.domain.model.KhrRoundingRule
import com.example.domain.model.SymbolPosition
import com.example.ui.components.MyMoneyCard
import com.example.ui.theme.LocalMoneyColors
import com.example.ui.theme.iosSpringClickable
import com.example.utils.CurrencyConverter
import com.example.utils.DateUtils
import com.example.viewmodel.CurrencyConverterUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurrencyConverterScreen(
    uiState: CurrencyConverterUiState,
    onAmountChange: (String) -> Unit,
    onQuickAmountSelected: (String) -> Unit,
    onSelectFromCurrency: (CurrencyCode) -> Unit,
    onSwapCurrencies: () -> Unit,
    onRefreshRate: () -> Unit,
    onManualRateInputChange: (String) -> Unit,
    onApplyManualRate: () -> Boolean,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectSymbolStyle: (CurrencySymbolStyle) -> Unit,
    onSelectSymbolPosition: (SymbolPosition) -> Unit,
    onSelectKhrRoundingRule: (KhrRoundingRule) -> Unit,
    onSelectUsdDecimals: (Int) -> Unit,
    onToggleGrouping: (Boolean) -> Unit,
    onToggleKhmerDigits: (Boolean) -> Unit,
    onTogglePlusSign: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onClearError: () -> Unit,
    onConsumeRefreshSuccess: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val moneyColors = LocalMoneyColors.current
    val locale = LocalConfiguration.current.locales.let { if (!it.isEmpty) it[0] else Locale.getDefault() }

    var showFormattingRules by remember { mutableStateOf(true) }
    var swapTurns by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapTurns * 180f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "swap_rotation"
    )

    LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) {
            onShowMessage(context.getString(R.string.converter_offline_msg))
            onClearError()
        }
    }

    LaunchedEffect(uiState.lastRefreshSucceeded) {
        if (uiState.lastRefreshSucceeded) {
            onShowMessage(context.getString(R.string.converter_rate_updated_msg))
            onConsumeRefreshSuccess()
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    val rateBadgeText = when (uiState.quote.source) {
        ExchangeRateSource.LIVE_API -> stringResource(R.string.converter_live_rate_badge)
        ExchangeRateSource.CACHED -> stringResource(R.string.converter_cached_rate_badge)
        ExchangeRateSource.MANUAL -> stringResource(R.string.converter_manual_rate_badge)
        ExchangeRateSource.DEFAULT -> stringResource(R.string.converter_default_rate_badge)
    }

    val updatedText = remember(uiState.quote.fetchedAtMillis, locale) {
        val ts = uiState.quote.fetchedAtMillis
        when {
            ts <= 0L -> null
            System.currentTimeMillis() - ts < 60_000L -> context.getString(R.string.converter_updated_just_now)
            else -> context.getString(R.string.converter_updated_at, DateUtils.formatDateShort(ts, locale))
        }
    }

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
                .testTag("currency_converter_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("converter_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.converter_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.converter_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshRate,
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier.testTag("converter_refresh_button")
                    ) {
                        if (uiState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.converter_refresh_rate),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Live exchange rate status banner
            item {
                MyMoneyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = CurrencyConverter.formatRatePair(
                                    uiState.quote.khrPerUsd,
                                    uiState.formatOptions
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("converter_rate_label")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyConverter.formatInverseRatePair(
                                    uiState.quote.khrPerUsd,
                                    uiState.formatOptions
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                            if (updatedText != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(updatedText)
                                        if (uiState.quote.providerName.isNotBlank()) {
                                            append(" • ")
                                            append(uiState.quote.providerName)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = moneyColors.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (uiState.quote.source == ExchangeRateSource.LIVE_API) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                moneyColors.cardElevated
                            },
                            border = BorderStroke(1.dp, moneyColors.cardBorder)
                        ) {
                            Text(
                                text = rateBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (uiState.quote.source == ExchangeRateSource.LIVE_API) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("converter_source_badge")
                            )
                        }
                    }
                }
            }

            // Main converter card
            item {
                MyMoneyCard {
                    Text(
                        text = stringResource(R.string.converter_from_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.fromCurrency == CurrencyCode.USD,
                            onClick = { onSelectFromCurrency(CurrencyCode.USD) },
                            label = { Text(stringResource(R.string.label_currency_usd)) },
                            colors = chipColors,
                            modifier = Modifier.testTag("converter_from_usd")
                        )
                        FilterChip(
                            selected = uiState.fromCurrency == CurrencyCode.KHR,
                            onClick = { onSelectFromCurrency(CurrencyCode.KHR) },
                            label = { Text(stringResource(R.string.label_currency_khr)) },
                            colors = chipColors,
                            modifier = Modifier.testTag("converter_from_khr")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.amountInput,
                        onValueChange = onAmountChange,
                        singleLine = true,
                        prefix = {
                            Text(
                                text = "${uiState.fromCurrency.symbol} ",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = moneyColors.textSecondary
                            )
                        },
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (uiState.fromCurrency == CurrencyCode.KHR) {
                                KeyboardType.Number
                            } else {
                                KeyboardType.Decimal
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("converter_amount_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val quickPresets = if (uiState.fromCurrency == CurrencyCode.USD) {
                        listOf("1", "5", "10", "50", "100")
                    } else {
                        listOf("1000", "5000", "10000", "50000", "100000")
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickPresets.forEach { preset ->
                            FilterChip(
                                selected = uiState.amountInput == preset,
                                onClick = { onQuickAmountSelected(preset) },
                                label = {
                                    Text(
                                        text = if (uiState.fromCurrency == CurrencyCode.USD) {
                                            "$$preset"
                                        } else {
                                            preset.toLongOrNull()?.let {
                                                String.format(Locale.US, "%,d ៛", it)
                                            } ?: preset
                                        }
                                    )
                                },
                                colors = chipColors,
                                modifier = Modifier.testTag("converter_preset_$preset")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.6f))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .iosSpringClickable(pressedScale = 0.9f) {
                                    swapTurns += 1f
                                    onSwapCurrencies()
                                }
                                .size(48.dp)
                                .testTag("converter_swap_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = stringResource(R.string.converter_swap_currencies),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .graphicsLayer { rotationZ = swapRotation }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "${stringResource(R.string.converter_to_label)} (${uiState.toCurrency.name})",
                        style = MaterialTheme.typography.labelLarge,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = moneyColors.cardElevated,
                        border = BorderStroke(1.dp, moneyColors.cardBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val outputText = uiState.result?.formattedTarget ?: "—"
                            AnimatedContent(
                                targetState = outputText,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + slideInVertically { it / 4 }) togetherWith
                                        (fadeOut(tween(140)) + slideOutVertically { -it / 4 })
                                },
                                label = "converter_output",
                                modifier = Modifier.weight(1f)
                            ) { text ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("converter_result_text")
                                )
                            }

                            IconButton(
                                onClick = {
                                    val copyText = uiState.result?.formattedTarget ?: return@IconButton
                                    clipboardManager.setText(AnnotatedString(copyText))
                                    onShowMessage(context.getString(R.string.converter_copied_msg, copyText))
                                },
                                enabled = uiState.result != null,
                                modifier = Modifier.testTag("converter_copy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.converter_copy_result),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Custom formatting rules card
            item {
                MyMoneyCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFormattingRules = !showFormattingRules }
                            .padding(vertical = 4.dp)
                            .testTag("converter_formatting_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.converter_formatting_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.converter_formatting_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = moneyColors.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showFormattingRules) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = moneyColors.textSecondary
                        )
                    }

                    AnimatedVisibility(
                        visible = showFormattingRules,
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                    ) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            Text(
                                text = stringResource(R.string.converter_symbol_style),
                                style = MaterialTheme.typography.labelLarge,
                                color = moneyColors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    CurrencySymbolStyle.SYMBOL to R.string.converter_style_symbol,
                                    CurrencySymbolStyle.ISO_CODE to R.string.converter_style_iso,
                                    CurrencySymbolStyle.KHMER_LABEL to R.string.converter_style_khmer,
                                    CurrencySymbolStyle.NONE to R.string.converter_style_none
                                ).forEach { (style, resId) ->
                                    FilterChip(
                                        selected = uiState.formatOptions.symbolStyle == style,
                                        onClick = { onSelectSymbolStyle(style) },
                                        label = { Text(stringResource(resId)) },
                                        colors = chipColors,
                                        modifier = Modifier.testTag("converter_style_${style.name}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.converter_symbol_position),
                                style = MaterialTheme.typography.labelLarge,
                                color = moneyColors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = uiState.formatOptions.usdSymbolPosition == SymbolPosition.LEADING &&
                                        uiState.formatOptions.khrSymbolPosition == SymbolPosition.LEADING,
                                    onClick = { onSelectSymbolPosition(SymbolPosition.LEADING) },
                                    label = { Text(stringResource(R.string.converter_pos_leading)) },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("converter_pos_leading")
                                )
                                FilterChip(
                                    selected = uiState.formatOptions.usdSymbolPosition == SymbolPosition.TRAILING &&
                                        uiState.formatOptions.khrSymbolPosition == SymbolPosition.TRAILING,
                                    onClick = { onSelectSymbolPosition(SymbolPosition.TRAILING) },
                                    label = { Text(stringResource(R.string.converter_pos_trailing)) },
                                    colors = chipColors,
                                    modifier = Modifier.testTag("converter_pos_trailing")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.converter_khr_rounding),
                                style = MaterialTheme.typography.labelLarge,
                                color = moneyColors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    KhrRoundingRule.EXACT to R.string.converter_round_exact,
                                    KhrRoundingRule.NEAREST_100 to R.string.converter_round_100,
                                    KhrRoundingRule.NEAREST_500 to R.string.converter_round_500,
                                    KhrRoundingRule.NEAREST_1000 to R.string.converter_round_1000
                                ).forEach { (rule, resId) ->
                                    FilterChip(
                                        selected = uiState.formatOptions.khrRoundingRule == rule,
                                        onClick = { onSelectKhrRoundingRule(rule) },
                                        label = { Text(stringResource(resId)) },
                                        colors = chipColors,
                                        modifier = Modifier.testTag("converter_round_${rule.name}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.converter_usd_decimals),
                                style = MaterialTheme.typography.labelLarge,
                                color = moneyColors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0, 2, 3, 4).forEach { decimals ->
                                    FilterChip(
                                        selected = uiState.formatOptions.usdDecimalPlaces == decimals,
                                        onClick = { onSelectUsdDecimals(decimals) },
                                        label = { Text(decimals.toString()) },
                                        colors = chipColors,
                                        modifier = Modifier.testTag("converter_decimals_$decimals")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))

                            ConverterSwitchRow(
                                title = stringResource(R.string.converter_grouping_toggle),
                                description = stringResource(R.string.converter_grouping_desc),
                                checked = uiState.formatOptions.groupingEnabled,
                                onCheckedChange = onToggleGrouping,
                                testTag = "converter_grouping_switch"
                            )
                            ConverterSwitchRow(
                                title = stringResource(R.string.converter_khmer_digits_toggle),
                                description = stringResource(R.string.converter_khmer_digits_desc),
                                checked = uiState.formatOptions.useKhmerDigits,
                                onCheckedChange = onToggleKhmerDigits,
                                testTag = "converter_khmer_digits_switch"
                            )
                            ConverterSwitchRow(
                                title = stringResource(R.string.converter_plus_sign_toggle),
                                description = stringResource(R.string.converter_plus_sign_desc),
                                checked = uiState.formatOptions.showPlusSign,
                                onCheckedChange = onTogglePlusSign,
                                testTag = "converter_plus_sign_switch"
                            )
                        }
                    }
                }
            }

            // Live rate sync & manual override card
            item {
                MyMoneyCard {
                    ConverterSwitchRow(
                        title = stringResource(R.string.converter_auto_sync_toggle),
                        description = stringResource(R.string.converter_auto_sync_desc),
                        checked = uiState.autoSyncEnabled,
                        onCheckedChange = onToggleAutoSync,
                        testTag = "converter_auto_sync_switch"
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.manualRateInput,
                            onValueChange = onManualRateInputChange,
                            label = { Text(stringResource(R.string.converter_manual_rate_label)) },
                            isError = uiState.manualRateError,
                            supportingText = if (uiState.manualRateError) {
                                { Text(stringResource(R.string.converter_manual_rate_invalid)) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("converter_manual_rate_input")
                        )
                        Button(
                            onClick = {
                                if (onApplyManualRate()) {
                                    onShowMessage(context.getString(R.string.converter_rate_saved_msg))
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("converter_apply_rate_button")
                        ) {
                            Text(stringResource(R.string.converter_apply_rate))
                        }
                    }
                }
            }

            // Quick conversion reference table
            item {
                MyMoneyCard {
                    Text(
                        text = stringResource(R.string.converter_quick_table_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.converter_quick_table_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    uiState.quickTable.forEachIndexed { index, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onQuickAmountSelected(row.rawSourceAmount) }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.sourceFormatted,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = moneyColors.textSecondary
                            )
                            Text(
                                text = row.targetFormatted,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (index < uiState.quickTable.lastIndex) {
                            HorizontalDivider(color = moneyColors.cardBorder.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConverterSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val moneyColors = LocalMoneyColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
