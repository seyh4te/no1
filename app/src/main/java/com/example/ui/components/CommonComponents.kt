package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionType
import com.example.ui.theme.IosMotion
import com.example.ui.theme.LocalMoneyColors
import com.example.ui.theme.iosBounceClick
import com.example.ui.theme.iosSpringClickable
import com.example.utils.CategoryIconMapper
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.viewmodel.TransactionItemUi
import java.util.Locale

@Composable
fun MyMoneyCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.iosSpringClickable(pressedScale = 0.975f, onClick = onClick) else Modifier
            ),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, moneyColors.cardBorder.copy(alpha = 0.7f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun MonthSwitcherBar(
    monthKey: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, moneyColors.cardBorder)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onPrevMonth,
                interactionSource = prevInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .iosBounceClick(prevInteraction, pressedScale = 0.86f)
                    .testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            AnimatedContent(
                targetState = monthKey,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(240, easing = IosMotion.EaseOut)) { w ->
                        if (forward) w / 2 else -w / 2
                    } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200, easing = IosMotion.EaseOut)) { w ->
                            if (forward) -w / 2 else w / 2
                        } + fadeOut(tween(150)))
                },
                label = "month_switcher_text"
            ) { currentMonth ->
                val locales = LocalConfiguration.current.locales
                val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                Text(
                    text = DateUtils.formatMonthDisplay(currentMonth, activeLocale),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            IconButton(
                onClick = onNextMonth,
                interactionSource = nextInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .iosBounceClick(nextInteraction, pressedScale = 0.86f)
                    .testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.action_next),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    item: TransactionItemUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val isIncome = item.entity.type == TransactionType.INCOME.name
    val currency = runCatching { CurrencyCode.valueOf(item.entity.currencyCode) }
        .getOrDefault(CurrencyCode.USD)
    val amountColor = if (isIncome) moneyColors.income else moneyColors.expense
    val formattedAmount = (if (isIncome) "+" else "-") +
        CurrencyUtils.formatMoney(item.entity.amountMinor, currency)
    val catColor = CategoryIconMapper.adaptiveColor(item.colorHex, moneyColors.isDark)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .iosSpringClickable(pressedScale = 0.97f, onClick = onClick)
            .testTag("transaction_card_${item.entity.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, moneyColors.cardBorder.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconMapper.iconFor(item.iconKey),
                    contentDescription = item.categoryName,
                    tint = catColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.entity.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val locales = LocalConfiguration.current.locales
                val activeLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
                Text(
                    text = "${item.categoryName} • ${DateUtils.formatDate(item.entity.timestampMillis, activeLocale)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = moneyColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.entity.note.isNotBlank()) {
                    Text(
                        text = item.entity.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = moneyColors.textSecondary.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formattedAmount,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = amountColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val moneyColors = LocalMoneyColors.current
    MyMoneyCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = moneyColors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

enum class BottomNavTab {
    HOME,
    HISTORY,
    STATISTICS,
    SETTINGS
}

@Composable
fun MyMoneyBottomBar(
    currentTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, moneyColors.cardBorder.copy(alpha = 0.8f)),
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            NavTabItem(
                label = stringResource(R.string.nav_home),
                selected = currentTab == BottomNavTab.HOME,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_home_tab",
                onClick = { onSelectTab(BottomNavTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            NavTabItem(
                label = stringResource(R.string.nav_history),
                selected = currentTab == BottomNavTab.HISTORY,
                selectedIcon = Icons.Rounded.History,
                unselectedIcon = Icons.Outlined.History,
                testTag = "nav_history_tab",
                onClick = { onSelectTab(BottomNavTab.HISTORY) },
                modifier = Modifier.weight(1f)
            )

            // Prominent Center Add Action with iOS spring bounce
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .iosSpringClickable(
                            pressedScale = 0.88f,
                            enableHaptic = true,
                            onClick = onAddClick
                        )
                        .background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .testTag("nav_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.nav_add),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            NavTabItem(
                label = stringResource(R.string.nav_statistics),
                selected = currentTab == BottomNavTab.STATISTICS,
                selectedIcon = Icons.Rounded.BarChart,
                unselectedIcon = Icons.Outlined.BarChart,
                testTag = "nav_statistics_tab",
                onClick = { onSelectTab(BottomNavTab.STATISTICS) },
                modifier = Modifier.weight(1f)
            )
            NavTabItem(
                label = stringResource(R.string.nav_settings),
                selected = currentTab == BottomNavTab.SETTINGS,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings_tab",
                onClick = { onSelectTab(BottomNavTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else moneyColors.textSecondary,
        animationSpec = tween(durationMillis = 220),
        label = "nav_tab_tint"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "nav_pill_color"
    )
    val pillHorizontalPad by animateDpAsState(
        targetValue = if (selected) 14.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_pill_width"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_icon_scale"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .iosSpringClickable(
                pressedScale = 0.92f,
                enableHaptic = true,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(pillColor)
                .padding(horizontal = pillHorizontalPad, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MyMoneyNavRail(
    currentTab: BottomNavTab,
    onSelectTab: (BottomNavTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onAddClick)
                    .testTag("rail_add_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.nav_add),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    ) {
        val itemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            unselectedIconColor = moneyColors.textSecondary,
            unselectedTextColor = moneyColors.textSecondary
        )
        NavigationRailItem(
            selected = currentTab == BottomNavTab.HOME,
            onClick = { onSelectTab(BottomNavTab.HOME) },
            icon = {
                Icon(
                    if (currentTab == BottomNavTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.nav_home)
                )
            },
            label = { Text(stringResource(R.string.nav_home), maxLines = 1) },
            colors = itemColors,
            modifier = Modifier.testTag("rail_home_tab")
        )
        NavigationRailItem(
            selected = currentTab == BottomNavTab.HISTORY,
            onClick = { onSelectTab(BottomNavTab.HISTORY) },
            icon = {
                Icon(
                    if (currentTab == BottomNavTab.HISTORY) Icons.Rounded.History else Icons.Outlined.History,
                    contentDescription = stringResource(R.string.nav_history)
                )
            },
            label = { Text(stringResource(R.string.nav_history), maxLines = 1) },
            colors = itemColors,
            modifier = Modifier.testTag("rail_history_tab")
        )
        NavigationRailItem(
            selected = currentTab == BottomNavTab.STATISTICS,
            onClick = { onSelectTab(BottomNavTab.STATISTICS) },
            icon = {
                Icon(
                    if (currentTab == BottomNavTab.STATISTICS) Icons.Rounded.BarChart else Icons.Outlined.BarChart,
                    contentDescription = stringResource(R.string.nav_statistics)
                )
            },
            label = { Text(stringResource(R.string.nav_statistics), maxLines = 1) },
            colors = itemColors,
            modifier = Modifier.testTag("rail_statistics_tab")
        )
        NavigationRailItem(
            selected = currentTab == BottomNavTab.SETTINGS,
            onClick = { onSelectTab(BottomNavTab.SETTINGS) },
            icon = {
                Icon(
                    if (currentTab == BottomNavTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.nav_settings)
                )
            },
            label = { Text(stringResource(R.string.nav_settings), maxLines = 1) },
            colors = itemColors,
            modifier = Modifier.testTag("rail_settings_tab")
        )
    }
}
