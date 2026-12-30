package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.components.LocalReducedMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.restorePreview
import com.example.data.inCurrency
import com.example.data.unassignedEntries
import com.example.data.AddMode
import com.example.data.BackupManager
import com.example.data.BillReminderWorker
import com.example.data.BillsTab
import com.example.data.GroupItemEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.MainTab
import com.example.data.PaymentReminderHelper
import com.example.data.ReminderSummary
import com.example.data.UserPreferencesRepository
import com.example.data.buildReminderSummary
import com.example.ui.components.FloatingBottomNav
import com.example.ui.components.PaperPlaneOverlay
import com.example.ui.components.UndoToastBanner
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.PinSetupMode
import com.example.ui.screens.PinSetupOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpendingScreen
import com.example.ui.screens.VerifyEmailScreen
import com.example.ui.screens.isBiometricAvailable
import com.example.ui.sheets.AddEntrySheet
import com.example.ui.sheets.AvatarPickerSheet
import com.example.ui.sheets.CategoriesOverviewSheet
import com.example.ui.sheets.CloudSocialSheet
import com.example.ui.sheets.CsvExportFilterSheet
import com.example.ui.sheets.ReminderCardSheet
import com.example.ui.sheets.EditNameDialog
import com.example.ui.sheets.GroupAddTxSheet
import com.example.ui.sheets.GroupDetailSheet
import com.example.ui.sheets.GroupItemDetailSheet
import com.example.ui.sheets.ImportBackupConfirmDialog
import com.example.ui.sheets.MonthStartDialog
import com.example.ui.sheets.NewEmiLoanSheet
import com.example.ui.sheets.NewGroupSheet
import com.example.ui.sheets.NewPersonSheet
import com.example.ui.sheets.NewSubscriptionSheet
import com.example.ui.sheets.NotificationAction
import com.example.ui.sheets.NotificationsSheet
import com.example.ui.sheets.PersonAvatarPickerSheet
import com.example.ui.sheets.PersonDetailSheet
import com.example.ui.sheets.QrScannerSheet
import com.example.ui.sheets.SmsImportSheet
import com.example.ui.sheets.KhatabookImportSheet
import com.example.ui.sheets.RecordReturnSheet
import com.example.ui.sheets.UpiIdSheet
import com.example.ui.sheets.countActiveNotifications
import com.example.ui.theme.HisabKitabTheme
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabViewModel

private tailrec fun android.content.Context.findActivity(): android.app.Activity? =
    this as? android.app.Activity
        ?: (this as? android.content.ContextWrapper)?.baseContext?.findActivity()

class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_QUICK_ADD = "com.example.EXTRA_QUICK_ADD"
        const val QUICK_ADD_EXPENSE = "expense"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { UserPreferencesRepository(applicationContext) }
            val account by prefs.accountFlow.collectAsStateWithLifecycle(initialValue = null)
            val selected = account ?: return@setContent
            androidx.compose.runtime.key(selected) {
                val owner = remember {
                    object : androidx.lifecycle.ViewModelStoreOwner {
                        override val viewModelStore = androidx.lifecycle.ViewModelStore()
                    }
                }
                androidx.compose.runtime.DisposableEffect(owner) {
                    onDispose { owner.viewModelStore.clear() }
                }
                val vm: HisabViewModel = viewModel(viewModelStoreOwner = owner, factory = viewModelFactory {
                    initializer {
                        val db = HisabDatabase.getInstance(applicationContext, selected)
                        val sync = if (selected.isEmpty()) null else com.example.data.LedgerSync(
                            db, HisabDatabase.getInstance(applicationContext), prefs, selected)
                        HisabViewModel(HisabRepository(db.dao(), prefs, db, sync))
                    }
                })
                val state by vm.uiState.collectAsStateWithLifecycle()
                HisabKitabTheme(
                    themeMode = state.prefs.themeMode,
                    appLanguage = state.prefs.appLanguage,
                    appCurrency = state.prefs.currency,
                    reducedMotion = state.prefs.reducedMotion
                ) {
                    HisabKitabApp(vm = vm, account = selected)
                }
            }
        }
    }
}

