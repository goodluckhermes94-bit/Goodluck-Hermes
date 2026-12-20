package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLang
import com.example.core.KikobaCalculator
import com.example.core.SundayCycle
import com.example.data.AuditLog
import com.example.data.Contribution
import com.example.data.FinancialTransaction
import com.example.data.Fine
import com.example.data.GroupConfig
import com.example.data.GroupSummary
import com.example.data.KikobaRepository
import com.example.data.Loan
import com.example.data.Member
import com.example.data.NotificationItem
import com.example.data.PeerLoan
import com.example.data.Repayment
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.unwrapFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KikobaDashboardSnapshot(
    val profile: UserProfile,
    val config: GroupConfig,
    val summary: GroupSummary,
    val members: List<Member>,
    val contributions: List<Contribution>,
    val fines: List<Fine>,
    val loans: List<Loan>,
    val repayments: List<Repayment>,
    val peerLoans: List<PeerLoan>,
    val transactions: List<FinancialTransaction>,
    val auditLogs: List<AuditLog>,
    val notifications: List<NotificationItem>,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class KikobaViewModel(
    private val repository: KikobaRepository,
    private val currentUserId: String,
    initialLang: AppLang,
) : ViewModel() {

    private val _language = MutableStateFlow(initialLang)
    val language: StateFlow<AppLang> = _language.asStateFlow()

    private val _selectedCycle = MutableStateFlow(KikobaCalculator.currentAndRecentSundays(1).first())
    val selectedCycle: StateFlow<SundayCycle> = _selectedCycle.asStateFlow()

    private val _profileState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile>> = _profileState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val recentCycles: List<SundayCycle> = KikobaCalculator.currentAndRecentSundays(8)

    private val isAdminFlow = _profileState.map { state ->
        (state as? UiState.Success)?.data?.isAdminRole == true
    }

    val membersState: StateFlow<List<Member>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeMembers(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val groupConfig: StateFlow<GroupConfig> = repository.observeGroupConfig()
        .catch { handleStreamError(it) { emit(GroupConfig()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GroupConfig())

    val groupSummary: StateFlow<GroupSummary> = repository.observeGroupSummary()
        .catch { handleStreamError(it) { emit(GroupSummary()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GroupSummary())

    val contributions: StateFlow<List<Contribution>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeContributions(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val fines: StateFlow<List<Fine>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeFines(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val loans: StateFlow<List<Loan>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeLoans(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val repayments: StateFlow<List<Repayment>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeRepayments(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val peerLoans: StateFlow<List<PeerLoan>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observePeerLoans(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val transactions: StateFlow<List<FinancialTransaction>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeTransactions(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = isAdminFlow
        .flatMapLatest { isAdmin ->
            if (isAdmin) repository.observeAuditLogs() else flowOf(emptyList())
        }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = isAdminFlow
        .flatMapLatest { isAdmin -> repository.observeNotifications(isAdmin, currentUserId) }
        .catch { handleStreamError(it) { emit(emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        bootstrapSession()
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            _profileState.value = UiState.Loading
            val res = repository.ensureUserProfile(_language.value.name)
            res.fold(
                onSuccess = { profile ->
                    _profileState.value = UiState.Success(profile)
                    val savedLang = if (profile.preferredLang == "SW") AppLang.SW else AppLang.EN
                    _language.value = savedLang
                },
                onFailure = { err ->
                    _profileState.value = UiState.Error(err.localizedMessage ?: "Failed to load profile")
                }
            )
        }
    }

    fun retryBootstrap() = bootstrapSession()

    fun toggleLanguage(lang: AppLang) {
        _language.value = lang
        viewModelScope.launch {
            repository.updatePreferredLanguage(lang.name)
        }
    }

    fun selectCycle(cycle: SundayCycle) {
        _selectedCycle.value = cycle
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun notifyMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun seedFoundingMembers() = runAction("12 members registered!") {
        repository.seedFoundingMembersAndDefaults()
    }

    fun updateGroupRules(
        groupName: String,
        contributionAmountTzs: Long,
        deadlineHour: Long,
        finePerDayTzs: Long,
    ) = runAction("Group rules updated") {
        repository.updateGroupConfig(groupName, contributionAmountTzs, deadlineHour, finePerDayTzs)
    }

    fun addMember(fullName: String, phone: String, email: String) = runAction("Member added") {
        repository.addMember(fullName, phone, email)
    }

    fun updateMember(memberId: String, fullName: String, phone: String, email: String, status: String) =
        runAction("Member updated") {
            repository.updateMemberDetails(memberId, fullName, phone, email, status)
        }

    fun confirmContribution(
        member: Member,
        cycle: SundayCycle,
        amountPaidTzs: Long,
        paymentMethod: String,
        note: String,
    ) = runAction("Contribution confirmed for ${member.fullName}") {
        val cfg = groupConfig.value
        repository.confirmContribution(
            member = member,
            cycleWeek = cycle.cycleWeek,
            deadlineMs = cycle.deadlineMs,
            amountDueTzs = cfg.contributionAmountTzs,
            amountPaidTzs = amountPaidTzs,
            finePerDayTzs = cfg.finePerDayTzs,
            paymentMethod = paymentMethod,
            referenceNote = note,
        )
    }

    fun reverseContribution(contribution: Contribution, reason: String) =
        runAction("Contribution reversed (audit logged)") {
            repository.reverseContribution(contribution, reason)
        }

    fun addManualFine(member: Member, reason: String, amountTzs: Long) =
        runAction("Fine recorded for ${member.fullName}") {
            repository.addManualFine(
                member = member,
                cycleWeek = _selectedCycle.value.cycleWeek,
                reason = reason,
                amountTzs = amountTzs,
            )
        }

    fun payFine(fine: Fine, amountTzs: Long) =
        runAction("Fine payment confirmed") {
            repository.recordFinePayment(fine, amountTzs)
        }

    fun waiveFine(fine: Fine, reason: String) =
        runAction("Fine waived (audit logged)") {
            repository.waiveFine(fine, reason)
        }

    fun issueLoan(
        member: Member,
        principalTzs: Long,
        interestRatePct: Double,
        purpose: String,
        dueDateMs: Long,
    ) = runAction("Loan issued to ${member.fullName}") {
        repository.issueLoan(
            member = member,
            principalTzs = principalTzs,
            interestRatePct = interestRatePct,
            purpose = purpose,
            dueDateMs = dueDateMs,
            availableCashTzs = groupSummary.value.availableCashBalanceTzs,
        )
    }

    fun recordRepayment(loan: Loan, amountTzs: Long, paymentMethod: String, note: String) =
        runAction("Repayment recorded for ${loan.memberName}") {
            repository.recordLoanRepayment(loan, amountTzs, paymentMethod, note)
        }

    fun reverseLoan(loan: Loan, reason: String) =
        runAction("Loan reversed (audit logged)") {
            repository.reverseLoan(loan, reason)
        }

    fun recordPeerLoan(lender: Member, borrower: Member, amountTzs: Long, dueDateMs: Long, note: String) =
        runAction("Member-to-member loan recorded") {
            repository.recordPeerLoan(lender, borrower, amountTzs, dueDateMs, note)
        }

    fun repayPeerLoan(peerLoan: PeerLoan, amountTzs: Long) =
        runAction("Peer loan repayment recorded") {
            repository.repayPeerLoan(peerLoan, amountTzs)
        }

    fun sendSundayReminder() = runAction("Sunday reminder sent to group") {
        val cfg = groupConfig.value
        val amt = com.example.core.TzsFormatter.format(cfg.contributionAmountTzs)
        val fine = com.example.core.TzsFormatter.format(cfg.finePerDayTzs)
        repository.sendGroupReminder(
            titleEn = "Sunday Contribution Reminder",
            titleSw = "Ukumbusho wa Mchango wa Jumapili",
            bodyEn = "Please pay your weekly $amt contribution before Sunday ${cfg.deadlineHour}:00 EAT to avoid the $fine/day late fine.",
            bodySw = "Tafadhali lipa mchango wako wa wiki wa $amt kabla ya Jumapili saa ${cfg.deadlineHour}:00 EAT kuepuka faini ya $fine/siku.",
            category = "SUNDAY_REMINDER",
        )
    }

    fun sendCustomNotification(title: String, message: String, category: String) =
        runAction("Notification sent") {
            repository.sendGroupReminder(
                titleEn = title.trim(),
                titleSw = title.trim(),
                bodyEn = message.trim(),
                bodySw = message.trim(),
                category = category,
            )
        }

    private fun runAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block().fold(
                    onSuccess = { _snackbarMessage.value = successMsg },
                    onFailure = { err -> _snackbarMessage.value = err.localizedMessage ?: "Action failed" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun handleStreamError(error: Throwable, emitFallback: suspend () -> Unit) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = unwrapFirestoreError(error)
        _snackbarMessage.value = root.localizedMessage
        emitFallback()
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
