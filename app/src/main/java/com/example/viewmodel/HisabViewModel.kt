package com.example.viewmodel

import com.example.data.schedule
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuthResult
import com.example.data.ResendVerificationResult
import com.example.data.VerifyEmailResult
import com.example.data.BackupManager
import com.example.data.BackupParseResult
import com.example.data.BillsTab
import com.example.data.HisabBackup
import com.example.data.DebtEntity
import com.example.data.ExpenseEntity
import com.example.data.GroupDetailTab
import com.example.data.GroupEntity
import com.example.data.GroupItemEntity
import com.example.data.HisabRepository
import com.example.data.LoanEntity
import com.example.data.MainTab
import com.example.data.PeopleFilter
import com.example.data.PersonEntity
import com.example.data.SubscriptionEntity
import com.example.data.UserPrefs
import com.example.data.AppThemeMode
import com.example.data.AvatarStorage
import com.example.data.addMonthsIso
import com.example.data.buildExportCsv
import com.example.data.computeEmiSchedule
import com.example.data.newUid
import com.example.data.profilePresetForName
import com.example.data.todayIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

data class ToastMessage(
    val id: Long = System.currentTimeMillis(),
    val text: String,
    val undoAction: (suspend () -> Unit)? = null
)

data class PlaneEvent(
    val id: Long = System.currentTimeMillis(),
    val text: String
)

data class PendingEmailVerification(
    val email: String,
    val notice: String? = null,
    val isErrorNotice: Boolean = false
)

data class HisabUiState(
    val people: List<PersonEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val groups: List<GroupEntity> = emptyList(),
    val groupItems: List<GroupItemEntity> = emptyList(),
    val prefs: UserPrefs = UserPrefs(),
    val activeTab: MainTab = MainTab.HOME,
    val billsTab: BillsTab = BillsTab.SUBS,
    val peopleFilter: PeopleFilter = PeopleFilter.ALL,
    val groupDetailTab: GroupDetailTab = GroupDetailTab.EXPENSES,
    val viewYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val viewMonth: Int = Calendar.getInstance().get(Calendar.MONTH),
    val isReady: Boolean = false,
    val outgoingCashPayments: List<DebtEntity> = emptyList()
)

private data class DataBundle(
    val people: List<PersonEntity>,
    val debts: List<DebtEntity>,
    val expenses: List<ExpenseEntity>,
    val subscriptions: List<SubscriptionEntity>,
    val loans: List<LoanEntity>,
    val groups: List<GroupEntity>,
    val groupItems: List<GroupItemEntity>,
    val prefs: UserPrefs
)

private data class NavBundle(
    val activeTab: MainTab,
    val billsTab: BillsTab,
    val peopleFilter: PeopleFilter,
    val groupDetailTab: GroupDetailTab,
    val viewYear: Int,
    val viewMonth: Int
)

class HisabViewModel(private val repo: HisabRepository) : ViewModel() {

    private val now = Calendar.getInstance()
    private val _activeTab = MutableStateFlow(MainTab.HOME)
    private val _billsTab = MutableStateFlow(BillsTab.SUBS)
    private val _peopleFilter = MutableStateFlow(PeopleFilter.ALL)
    private val _groupDetailTab = MutableStateFlow(GroupDetailTab.EXPENSES)
    private val _viewYear = MutableStateFlow(now.get(Calendar.YEAR))
    private val _viewMonth = MutableStateFlow(now.get(Calendar.MONTH))

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    private val _planeEvent = MutableStateFlow<PlaneEvent?>(null)
    val planeEvent: StateFlow<PlaneEvent?> = _planeEvent.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authInfoMessage = MutableStateFlow<String?>(null)
    val authInfoMessage: StateFlow<String?> = _authInfoMessage.asStateFlow()

    private val _prefilledAuthEmail = MutableStateFlow<String?>(null)
    val prefilledAuthEmail: StateFlow<String?> = _prefilledAuthEmail.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _pendingVerification = MutableStateFlow<PendingEmailVerification?>(null)
    val pendingVerification: StateFlow<PendingEmailVerification?> = _pendingVerification.asStateFlow()

    private val _verifyLoading = MutableStateFlow(false)
    val verifyLoading: StateFlow<Boolean> = _verifyLoading.asStateFlow()

    private val _resendLoading = MutableStateFlow(false)
    val resendLoading: StateFlow<Boolean> = _resendLoading.asStateFlow()

    private val _verifyError = MutableStateFlow<String?>(null)
    val verifyError: StateFlow<String?> = _verifyError.asStateFlow()

    private val _verifyInfo = MutableStateFlow<String?>(null)
    val verifyInfo: StateFlow<String?> = _verifyInfo.asStateFlow()

    private val _resendCooldownEndsAtMs = MutableStateFlow(0L)
    val resendCooldownEndsAtMs: StateFlow<Long> = _resendCooldownEndsAtMs.asStateFlow()

    private val _pendingImportBackup = MutableStateFlow<HisabBackup?>(null)
    val pendingImportBackup: StateFlow<HisabBackup?> = _pendingImportBackup.asStateFlow()

    private val dataFlow1 = combine(repo.people, repo.debts, repo.expenses, repo.subscriptions) { p, d, e, s ->
        listOf(p, d, e, s)
    }
    private val dataFlow2 = combine(repo.loans, repo.groups, repo.groupItems, repo.userPrefs) { l, g, gi, pr ->
        listOf(l, g, gi, pr)
    }

    @Suppress("UNCHECKED_CAST")
    private val dataBundle = combine(dataFlow1, dataFlow2) { a, b ->
        DataBundle(
            people = a[0] as List<PersonEntity>,
            debts = a[1] as List<DebtEntity>,
            expenses = a[2] as List<ExpenseEntity>,
            subscriptions = a[3] as List<SubscriptionEntity>,
            loans = b[0] as List<LoanEntity>,
            groups = b[1] as List<GroupEntity>,
            groupItems = b[2] as List<GroupItemEntity>,
            prefs = b[3] as UserPrefs
        )
    }

    private val navBundle = combine(
        combine(_activeTab, _billsTab, _peopleFilter, _groupDetailTab) { t, bt, pf, gdt ->
            arrayOf(t, bt, pf, gdt)
        },
        combine(_viewYear, _viewMonth) { y, m -> y to m }
    ) { arr, ym ->
        NavBundle(
            activeTab = arr[0] as MainTab,
            billsTab = arr[1] as BillsTab,
            peopleFilter = arr[2] as PeopleFilter,
            groupDetailTab = arr[3] as GroupDetailTab,
            viewYear = ym.first,
            viewMonth = ym.second
        )
    }

