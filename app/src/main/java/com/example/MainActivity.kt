package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AddMode
import com.example.data.BackupManager
import com.example.data.BillsTab
import com.example.data.GroupItemEntity
import com.example.data.HisabDatabase
import com.example.data.HisabRepository
import com.example.data.MainTab
import com.example.data.UserPreferencesRepository
import com.example.ui.components.FloatingBottomNav
import com.example.ui.components.PaperPlaneOverlay
import com.example.ui.components.UndoToastBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpendingScreen
import com.example.ui.sheets.AddEntrySheet
import com.example.ui.sheets.AvatarPickerSheet
import com.example.ui.sheets.CategoriesOverviewSheet
import com.example.ui.sheets.CsvExportFilterSheet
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
import com.example.ui.sheets.PersonAvatarPickerSheet
import com.example.ui.sheets.PersonDetailSheet
import com.example.ui.sheets.RecordReturnSheet
import com.example.ui.sheets.ResetConfirmDialog
import com.example.ui.sheets.UpiIdSheet
import com.example.ui.theme.HisabKitabTheme
import com.example.ui.theme.HisabTheme
import com.example.viewmodel.HisabViewModel

class MainActivity : ComponentActivity() {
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
                HisabKitabTheme(themeMode = state.prefs.themeMode) {
                    HisabKitabApp(vm = vm)
                }
            }
        }
    }
}

