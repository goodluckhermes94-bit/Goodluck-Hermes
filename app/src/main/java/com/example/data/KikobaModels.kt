package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "MEMBER",
    val linkedMemberId: String = "",
    val preferredLang: String = "EN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isAdminRole: Boolean get() = role == "ADMIN"
}

@Keep
@IgnoreExtraProperties
data class GroupConfig(
    @DocumentId val id: String = "",
    val groupName: String = "KIKOBA Manager",
    val currency: String = "TZS",
    val contributionAmountTzs: Long = 5_000L,
    val deadlineDayOfWeek: Long = 7L,
    val deadlineHour: Long = 18L,
    val finePerDayTzs: Long = 500L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GroupSummary(
    @DocumentId val id: String = "",
    val totalContributionsTzs: Long = 0L,
    val totalFinesCollectedTzs: Long = 0L,
    val outstandingFinesTzs: Long = 0L,
    val totalLoansIssuedTzs: Long = 0L,
    val totalLoansRepaidTzs: Long = 0L,
    val outstandingLoanBalanceTzs: Long = 0L,
    val availableCashBalanceTzs: Long = 0L,
    val currentWeekTargetTzs: Long = 60_000L,
    val currentWeekCollectedTzs: Long = 0L,
    val currentWeekPaidCount: Long = 0L,
    val totalMembers: Long = 12L,
    val currentCycleWeek: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val totalMoneyCollectedTzs: Long get() = totalContributionsTzs + totalFinesCollectedTzs
}

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val memberCode: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val linkedUid: String = "unlinked",
    val status: String = "ACTIVE",
    val totalContributionsTzs: Long = 0L,
    val outstandingFinesTzs: Long = 0L,
    val paidFinesTzs: Long = 0L,
    val totalLoansBorrowedTzs: Long = 0L,
    val outstandingLoanBalanceTzs: Long = 0L,
    val missedWeeksCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Contribution(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberUid: String = "unlinked",
    val cycleWeek: String = "",
    val dueDateMs: Long = 0L,
    val amountDueTzs: Long = 5_000L,
    val amountPaidTzs: Long = 0L,
    val lateDays: Long = 0L,
    val autoFineTzs: Long = 0L,
    val status: String = "CONFIRMED",
    val paymentMethod: String = "M-Pesa",
    val referenceNote: String = "",
    val paidAtMs: Long = 0L,
    val confirmedByUid: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Fine(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberUid: String = "unlinked",
    val sourceType: String = "LATE_CONTRIBUTION",
    val referenceId: String = "",
    val cycleWeek: String = "",
    val reason: String = "",
    val daysLate: Long = 0L,
    val amountTzs: Long = 0L,
    val amountPaidTzs: Long = 0L,
    val status: String = "UNPAID",
    val paidAtMs: Long = 0L,
    val confirmedByUid: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val unpaidBalanceTzs: Long get() = (amountTzs - amountPaidTzs).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberUid: String = "unlinked",
    val principalTzs: Long = 0L,
    val interestRatePct: Double = 0.0,
    val totalPayableTzs: Long = 0L,
    val amountRepaidTzs: Long = 0L,
    val outstandingBalanceTzs: Long = 0L,
    val purpose: String = "",
    val issuedDateMs: Long = 0L,
    val dueDateMs: Long = 0L,
    val status: String = "ACTIVE",
    val issuedByUid: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Repayment(
    @DocumentId val id: String = "",
    val loanId: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberUid: String = "unlinked",
    val amountTzs: Long = 0L,
    val paymentMethod: String = "M-Pesa",
    val note: String = "",
    val paidAtMs: Long = 0L,
    val status: String = "CONFIRMED",
    val confirmedByUid: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PeerLoan(
    @DocumentId val id: String = "",
    val lenderMemberId: String = "",
    val lenderName: String = "",
    val lenderUid: String = "unlinked",
    val borrowerMemberId: String = "",
    val borrowerName: String = "",
    val borrowerUid: String = "unlinked",
    val amountTzs: Long = 0L,
    val amountRepaidTzs: Long = 0L,
    val outstandingTzs: Long = 0L,
    val dueDateMs: Long = 0L,
    val note: String = "",
    val status: String = "ACTIVE",
    val recordedByUid: String = "",
    val reversalReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val txType: String = "CONTRIBUTION",
    val direction: String = "IN",
    val memberId: String = "",
    val memberName: String = "",
    val memberUid: String = "unlinked",
    val amountTzs: Long = 0L,
    val referenceId: String = "",
    val description: String = "",
    val status: String = "POSTED",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleSw: String = "",
    val bodyEn: String = "",
    val bodySw: String = "",
    val category: String = "SUNDAY_REMINDER",
    val memberId: String = "",
    val memberUid: String = "unlinked",
    val recipientScope: String = "GROUP",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