    val uiState: StateFlow<HisabUiState> = combine(dataBundle, navBundle) { data, nav ->
        HisabUiState(
            people = data.people,
            debts = data.debts,
            expenses = data.expenses,
            subscriptions = data.subscriptions,
            loans = data.loans,
            groups = data.groups,
            groupItems = data.groupItems,
            prefs = data.prefs,
            activeTab = nav.activeTab,
            billsTab = nav.billsTab,
            peopleFilter = nav.peopleFilter,
            groupDetailTab = nav.groupDetailTab,
            viewYear = nav.viewYear,
            viewMonth = nav.viewMonth,
            isReady = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HisabUiState()
    )

    private val _syncStatus = MutableStateFlow("Waiting to sync")
    val syncStatus = _syncStatus.asStateFlow()
    private val _syncConflict = MutableStateFlow<String?>(null)
    val syncConflict = _syncConflict.asStateFlow()
    private val syncGate = kotlinx.coroutines.sync.Mutex()

    private suspend fun runSync(resolve: String? = null, keepDevice: Boolean = false) {
        val sync = repo.ledgerSync ?: return
        if (!syncGate.tryLock()) return
        try {
            _syncStatus.value = "Syncing…"
            sync.synchronize(resolve, keepDevice)
            sync.sendQueued()
            _syncConflict.value = null
            _syncStatus.value = "Ledger synced"
        } catch (e: com.example.data.LedgerConflict) {
            _syncConflict.value = e.entry
            _syncStatus.value = "Two devices changed the same entry: " + e.entry
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.example.data.AccountError) {
            if (e.status == 401) repo.refreshSession()
            _syncStatus.value = "Sync paused. Sign in or try again."
        } catch (e: Exception) {
            _syncStatus.value = "Sync paused. Your changes are saved on this device."
        } finally {
            syncGate.unlock()
        }
    }

    fun syncLedger(resolve: String? = null, keepDevice: Boolean = false) {
        viewModelScope.launch { runSync(resolve, keepDevice) }
    }

    fun importGuestLedger() {
        viewModelScope.launch {
            val added = repo.ledgerSync?.importGuest() ?: return@launch
            showToast(if (added) "Guest entries merged into your account" else "No new guest entries to import")
            runSync()
        }
    }

    // Cloud Social: Connections, Shared Debts/Settlements, Paper-Plane Inbox & SSE
    data class CloudSocialState(
        val connections: List<com.example.data.CloudConnection> = emptyList(),
        val sharedDebts: List<com.example.data.CloudDebt> = emptyList(),
        val sharedSettlements: List<com.example.data.CloudSettlement> = emptyList(),
        val inboxItems: List<com.example.data.CloudInboxItem> = emptyList(),
        val lookupResult: com.example.data.CloudUserLookup? = null,
        val lookupQuery: String = "",
        val lookingUp: Boolean = false,
        val lookupError: String? = null,
        val busy: Boolean = false
    )

    private val _cloudSocial = MutableStateFlow(CloudSocialState())
    val cloudSocial: StateFlow<CloudSocialState> = _cloudSocial.asStateFlow()
    private val cloudSocialRefreshGate = kotlinx.coroutines.sync.Mutex()
    private var cloudSocialRefreshPending = false
    private val cloudSocialRefreshNeeded = AtomicBoolean(true)
    private val cloudEventsConnected = AtomicBoolean(false)
    private val acknowledgedInboxItems = mutableSetOf<String>()

    /**
     * A POST success only means the server stored the entry. Keep checking its receipt until the
     * other user's app has acknowledged it; `opened_at` is also accepted because the backend
     * back-fills `delivered_at` on open.
     */
    private fun hasUndeliveredOutgoingEntries(): Boolean {
        val state = _cloudSocial.value
        return state.sharedDebts.any { it.createdByMe && !it.delivery.isDelivered } ||
            state.sharedSettlements.any { it.createdByMe && !it.delivery.isDelivered }
    }

    private fun shouldAcknowledgeInboxItem(
        item: com.example.data.CloudInboxItem,
        cloudDebtIds: Set<String>,
        cloudSettlementIds: Set<String>,
        mergedDebtIds: Set<String>?,
        settlementsLoaded: Boolean
    ): Boolean {
        if (item.delivery.isDelivered) return false
        val type = item.itemType.lowercase()
        val subjectType = item.subjectType.lowercase()
        val isDebt = type.contains("debt") || subjectType.contains("debt") || item.subjectId in cloudDebtIds
        val isSettlement = type.contains("settlement") || subjectType.contains("settlement") ||
            item.subjectId in cloudSettlementIds
        return when {
            isDebt && isSettlement -> false
            isDebt -> item.subjectId in mergedDebtIds.orEmpty()
            // A settlement is visible in Cloud Social once its list fetch succeeds. Unlike a
            // debt, it is not automatically copied into the Room ledger by this refresh.
            isSettlement -> settlementsLoaded && item.subjectId in cloudSettlementIds
            // Preserve the existing receipt behavior for connection/reminder inbox items.
            else -> true
        }
    }

    fun clearCloudLookup() {
        _cloudSocial.update { it.copy(lookupQuery = "", lookingUp = false, lookupResult = null, lookupError = null) }
    }

    fun refreshCloudSocial() {
        if (repo.ledgerSync == null) return
        viewModelScope.launch {
            // SSE, manual refreshes and the fallback poll can arrive together. Only one request
            // set may run; a newer event requests one immediate follow-up instead of being lost.
            if (!cloudSocialRefreshGate.tryLock()) {
                cloudSocialRefreshPending = true
                return@launch
            }
            cloudSocialRefreshPending = false
            var refreshCompleted = false
            try {
                val token = repo.prefs.sessionToken() ?: return@launch
                val myUserId = repo.prefs.accountFlow.first()
                _cloudSocial.update { it.copy(busy = true) }
                coroutineScope {
                    // These are independent reads; running them together keeps the fallback poll
                    // close to the backend's SSE latency instead of adding four network waits.
                    val connsRequest = async {
                        runCatching { com.example.data.CloudSocialApi.getConnections(token) }
                    }
                    val debtsRequest = async {
                        runCatching { com.example.data.CloudSocialApi.getDebts(token, myUserId) }
                    }
                    val settlementsRequest = async {
                        runCatching { com.example.data.CloudSocialApi.getSettlements(token, myUserId) }
                    }
                    val inboxRequest = async {
                        runCatching { com.example.data.CloudSocialApi.getInbox(token) }
                    }
                    val conns = connsRequest.await().getOrNull()
                    val debts = debtsRequest.await().getOrNull()
                    val settlements = settlementsRequest.await().getOrNull()
                    val inbox = inboxRequest.await().getOrNull()
                    var refreshFailed = conns == null || debts == null || settlements == null ||
                        inbox == null || myUserId.isBlank()
                    val cloudDebtIds = debts.orEmpty().mapTo(mutableSetOf()) { it.id }
                    val cloudSettlementIds = settlements.orEmpty().mapTo(mutableSetOf()) { it.id }
                    var mergedDebtIds: Set<String>? = null
                    if (conns != null && debts != null && myUserId.isNotBlank()) {
                        // Materialize shared debts locally as well as showing them in Cloud Social.
                        // accountFlow contains the cloud user ID, so myUserId is also the account
                        // scope used by sharedEntryId for the creator's original local row.
                        try {
                            mergedDebtIds = repo.syncSharedDebts(debts, conns, myUserId, myUserId)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Keep the social state usable, but do not acknowledge an entry whose
                            // local merge failed; the next refresh will retry both merge and receipt.
                            mergedDebtIds = null
                            refreshFailed = true
                        }
                    }
                    // Publish the fetched state first, then acknowledge only entries that are
                    // actually available locally (debts) or in Cloud Social (settlements).
                    _cloudSocial.update { s ->
                        s.copy(
                            connections = conns ?: s.connections,
                            sharedDebts = debts ?: s.sharedDebts,
                            sharedSettlements = settlements ?: s.sharedSettlements,
                            inboxItems = inbox ?: s.inboxItems,
                            busy = false
                        )
                    }
                    inbox?.filter { it.state == "new" }?.forEach { item ->
                        val acknowledgementKey = "$myUserId/${item.id}"
                        if (acknowledgementKey !in acknowledgedInboxItems &&
                            shouldAcknowledgeInboxItem(
                                item, cloudDebtIds, cloudSettlementIds, mergedDebtIds, settlements != null
                            )
                        ) {
                            try {
                                com.example.data.CloudSocialApi.markDelivered(token, item.id)
                                acknowledgedInboxItems.add(acknowledgementKey)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                // A failed receipt is retried on the next refresh; the entry remains
                                // pending on the sender until the backend returns delivered_at.
                                refreshFailed = true
                            }
                        }
                    }
                    cloudSocialRefreshNeeded.set(refreshFailed)
                    refreshCompleted = true
                }
            } finally {
                if (!refreshCompleted) cloudSocialRefreshNeeded.set(true)
                _cloudSocial.update { it.copy(busy = false) }
                cloudSocialRefreshGate.unlock()
                if (cloudSocialRefreshPending) {
                    cloudSocialRefreshPending = false
                    refreshCloudSocial()
                }
            }
        }
    }

    fun lookupCloudUser(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            _cloudSocial.update { it.copy(lookupResult = null, lookupError = "Enter an HK-ID or email.") }
            return
        }
        _cloudSocial.update { it.copy(lookingUp = true, lookupQuery = clean, lookupResult = null, lookupError = null) }
        viewModelScope.launch {
            val result = lookupCloudUserDirect(clean)
            _cloudSocial.update { state ->
                if (state.lookupQuery != clean) state
                else state.copy(
                    lookingUp = false,
                    lookupResult = result.getOrNull(),
                    lookupError = result.exceptionOrNull()?.let { it.message ?: "Account not found." }
                )
            }
        }
    }

