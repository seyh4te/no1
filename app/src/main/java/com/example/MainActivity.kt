package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.AppLanguage
import com.example.domain.model.TransactionType
import com.example.ui.components.BottomNavTab
import com.example.ui.components.MyMoneyBottomBar
import com.example.ui.components.MyMoneyNavRail
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.AddEditTransactionScreen
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.BudgetManagementScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.CurrencyConverterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RecurringTransactionsScreen
import com.example.ui.screens.SavingsGoalsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.WalletsScreen
import com.example.ui.theme.IosMotion
import com.example.ui.theme.MyMoneyTheme
import com.example.utils.BiometricAuthHelper
import com.example.utils.BiometricCapability
import com.example.utils.BudgetNotificationHelper
import com.example.utils.LocaleHelper
import com.example.viewmodel.BudgetViewModel
import com.example.viewmodel.CurrencyConverterViewModel
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.ManagementViewModel
import com.example.viewmodel.MyMoneyViewModelFactory
import com.example.viewmodel.SavingsGoalsViewModel
import com.example.viewmodel.StatisticsViewModel
import com.example.viewmodel.TransactionViewModel
import com.example.viewmodel.WalletsViewModel
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var openBudgetsFromNotification by mutableStateOf(false)
    private var suppressNextBackgroundLock = false
    private var isAuthPromptActive = false
    private var onBackgroundedLock: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(BudgetNotificationHelper.EXTRA_OPEN_BUDGETS, false) == true) {
            openBudgetsFromNotification = true
        }
        setContent {
            val factory = remember(application) { MyMoneyViewModelFactory(application) }
            val mainViewModel: MainViewModel = viewModel(factory = factory)
            val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()

            onBackgroundedLock = { mainViewModel.lockIfBiometricEnabled() }
            latestAppLanguage = prefs.language

            val rootConfig = LocalConfiguration.current
            val locale = remember(prefs.language, rootConfig) {
                LocaleHelper.resolveLocale(prefs.language)
            }

            LocaleHelper.ProvideAppLocale(language = prefs.language) {
                val localizedConfig = LocalConfiguration.current
                val activeLocale = remember(locale, localizedConfig) {
                    if (!localizedConfig.locales.isEmpty) localizedConfig.locales[0] else locale
                }
                MyMoneyTheme(themeMode = prefs.themeMode) {
                    MyMoneyAppRoot(
                        factory = factory,
                        mainViewModel = mainViewModel,
                        activeLocale = activeLocale,
                        openBudgetsFromNotification = openBudgetsFromNotification,
                        onConsumedOpenBudgetsNotification = { openBudgetsFromNotification = false },
                        onBeforeExternalPicker = { suppressNextBackgroundLock = true },
                        onRequestBiometricUnlock = { onSuccess, onError ->
                            triggerBiometricUnlock(onSuccess = onSuccess, onError = onError)
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextBackgroundLock = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isAuthPromptActive && !suppressNextBackgroundLock) {
            onBackgroundedLock?.invoke()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(BudgetNotificationHelper.EXTRA_OPEN_BUDGETS, false)) {
            openBudgetsFromNotification = true
        }
    }

    private var latestAppLanguage by mutableStateOf(AppLanguage.SYSTEM)

    private fun triggerBiometricUnlock(
        onSuccess: () -> Unit,
        onError: (String?) -> Unit
    ) {
        val localized = LocaleHelper.createLocalizedContext(this, latestAppLanguage)
        when (BiometricAuthHelper.getCapability(this)) {
            BiometricCapability.NONE_ENROLLED -> {
                onError(localized.getString(R.string.biometric_not_enrolled))
                return
            }
            BiometricCapability.UNAVAILABLE -> {
                onError(localized.getString(R.string.biometric_unavailable))
                return
            }
            BiometricCapability.AVAILABLE -> Unit
        }
        if (isAuthPromptActive) return
        isAuthPromptActive = true
        BiometricAuthHelper.authenticate(
            activity = this,
            title = localized.getString(R.string.biometric_prompt_title),
            subtitle = localized.getString(R.string.biometric_prompt_subtitle),
            negativeButtonText = localized.getString(R.string.biometric_prompt_cancel),
            onSuccess = {
                isAuthPromptActive = false
                onSuccess()
            },
            onError = { err ->
                isAuthPromptActive = false
                onError(err)
            }
        )
    }
}

@Composable
fun MyMoneyAppRoot(
    factory: MyMoneyViewModelFactory,
    mainViewModel: MainViewModel,
    activeLocale: Locale = Locale.getDefault(),
    openBudgetsFromNotification: Boolean = false,
    onConsumedOpenBudgetsNotification: () -> Unit = {},
    onBeforeExternalPicker: () -> Unit = {},
    onRequestBiometricUnlock: (onSuccess: () -> Unit, onError: (String?) -> Unit) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val currentConfig = LocalConfiguration.current
    val resolvedLocale = remember(activeLocale, currentConfig) {
        if (!currentConfig.locales.isEmpty) currentConfig.locales[0] else activeLocale
    }
    SideEffect {
        if (Locale.getDefault() != resolvedLocale) {
            Locale.setDefault(resolvedLocale)
        }
    }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val prefs by mainViewModel.preferences.collectAsStateWithLifecycle()
    val splashFinished by mainViewModel.splashFinished.collectAsStateWithLifecycle()
    val initialPrefsLoaded by mainViewModel.initialPrefsLoaded.collectAsStateWithLifecycle()
    val isBiometricUnlocked by mainViewModel.isBiometricUnlocked.collectAsStateWithLifecycle()

    val shouldShowBiometricLock =
        splashFinished && initialPrefsLoaded && prefs.biometricLockEnabled && !isBiometricUnlocked
    var biometricAuthError by remember { mutableStateOf<String?>(null) }
    var autoPromptedForCurrentLock by remember { mutableStateOf(false) }

    DisposableEffect(context, prefs.biometricLockEnabled) {
        val window = (context as? Activity)?.window
        if (prefs.biometricLockEnabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (!prefs.biometricLockEnabled) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LaunchedEffect(shouldShowBiometricLock) {
        if (shouldShowBiometricLock && !autoPromptedForCurrentLock) {
            autoPromptedForCurrentLock = true
            biometricAuthError = null
            onRequestBiometricUnlock(
                { mainViewModel.markBiometricUnlocked() },
                { err ->
                    biometricAuthError = err?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.biometric_auth_failed)
                }
            )
        } else if (!shouldShowBiometricLock) {
            autoPromptedForCurrentLock = false
            biometricAuthError = null
        }
    }

    val homeViewModel: HomeViewModel = viewModel(factory = factory)
    val transactionViewModel: TransactionViewModel = viewModel(factory = factory)
    val statisticsViewModel: StatisticsViewModel = viewModel(factory = factory)
    val budgetViewModel: BudgetViewModel = viewModel(factory = factory)
    val savingsGoalsViewModel: SavingsGoalsViewModel = viewModel(factory = factory)
    val managementViewModel: ManagementViewModel = viewModel(factory = factory)
    val currencyConverterViewModel: CurrencyConverterViewModel = viewModel(factory = factory)
    val walletsViewModel: WalletsViewModel = viewModel(factory = factory)

    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val historyUiState by transactionViewModel.historyUiState.collectAsStateWithLifecycle()
    val statsUiState by statisticsViewModel.uiState.collectAsStateWithLifecycle()
    val budgetUiState by budgetViewModel.uiState.collectAsStateWithLifecycle()
    val savingsGoalsUiState by savingsGoalsViewModel.uiState.collectAsStateWithLifecycle()
    val converterUiState by currencyConverterViewModel.uiState.collectAsStateWithLifecycle()
    val walletsUiState by walletsViewModel.uiState.collectAsStateWithLifecycle()
    val walletEntities by transactionViewModel.wallets.collectAsStateWithLifecycle()
    val walletStatusMessage by walletsViewModel.statusMessage.collectAsStateWithLifecycle()
    val categories by managementViewModel.categories.collectAsStateWithLifecycle()
    val recurringRules by managementViewModel.recurringRules.collectAsStateWithLifecycle()
    val isBusy by managementViewModel.isBusy.collectAsStateWithLifecycle()
    val pendingRestorePreview by managementViewModel.pendingRestorePreview.collectAsStateWithLifecycle()
    val statusMessage by managementViewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            managementViewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(walletStatusMessage) {
        walletStatusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            walletsViewModel.clearStatusMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val destination = navBackStackEntry?.destination

    val currentTopLevelTab: BottomNavTab? = when {
        destination?.hasRoute<AppRoute.Home>() == true -> BottomNavTab.HOME
        destination?.hasRoute<AppRoute.History>() == true -> BottomNavTab.HISTORY
        destination?.hasRoute<AppRoute.Statistics>() == true -> BottomNavTab.STATISTICS
        destination?.hasRoute<AppRoute.Settings>() == true -> BottomNavTab.SETTINGS
        else -> null
    }

    fun navigateTopLevel(tab: BottomNavTab?) {
        if (tab == null) return
        val liveDest = navController.currentBackStackEntry?.destination
        val isAlreadyOnTab = when (tab) {
            BottomNavTab.HOME -> liveDest?.hasRoute<AppRoute.Home>() == true
            BottomNavTab.HISTORY -> liveDest?.hasRoute<AppRoute.History>() == true
            BottomNavTab.STATISTICS -> liveDest?.hasRoute<AppRoute.Statistics>() == true
            BottomNavTab.SETTINGS -> liveDest?.hasRoute<AppRoute.Settings>() == true
        }
        if (isAlreadyOnTab) return
        val secondaryTabOptions: NavOptionsBuilder.() -> Unit = {
            popUpTo<AppRoute.Home> {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        when (tab) {
            BottomNavTab.HOME -> {
                val popped = navController.popBackStack<AppRoute.Home>(inclusive = false)
                if (!popped) {
                    navController.navigateSafely(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            BottomNavTab.HISTORY -> navController.navigateSafely(AppRoute.History, secondaryTabOptions)
            BottomNavTab.STATISTICS -> navController.navigateSafely(AppRoute.Statistics, secondaryTabOptions)
            BottomNavTab.SETTINGS -> navController.navigateSafely(AppRoute.Settings, secondaryTabOptions)
        }
    }

    LaunchedEffect(splashFinished, initialPrefsLoaded, openBudgetsFromNotification) {
        if (splashFinished && initialPrefsLoaded) {
            val currentDest = navController.currentBackStackEntry?.destination
            if (currentDest?.hasRoute<AppRoute.Splash>() == true) {
                if (prefs.onboardingCompleted) {
                    navController.navigateSafely(AppRoute.Home) {
                        popUpTo<AppRoute.Splash> { inclusive = true }
                    }
                    if (openBudgetsFromNotification) {
                        navController.navigateSafely(AppRoute.Budgets) {
                            launchSingleTop = true
                        }
                        onConsumedOpenBudgetsNotification()
                    }
                } else {
                    navController.navigateSafely(AppRoute.Onboarding) {
                        popUpTo<AppRoute.Splash> { inclusive = true }
                    }
                }
            } else if (openBudgetsFromNotification && currentDest?.hasRoute<AppRoute.Budgets>() != true) {
                navController.navigateSafely(AppRoute.Budgets) {
                    launchSingleTop = true
                }
                onConsumedOpenBudgetsNotification()
            } else if (openBudgetsFromNotification) {
                onConsumedOpenBudgetsNotification()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp && currentTopLevelTab != null

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    MyMoneyNavRail(
                        currentTab = currentTopLevelTab,
                        onSelectTab = ::navigateTopLevel,
                        onAddClick = { navController.navigateSafely(AppRoute.AddTransaction()) }
                    )
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    contentWindowInsets = if (currentTopLevelTab != null) {
                        WindowInsets.statusBars
                    } else {
                        WindowInsets(0, 0, 0, 0)
                    },
                    bottomBar = {
                        if (!useNavRail && currentTopLevelTab != null) {
                            MyMoneyBottomBar(
                                currentTab = currentTopLevelTab,
                                onSelectTab = ::navigateTopLevel,
                                onAddClick = { navController.navigateSafely(AppRoute.AddTransaction()) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = AppRoute.Splash,
                            enterTransition = { IosMotion.pushEnter() },
                            exitTransition = { IosMotion.pushExit() },
                            popEnterTransition = { IosMotion.popEnter() },
                            popExitTransition = { IosMotion.popExit() }
                        ) {
                            composable<AppRoute.Splash>(
                                enterTransition = { fadeIn(tween(240)) },
                                exitTransition = { fadeOut(tween(280)) }
                            ) {
                                SplashScreen()
                            }

                            composable<AppRoute.Onboarding>(
                                enterTransition = { IosMotion.tabEnter() },
                                exitTransition = { IosMotion.tabExit() }
                            ) {
                                OnboardingScreen(
                                    preferences = prefs,
                                    onSelectLanguageLive = mainViewModel::setLanguage,
                                    onComplete = { lang, currency ->
                                        mainViewModel.completeOnboarding(lang, currency)
                                        navController.navigateSafely(AppRoute.Home) {
                                            popUpTo<AppRoute.Onboarding> { inclusive = true }
                                        }
                                    },
                                    onSkip = {
                                        mainViewModel.skipOnboarding()
                                        navController.navigateSafely(AppRoute.Home) {
                                            popUpTo<AppRoute.Onboarding> { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable<AppRoute.Home>(
                                enterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.popEnter()
                                },
                                exitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.pushExit()
                                },
                                popEnterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.popEnter()
                                },
                                popExitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.popExit()
                                }
                            ) {
                                HomeDashboardScreen(
                                    uiState = homeUiState,
                                    onPrevMonth = { homeViewModel.shiftMonth(-1) },
                                    onNextMonth = { homeViewModel.shiftMonth(1) },
                                    onQuickAddIncome = {
                                        navController.navigateSafely(
                                            AppRoute.AddTransaction(TransactionType.INCOME.name)
                                        )
                                    },
                                    onQuickAddExpense = {
                                        navController.navigateSafely(
                                            AppRoute.AddTransaction(TransactionType.EXPENSE.name)
                                        )
                                    },
                                    onSwitchDashboardCurrency = { currency ->
                                        mainViewModel.setPreferredCurrency(currency)
                                        homeViewModel.selectChartCurrency(currency)
                                    },
                                    onSelectChartCurrency = homeViewModel::selectChartCurrency,
                                    onSelectCategorySlice = homeViewModel::toggleSliceSelection,
                                    onTransactionClick = { txId ->
                                        if (txId > 0L) {
                                            navController.navigateSafely(AppRoute.EditTransaction(txId))
                                        }
                                    },
                                    onViewAllHistory = { navigateTopLevel(BottomNavTab.HISTORY) },
                                    onOpenBudgets = { navController.navigateSafely(AppRoute.Budgets) },
                                    onOpenRecurring = { navController.navigateSafely(AppRoute.Recurring) },
                                    onOpenSavingsGoals = { navController.navigateSafely(AppRoute.SavingsGoals) },
                                    onOpenConverter = { navController.navigateSafely(AppRoute.CurrencyConverter) },
                                    onOpenWallets = { navController.navigateSafely(AppRoute.Wallets) },
                                    onContributeSavingsGoal = homeViewModel::contributeToSavingsGoal
                                )
                            }

                            composable<AppRoute.History>(
                                enterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.pushEnter()
                                },
                                exitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.pushExit()
                                },
                                popEnterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.popEnter()
                                },
                                popExitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.popExit()
                                }
                            ) {
                                TransactionHistoryScreen(
                                    uiState = historyUiState,
                                    pendingRestorePreview = pendingRestorePreview,
                                    onSearchQueryChange = transactionViewModel::setSearchQuery,
                                    onTypeFilterChange = transactionViewModel::setTypeFilter,
                                    onCategoryFilterChange = transactionViewModel::setCategoryFilter,
                                    onDateFilterChange = transactionViewModel::setDateFilter,
                                    onClearFilters = transactionViewModel::clearFilters,
                                    onEditTransaction = { txId ->
                                        if (txId > 0L) {
                                            navController.navigateSafely(AppRoute.EditTransaction(txId))
                                        }
                                    },
                                    onDeleteTransaction = { txId ->
                                        transactionViewModel.deleteTransaction(txId) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.tx_deleted_msg)
                                                )
                                            }
                                        }
                                    },
                                    onExportJsonBackup = managementViewModel::exportJsonBackup,
                                    onExportCsvReport = managementViewModel::exportCsvReport,
                                    onInspectJsonRestore = managementViewModel::inspectBackupFile,
                                    onConfirmRestore = managementViewModel::confirmRestore,
                                    onDismissRestorePreview = managementViewModel::dismissRestorePreview,
                                    onBeforeExternalPicker = onBeforeExternalPicker
                                )
                            }

                            composable<AppRoute.AddTransaction>(
                                enterTransition = { IosMotion.sheetEnter() },
                                exitTransition = { IosMotion.sheetExit() },
                                popEnterTransition = { IosMotion.sheetEnter() },
                                popExitTransition = { IosMotion.sheetExit() }
                            ) { backStackEntry ->
                                val route = runCatching {
                                    backStackEntry.toRoute<AppRoute.AddTransaction>()
                                }.getOrNull()
                                val initialType = runCatching {
                                    TransactionType.valueOf(route?.initialType ?: TransactionType.EXPENSE.name)
                                }.getOrDefault(TransactionType.EXPENSE)
                                AddEditTransactionScreen(
                                    editingTransactionId = null,
                                    initialType = initialType,
                                    defaultCurrency = prefs.preferredCurrency,
                                    categories = categories,
                                    wallets = walletEntities,
                                    loadTransaction = transactionViewModel::getTransactionById,
                                    onSaveTransaction = { id, title, amountMinor, currency, type, catId, ts, note, walletId ->
                                        transactionViewModel.saveTransaction(
                                            id = id,
                                            title = title,
                                            amountMinor = amountMinor,
                                            currency = currency,
                                            type = type,
                                            categoryId = catId,
                                            timestampMillis = ts,
                                            note = note,
                                            walletId = walletId,
                                            onSaved = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(R.string.tx_saved_msg)
                                                    )
                                                }
                                                navController.popBackStack()
                                            }
                                        )
                                    },
                                    onDeleteTransaction = {},
                                    onCreateCustomCategory = { name, type, iconKey, colorHex ->
                                        managementViewModel.saveCategory(0L, name, type, iconKey, colorHex)
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    onBeforeExternalPicker = onBeforeExternalPicker
                                )
                            }

                            composable<AppRoute.EditTransaction> { backStackEntry ->
                                val route = runCatching {
                                    backStackEntry.toRoute<AppRoute.EditTransaction>()
                                }.getOrNull()
                                val editingId = route?.transactionId?.takeIf { it > 0L }
                                AddEditTransactionScreen(
                                    editingTransactionId = editingId,
                                    initialType = TransactionType.EXPENSE,
                                    defaultCurrency = prefs.preferredCurrency,
                                    categories = categories,
                                    wallets = walletEntities,
                                    loadTransaction = transactionViewModel::getTransactionById,
                                    onSaveTransaction = { id, title, amountMinor, currency, type, catId, ts, note, walletId ->
                                        transactionViewModel.saveTransaction(
                                            id = id,
                                            title = title,
                                            amountMinor = amountMinor,
                                            currency = currency,
                                            type = type,
                                            categoryId = catId,
                                            timestampMillis = ts,
                                            note = note,
                                            walletId = walletId,
                                            onSaved = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(R.string.tx_saved_msg)
                                                    )
                                                }
                                                navController.popBackStack()
                                            }
                                        )
                                    },
                                    onDeleteTransaction = { txId ->
                                        transactionViewModel.deleteTransaction(txId) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.tx_deleted_msg)
                                                )
                                            }
                                            navController.popBackStack()
                                        }
                                    },
                                    onCreateCustomCategory = { name, type, iconKey, colorHex ->
                                        managementViewModel.saveCategory(0L, name, type, iconKey, colorHex)
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                    onBeforeExternalPicker = onBeforeExternalPicker
                                )
                            }

                            composable<AppRoute.Statistics>(
                                enterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.pushEnter()
                                },
                                exitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.pushExit()
                                },
                                popEnterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.popEnter()
                                },
                                popExitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.popExit()
                                }
                            ) {
                                StatisticsScreen(
                                    uiState = statsUiState,
                                    onPrevMonth = { statisticsViewModel.shiftMonth(-1) },
                                    onNextMonth = { statisticsViewModel.shiftMonth(1) },
                                    onSelectCurrency = statisticsViewModel::selectCurrency
                                )
                            }

                            composable<AppRoute.Budgets> {
                                BudgetManagementScreen(
                                    uiState = budgetUiState,
                                    onPrevMonth = { budgetViewModel.shiftMonth(-1) },
                                    onNextMonth = { budgetViewModel.shiftMonth(1) },
                                    onSaveBudget = budgetViewModel::saveBudget,
                                    onDeleteBudget = budgetViewModel::deleteBudget,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.Categories> {
                                CategoriesScreen(
                                    categories = categories,
                                    onSaveCategory = managementViewModel::saveCategory,
                                    onDeleteCategory = managementViewModel::deleteCustomCategory,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.Recurring> {
                                RecurringTransactionsScreen(
                                    rules = recurringRules,
                                    categories = categories,
                                    defaultCurrency = prefs.preferredCurrency,
                                    onSaveRule = { id, title, amountMinor, currency, type, catId, freq, intervalDays, nextDue, note, endDateMillis ->
                                        managementViewModel.saveRecurringRule(
                                            id = id,
                                            title = title,
                                            amountMinor = amountMinor,
                                            currency = currency,
                                            type = type,
                                            categoryId = catId,
                                            frequency = freq,
                                            intervalDays = intervalDays,
                                            nextDueDateMillis = nextDue,
                                            note = note,
                                            endDateMillis = endDateMillis
                                        )
                                    },
                                    onTogglePaused = managementViewModel::toggleRecurringPaused,
                                    onDeleteRule = managementViewModel::deleteRecurringRule,
                                    onProcessDueNow = managementViewModel::processDueRecurringNow,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.SavingsGoals> {
                                SavingsGoalsScreen(
                                    uiState = savingsGoalsUiState,
                                    onSaveGoal = savingsGoalsViewModel::saveGoal,
                                    onContributeGoal = savingsGoalsViewModel::contributeToGoal,
                                    onDeleteGoal = savingsGoalsViewModel::deleteGoal,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.CurrencyConverter> {
                                CurrencyConverterScreen(
                                    uiState = converterUiState,
                                    onAmountChange = currencyConverterViewModel::onAmountChange,
                                    onQuickAmountSelected = currencyConverterViewModel::onQuickAmountSelected,
                                    onSelectFromCurrency = currencyConverterViewModel::onSelectFromCurrency,
                                    onSwapCurrencies = currencyConverterViewModel::onSwapCurrencies,
                                    onRefreshRate = currencyConverterViewModel::refreshLiveRate,
                                    onManualRateInputChange = currencyConverterViewModel::onManualRateInputChange,
                                    onApplyManualRate = currencyConverterViewModel::applyManualRate,
                                    onToggleAutoSync = currencyConverterViewModel::setAutoSyncEnabled,
                                    onSelectSymbolStyle = currencyConverterViewModel::setSymbolStyle,
                                    onSelectSymbolPosition = currencyConverterViewModel::setSymbolPosition,
                                    onSelectKhrRoundingRule = currencyConverterViewModel::setKhrRoundingRule,
                                    onSelectUsdDecimals = currencyConverterViewModel::setUsdDecimalPlaces,
                                    onToggleGrouping = currencyConverterViewModel::setGroupingEnabled,
                                    onToggleKhmerDigits = currencyConverterViewModel::setUseKhmerDigits,
                                    onTogglePlusSign = currencyConverterViewModel::setShowPlusSign,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onClearError = currencyConverterViewModel::clearError,
                                    onConsumeRefreshSuccess = currencyConverterViewModel::consumeRefreshSuccess,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.Wallets> {
                                WalletsScreen(
                                    uiState = walletsUiState,
                                    onSaveWallet = walletsViewModel::saveWallet,
                                    onDeleteWallet = walletsViewModel::deleteWallet,
                                    onCreateTransfer = { fromId, toId, srcMinor, dstMinor, rateUsed, note, onSuccess ->
                                        walletsViewModel.createTransfer(
                                            fromWalletId = fromId,
                                            toWalletId = toId,
                                            sourceAmountMinor = srcMinor,
                                            targetAmountMinor = dstMinor,
                                            exchangeRateUsed = rateUsed,
                                            note = note,
                                            onSuccess = onSuccess
                                        )
                                    },
                                    onDeleteTransfer = walletsViewModel::deleteTransfer,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable<AppRoute.Settings>(
                                enterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.pushEnter()
                                },
                                exitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.pushExit()
                                },
                                popEnterTransition = {
                                    if (isTopLevelDestination(initialState.destination)) IosMotion.tabEnter()
                                    else IosMotion.popEnter()
                                },
                                popExitTransition = {
                                    if (isTopLevelDestination(targetState.destination)) IosMotion.tabExit()
                                    else IosMotion.popExit()
                                }
                            ) {
                                SettingsScreen(
                                    preferences = prefs,
                                    isBusy = isBusy,
                                    pendingRestorePreview = pendingRestorePreview,
                                    onSelectTheme = mainViewModel::setThemeMode,
                                    onSelectLanguage = mainViewModel::setLanguage,
                                    onSelectCurrency = mainViewModel::setPreferredCurrency,
                                    onSaveExchangeRate = mainViewModel::setExchangeRate,
                                    onToggleCombineCurrencies = mainViewModel::setCombineCurrencies,
                                    onToggleBudgetNotifications = mainViewModel::setBudgetNotificationsEnabled,
                                    onOpenCategories = { navController.navigateSafely(AppRoute.Categories) },
                                    onOpenRecurring = { navController.navigateSafely(AppRoute.Recurring) },
                                    onOpenBudgets = { navController.navigateSafely(AppRoute.Budgets) },
                                    onOpenSavingsGoals = { navController.navigateSafely(AppRoute.SavingsGoals) },
                                    onOpenConverter = { navController.navigateSafely(AppRoute.CurrencyConverter) },
                                    onOpenWallets = { navController.navigateSafely(AppRoute.Wallets) },
                                    onExportJsonBackup = managementViewModel::exportJsonBackup,
                                    onInspectJsonRestore = managementViewModel::inspectBackupFile,
                                    onExportCsvReport = managementViewModel::exportCsvReport,
                                    onConfirmRestore = managementViewModel::confirmRestore,
                                    onDismissRestorePreview = managementViewModel::dismissRestorePreview,
                                    onReplayOnboarding = {
                                        mainViewModel.replayOnboarding()
                                        navController.navigateSafely(AppRoute.Onboarding) {
                                            popUpTo<AppRoute.Home> { inclusive = true }
                                        }
                                    },
                                    onToggleBiometricLock = mainViewModel::setBiometricLockEnabled,
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    },
                                    onBeforeExternalPicker = onBeforeExternalPicker
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = shouldShowBiometricLock,
            enter = fadeIn(tween(240, easing = IosMotion.EaseOut)) +
                scaleIn(initialScale = 1.03f, animationSpec = tween(260, easing = IosMotion.EaseOut)),
            exit = fadeOut(tween(220, easing = IosMotion.EaseOut)) +
                scaleOut(targetScale = 1.03f, animationSpec = tween(220, easing = IosMotion.EaseOut))
        ) {
            BiometricLockScreen(
                errorMessage = biometricAuthError,
                onUnlockClick = {
                    biometricAuthError = null
                    onRequestBiometricUnlock(
                        { mainViewModel.markBiometricUnlocked() },
                        { err ->
                            biometricAuthError = err?.takeIf { it.isNotBlank() }
                                ?: context.getString(R.string.biometric_auth_failed)
                        }
                    )
                }
            )
        }
    }
}

private fun NavHostController.navigateSafely(
    route: AppRoute?,
    builder: NavOptionsBuilder.() -> Unit = {}
) {
    if (route == null) return
    val currentGraph = runCatching { graph }.getOrNull() ?: return
    when (route) {
        is AppRoute.AddTransaction -> {
            val safeType = runCatching {
                TransactionType.valueOf(route.initialType.trim())
            }.getOrDefault(TransactionType.EXPENSE).name
            navigate(AppRoute.AddTransaction(safeType), builder)
        }
        is AppRoute.EditTransaction -> {
            if (route.transactionId <= 0L) return
            navigate(route, builder)
        }
        AppRoute.Statistics -> {
            if (currentGraph.hasRoute<AppRoute.Statistics>() || runCatching { findDestination<AppRoute.Statistics>() }.getOrNull() != null) {
                navigate(AppRoute.Statistics, builder)
            }
        }
        AppRoute.Settings -> {
            if (currentGraph.hasRoute<AppRoute.Settings>() || runCatching { findDestination<AppRoute.Settings>() }.getOrNull() != null) {
                navigate(AppRoute.Settings, builder)
            }
        }
        AppRoute.History -> navigate(AppRoute.History, builder)
        AppRoute.Home -> navigate(AppRoute.Home, builder)
        AppRoute.Budgets -> navigate(AppRoute.Budgets, builder)
        AppRoute.Categories -> navigate(AppRoute.Categories, builder)
        AppRoute.Recurring -> navigate(AppRoute.Recurring, builder)
        AppRoute.SavingsGoals -> navigate(AppRoute.SavingsGoals, builder)
        AppRoute.CurrencyConverter -> navigate(AppRoute.CurrencyConverter, builder)
        AppRoute.Wallets -> navigate(AppRoute.Wallets, builder)
        AppRoute.Onboarding -> navigate(AppRoute.Onboarding, builder)
        AppRoute.Splash -> navigate(AppRoute.Splash, builder)
    }
}

private inline fun <reified T : AppRoute> NavHostController.findDestination(): NavDestination? {
    return graph.find { it.hasRoute<T>() }
}

private fun isTopLevelDestination(destination: NavDestination?): Boolean {
    return destination?.hasRoute<AppRoute.Home>() == true ||
        destination?.hasRoute<AppRoute.History>() == true ||
        destination?.hasRoute<AppRoute.Statistics>() == true ||
        destination?.hasRoute<AppRoute.Settings>() == true
}