@Composable
fun HisabKitabApp(vm: HisabViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val plane by vm.planeEvent.collectAsStateWithLifecycle()
    val authError by vm.authError.collectAsStateWithLifecycle()
    val authLoading by vm.authLoading.collectAsStateWithLifecycle()
    val pendingImportBackup by vm.pendingImportBackup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = HisabTheme.colors

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            vm.exportBackupToUri(context.contentResolver, uri)
        }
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
    var showAuthScreen by remember { mutableStateOf(false) }
    var showAddEntry by remember { mutableStateOf(false) }
    var addEntryMode by remember { mutableStateOf(AddMode.EXPENSE) }
    var addEntryPresetPersonId by remember { mutableStateOf<String?>(null) }

    var activePersonId by remember { mutableStateOf<String?>(null) }
    var activeGroupId by remember { mutableStateOf<String?>(null) }
    var showNewGroup by remember { mutableStateOf(false) }
    var showGroupAddTx by remember { mutableStateOf(false) }
    var activeGroupItem by remember { mutableStateOf<GroupItemEntity?>(null) }

    var showNewPerson by remember { mutableStateOf(false) }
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
    var showResetConfirm by remember { mutableStateOf(false) }
    var showExportCsv by remember { mutableStateOf(false) }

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
                        }
                    )

                    MainTab.BILLS -> BillsScreen(
                        state = state,
                        onSelectBillsTab = vm::selectBillsTab,
                        onAddClick = {
                            if (state.billsTab == BillsTab.SUBS) showNewSub = true else showNewEmi = true
                        },
                        onMarkSubPaid = vm::markSubscriptionPaid,
                        onToggleSubPaused = vm::toggleSubscriptionPaused,
                        onDeleteSub = vm::deleteSubscription,
                        onMarkEmiPaid = vm::markEmiPaid,
                        onDeleteLoan = vm::deleteLoan
                    )

                    MainTab.PEOPLE -> PeopleScreen(
                        state = state,
                        onSelectFilter = vm::selectPeopleFilter,
                        onNewPerson = { showNewPerson = true },
                        onNewGroup = { showNewGroup = true },
                        onOpenPerson = { activePersonId = it },
                        onOpenGroup = { activeGroupId = it }
                    )

                    MainTab.SPENDING -> SpendingScreen(
                        state = state,
                        onPrevMonth = { vm.shiftMonth(-1) },
                        onNextMonth = { vm.shiftMonth(1) }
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
                syncStatus = syncStatus,
                conflict = conflict,
                onSync = { vm.syncLedger() },
                onResolve = { vm.syncLedger(conflict, it) },
                onImportGuest = vm::importGuestLedger,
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
                    exportBackupLauncher.launch(BackupManager.suggestedFileName())
                },
                onImportBackup = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onSelectMonthStart = { showMonthStart = true },
                onSelectTheme = vm::setThemeMode,
                onOpenUpiId = {
                    upiSheetSubtitle = "Add your UPI ID so friends in your groups can pay you back."
                    showUpiSheet = true
                },
                onToggleHideAmounts = vm::setHideAmounts,
                onToggleReducedMotion = vm::setReducedMotion,
                onReplayDigitRoll = {
                    showSettings = false
                    vm.replayDigitRoll()
                },
                onResetDemo = { showResetConfirm = true },
                onOpenAuth = {
                    vm.clearAuthError()
                    showAuthScreen = true
                },
                onSignOut = {
                    vm.signOut()
                }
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

        // Full-screen Email & Password Auth overlay
        AnimatedVisibility(
            visible = showAuthScreen,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            AuthScreen(
                errorMessage = authError,
                isLoading = authLoading,
                onClearError = vm::clearAuthError,
                onSignIn = { email, password ->
                    vm.signInWithEmail(email, password) {
                        showAuthScreen = false
                    }
                },
                onCreateAccount = { name, email, password, confirmPassword ->
                    vm.createAccountWithEmail(name, email, password, confirmPassword) {
                        showAuthScreen = false
                    }
                },
                onClose = {
                    vm.clearAuthError()
                    showAuthScreen = false
                }
            )
        }

        // Full-screen Person Detail Ledger
        AnimatedVisibility(
            visible = activePerson != null,
            enter = slideInVertically { it / 5 } + fadeIn(),
            exit = slideOutVertically { it / 5 } + fadeOut()
        ) {
            activePerson?.let { person ->
                PersonDetailSheet(
                    person = person,
                    debts = state.debts,
                    hideAmounts = state.prefs.hideAmounts,
                    onClose = { activePersonId = null },
                    onAvatarClick = { showPersonAvatarPicker = true },
                    onDeletePerson = {
                        vm.deletePerson(person.id)
                        activePersonId = null
                    },
                    onVerifyDebt = vm::verifyDebt,
                    onDeleteDebt = vm::deleteDebt,
                    onRecordReturn = { showRecordReturn = true },
                    onAddEntry = {
                        addEntryMode = AddMode.THEY_OWE
                        addEntryPresetPersonId = person.id
                        showAddEntry = true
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
                    group = group,
                    allItems = state.groupItems,
                    activeTab = state.groupDetailTab,
                    simplifyDebts = state.prefs.simplifyDebts,
                    onSelectTab = vm::selectGroupDetailTab,
                    onToggleSimplify = vm::toggleSimplifyDebts,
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
                    onSave = { mode, title, category, amount, paidBy, splitWith ->
                        vm.addGroupItem(group.id, mode, title, category, amount, paidBy, splitWith)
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
                onClose = { showAddEntry = false },
                onAddNewPersonInline = { showNewPerson = true },
                onSaveExpense = vm::saveExpense,
                onSaveDebt = vm::saveDebt
            )
        }

        // Modals & Dialogs
        if (showNewPerson) {
            NewPersonSheet(
                onDismiss = { showNewPerson = false },
                onSave = { name, verified, avatarPreset, avatarPhotoPath ->
                    vm.addPerson(name, verified, avatarPreset, avatarPhotoPath) { created ->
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
                name = state.prefs.username.ifBlank { "Anuj" },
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
            RecordReturnSheet(
                onDismiss = { showRecordReturn = false },
                onSave = { dir, amt, note ->
                    vm.saveDebt(activePerson.id, dir, amt, com.example.data.todayIso(), note, "UPI")
                }
            )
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
        if (showResetConfirm) {
            ResetConfirmDialog(
                onDismiss = { showResetConfirm = false },
                onConfirm = {
                    showSettings = false
                    vm.resetDemoData()
                }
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
        pendingImportBackup?.let { backup ->
            ImportBackupConfirmDialog(
                summaryText = backup.summaryText(),
                onDismiss = vm::cancelImportBackup,
                onConfirm = vm::confirmImportBackup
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