    suspend fun lookupCloudUserDirect(query: String): Result<com.example.data.CloudUserLookup> {
        val clean = query.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Enter a unique ID (e.g., HK-7X4M9P)."))
        val token = repo.prefs.sessionToken()
            ?: return Result.failure(IllegalStateException("Sign in to verify user IDs online."))
        return try {
            Result.success(com.example.data.CloudSocialApi.lookupUser(token, clean))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun sendConnectionRequest(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            _cloudSocial.update { it.copy(busy = true) }
            try {
                com.example.data.CloudSocialApi.requestConnection(token, clean)
                _cloudSocial.update { it.copy(lookupResult = null, lookupError = null, busy = false) }
                triggerPlane("Connection request sent")
                refreshCloudSocial()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                _cloudSocial.update { it.copy(busy = false) }
                showToast(t.message ?: "Could not send request")
            }
        }
    }

    fun respondConnection(connectionId: String, action: String) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.actOnConnection(token, connectionId, action)
            }.onSuccess {
                showToast(
                    when (action) {
                        "accept" -> "Connection accepted"
                        "reject" -> "Request declined"
                        else -> "User blocked"
                    }
                )
                refreshCloudSocial()
            }.onFailure {
                showToast(it.message ?: "Action failed")
            }
        }
    }

    fun sendSharedDebt(
        counterpartyUserId: String,
        iAmCreditor: Boolean,
        amountRupees: Double,
        note: String,
        entryDate: String = todayIso()
    ) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.createDebt(
                    token = token,
                    counterpartyUserId = counterpartyUserId,
                    iAmCreditor = iAmCreditor,
                    amountRupees = amountRupees,
                    note = note,
                    entryDate = entryDate, currency = uiState.value.prefs.currency
                )
            }.onSuccess {
                triggerPlane("Shared debt sent")
                refreshCloudSocial()
            }.onFailure {
                showToast(it.message ?: "Could not send shared debt")
            }
        }
    }

    fun respondSharedDebt(debtId: String, action: String, reasonCode: String = "other", note: String = "") {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.actOnDebt(token, debtId, action, reasonCode, note)
            }.onSuccess {
                showToast(
                    when (action) {
                        "proposal" -> "Correction updated"
                        "confirm" -> "Debt confirmed"
                        "dispute" -> "Debt disputed"
                        else -> "Debt cancelled"
                    }
                )
                refreshCloudSocial()
            }.onFailure {
                showToast(it.message ?: "Could not update debt")
            }
        }
    }

    fun sendSharedSettlement(
        counterpartyUserId: String,
        iAmPayer: Boolean,
        amountRupees: Double,
        note: String,
        paidOn: String = todayIso()
    ) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.createSettlement(
                    token = token,
                    counterpartyUserId = counterpartyUserId,
                    iAmPayer = iAmPayer,
                    amountRupees = amountRupees,
                    note = note,
                    paidOn = paidOn, currency = uiState.value.prefs.currency
                )
            }.onSuccess {
                triggerPlane("Settlement sent")
                refreshCloudSocial()
            }.onFailure {
                showToast(it.message ?: "Could not send settlement")
            }
        }
    }

    fun matchSettlement(settlement: com.example.data.CloudSettlement, person: PersonEntity, existing: String?) {
        viewModelScope.launch {
            if (repo.matchSettlement(settlement, person, existing)) showToast("Linked to the confirmed payment")
            else showToast("Payment changed. Review the match again.")
        }
    }

    fun respondSharedSettlement(
        settlementId: String,
        action: String,
        reasonCode: String = "other",
        note: String = ""
    ) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.actOnSettlement(token, settlementId, action, reasonCode, note)
            }.onSuccess {
                showToast(
                    when (action) {
                        "confirm" -> "Settlement confirmed"
                        "dispute" -> "Settlement disputed"
                        else -> "Settlement cancelled"
                    }
                )
                refreshCloudSocial()
            }.onFailure {
                showToast(it.message ?: "Could not update settlement")
            }
        }
    }

    fun openInboxItem(itemId: String) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.markOpened(token, itemId)
            }.onSuccess {
                refreshCloudSocial()
            }
        }
    }

    fun registerNtfyPush(topicUrl: String) {
        val clean = topicUrl.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.CloudSocialApi.registerPush(token, clean, "ntfy")
            }.onSuccess {
                showToast("Push notifications registered")
            }.onFailure {
                showToast(it.message ?: "Could not register push")
            }
        }
    }

    init {
        if (repo.ledgerSync != null) {
            viewModelScope.launch {
                @OptIn(kotlinx.coroutines.FlowPreview::class)
                combine(repo.people, repo.debts, repo.expenses, repo.subscriptions, dataFlow2) { p, d, e, s, other ->
                    listOf(p, d, e, s, other)
                }.distinctUntilChanged().drop(1).debounce(800).collect {
                    if (_syncConflict.value == null) runSync()
                }
            }
            viewModelScope.launch {
                while (true) {
                    val token = repo.prefs.sessionToken()
                    if (token != null) {
                        cloudEventsConnected.set(false)
                        // Catch up after a reconnect as well as on the first connection; events
                        // emitted while the stream was down cannot be recovered from the stream.
                        refreshCloudSocial()
                        try {
                            com.example.data.AccountApi.streamEvents(
                                token = token,
                                onEvent = { refreshCloudSocial() },
                                onConnectionState = { connected ->
                                    cloudEventsConnected.set(connected)
                                    if (connected) refreshCloudSocial()
                                }
                            )
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // The poll loop below takes over until the next reconnect.
                        }
                    }
                    cloudEventsConnected.set(false)
                    kotlinx.coroutines.delay(10_000)
                }
            }
            // With a healthy SSE stream, incoming changes need no periodic HTTP poll. Keep the
            // fallback for a disconnected stream, a failed refresh, or an outgoing entry awaiting
            // its recipient receipt. Once all three clear, polling stops.
            viewModelScope.launch {
                while (true) {
                    delay(CLOUD_SOCIAL_POLL_MS)
                    if (repo.prefs.sessionToken() != null &&
                        (!cloudEventsConnected.get() || cloudSocialRefreshNeeded.get() ||
                            hasUndeliveredOutgoingEntries())
                    ) {
                        refreshCloudSocial()
                    }
                }
            }
            // Retry queued shares independently of the 30-second full ledger sync. Otherwise an
            // entry created offline could wait an extra 30 seconds after connectivity returns.
            viewModelScope.launch {
                val sync = repo.ledgerSync ?: return@launch
                while (true) {
                    delay(CLOUD_SOCIAL_POLL_MS)
                    if (repo.prefs.sessionToken() == null) continue
                    try {
                        sync.sendQueued()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // The queue is intentionally retained; retry again on the next tick.
                    }
                }
            }
        }
        viewModelScope.launch {
            if (repo.ledgerSync != null) {
                runCatching { repo.ledgerSync.importGuest() }
            }
            repo.refreshSession()
            if (repo.ledgerSync != null) {
                while (true) {
                    if (_syncConflict.value == null) runSync()
                    kotlinx.coroutines.delay(30_000)
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun selectBillsTab(tab: BillsTab) {
        _billsTab.value = tab
    }

    fun selectPeopleFilter(filter: PeopleFilter) {
        _peopleFilter.value = filter
    }

    fun selectGroupDetailTab(tab: GroupDetailTab) {
        _groupDetailTab.value = tab
    }

    fun shiftMonth(delta: Int) {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(_viewYear.value, _viewMonth.value, 1)
        cal.add(Calendar.MONTH, delta)
        _viewYear.value = cal.get(Calendar.YEAR)
        _viewMonth.value = cal.get(Calendar.MONTH)
    }

    // Preferences
    fun toggleHideAmounts() = viewModelScope.launch {
        repo.prefs.setHideAmounts(!uiState.value.prefs.hideAmounts)
    }

    fun setHideAmounts(hide: Boolean) = viewModelScope.launch {
        repo.prefs.setHideAmounts(hide)
    }

    fun setReducedMotion(reduced: Boolean) = viewModelScope.launch {
        repo.prefs.setReducedMotion(reduced)
    }

    fun setUsername(name: String) = viewModelScope.launch {
        showToast(repo.updateProfileName(name) ?: "Name updated")
    }

    fun completeOnboarding(name: String) = viewModelScope.launch {
        val clean = name.trim()
        if (clean.isNotEmpty() && clean != uiState.value.prefs.username) {
            repo.prefs.setUsername(clean)
        }
        repo.prefs.setOnboardingCompleted(true)
    }

    // Email & Password Authentication
    fun clearAuthError() {
        _authError.value = null
    }

    fun clearAuthInfo() {
        _authInfoMessage.value = null
    }

    fun clearVerifyMessages() {
        _verifyError.value = null
        _verifyInfo.value = null
    }

    fun openVerifyEmail(
        email: String,
        notice: String? = null,
        isError: Boolean = false,
        startCooldown: Boolean = false,
        cooldownEndsAtMs: Long = 0L
    ) {
        val cleanEmail = email.trim().lowercase(java.util.Locale.ROOT)
        if (cleanEmail.isEmpty()) return
        _authError.value = null
        _authInfoMessage.value = null
        _verifyError.value = if (isError) notice else null
        _verifyInfo.value = if (!isError) notice else null
        _pendingVerification.value = PendingEmailVerification(
            email = cleanEmail,
            notice = notice,
            isErrorNotice = isError
        )
        if (cooldownEndsAtMs > System.currentTimeMillis()) {
            _resendCooldownEndsAtMs.value = cooldownEndsAtMs
        } else if (startCooldown) {
            _resendCooldownEndsAtMs.value = System.currentTimeMillis() + RESEND_COOLDOWN_MS
        }
    }

    fun dismissVerifyEmail() {
        _pendingVerification.value = null
        _verifyError.value = null
        _verifyInfo.value = null
    }

    private fun finishVerificationToSignIn(email: String) {
        _pendingVerification.value = null
        _verifyError.value = null
        _verifyInfo.value = null
        _authError.value = null
        _resendCooldownEndsAtMs.value = 0L
        _prefilledAuthEmail.value = email
        _authInfoMessage.value = EMAIL_VERIFIED_MESSAGE
    }

    fun signInWithEmail(email: String, password: String, onSuccess: () -> Unit) {
        if (_authLoading.value) return
        _authError.value = null
        _authInfoMessage.value = null
        _authLoading.value = true
        viewModelScope.launch {
            try {
                when (val result = repo.signIn(email, password)) {
                    is AuthResult.Success -> {
                        _pendingVerification.value = null
                        _prefilledAuthEmail.value = null
                        showToast("Signed in as ${result.displayName}")
                        onSuccess()
                    }
                    is AuthResult.VerificationRequired -> {
                        openVerifyEmail(
                            email = result.email,
                            notice = result.message,
                            isError = result.deliveryFailed,
                            startCooldown = result.startCooldown
                        )
                    }
                    is AuthResult.Error -> _authError.value = result.message
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                _authError.value = "${t::class.java.simpleName}: ${t.message ?: "Sign-in failed"}"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun createAccountWithEmail(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
        onSuccess: () -> Unit
    ) {
        if (_authLoading.value) return
        if (password != confirmPassword) {
            _authError.value = "Passwords do not match."
            return
        }
        _authError.value = null
        _authInfoMessage.value = null
        _authLoading.value = true
        viewModelScope.launch {
            try {
                when (val result = repo.registerAccount(name, email, password)) {
                    is AuthResult.Success -> {
                        _pendingVerification.value = null
                        _prefilledAuthEmail.value = null
                        showToast("Account created for ${result.displayName}")
                        onSuccess()
                    }
                    is AuthResult.VerificationRequired -> {
                        openVerifyEmail(
                            email = result.email,
                            notice = result.message,
                            isError = result.deliveryFailed,
                            startCooldown = result.startCooldown
                        )
                    }
                    is AuthResult.Error -> _authError.value = result.message
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                _authError.value = "${t::class.java.simpleName}: ${t.message ?: "Registration failed"}"
            } finally {
                _authLoading.value = false
            }
        }
    }

    fun verifyEmailCode(rawCode: String, email: String, onVerified: (String) -> Unit) {
        if (_verifyLoading.value || _resendLoading.value) return
        _verifyError.value = null
        _verifyInfo.value = null
        _verifyLoading.value = true
        val normalizedEmail = email.trim().lowercase(java.util.Locale.ROOT)
        viewModelScope.launch {
            try {
                when (val result = repo.verifyEmail(rawCode)) {
                    is VerifyEmailResult.Verified -> {
                        finishVerificationToSignIn(normalizedEmail)
                        onVerified(normalizedEmail)
                    }
                    is VerifyEmailResult.Error -> {
                        _verifyError.value = result.message
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                _verifyError.value = "Could not verify your email. Please try again."
            } finally {
                _verifyLoading.value = false
            }
        }
    }

    fun resendVerificationCode(
        email: String,
        onClearCode: () -> Unit,
        onAlreadyVerified: (String) -> Unit
    ) {
        if (_verifyLoading.value || _resendLoading.value) return
        if (System.currentTimeMillis() < _resendCooldownEndsAtMs.value) return
        _verifyError.value = null
        _verifyInfo.value = null
        _resendLoading.value = true
        val normalizedEmail = email.trim().lowercase(java.util.Locale.ROOT)
        viewModelScope.launch {
            try {
                when (val result = repo.resendVerification(normalizedEmail)) {
                    is ResendVerificationResult.Sent -> {
                        onClearCode()
                        _verifyInfo.value = NEW_CODE_SENT_MESSAGE
                        _resendCooldownEndsAtMs.value = System.currentTimeMillis() + RESEND_COOLDOWN_MS
                    }
                    is ResendVerificationResult.AlreadyVerified -> {
                        finishVerificationToSignIn(normalizedEmail)
                        onAlreadyVerified(normalizedEmail)
                    }
                    is ResendVerificationResult.Cooldown -> {
                        _verifyError.value = result.message
                        _resendCooldownEndsAtMs.value = System.currentTimeMillis() + RESEND_COOLDOWN_MS
                    }
                    is ResendVerificationResult.Error -> {
                        _verifyError.value = result.message
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                _verifyError.value = "Could not resend the verification code. Please try again."
            } finally {
                _resendLoading.value = false
            }
        }
    }

    companion object {
        const val RESEND_COOLDOWN_MS = 60_000L
        const val EMAIL_VERIFIED_MESSAGE = "Email verified. Sign in to continue."
        const val NEW_CODE_SENT_MESSAGE = "A new code has been sent. Only the newest code works."
        const val CLOUD_SOCIAL_POLL_MS = 5_000L
    }

    fun signOut() = viewModelScope.launch {
        repo.signOut()
        showToast("Signed out")
    }

    fun setUpiId(upiId: String) = viewModelScope.launch {
        repo.prefs.setUpiId(upiId)
        showToast(if (upiId.isBlank()) "UPI ID removed" else "UPI ID saved")
    }

    fun setMonthStartDay(day: Int) = viewModelScope.launch {
        repo.prefs.setMonthStartDay(day)
        showToast("Month starts on day $day")
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch {
        repo.prefs.setThemeMode(mode)
    }

    fun assignCurrency(entries: List<com.example.data.UnassignedEntry>, currency: com.example.data.AppCurrency) {
        viewModelScope.launch { repo.assignCurrency(entries, currency) }
    }

    fun setCurrency(currency: com.example.data.AppCurrency) = viewModelScope.launch {
        com.example.data.CurrencyConfig.current = currency
        repo.prefs.setCurrency(currency)
        showToast("Currency set to ${currency.label}")
    }

    fun setUpiSmsImportEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.prefs.setUpiSmsImportEnabled(enabled)
    }

    fun markNotificationPermissionAsked() = viewModelScope.launch {
        repo.prefs.markNotificationPermissionAsked()
    }

    fun scanUpiSms(
        context: android.content.Context,
        onResult: (List<com.example.data.UpiSmsCandidate>) -> Unit
    ) = viewModelScope.launch {
        onResult(readUpiSmsCandidates(context))
    }

    /** Reads recent inbox messages only when explicitly enabled by the user. Never auto-saves. */
    private suspend fun readUpiSmsCandidates(context: android.content.Context): List<com.example.data.UpiSmsCandidate> =
        withContext(Dispatchers.IO) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.READ_SMS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) return@withContext emptyList()
            val current = uiState.value
            val results = mutableListOf<com.example.data.UpiSmsCandidate>()
            val seen = HashSet<String>()
            try {
                context.contentResolver.query(
                    android.provider.Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(android.provider.Telephony.Sms.BODY, android.provider.Telephony.Sms.DATE),
                    null, null, "${android.provider.Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val bodyIdx = cursor.getColumnIndex(android.provider.Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(android.provider.Telephony.Sms.DATE)
                    var scanned = 0
                    while (cursor.moveToNext() && scanned < 100 && results.size < 40) {
                        scanned++
                        if (bodyIdx < 0) continue
                        val body = cursor.getString(bodyIdx).orEmpty()
                        val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                        val parsed = com.example.data.UpiSmsParser.parse(body, date) ?: continue
                        if (!seen.add(parsed.dedupeKey)) continue
                        if (com.example.data.UpiSmsParser.isDuplicate(parsed, current.expenses, current.debts)) continue
                        results.add(parsed)
                    }
                }
            } catch (_: Exception) {
                // SMS provider unavailable or query restricted; review sheet simply shows empty.
            }
            results
        }

    fun importUpiSms(
        candidates: List<com.example.data.UpiSmsCandidate>,
        kinds: Map<String, String>
    ) = viewModelScope.launch {
        val code = uiState.value.prefs.currency.code
        var count = 0
        for (c in candidates) {
            val note = buildString {
                append(c.merchant)
                if (c.reference.isNotBlank()) append(" · UPI ${c.reference}")
            }.trim()
            when (kinds[c.id] ?: "expense") {
                "they_owe", "i_owe" -> {
                    val person = findOrCreatePerson(c.merchant)
                    repo.addDebt(
                        DebtEntity(
                            id = newUid("d"), personId = person.id, dir = kinds[c.id] ?: "i_owe",
                            amount = c.amount, date = c.date, note = note, method = "UPI",
                            currencyCode = code
                        )
                    )
                }
                else -> repo.addExpense(
                    ExpenseEntity(
                        id = newUid("e"), amount = c.amount, date = c.date, categoryId = "other",
                        note = note, method = "UPI", currencyCode = code
                    )
                )
            }
            count++
        }
        if (count > 0) showToast("Imported $count UPI entries")
    }

    private suspend fun findOrCreatePerson(name: String): PersonEntity {
        val clean = name.trim().ifBlank { "UPI contact" }
        return uiState.value.people.firstOrNull { it.name.equals(clean, ignoreCase = true) }
            ?: uiState.value.people.firstOrNull {
                it.name.contains(clean, ignoreCase = true) || clean.contains(it.name, ignoreCase = true)
            }
            ?: repo.addPerson(name = clean, verified = false)
    }

    fun toggleSimplifyDebts() = viewModelScope.launch {
        repo.prefs.setSimplifyDebts(!uiState.value.prefs.simplifyDebts)
    }

    fun setUserAvatar(avatarPreset: String, avatarPhotoPath: String) = viewModelScope.launch {
        val prevPath = uiState.value.prefs.avatarPhotoPath
        if (prevPath.isNotBlank() && prevPath != avatarPhotoPath) {
            AvatarStorage.deleteFileQuietly(prevPath)
        }
        repo.prefs.setAvatar(avatarPreset, avatarPhotoPath)
        showToast("Profile avatar updated")
    }

    fun setAutoBillReminders(enabled: Boolean) = viewModelScope.launch {
        repo.prefs.setAutoBillReminders(enabled)
        showToast(if (enabled) "Automatic bill reminders enabled" else "Automatic bill reminders paused")
    }

    // Expenses & Debts
    fun saveExpense(amount: Double, date: String, categoryId: String, note: String, method: String) =
        viewModelScope.launch {
            val exp = ExpenseEntity(
                currencyCode = uiState.value.prefs.currency.code,
                id = newUid("e"),
                amount = amount,
                date = date.ifBlank { todayIso() },
                categoryId = categoryId,
                note = note.trim(),
                method = if (categoryId == "card_payment" && method == "Card") "Bank" else method
            )
            repo.addExpense(exp)
            showToast("Saved ${com.example.data.CurrencyConfig.symbol}${amount.toLong().takeIf { amount % 1.0 == 0.0 } ?: amount}") {
                repo.deleteExpense(exp.id)
            }
        }

    fun updateExpense(expense: ExpenseEntity) = viewModelScope.launch {
        val old = uiState.value.expenses.find { it.id == expense.id }
        repo.addExpense(expense)
        showToast("Expense updated") {
            if (old != null) repo.addExpense(old)
        }
    }

    fun deleteExpense(id: String) = viewModelScope.launch {
        val old = uiState.value.expenses.find { it.id == id } ?: return@launch
        repo.deleteExpense(id)
        showToast("Expense deleted") { repo.addExpense(old) }
    }

    private suspend fun acceptedConnectionFor(person: PersonEntity): com.example.data.CloudConnection? {
        if (repo.ledgerSync == null || !person.verified || person.publicId.isBlank()) return null
        val matches = { connections: List<com.example.data.CloudConnection> ->
            connections.firstOrNull {
                it.status == "accepted" && it.publicId.equals(person.publicId, ignoreCase = true)
            }
        }
        matches(_cloudSocial.value.connections)?.let { return it }

        val token = repo.prefs.sessionToken() ?: return null
        val fresh = try {
            com.example.data.CloudSocialApi.getConnections(token)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        _cloudSocial.update { it.copy(connections = fresh) }
        return matches(fresh)
    }

    fun saveDebt(
        personId: String,
        dir: String,
        amount: Double,
        date: String,
        note: String,
        method: String
    ) = viewModelScope.launch {
        val person = uiState.value.people.find { it.id == personId } ?: return@launch
        // A verified person with an accepted connection represents a shared ledger, not just a
        // private contact. Save locally first-class as pending and queue the same entry to the
        // other user; if the network is unavailable the share queue retains it for retry.
        val connection = acceptedConnectionFor(person)
        val debt = DebtEntity(
            currencyCode = uiState.value.prefs.currency.code,
            id = newUid("d"),
            personId = personId,
            dir = dir,
            amount = amount,
            date = date.ifBlank { todayIso() },
            note = note.trim(),
            method = method,
            verifiedStatus = if (connection == null) "confirmed" else "pending"
        )
        repo.addDebt(debt)
        if (connection == null) {
            showToast("Saved to your private ledger") { repo.deleteDebt(debt.id) }
        } else {
            try {
                val sharedMinor = shareEntryNow(debt, connection)
                if (sharedMinor == null) {
                    showToast("Could not share this entry")
                } else {
                    showToast("Saved and shared with ${connection.displayName}")
                    refreshCloudSocial()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                showToast("Saved; entry will be shared when connected")
            }
        }
        syncLedger()
    }

    fun recordRepayment(payment: DebtEntity) {
        viewModelScope.launch {
            if (repo.recordRepayment(payment)) showToast("Repayment recorded") { repo.deleteDebt(payment.id) }
            else showToast("The outstanding balance changed. Review the payment again.")
        }
    }

    fun verifyDebt(debtId: String) = viewModelScope.launch {
        val debt = uiState.value.debts.find { it.id == debtId } ?: return@launch
        val account = repo.prefs.accountFlow.first()
        val cloudId = debt.sharedPaymentId.ifBlank {
            if (account.isBlank()) "" else com.example.data.sharedEntryId(account, debt.id)
        }
        val shared = _cloudSocial.value.sharedDebts.firstOrNull { it.id == cloudId }
        if (shared == null && debt.sharedPaymentId.isNotBlank()) {
            showToast("Shared entry will update when connected")
            return@launch
        }
        if (shared != null) {
            when (shared.status) {
                "cancelled" -> {
                    showToast("This shared entry was cancelled")
                    return@launch
                }
                "disputed" -> {
                    showToast("Review the shared entry before verifying")
                    return@launch
                }
                "pending" -> {
                    if (shared.createdByMe) {
                        showToast("Waiting for the other person to confirm")
                        return@launch
                    }
                    val token = repo.prefs.sessionToken()
                    if (token == null) {
                        showToast("Sign in to confirm this shared entry")
                        return@launch
                    }
                    try {
                        com.example.data.CloudSocialApi.actOnDebt(token, shared.id, "confirm")
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        showToast(e.message ?: "Could not confirm shared entry")
                        return@launch
                    }
                }
            }
        }
        repo.verifyDebt(debtId)
        showToast("Verified! Home balance updated.")
        if (shared != null) refreshCloudSocial()
    }

    fun updateDebt(updated: DebtEntity) = viewModelScope.launch {
        val old = uiState.value.debts.find { it.id == updated.id }
        repo.addDebt(updated)
        showToast("Entry updated") {
            if (old != null) repo.addDebt(old)
        }
        syncLedger()
    }

    fun deleteDebt(debtId: String) = viewModelScope.launch {
        val old = uiState.value.debts.find { it.id == debtId } ?: return@launch
        repo.deleteDebt(debtId)
        showToast("Entry removed") {
            repo.addDebt(old)
            syncLedger()
        }
        syncLedger()
    }

    // People
    fun addPerson(
        name: String,
        verified: Boolean,
        avatarPreset: String = "",
        avatarPhotoPath: String = "",
        publicId: String = "",
        onCreated: (PersonEntity) -> Unit = {}
    ) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        val cleanId = if (verified) publicId.trim().uppercase() else ""
        val created = repo.addPerson(
            name = name,
            verified = verified,
            avatarPreset = avatarPreset,
            avatarPhotoPath = avatarPhotoPath,
            profileAvatarKey = if (verified) profilePresetForName(name) else "",
            publicId = cleanId
        )
        onCreated(created)
        showToast("Added ${created.name}")
        if (verified && cleanId.isNotBlank() && uiState.value.prefs.signedInEmail.isNotBlank()) {
            val token = repo.prefs.sessionToken()
            if (token != null) {
                runCatching { com.example.data.CloudSocialApi.requestConnection(token, cleanId) }
                    .onSuccess { refreshCloudSocial() }
            }
        }
    }

    fun linkContact(person: PersonEntity, connection: com.example.data.CloudConnection) {
        viewModelScope.launch {
            if (connection.status != "accepted" || connection.publicId.isBlank()) return@launch
            showToast(if (repo.linkContact(person.id, connection.publicId)) "Linked. New entries will be shared."
                else "This account is already linked to a contact.")
        }
    }

    fun remindContact(connection: com.example.data.CloudConnection) {
        viewModelScope.launch {
            val token = repo.prefs.sessionToken() ?: return@launch
            runCatching {
                com.example.data.AccountApi.request("cloud/reminders/${android.net.Uri.encode(connection.userId)}",
                    org.json.JSONObject(), token)
            }.onSuccess { showToast("Reminder sent to ${connection.displayName}"); refreshCloudSocial() }
             .onFailure { showToast("Could not send reminder") }
        }
    }

    /** Queues and sends one entry, returning its minor units (or null for an invalid repayment). */
    private suspend fun shareEntryNow(
        entry: DebtEntity,
        connection: com.example.data.CloudConnection
    ): Long? {
        val account = repo.prefs.accountFlow.first()
        val sync = repo.ledgerSync ?: throw java.io.IOException("Sign in to share entries.")
        val currency = com.example.data.AppCurrency.entries.find { it.code == entry.currencyCode }
            ?: uiState.value.prefs.currency
        val settlement = entry.dir.endsWith("returned")
        // Reuse the id on subsequent attempts. This makes automatic and manual sharing idempotent.
        val requestId = entry.sharedPaymentId.ifBlank { com.example.data.sharedEntryId(account, entry.id) }
        var minor = com.example.data.minorUnits(entry.amount).coerceAtLeast(1L)
        if (settlement && entry.allocationJson.isNotBlank()) {
            val allocations = org.json.JSONObject(entry.allocationJson)
            val shared = _cloudSocial.value.sharedDebts.filter { it.status == "confirmed" &&
                it.currencyCode == currency.code && connection.userId in listOf(it.creditorUserId, it.debtorUserId) }
                .map { it.id }.toSet()
            minor = allocations.keys().asSequence()
                .filter { com.example.data.sharedEntryId(account, it) in shared }
                .sumOf { allocations.getLong(it) }
            if (minor == 0L) return null
        }
        val body = org.json.JSONObject().put("id", requestId).put("counterparty_user_id", connection.userId)
            .put("amount_minor", minor).put("currency_code", currency.code)
        if (settlement) body.put("i_am_payer", entry.dir == "i_returned").put("paid_on", entry.date)
        else body.put("i_am_creditor", entry.dir == "they_owe").put("entry_date", entry.date)
        if (!settlement && entry.note.isNotBlank()) body.put("note", entry.note)
        sync.queueShare(if (settlement) "cloud/settlements" else "cloud/debts", body)
        // Mark the row before sending so an offline failure cannot leave an editable, unguarded
        // copy that could later be shared a second time.
        repo.addDebt(entry.copy(sharedPaymentId = requestId))
        sync.sendQueued()
        return minor
    }

    fun shareEntry(entry: DebtEntity, connection: com.example.data.CloudConnection) {
        viewModelScope.launch {
            try {
                val minor = shareEntryNow(entry, connection)
                if (minor == null) {
                    showToast("No confirmed shared entries in this repayment")
                } else {
                    val currency = com.example.data.AppCurrency.entries.find { it.code == entry.currencyCode }
                        ?: uiState.value.prefs.currency
                    refreshCloudSocial()
                    showToast("Shared ${currency.code} ${minor / 100.0} with ${connection.displayName}")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                showToast("Saved to share when connected")
            }
        }
    }

    suspend fun guestCounts() = repo.ledgerSync?.guestCounts().orEmpty()

    fun updatePersonAvatar(personId: String, avatarPreset: String, avatarPhotoPath: String) =
        viewModelScope.launch {
            val person = uiState.value.people.find { it.id == personId } ?: return@launch
            if (person.verified) return@launch
            val prevPath = person.avatarPhotoPath
            if (prevPath.isNotBlank() && prevPath != avatarPhotoPath) {
                AvatarStorage.deleteFileQuietly(prevPath)
            }
            repo.updatePersonAvatar(personId, avatarPreset, avatarPhotoPath)
            showToast("Avatar updated for ${person.name}")
        }

    fun deletePerson(personId: String) = viewModelScope.launch {
        val person = uiState.value.people.find { it.id == personId }
        if (person != null && person.avatarPhotoPath.isNotBlank()) {
            AvatarStorage.deleteFileQuietly(person.avatarPhotoPath)
        }
        repo.deletePerson(personId)
        showToast("Person deleted")
    }

    // Subscriptions
    fun addSubscription(name: String, amount: Double, cycle: String, nextDue: String) =
        viewModelScope.launch {
            repo.addSubscription(
                SubscriptionEntity(
                    currencyCode = uiState.value.prefs.currency.code,
                    id = newUid("s"),
                    name = name.trim(),
                    amount = amount,
                    cycle = cycle,
                    nextDue = nextDue.ifBlank { todayIso(30) }
                )
            )
            showToast("Subscription saved")
        }

    fun markSubscriptionPaid(sub: SubscriptionEntity) = viewModelScope.launch {
        val nextDue = com.example.data.nextRenewal(sub)
        val expense = ExpenseEntity("sub_${sub.id}_${sub.nextDue}", sub.amount, todayIso(),
            "subscriptions", sub.name, "UPI", currencyCode = sub.currencyCode)
        if (repo.paySubscription(sub, nextDue, expense)) {
            showToast("Paid ${sub.name}") { repo.reverseSubscription(sub, nextDue, expense.id) }
        }
    }

    fun skipRenewal(sub: SubscriptionEntity) { viewModelScope.launch {
        if (repo.skipRenewal(sub) == 1) showToast("Renewal skipped")
    } }

    fun reverseRenewal(sub: SubscriptionEntity, expenseId: String) { viewModelScope.launch {
        val previous = expenseId.substringAfterLast('_')
        if (com.example.data.nextRenewal(sub, previous) == sub.nextDue)
            repo.reverseSubscription(sub.copy(nextDue = previous), sub.nextDue, expenseId)
    } }

    fun reverseEmi(loan: LoanEntity, expense: ExpenseEntity) { viewModelScope.launch {
        val earlier = com.example.data.previousInstallment(loan, expense) ?: return@launch
        repo.reverseInstallment(loan, earlier, expense.id)
    } }

    fun toggleSubscriptionPaused(sub: SubscriptionEntity) = viewModelScope.launch {
        repo.pauseRenewal(sub.id, !sub.paused)
        showToast(if (!sub.paused) "${sub.name} paused" else "${sub.name} resumed")
    }

    fun updateSubscription(sub: SubscriptionEntity) = viewModelScope.launch {
        repo.updateSubscription(sub)
        showToast("Subscription updated")
    }

    fun deleteSubscription(id: String) = viewModelScope.launch {
        repo.deleteSubscription(id)
        showToast("Subscription deleted")
    }

    // Loans
    fun addLoan(name: String, principal: Double, rate: Double, tenure: Int, firstEmiDate: String) =
        viewModelScope.launch {
            repo.addLoan(
                LoanEntity(
                    currencyCode = uiState.value.prefs.currency.code,
                    id = newUid("l"),
                    name = name.trim(),
                    principal = principal,
                    rate = rate,
                    tenure = tenure.coerceAtLeast(1),
                    firstEmiDate = firstEmiDate.ifBlank { todayIso(7) }
                )
            )
            showToast("EMI loan saved")
        }

    fun payExtraPrincipal(loan: LoanEntity, amount: Long, revised: LoanEntity) {
        viewModelScope.launch {
            val payment = ExpenseEntity(newUid("principal"), amount / 100.0, todayIso(), "emi",
                "${loan.name} · Extra principal", "Bank", currencyCode = loan.currencyCode, principalPaid = amount / 100.0)
            showToast(if (repo.payExtraPrincipal(loan, revised, payment)) "Principal payment recorded"
                else "Loan changed. Review the updated balance.")
        }
    }

    fun markEmiPaid(loan: LoanEntity, payment: Double) = viewModelScope.launch {
        val next = loan.schedule()
            .rows.getOrNull(loan.paidCount) ?: return@launch
        val paid = com.example.data.minorUnits(loan.installmentPaid)
        val amount = com.example.data.minorUnits(payment)
        val remaining = com.example.data.minorUnits(next.emi) - paid
        if (amount !in 1..remaining) return@launch
        val interest = minOf(amount, (com.example.data.minorUnits(next.interest) - paid).coerceAtLeast(0L))
        val complete = amount == remaining
        val updated = loan.copy(paidCount = loan.paidCount + if (complete) 1 else 0,
            installmentPaid = if (complete) 0.0 else (paid + amount) / 100.0)
        val expense = ExpenseEntity("emi_${loan.id}_${next.index}_${paid}", amount / 100.0,
            todayIso(), "emi", "${loan.name} EMI #${next.index}", "Bank",
            currencyCode = loan.currencyCode, principalPaid = (amount - interest) / 100.0)
        if (repo.payInstallment(loan, updated, expense)) {
            showToast("Recorded payment on EMI #${next.index}") { repo.reverseInstallment(updated, loan, expense.id) }
        }
    }

    fun updateLoan(loan: LoanEntity) = viewModelScope.launch {
        repo.updateLoan(loan)
        showToast("EMI loan updated")
    }

    fun deleteLoan(id: String) = viewModelScope.launch {
        repo.deleteLoan(id)
        showToast("EMI loan deleted")
    }

    // Split Groups
    fun createGroup(
        name: String,
        type: String,
        icon: String,
        members: List<String>,
        splitPreference: String,
        onCreated: (GroupEntity) -> Unit
    ) = viewModelScope.launch {
        val cleanMembers = members.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val group = GroupEntity(
            id = newUid("g"),
            name = name.trim().ifEmpty { "$type group" },
            type = type,
            icon = icon,
            membersCsv = cleanMembers.joinToString("||"),
            splitPreference = splitPreference
        )
        repo.addGroup(group)
        onCreated(group)
    }

    fun updateGroup(group: GroupEntity) { viewModelScope.launch { repo.addGroup(group) } }

    fun deleteGroup(groupId: String) = viewModelScope.launch {
        repo.deleteGroup(groupId)
        showToast("Group deleted")
    }

    fun addGroupItem(
        groupId: String,
        mode: String,
        title: String,
        category: String,
        amount: Double,
        paidBy: String,
        splitWith: List<String>,
        shares: List<Long>,
        dateLabel: String = todayIso()
    ) = viewModelScope.launch {
        val item = GroupItemEntity(
                currencyCode = uiState.value.prefs.currency.code,
            id = newUid("gi"),
            groupId = groupId,
            mode = mode,
            title = title.trim().ifEmpty { if (mode == "loan") "Loan" else category },
            category = category,
            amount = amount,
            paidBy = paidBy,
            splitWithCsv = splitWith.joinToString("||"),
            shareMinorCsv = shares.joinToString(","),
            dateLabel = dateLabel
        )
        repo.addGroupItem(item)
        showToast(if (mode == "loan") "Loan recorded" else "Expense split!")
    }

    fun deleteGroupItem(itemId: String) = viewModelScope.launch {
        repo.deleteGroupItem(itemId)
        showToast("Deleted")
    }

    fun recordGroupSettlement(groupId: String, memberName: String, signedOwedToYou: Double) =
        viewModelScope.launch {
            val isMemberOwesYou = signedOwedToYou > 0
            val item = GroupItemEntity(
                currencyCode = uiState.value.prefs.currency.code,
                id = newUid("gi"),
                groupId = groupId,
                mode = "loan",
                title = "Settled payment",
                category = "Settlement",
                amount = kotlin.math.abs(signedOwedToYou),
                paidBy = if (isMemberOwesYou) memberName else "You",
                splitWithCsv = if (isMemberOwesYou) "You" else memberName,
                dateLabel = todayIso()
            )
            repo.addGroupItem(item)
            showToast("Recorded payment with $memberName") { repo.deleteGroupItem(item.id) }
        }

    // Export & Reset
    fun generateExportCsv(startDateIso: String? = null, endDateIso: String? = null): String {
        val s = uiState.value
        return buildExportCsv(
            people = s.people,
            debts = s.debts,
            expenses = s.expenses,
            subscriptions = s.subscriptions,
            loans = s.loans,
            groups = s.groups,
            groupItems = s.groupItems,
            startDateIso = startDateIso,
            endDateIso = endDateIso
        )
    }

    // JSON Backup Export & Import
    fun exportBackupToUri(contentResolver: ContentResolver, uri: Uri, password: String?) {
        val snapshot = uiState.value
        viewModelScope.launch {
            val saved = runCatching {
                val json = withContext(Dispatchers.Default) {
                    BackupManager.encode(
                        prefs = snapshot.prefs,
                        people = snapshot.people,
                        debts = snapshot.debts,
                        expenses = snapshot.expenses,
                        subscriptions = snapshot.subscriptions,
                        loans = snapshot.loans,
                        groups = snapshot.groups,
                        groupItems = snapshot.groupItems
                    )
                }
                val payload = withContext(Dispatchers.Default) {
                    val output = if (password == null) json else com.example.data.PortableBackup.encrypt(json, password.toCharArray())
                    output.toByteArray(Charsets.UTF_8).also { require(it.size <= com.example.data.MAX_BACKUP_BYTES) }
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(payload)
                        out.flush()
                    } ?: error("Cannot open output stream")
                }
            }.isSuccess
            showToast(if (saved) "Backup saved" else "Unable to save backup")
        }
    }

    private val _lockedBackup = MutableStateFlow<String?>(null)
    val lockedBackup = _lockedBackup.asStateFlow()
    fun dismissLockedBackup() { _lockedBackup.value = null }
    fun unlockBackup(password: String) = viewModelScope.launch {
        val raw = _lockedBackup.value ?: return@launch
        val result = withContext(Dispatchers.Default) {
            runCatching { BackupManager.parse(com.example.data.PortableBackup.decrypt(raw, password.toCharArray())) }
        }.getOrNull()
        if (result is BackupParseResult.Success) {
            _lockedBackup.value = null
            _pendingImportBackup.value = result.backup
        } else showToast("Could not unlock backup. Check the password and file.")
    }

    fun previewBackupFromUri(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BackupManager.readBoundedUtf8(stream)
                    }
                }.getOrNull()
            }
            if (raw == null) {
                showToast("Could not read backup file (missing or over 5 MB)")
                return@launch
            }
            if (withContext(Dispatchers.Default) { com.example.data.PortableBackup.protected(raw) }) {
                _lockedBackup.value = raw
                return@launch
            }
            when (val result = withContext(Dispatchers.Default) { BackupManager.parse(raw) }) {
                is BackupParseResult.Success -> _pendingImportBackup.value = result.backup
                is BackupParseResult.Error -> showToast(result.message)
            }
        }
    }

    fun importKhatabook(
        preview: com.example.data.KhatabookImportPreview,
        onComplete: (com.example.data.KhatabookImportResult) -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                repo.importKhatabook(preview)
            }.onSuccess { result ->
                val message = if (result.newPeopleCount == 0 && result.newDebtsCount == 0) {
                    "Already up to date — no new Khatabook entries"
                } else {
                    "Imported ${result.newPeopleCount} people, ${result.newDebtsCount} entries"
                }
                showToast(message)
                syncLedger()
                onComplete(result)
            }.onFailure {
                showToast("Could not import Khatabook data")
            }
        }
    }

    fun confirmImportBackup(replace: Boolean) {
        val backup = _pendingImportBackup.value ?: return
        _pendingImportBackup.value = null
        viewModelScope.launch {
            runCatching {
                repo.restoreBackup(backup, replace)
            }.onSuccess {
                showToast("Backup restored")
            }.onFailure {
                showToast("Failed to restore backup")
            }
        }
    }

    fun cancelImportBackup() {
        _pendingImportBackup.value = null
    }

    // Toast & Paper Plane
    fun showToast(text: String, undoAction: (suspend () -> Unit)? = null) {
        val id = System.currentTimeMillis()
        _toast.value = ToastMessage(id = id, text = text, undoAction = undoAction)
        viewModelScope.launch {
            delay(if (undoAction != null) 4500L else 2400L)
            if (_toast.value?.id == id) _toast.value = null
        }
    }

    fun triggerUndo() {
        val action = _toast.value?.undoAction ?: return
        _toast.value = null
        viewModelScope.launch { action() }
    }

    fun dismissToast() {
        _toast.value = null
    }

    private fun triggerPlane(text: String) {
        if (uiState.value.prefs.reducedMotion) {
            showToast(text)
            return
        }
        val id = System.currentTimeMillis()
        _planeEvent.value = PlaneEvent(id = id, text = text)
        viewModelScope.launch {
            delay(1250L)
            if (_planeEvent.value?.id == id) _planeEvent.value = null
        }
    }

    // App Lock & Language
    fun enableAppLock(pin: String, enableBiometric: Boolean) = viewModelScope.launch {
        repo.prefs.enableAppLockWithPin(pin, enableBiometric)
        showToast("App lock enabled")
    }

    fun updateAppLockPin(pin: String) = viewModelScope.launch {
        repo.prefs.updateAppLockPin(pin)
        showToast("PIN updated")
    }

    fun setAppLockBiometric(enabled: Boolean) = viewModelScope.launch {
        repo.prefs.setAppLockBiometric(enabled)
    }

    fun disableAppLock() = viewModelScope.launch {
        repo.prefs.disableAppLock()
        showToast("App lock turned off")
    }

    fun setAppLanguage(language: com.example.data.AppLanguage) = viewModelScope.launch {
        repo.prefs.setAppLanguage(language)
        repo.updateCloudLanguage(language)
    }
}