@Composable
fun HisabKitabApp(vm: HisabViewModel, account: String) {
    val fullState by vm.uiState.collectAsStateWithLifecycle()
    val state = remember(fullState) { fullState.inCurrency(fullState.prefs.currency.code) }
    val unresolved = remember(fullState) { fullState.unassignedEntries() }
    var reviewCurrency by remember { mutableStateOf(false) }
    val toast by vm.toast.collectAsStateWithLifecycle()
    val plane by vm.planeEvent.collectAsStateWithLifecycle()
    val authError by vm.authError.collectAsStateWithLifecycle()
    val authInfoMessage by vm.authInfoMessage.collectAsStateWithLifecycle()
    val prefilledAuthEmail by vm.prefilledAuthEmail.collectAsStateWithLifecycle()
    val authLoading by vm.authLoading.collectAsStateWithLifecycle()
    val pendingVerification by vm.pendingVerification.collectAsStateWithLifecycle()
    val verifyLoading by vm.verifyLoading.collectAsStateWithLifecycle()
    val resendLoading by vm.resendLoading.collectAsStateWithLifecycle()
    val verifyError by vm.verifyError.collectAsStateWithLifecycle()
    val verifyInfo by vm.verifyInfo.collectAsStateWithLifecycle()
    val resendCooldownEndsAtMs by vm.resendCooldownEndsAtMs.collectAsStateWithLifecycle()
    val pendingImportBackup by vm.pendingImportBackup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = HisabTheme.colors

    var chooseBackupProtection by remember { mutableStateOf(false) }
    var exportKey by remember { mutableStateOf<String?>(null) }
    var exportPrepared by remember { mutableStateOf(false) }
    val lockedBackup by vm.lockedBackup.collectAsStateWithLifecycle()
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && exportPrepared) vm.exportBackupToUri(context.contentResolver, uri, exportKey)
        exportKey = null
        exportPrepared = false
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.previewBackupFromUri(context.contentResolver, uri)
        }
    }

    // Navigation & Modal states
    var showSettings by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showAuthScreen by rememberSaveable { mutableStateOf(false) }
    // Email-only non-secret state so rotation keeps the verification screen & cooldown intact (never saves codes or passwords).
    var savedVerifyEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var savedVerifyNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var savedVerifyNoticeIsError by rememberSaveable { mutableStateOf(false) }
    var savedCooldownEndsAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var savedAuthEmail by rememberSaveable { mutableStateOf("") }
    var savedAuthInfo by rememberSaveable { mutableStateOf<String?>(null) }
    var forceSignInSignal by rememberSaveable { mutableIntStateOf(0) }
    var pendingEnableBillReminders by remember { mutableStateOf(false) }
    var showAddEntry by remember { mutableStateOf(false) }
    var addEntryMode by remember { mutableStateOf(AddMode.EXPENSE) }
    var showSmsImport by remember { mutableStateOf(false) }
    var smsCandidates by remember { mutableStateOf<List<com.example.data.UpiSmsCandidate>>(emptyList()) }
    var showSmsRestrictedGuide by remember { mutableStateOf(false) }
    var smsEnableRequested by remember { mutableStateOf(false) }
    fun isSmsGranted(): Boolean = androidx.core.content.ContextCompat.checkSelfPermission(
        context, Manifest.permission.READ_SMS
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    var smsGranted by remember { mutableStateOf(isSmsGranted()) }

    val runSmsScan: () -> Unit = {
        vm.scanUpiSms(context) { found ->
            smsCandidates = found
            if (found.isNotEmpty()) {
                showSmsImport = true
            } else {
                vm.showToast(context.getString(R.string.sms_import_empty))
            }
        }
    }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        smsGranted = isSmsGranted()
        if (granted) {
            smsEnableRequested = false
            showSmsRestrictedGuide = false
            vm.setUpiSmsImportEnabled(true)
            vm.showToast(context.getString(R.string.settings_upi_sms_enabled))
            runSmsScan()
        } else {
            // On Android 15+ sideloaded APKs, READ_SMS is a restricted permission:
            // the system may deny without a dialog and ignore later requests until
            // "Allow restricted settings" is enabled in App info.
            showSmsRestrictedGuide = true
        }
    }
    val openAppInfoSettings: () -> Unit = {
        showSmsRestrictedGuide = false
        runCatching {
            context.startActivity(
                android.content.Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:${context.packageName}")
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    LaunchedEffect(Unit) {
        val host = context.findActivity()
        if (host?.intent?.getStringExtra(MainActivity.EXTRA_QUICK_ADD) == MainActivity.QUICK_ADD_EXPENSE) {
            addEntryMode = AddMode.EXPENSE
            showAddEntry = true
            host.intent.removeExtra(MainActivity.EXTRA_QUICK_ADD)
        }
    }
    var addEntryPresetPersonId by remember { mutableStateOf<String?>(null) }
    var editingDebt by remember { mutableStateOf<com.example.data.DebtEntity?>(null) }

    LaunchedEffect(Unit) {
        val emailToRestore = savedVerifyEmail
        if (showAuthScreen && !emailToRestore.isNullOrBlank() && pendingVerification == null) {
            vm.openVerifyEmail(
                email = emailToRestore,
                notice = savedVerifyNotice,
                isError = savedVerifyNoticeIsError,
                cooldownEndsAtMs = savedCooldownEndsAtMs
            )
        }
    }
    LaunchedEffect(pendingVerification) {
        pendingVerification?.let {
            savedVerifyEmail = it.email
        }
    }
    LaunchedEffect(verifyInfo, verifyError) {
        if (pendingVerification != null) {
            when {
                !verifyError.isNullOrBlank() -> {
                    savedVerifyNotice = verifyError
                    savedVerifyNoticeIsError = true
                }
                !verifyInfo.isNullOrBlank() -> {
                    savedVerifyNotice = verifyInfo
                    savedVerifyNoticeIsError = false
                }
            }
        }
    }
    LaunchedEffect(resendCooldownEndsAtMs) {
        if (resendCooldownEndsAtMs > 0L) {
            savedCooldownEndsAtMs = resendCooldownEndsAtMs
        }
    }

    var activePersonId by remember { mutableStateOf<String?>(null) }
    var activeGroupId by remember { mutableStateOf<String?>(null) }
    var showNewGroup by remember { mutableStateOf(false) }
    var showGroupAddTx by remember { mutableStateOf(false) }
    var activeGroupItem by remember { mutableStateOf<GroupItemEntity?>(null) }

    val cloudSocialState by vm.cloudSocial.collectAsStateWithLifecycle()
    val notificationCount = remember(state.subscriptions, state.loans, state.debts, cloudSocialState) {
        countActiveNotifications(state, cloudSocialState)
    }

    var showNewPerson by remember { mutableStateOf(false) }
    var newPersonInitVerified by remember { mutableStateOf(false) }
    var newPersonInitPublicId by remember { mutableStateOf("") }
    var choosePersonMode by remember { mutableStateOf(false) }
    var showPeopleQrScanner by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showRecordReturn by remember { mutableStateOf(false) }
    var showNewSub by remember { mutableStateOf(false) }
    var showNewEmi by remember { mutableStateOf(false) }
    var showUpiSheet by remember { mutableStateOf(false) }
    var upiSheetSubtitle by remember { mutableStateOf("Add your UPI ID so friends can pay you back easily.") }
    var showCategories by remember { mutableStateOf(false) }
    var showEditName by remember { mutableStateOf(false) }
    var showEditUserAvatar by remember { mutableStateOf(false) }
    var showPersonAvatarPicker by remember { mutableStateOf(false) }
    var showMonthStart by remember { mutableStateOf(false) }
    var showExportCsv by remember { mutableStateOf(false) }
    var showKhatabookImport by remember { mutableStateOf(false) }
    var showCloudSocial by remember { mutableStateOf(false) }
    var pinSetupMode by remember { mutableStateOf<PinSetupMode?>(null) }
    var activeReminderCard by remember { mutableStateOf<ReminderSummary?>(null) }
    var pendingNotificationReminder by remember { mutableStateOf<ReminderSummary?>(null) }
    var isUnlocked by remember { mutableStateOf(false) }
    var lastBackgroundedAt by remember { mutableStateOf(0L) }

    val activity = com.example.ui.theme.LocalHostActivity.current
    val biometricSupported = remember(activity) { isBiometricAvailable(activity) }

    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, state.prefs.appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastBackgroundedAt = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_START -> {
                    if (state.prefs.appLockEnabled && lastBackgroundedAt > 0L &&
                        System.currentTimeMillis() - lastBackgroundedAt > 3_000L
                    ) {
                        isUnlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Re-check READ_SMS when returning from Android settings after enabling restricted settings.
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = isSmsGranted()
                smsGranted = nowGranted
                if (nowGranted && smsEnableRequested) {
                    smsEnableRequested = false
                    showSmsRestrictedGuide = false
                    vm.setUpiSmsImportEnabled(true)
                    vm.showToast(context.getString(R.string.settings_upi_sms_enabled))
                    runSmsScan()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.compose.runtime.LaunchedEffect(state.isReady, state.prefs.autoBillReminders) {
        if (state.isReady) {
            BillReminderWorker.sync(context, state.prefs.autoBillReminders)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingEnableBillReminders) {
            pendingEnableBillReminders = false
            if (granted) {
                vm.setAutoBillReminders(true)
            } else {
                vm.setAutoBillReminders(false)
                vm.showToast("Allow notifications to enable automatic bill reminders")
            }
            return@rememberLauncherForActivityResult
        }
        val pending = pendingNotificationReminder
        pendingNotificationReminder = null
        if (granted && pending != null) {
            val sent = PaymentReminderHelper.sendAppUserNotification(context, pending)
            vm.showToast(
                if (sent) "Reminder notification sent for ${pending.person.name}"
                else "Unable to send notification"
            )
        } else if (!granted && pending != null) {
            vm.showToast("Allow notifications to send reminders")
        }
    }

    if (!state.isReady) {
        com.example.ui.components.AppLoadingSkeleton()
        return
    }

    // Ask for notification permission exactly once, during first-launch onboarding.
    androidx.compose.runtime.LaunchedEffect(
        state.prefs.onboardingCompleted,
        state.prefs.notificationPermissionAsked
    ) {
        if (!state.prefs.onboardingCompleted &&
            !state.prefs.notificationPermissionAsked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PaymentReminderHelper.hasNotificationPermission(context)
        ) {
            vm.markNotificationPermissionAsked()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

        if (state.isReady && state.prefs.appLockEnabled && !isUnlocked && state.prefs.appLockPinHash.isNotBlank()) {
            AppLockScreen(
                pinHash = state.prefs.appLockPinHash,
                pinSalt = state.prefs.appLockPinSalt,
                biometricEnabled = state.prefs.appLockBiometric,
                onUnlocked = { isUnlocked = true }
            )
            return
        }

    var manualCheck by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var release by remember { mutableStateOf<com.example.data.ReleaseUpdates.Release?>(null) }
    androidx.compose.runtime.LaunchedEffect(manualCheck) {
        val manual = manualCheck > 0
        try {
            if (manual) vm.showToast("Checking for updates…")
            val result = com.example.data.ReleaseUpdates.check(context, manual)
            release = result
            if (manual && result == null) vm.showToast("You are up to date")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            if (manual) vm.showToast("Could not check for updates")
        } catch (e: IllegalStateException) {
            if (manual) vm.showToast("Release service unavailable")
        } catch (e: org.json.JSONException) {
            if (manual) vm.showToast("Could not read release information")
        } catch (e: Exception) {
            if (manual) vm.showToast("Could not check for updates")
        }
    }
    val editorOpen = showAddEntry || showRecordReturn || showNewSub || showNewEmi || showGroupAddTx ||
        showNewGroup || showNewPerson || showCloudSocial || activeGroupId != null || activePersonId != null ||
        showAuthScreen || showProfile || pinSetupMode != null || chooseBackupProtection || reviewCurrency ||
        pendingImportBackup != null || lockedBackup != null || showPeopleQrScanner
    // Show the update popup on any tab (and over Settings after a manual check),
    // not only on HOME — otherwise an update found at startup or from Settings
    // while another tab is active silently never appears. Still keep it behind
    // editors and first-launch onboarding; the found release stays in state and
    // the popup appears once those close.
    if (!editorOpen && state.prefs.onboardingCompleted) release?.let { update ->
        com.example.ui.components.AppConfirmDialog(
            title = "HisabKitab ${update.tag} is available",
            message = "Download the signed APK from GitHub to update this installation.",
            confirmText = "Download update",
            dismissText = "Later",
            onConfirm = {
                release = null
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(update.download)
                        )
                    )
                }.onFailure { vm.showToast("No download handler available") }
            },
            onDismiss = { release = null }
        )
    }
    if (chooseBackupProtection) com.example.ui.components.BackupPasswordDialog(true, { chooseBackupProtection = false }) { key ->
        chooseBackupProtection = false
        exportKey = key
        exportPrepared = true
        exportBackupLauncher.launch(BackupManager.suggestedFileName())
    }
    if (lockedBackup != null) com.example.ui.components.BackupPasswordDialog(false, vm::dismissLockedBackup) { key ->
        if (key != null) vm.unlockBackup(key)
    }
    if (reviewCurrency) com.example.ui.components.CurrencyReview(unresolved, state.prefs.currency,
        { reviewCurrency = false }, vm::assignCurrency)

    val activePerson = state.people.find { it.id == activePersonId }
    val activeGroup = state.groups.find { it.id == activeGroupId }

    CompositionLocalProvider(LocalReducedMotion provides state.prefs.reducedMotion) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Main 4-tab content area with directional spring transitions
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            AnimatedContent(
                targetState = state.activeTab,
                transitionSpec = {
                    if (state.prefs.reducedMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                    } else {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enterSlide = slideInHorizontally(
                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                        ) { fullW -> if (forward) fullW / 5 else -fullW / 5 }
                        val exitSlide = slideOutHorizontally(
                            animationSpec = tween(220)
                        ) { fullW -> if (forward) -fullW / 7 else fullW / 7 }
                        (enterSlide + fadeIn(tween(240))) togetherWith (exitSlide + fadeOut(tween(160)))
                    }
                },
                label = "main_tab_transition"
            ) { tab ->
                when (tab) {
                    MainTab.HOME -> HomeScreen(
                        fullState = fullState, onCurrency = vm::setCurrency, onReviewShared = { showCloudSocial = true },
                        reviewCount = cloudSocialState.sharedDebts.count { it.status == "disputed" || (it.status == "pending" && !it.createdByMe) } +
                            cloudSocialState.sharedSettlements.count { it.status == "disputed" || (it.status == "pending" && !it.createdByMe) },
                        unresolvedCount = unresolved.size, onReviewCurrency = { reviewCurrency = true },
                        state = state,
                        onTogglePrivacy = vm::toggleHideAmounts,
                        onOpenSettings = { showSettings = true },
                        onPrevMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) },
                        onOpenGroups = { vm.selectTab(MainTab.PEOPLE) },
                        onOpenPerson = { activePersonId = it },
                        onOpenBills = { billsTab ->
                            vm.selectBillsTab(billsTab)
                            vm.selectTab(MainTab.BILLS)
                        },
                        onOpenProfile = { showProfile = true },
                        notificationCount = notificationCount,
                        onOpenNotifications = {
                            if (state.prefs.signedInEmail.isNotBlank()) vm.refreshCloudSocial()
                            showNotifications = true
                        }
                    )

                    MainTab.BILLS -> BillsScreen(
                        state = state,
                        onSelectBillsTab = vm::selectBillsTab,
                        onAddClick = {
                            if (state.billsTab == BillsTab.SUBS) showNewSub = true else showNewEmi = true
                        },
                        onMarkSubPaid = vm::markSubscriptionPaid,
                        onExtraPrincipal = vm::payExtraPrincipal,
                        onSkipSub = vm::skipRenewal, onReverseSub = vm::reverseRenewal, onReverseEmi = vm::reverseEmi,
                        onToggleSubPaused = vm::toggleSubscriptionPaused,
                        onUpdateSub = vm::updateSubscription,
                        onDeleteSub = vm::deleteSubscription,
                        onMarkEmiPaid = vm::markEmiPaid,
                        onUpdateLoan = vm::updateLoan,
                        onDeleteLoan = vm::deleteLoan
                    )

                    MainTab.PEOPLE -> {
                        val cloudUnread = cloudSocialState.inboxItems.count { it.state == "new" } +
                            cloudSocialState.connections.count { it.status == "pending" && it.direction == "incoming" }
                        PeopleScreen(
                            state = state,
                            onSelectFilter = vm::selectPeopleFilter,
                            onNewPerson = { choosePersonMode = true },
                            onNewGroup = { showNewGroup = true },
                            onOpenPerson = { activePersonId = it },
                            onOpenGroup = { activeGroupId = it },
                            cloudUnreadCount = cloudUnread,
                            onOpenCloudSocial = if (state.prefs.signedInEmail.isNotBlank()) {
                                {
                                    vm.refreshCloudSocial()
                                    showCloudSocial = true
                                }
                            } else null,
                            onScanToAdd = { showPeopleQrScanner = true }
                        )
                    }

                    MainTab.SPENDING -> SpendingScreen(
                        state = state,
                        onPrevMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) },
                        onUpdateExpense = vm::updateExpense,
                        onDeleteExpense = vm::deleteExpense
                    )
                }
            }
        }

        // Locked floating 5-slot bottom nav bar
        FloatingBottomNav(
            activeTab = state.activeTab,
            onSelectTab = vm::selectTab,
            onAddClick = {
                addEntryMode = AddMode.EXPENSE
                addEntryPresetPersonId = null
                showAddEntry = true
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Full-screen Settings overlay
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            val syncStatus by vm.syncStatus.collectAsStateWithLifecycle()
            val conflict by vm.syncConflict.collectAsStateWithLifecycle()
            SettingsScreen(
                onCheckUpdates = { manualCheck++ },
                unresolvedCount = unresolved.size,
                onReviewCurrency = { reviewCurrency = true },
                syncStatus = syncStatus,
                conflict = conflict,
                onSync = { vm.syncLedger() },
                onResolve = { vm.syncLedger(conflict, it) },
                onImportGuest = vm::importGuestLedger, guestCounts = vm::guestCounts,
                state = state,
                onBack = { showSettings = false },
                onEditName = { showEditName = true },
                onEditAvatar = { showEditUserAvatar = true },
                onOpenRecurring = {
                    showSettings = false
                    vm.selectBillsTab(BillsTab.SUBS)
                    vm.selectTab(MainTab.BILLS)
                },
                onOpenCategories = { showCategories = true },
                onExportCsv = {
                    showExportCsv = true
                },
                onExportBackup = {
                    chooseBackupProtection = true
                },
                onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onImportKhatabook = {
                    showKhatabookImport = true
                },
                onSelectMonthStart = { showMonthStart = true },
                onSelectTheme = vm::setThemeMode,
                onOpenUpiId = {
                    upiSheetSubtitle = "Add your UPI ID so friends in your groups can pay you back."
                    showUpiSheet = true
                },
                onToggleHideAmounts = vm::setHideAmounts,
                onToggleReducedMotion = vm::setReducedMotion,
                onSelectLanguage = vm::setAppLanguage,
                onSelectCurrency = vm::setCurrency,
                onToggleAppLock = { enable ->
                    pinSetupMode = if (enable) PinSetupMode.CREATE else PinSetupMode.DISABLE
                },
                onToggleBiometric = vm::setAppLockBiometric,
                onChangePin = { pinSetupMode = PinSetupMode.CHANGE },
                biometricAvailable = biometricSupported,
                onOpenAuth = {
                    vm.clearAuthError()
                    showAuthScreen = true
                },
                onSignOut = {
                    vm.signOut()
                },
                onOpenProfile = {
                    showProfile = true
                },
                onToggleUpiSmsImport = { enable ->
                    if (enable) {
                        smsEnableRequested = true
                        if (smsGranted) {
                            vm.setUpiSmsImportEnabled(true)
                        } else {
                            smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                        }
                    } else {
                        smsEnableRequested = false
                        showSmsRestrictedGuide = false
                        vm.setUpiSmsImportEnabled(false)
                    }
                },
                onScanUpiSms = {
                    if (smsGranted) {
                        runSmsScan()
                    } else {
                        smsEnableRequested = true
                        smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
                    }
                },
                onToggleAutoBillReminders = { enable ->
                    if (enable && !PaymentReminderHelper.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        pendingEnableBillReminders = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setAutoBillReminders(enable)
                    }
                }
            )
        }

        // Full-screen Profile overlay (accessible from Home and Settings)
        AnimatedVisibility(
            visible = showProfile,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            ProfileScreen(
                ledger = state,
                prefs = state.prefs,
                onBack = { showProfile = false },
                onEditName = { showEditName = true },
                onEditAvatar = { showEditUserAvatar = true },
                onOpenAuth = {
                    vm.clearAuthError()
                    showAuthScreen = true
                },
                onOpenCloudSocial = {
                    vm.refreshCloudSocial()
                    showCloudSocial = true
                },
                onCopied = vm::showToast
            )
        }

        // First-launch onboarding overlay (below AuthScreen and AvatarPickerSheet)
        AnimatedVisibility(
            visible = state.isReady && !state.prefs.onboardingCompleted,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            OnboardingScreen(
                state = state,
                onSelectTheme = vm::setThemeMode,
                onEditAvatar = { showEditUserAvatar = true },
                onFinish = { name -> vm.completeOnboarding(name) },
                onOpenAuth = { name ->
                    vm.completeOnboarding(name)
                    vm.clearAuthError()
                    showAuthScreen = true
                }
            )
        }

        // Full-screen Email & Password Auth / Email Verification overlay
        AnimatedVisibility(
            visible = showAuthScreen,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            val activeVerifyEmail = pendingVerification?.email ?: savedVerifyEmail
            val clearVerifyUiState = {
                savedVerifyEmail = null
                savedVerifyNotice = null
                savedVerifyNoticeIsError = false
                savedCooldownEndsAtMs = 0L
                vm.dismissVerifyEmail()
            }
            val moveToVerifiedSignIn: (String) -> Unit = { verifiedEmail ->
                savedVerifyEmail = null
                savedVerifyNotice = null
                savedVerifyNoticeIsError = false
                savedCooldownEndsAtMs = 0L
                savedAuthEmail = verifiedEmail
                savedAuthInfo = HisabViewModel.EMAIL_VERIFIED_MESSAGE
                forceSignInSignal++
            }
            if (!activeVerifyEmail.isNullOrBlank()) {
                VerifyEmailScreen(
                    email = activeVerifyEmail,
                    isVerifying = verifyLoading,
                    isResending = resendLoading,
                    resendCooldownEndsAtMs = maxOf(resendCooldownEndsAtMs, savedCooldownEndsAtMs),
                    infoMessage = verifyInfo ?: if (!savedVerifyNoticeIsError) savedVerifyNotice else null,
                    errorMessage = verifyError ?: if (savedVerifyNoticeIsError) savedVerifyNotice else null,
                    onClearMessages = {
                        savedVerifyNotice = null
                        vm.clearVerifyMessages()
                    },
                    onVerify = { code ->
                        vm.verifyEmailCode(code, activeVerifyEmail, onVerified = moveToVerifiedSignIn)
                    },
                    onResend = { clearCode ->
                        vm.resendVerificationCode(
                            email = activeVerifyEmail,
                            onClearCode = clearCode,
                            onAlreadyVerified = moveToVerifiedSignIn
                        )
                    },
                    onBack = {
                        savedAuthEmail = activeVerifyEmail
                        clearVerifyUiState()
                    }
                )
            } else {
                AuthScreen(
                    errorMessage = authError,
                    isLoading = authLoading,
                    prefilledEmail = prefilledAuthEmail ?: savedAuthEmail,
                    infoMessage = authInfoMessage ?: savedAuthInfo,
                    forceSignInSignal = forceSignInSignal,
                    onClearError = vm::clearAuthError,
                    onClearInfo = {
                        savedAuthInfo = null
                        vm.clearAuthInfo()
                    },
                    onSignIn = { email, password ->
                        savedAuthEmail = email.trim()
                        savedAuthInfo = null
                        vm.signInWithEmail(email, password) {
                            clearVerifyUiState()
                            savedAuthEmail = ""
                            savedAuthInfo = null
                            showAuthScreen = false
                        }
                    },
                    onCreateAccount = { name, email, password, confirmPassword ->
                        savedAuthEmail = email.trim()
                        savedAuthInfo = null
                        vm.createAccountWithEmail(name, email, password, confirmPassword) {
                            clearVerifyUiState()
                            savedAuthEmail = ""
                            savedAuthInfo = null
                            showAuthScreen = false
                        }
                    },
                    onClose = {
                        clearVerifyUiState()
                        savedAuthInfo = null
                        vm.clearAuthError()
                        vm.clearAuthInfo()
                        showAuthScreen = false
                    }
                )
            }
        }

        // Full-screen Person Detail Ledger
        AnimatedVisibility(
            visible = activePerson != null,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            activePerson?.let { person ->
                val connection = cloudSocialState.connections.firstOrNull {
                    it.status == "accepted" && it.publicId.isNotEmpty() &&
                        it.publicId.equals(person.publicId, ignoreCase = true)
                }
                val agreed = connection?.let { peer ->
                    cloudSocialState.sharedDebts.filter {
                        it.currencyCode == state.prefs.currency.code && it.status == "confirmed" &&
                            peer.userId in listOf(it.creditorUserId, it.debtorUserId)
                    }.sumOf { if (it.iAmCreditor) it.amountMinor else -it.amountMinor } +
                    cloudSocialState.sharedSettlements.filter {
                        it.currencyCode == state.prefs.currency.code && it.status == "confirmed" &&
                            peer.userId in listOf(it.payerUserId, it.receiverUserId)
                    }.sumOf { if (it.iAmPayer) it.amountMinor else -it.amountMinor }
                }
                val sharedRemoteIds = remember(cloudSocialState.sharedDebts, cloudSocialState.sharedSettlements) {
                    cloudSocialState.sharedDebts.map { it.id }.toSet() +
                        cloudSocialState.sharedSettlements.map { it.id }.toSet()
                }
                val sharedLocalIds = remember(account, state.debts, sharedRemoteIds) {
                    if (sharedRemoteIds.isEmpty()) emptySet()
                    else state.debts.filter {
                        it.sharedPaymentId in sharedRemoteIds ||
                            (account.isNotBlank() && com.example.data.sharedEntryId(account, it.id) in sharedRemoteIds)
                    }.map { it.id }.toSet()
                }
                PersonDetailSheet(
                    person = person,
                    connections = cloudSocialState.connections, agreedMinor = agreed,
                    linked = connection != null, onLink = { vm.linkContact(person, it) },
                    onShare = { entry -> connection?.let { vm.shareEntry(entry, it) } },
                    debts = state.debts,
                    sharedEntryIds = sharedLocalIds,
                    hideAmounts = state.prefs.hideAmounts,
                    onClose = { activePersonId = null },
                    onAvatarClick = { showPersonAvatarPicker = true },
                    onDeletePerson = {
                        vm.deletePerson(person.id)
                        activePersonId = null
                    },
                    onVerifyDebt = vm::verifyDebt,
                    onEditDebt = { debt ->
                        editingDebt = debt
                        addEntryPresetPersonId = debt.personId
                        showAddEntry = true
                    },
                    onDeleteDebt = vm::deleteDebt,
                    onGuardedEditMessage = {
                        vm.showToast(context.getString(R.string.person_entry_shared_guard))
                    },
                    onRecordReturn = { showRecordReturn = true },
                    onAddEntry = {
                        editingDebt = null
                        addEntryMode = AddMode.THEY_OWE
                        addEntryPresetPersonId = person.id
                        showAddEntry = true
                    },
                    onRemind = {
                        val summary = buildReminderSummary(
                            senderName = state.prefs.username,
                            senderUpiId = state.prefs.upiId,
                            person = person,
                            debts = state.debts
                        )
                        if (connection == null) activeReminderCard = summary else vm.remindContact(connection)
                    }
                )
            }
        }

        // Full-screen Group Detail
        AnimatedVisibility(
            visible = activeGroup != null,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            activeGroup?.let { group ->
                GroupDetailSheet(
                    people = state.people, onSaveMembers = vm::updateGroup,
                    group = group,
                    allItems = state.groupItems,
                    activeTab = state.groupDetailTab,
                    simplifyDebts = group.simplify,
                    suggestions = com.example.data.settlementSuggestions(account, group, state.groupItems, cloudSocialState.sharedDebts, state.debts, state.prefs.currency.code),
                    onSelectTab = vm::selectGroupDetailTab,
                    onToggleSimplify = { vm.updateGroup(group.copy(simplify = !group.simplify)) },
                    onClose = { activeGroupId = null },
                    onDeleteGroup = {
                        vm.deleteGroup(group.id)
                        activeGroupId = null
                    },
                    onAddExpenseClick = { showGroupAddTx = true },
                    onOpenItemDetail = { activeGroupItem = it },
                    onOpenUpiQr = { friendName, amt ->
                        upiSheetSubtitle = "Share your UPI ID so $friendName can pay you $amt."
                        showUpiSheet = true
                    },
                    onRecordSettlement = { member, signedAmt ->
                        vm.recordGroupSettlement(group.id, member, signedAmt)
                    },
                    onRemindCopied = { name ->
                        vm.showToast("Copied reminder for $name")
                    }
                )
            }
        }

        if (showSmsRestrictedGuide) {
            com.example.ui.components.AppConfirmDialog(
                title = stringResource(R.string.settings_upi_sms_restricted_title),
                message = stringResource(R.string.settings_upi_sms_restricted_body),
                confirmText = stringResource(R.string.settings_upi_sms_open_app_info),
                dismissText = stringResource(R.string.action_cancel),
                onConfirm = openAppInfoSettings,
                onDismiss = { showSmsRestrictedGuide = false },
                confirmTestTag = "sms_open_app_info"
            )
        }

        // Opt-in UPI SMS review — nothing is saved until the user taps Import
        if (showSmsImport) {
            SmsImportSheet(
                candidates = smsCandidates,
                onClose = { showSmsImport = false },
                onImport = { chosen, kinds ->
                    vm.importUpiSms(chosen, kinds)
                    showSmsImport = false
                }
            )
        }

        // Full-screen Group Add Expense / Loan
        AnimatedVisibility(
            visible = showGroupAddTx && activeGroup != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            activeGroup?.let { group ->
                GroupAddTxSheet(
                    group = group,
                    onClose = { showGroupAddTx = false },
                    onSave = { mode, title, category, amount, paidBy, splitWith, shares ->
                        vm.addGroupItem(group.id, mode, title, category, amount, paidBy, splitWith, shares)
                    }
                )
            }
        }

        // Full-screen New Group
        AnimatedVisibility(
            visible = showNewGroup,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            NewGroupSheet(
                onClose = { showNewGroup = false },
                onCreateGroup = { name, type, icon, members, splitPref ->
                    vm.createGroup(name, type, icon, members, splitPref) { created ->
                        showNewGroup = false
                        activeGroupId = created.id
                    }
                }
            )
        }

        // Full-screen Main Add Entry Sheet
        AnimatedVisibility(
            visible = showAddEntry,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            AddEntrySheet(
                people = state.people,
                initialMode = addEntryMode,
                presetPersonId = addEntryPresetPersonId,
                editingDebt = editingDebt,
                onClose = {
                    showAddEntry = false
                    editingDebt = null
                },
                onAddNewPersonInline = {
                    newPersonInitVerified = false
                    newPersonInitPublicId = ""
                    showNewPerson = true
                },
                onSaveExpense = vm::saveExpense,
                onSaveDebt = vm::saveDebt,
                onUpdateDebt = vm::updateDebt
            )
        }

        // Modals & Dialogs
        if (showNotifications) {
            NotificationsSheet(
                state = state,
                socialState = cloudSocialState,
                onDismiss = { showNotifications = false },
                onAction = { action ->
                    when (action) {
                        NotificationAction.OpenCloud -> {
                            vm.refreshCloudSocial()
                            showCloudSocial = true
                        }
                        is NotificationAction.OpenBills -> {
                            vm.selectBillsTab(action.tab)
                            vm.selectTab(MainTab.BILLS)
                        }
                        NotificationAction.OpenSpending -> vm.selectTab(MainTab.SPENDING)
                        is NotificationAction.OpenGroup -> activeGroupId = action.id
                        is NotificationAction.OpenPerson -> {
                            activePersonId = action.personId
                        }
                    }
                }
            )
        }
        if (choosePersonMode) {
            com.example.ui.components.AppDialogCard(
                title = "Add a person",
                subtitle = "Quick add connects by QR, HK-ID, or email. Manual add saves a local contact.",
                onDismiss = { choosePersonMode = false }
            ) {
                com.example.ui.components.PrimaryPillButton(
                    text = if (state.prefs.signedInEmail.isBlank()) "Sign in for quick add" else "Quick add",
                    onClick = {
                        choosePersonMode = false
                        if (state.prefs.signedInEmail.isBlank()) showAuthScreen = true
                        else {
                            newPersonInitVerified = true
                            newPersonInitPublicId = ""
                            showNewPerson = true
                        }
                    }
                )
                com.example.ui.components.SecondaryPillButton(
                    text = "Manual add",
                    onClick = {
                        choosePersonMode = false
                        newPersonInitVerified = false
                        newPersonInitPublicId = ""
                        showNewPerson = true
                    }
                )
            }
        }
        if (showNewPerson) {
            NewPersonSheet(
                initialVerified = newPersonInitVerified,
                initialPublicId = newPersonInitPublicId,
                isSignedIn = state.prefs.signedInEmail.isNotBlank(),
                onLookupUser = vm::lookupCloudUserDirect,
                onDismiss = {
                    showNewPerson = false
                    newPersonInitVerified = false
                    newPersonInitPublicId = ""
                },
                onSave = { name, verified, avatarPreset, avatarPhotoPath, publicId ->
                    vm.addPerson(name, verified, avatarPreset, avatarPhotoPath, publicId) { created ->
                        addEntryPresetPersonId = created.id
                    }
                }
            )
        }
        if (showPersonAvatarPicker && activePerson != null) {
            PersonAvatarPickerSheet(
                person = activePerson,
                onDismiss = { showPersonAvatarPicker = false },
                onSave = { preset, photoPath ->
                    vm.updatePersonAvatar(activePerson.id, preset, photoPath)
                }
            )
        }
        if (showEditUserAvatar) {
            AvatarPickerSheet(
                title = "Your avatar",
                name = state.prefs.username.ifBlank { "You" },
                ownerKey = "me",
                isLockedAppUser = false,
                initialPreset = state.prefs.avatarPreset,
                initialPhotoPath = state.prefs.avatarPhotoPath,
                allowInitials = true,
                onDismiss = { showEditUserAvatar = false },
                onSave = vm::setUserAvatar
            )
        }
        if (showRecordReturn && activePerson != null) {
            com.example.ui.sheets.RepaymentSheet(activePerson, state.debts, state.prefs.currency,
                { showRecordReturn = false }, vm::recordRepayment)
        }
        if (showNewSub) {
            NewSubscriptionSheet(
                onDismiss = { showNewSub = false },
                onSave = vm::addSubscription
            )
        }
        if (showNewEmi) {
            NewEmiLoanSheet(
                onDismiss = { showNewEmi = false },
                onSave = vm::addLoan
            )
        }
        if (showUpiSheet) {
            UpiIdSheet(
                currentUpiId = state.prefs.upiId,
                subtitle = upiSheetSubtitle,
                onDismiss = { showUpiSheet = false },
                onSave = vm::setUpiId,
                onCopied = { vm.showToast("UPI ID copied") }
            )
        }
        activeGroupItem?.let { item ->
            GroupItemDetailSheet(
                item = item,
                hideAmounts = state.prefs.hideAmounts,
                onDismiss = { activeGroupItem = null },
                onDelete = { vm.deleteGroupItem(item.id) }
            )
        }
        if (showCategories) {
            CategoriesOverviewSheet(
                expenses = state.expenses,
                onDismiss = { showCategories = false }
            )
        }
        if (showEditName) {
            EditNameDialog(
                currentName = state.prefs.username,
                onDismiss = { showEditName = false },
                onSave = vm::setUsername
            )
        }
        if (showMonthStart) {
            MonthStartDialog(
                currentDay = state.prefs.monthStartDay,
                onDismiss = { showMonthStart = false },
                onSelect = vm::setMonthStartDay
            )
        }
        if (showExportCsv) {
            CsvExportFilterSheet(
                state = state,
                onDismiss = { showExportCsv = false },
                onExport = { startIso, endIso, rangeLabel ->
                    val csv = vm.generateExportCsv(startIso, endIso)
                    val subject = if (startIso == null && endIso == null) {
                        "HisabKitab Export"
                    } else {
                        "HisabKitab Export ($rangeLabel)"
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Export HisabKitab data"))
                    }.onFailure {
                        vm.showToast("Unable to open share sheet")
                    }
                }
            )
        }
        activeReminderCard?.let { summary ->
            ReminderCardSheet(
                summary = summary,
                onDismiss = { activeReminderCard = null },
                onError = vm::showToast
            )
        }
        pendingImportBackup?.let { backup ->
            ImportBackupConfirmDialog(
                summaryText = fullState.restorePreview(backup),
                onDismiss = vm::cancelImportBackup,
                onConfirm = vm::confirmImportBackup
            )
        }
        if (showKhatabookImport) {
            KhatabookImportSheet(
                onDismiss = { showKhatabookImport = false },
                onConfirmImport = { preview, onFinished ->
                    vm.importKhatabook(preview) {
                        onFinished()
                    }
                },
                onNotice = vm::showToast
            )
        }

        // PIN setup / change / disable overlay
        pinSetupMode?.let { mode ->
            PinSetupOverlay(
                mode = mode,
                currentPinHash = state.prefs.appLockPinHash,
                currentPinSalt = state.prefs.appLockPinSalt,
                onDismiss = { pinSetupMode = null },
                onCompleteCreateOrChange = { pin ->
                    if (mode == PinSetupMode.CREATE) {
                        vm.enableAppLock(pin, enableBiometric = biometricSupported)
                        isUnlocked = true
                    } else {
                        vm.updateAppLockPin(pin)
                    }
                    pinSetupMode = null
                },
                onCompleteDisable = {
                    vm.disableAppLock()
                    pinSetupMode = null
                }
            )
        }

        AnimatedVisibility(
            visible = showCloudSocial,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            CloudSocialSheet(
                publicId = state.prefs.publicId,
                socialState = cloudSocialState,
                onClose = { showCloudSocial = false },
                onRefresh = vm::refreshCloudSocial,
                onLookup = vm::lookupCloudUser,
                onClearLookup = vm::clearCloudLookup,
                onSendRequest = vm::sendConnectionRequest,
                onRespondConnection = vm::respondConnection,
                onSendSharedDebt = { id, cred, amt, note -> vm.sendSharedDebt(id, cred, amt, note) },
                onRespondSharedDebt = vm::respondSharedDebt,
                onSendSharedSettlement = { id, payer, amt, note -> vm.sendSharedSettlement(id, payer, amt, note) },
                ledger = fullState, account = account, onMatch = vm::matchSettlement,
                onRespondSharedSettlement = vm::respondSharedSettlement,
                onOpenInboxItem = vm::openInboxItem
            )
        }

        AnimatedVisibility(
            visible = showPeopleQrScanner,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            QrScannerSheet(
                onDismiss = { showPeopleQrScanner = false },
                onScanned = { scannedId ->
                    showPeopleQrScanner = false
                    newPersonInitVerified = true
                    newPersonInitPublicId = scannedId
                    showNewPerson = true
                }
            )
        }

        // Paper Plane Celebration & Undo Toast Banner
        PaperPlaneOverlay(plane = plane)
        UndoToastBanner(
            toast = toast,
            onUndo = vm::triggerUndo,
            onDismiss = vm::dismissToast,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
        )
    }
    }
}
