package com.example.data

import com.example.core.KikobaCalculator
import com.example.core.TzsFormatter
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class KikobaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUser(): FirebaseUser =
        auth.currentUser ?: throw IllegalStateException("User must be signed in with Google.")

    private fun requireUserId(): String = requireUser().uid

    private fun newId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

    // --- BOOTSTRAP PROFILE & ADMIN CHECK ---
    suspend fun ensureUserProfile(preferredLang: String): Result<UserProfile> {
        val user = try {
            requireUser()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uid = user.uid
        val path = "user_profiles/$uid"
        return try {
            val isBootstrappedAdmin =
                user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
            val adminDocExists = if (isBootstrappedAdmin) {
                true
            } else {
                try {
                    db.collection("admins").document(uid).get().await().exists()
                } catch (_: Exception) {
                    false
                }
            }
            val effectiveRole = if (adminDocExists) "ADMIN" else "MEMBER"

            val profileRef = db.collection("user_profiles").document(uid)
            val snap = profileRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to (user.displayName?.take(120)?.ifBlank { null } ?: user.email?.substringBefore("@") ?: "Member"),
                    "email" to (user.email ?: "").take(200),
                    "role" to effectiveRole,
                    "preferredLang" to if (preferredLang == "SW") "SW" else "EN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                profileRef.set(payload).await()
            } else if (isBootstrappedAdmin && snap.getString("role") != "ADMIN") {
                profileRef.update(
                    mapOf(
                        "role" to "ADMIN",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val updated = profileRef.get().await().toObject(UserProfile::class.java, est)
                ?: UserProfile(uid = uid, displayName = user.displayName ?: "Member", email = user.email ?: "", role = effectiveRole, preferredLang = preferredLang)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(lang: String): Result<Unit> {
        var path = "user_profiles"
        return try {
            val uid = requireUserId()
            val ref = db.collection("user_profiles").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "preferredLang" to if (lang == "SW") "SW" else "EN",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME STREAMS (ALL AUTH-GATED & QUERY-ALIGNED) ---
    fun observeGroupConfig(): Flow<GroupConfig> =
        db.collection("group_config").document("rules")
            .snapshots()
            .map { snap -> snap.toObject(GroupConfig::class.java, est) ?: GroupConfig() }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr !is FirebaseFirestoreException && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr, OperationType.GET, "group_config/rules")
                emit(GroupConfig())
            }

    fun observeGroupSummary(): Flow<GroupSummary> =
        db.collection("group_summary").document("current")
            .snapshots()
            .map { snap ->
                snap.toObject(GroupSummary::class.java, est)
                    ?: GroupSummary(currentCycleWeek = KikobaCalculator.currentAndRecentSundays(1).first().cycleWeek)
            }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr !is FirebaseFirestoreException && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(fsErr, OperationType.GET, "group_summary/current")
                emit(GroupSummary(currentCycleWeek = KikobaCalculator.currentAndRecentSundays(1).first().cycleWeek))
            }

    fun observeMembers(isAdmin: Boolean, uid: String): Flow<List<Member>> {
        val query = if (isAdmin) {
            db.collection("members")
        } else {
            db.collection("members").whereEqualTo("linkedUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Member::class.java, est)
                    .sortedBy { it.memberCode.ifBlank { it.fullName } }
            }
            .logFlowError("members", uid)
    }

    fun observeContributions(isAdmin: Boolean, uid: String): Flow<List<Contribution>> {
        val query = if (isAdmin) {
            db.collection("contributions")
        } else {
            db.collection("contributions").whereEqualTo("memberUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Contribution::class.java, est)
                    .sortedByDescending { it.paidAtMs.takeIf { ms -> ms > 0 } ?: it.dueDateMs }
            }
            .logFlowError("contributions", uid)
    }

    fun observeFines(isAdmin: Boolean, uid: String): Flow<List<Fine>> {
        val query = if (isAdmin) {
            db.collection("fines")
        } else {
            db.collection("fines").whereEqualTo("memberUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Fine::class.java, est)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFlowError("fines", uid)
    }

    fun observeLoans(isAdmin: Boolean, uid: String): Flow<List<Loan>> {
        val query = if (isAdmin) {
            db.collection("loans")
        } else {
            db.collection("loans").whereEqualTo("memberUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Loan::class.java, est)
                    .sortedByDescending { it.issuedDateMs }
            }
            .logFlowError("loans", uid)
    }

    fun observeRepayments(isAdmin: Boolean, uid: String): Flow<List<Repayment>> {
        val query = if (isAdmin) {
            db.collection("repayments")
        } else {
            db.collection("repayments").whereEqualTo("memberUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Repayment::class.java, est)
                    .sortedByDescending { it.paidAtMs }
            }
            .logFlowError("repayments", uid)
    }

    fun observePeerLoans(isAdmin: Boolean, uid: String): Flow<List<PeerLoan>> {
        if (isAdmin) {
            return db.collection("peer_loans").snapshots()
                .map { snap -> snap.toObjects(PeerLoan::class.java, est).sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
                .logFlowError("peer_loans", uid)
        }
        val asLender = db.collection("peer_loans").whereEqualTo("lenderUid", uid).snapshots()
            .map { it.toObjects(PeerLoan::class.java, est) }
        val asBorrower = db.collection("peer_loans").whereEqualTo("borrowerUid", uid).snapshots()
            .map { it.toObjects(PeerLoan::class.java, est) }
        return combine(asLender, asBorrower) { l, b ->
            (l + b).distinctBy { it.id }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }.logFlowError("peer_loans", uid)
    }

    fun observeTransactions(isAdmin: Boolean, uid: String): Flow<List<FinancialTransaction>> {
        val query = if (isAdmin) {
            db.collection("transactions")
        } else {
            db.collection("transactions").whereEqualTo("memberUid", uid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(FinancialTransaction::class.java, est)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFlowError("transactions", uid)
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        db.collection("audit_logs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, est)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFlowError("audit_logs", uid)
            .collect { emit(it) }
    }

    fun observeNotifications(isAdmin: Boolean, uid: String): Flow<List<NotificationItem>> {
        if (isAdmin) {
            return db.collection("notifications").snapshots()
                .map { snap -> snap.toObjects(NotificationItem::class.java, est).sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
                .logFlowError("notifications", uid)
        }
        val groupNotifs = db.collection("notifications").whereEqualTo("recipientScope", "GROUP").snapshots()
            .map { it.toObjects(NotificationItem::class.java, est) }
        val personalNotifs = db.collection("notifications").whereEqualTo("memberUid", uid).snapshots()
            .map { it.toObjects(NotificationItem::class.java, est) }
        return combine(groupNotifs, personalNotifs) { g, p ->
            (g + p).distinctBy { it.id }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }.logFlowError("notifications", uid)
    }

    private fun <T> Flow<T>.logFlowError(path: String, uid: String): Flow<T> = this.catch { error ->
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = fsErr ?: (error as? Exception)
        if (root != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(root, OperationType.LIST, path)
        }
        throw error
    }

    // --- ADMIN SEEDING & CONFIGURATION ---
    suspend fun seedFoundingMembersAndDefaults(): Result<Unit> {
        return try {
            val user = requireUser()
            val batch = db.batch()
            val currentWeek = KikobaCalculator.currentAndRecentSundays(1).first().cycleWeek

            val configRef = db.collection("group_config").document("rules")
            val configSnap = configRef.get().await()
            if (!configSnap.exists()) {
                batch.set(
                    configRef,
                    mapOf(
                        "groupName" to "KIKOBA Manager",
                        "currency" to "TZS",
                        "contributionAmountTzs" to KikobaCalculator.DEFAULT_CONTRIBUTION_TZS,
                        "deadlineDayOfWeek" to 7L,
                        "deadlineHour" to KikobaCalculator.DEFAULT_DEADLINE_HOUR_EAT.toLong(),
                        "finePerDayTzs" to KikobaCalculator.DEFAULT_FINE_PER_DAY_TZS,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            val existingMembers = db.collection("members").get().await().documents.map { it.id }.toSet()
            var seededCount = 0
            KikobaCalculator.FOUNDING_MEMBERS.forEach { (id, codeAndName) ->
                if (id !in existingMembers) {
                    val (code, name) = codeAndName
                    batch.set(
                        db.collection("members").document(id),
                        mapOf(
                            "memberCode" to code,
                            "fullName" to name,
                            "phone" to "",
                            "email" to "",
                            "linkedUid" to KikobaCalculator.UNLINKED_UID,
                            "status" to "ACTIVE",
                            "totalContributionsTzs" to 0L,
                            "outstandingFinesTzs" to 0L,
                            "paidFinesTzs" to 0L,
                            "totalLoansBorrowedTzs" to 0L,
                            "outstandingLoanBalanceTzs" to 0L,
                            "missedWeeksCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    seededCount++
                }
            }

            val summaryRef = db.collection("group_summary").document("current")
            if (!summaryRef.get().await().exists()) {
                batch.set(
                    summaryRef,
                    mapOf(
                        "totalContributionsTzs" to 0L,
                        "totalFinesCollectedTzs" to 0L,
                        "outstandingFinesTzs" to 0L,
                        "totalLoansIssuedTzs" to 0L,
                        "totalLoansRepaidTzs" to 0L,
                        "outstandingLoanBalanceTzs" to 0L,
                        "availableCashBalanceTzs" to 0L,
                        "currentWeekTargetTzs" to (12L * KikobaCalculator.DEFAULT_CONTRIBUTION_TZS),
                        "currentWeekCollectedTzs" to 0L,
                        "currentWeekPaidCount" to 0L,
                        "totalMembers" to 12L,
                        "currentCycleWeek" to currentWeek,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (seededCount > 0) {
                val notifId = newId("notif")
                batch.set(
                    db.collection("notifications").document(notifId),
                    mapOf(
                        "titleEn" to "Welcome to KIKOBA Manager",
                        "titleSw" to "Karibu KIKOBA Manager",
                        "bodyEn" to "All 12 founding members are registered. Sunday contributions are TZS 5,000 by 6:00 PM EAT (TZS 500/day late fine).",
                        "bodySw" to "Wanachama 12 wamesajiliwa. Michango ya Jumapili ni TZS 5,000 kabla ya saa 12:00 jioni (faini TZS 500/siku).",
                        "category" to "SUNDAY_REMINDER",
                        "memberId" to "GROUP",
                        "memberUid" to KikobaCalculator.UNLINKED_UID,
                        "recipientScope" to "GROUP",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    db.collection("audit_logs").document(newId("audit")),
                    auditPayload(
                        action = "SEED_MEMBERS",
                        entityType = "members",
                        entityId = "founding_12",
                        summary = "Initialized $seededCount founding members and group rules",
                        actorUid = user.uid,
                        actorEmail = user.email ?: "",
                        newValue = "$seededCount members registered",
                    )
                )
            }

            batch.commit().await()
            recomputeAndPersistAggregates()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "members")
            Result.failure(e)
        }
    }

    suspend fun updateGroupConfig(
        groupName: String,
        contributionAmountTzs: Long,
        deadlineHour: Long,
        finePerDayTzs: Long,
    ): Result<Unit> = runCatchingFs(OperationType.UPDATE, "group_config/rules") {
        val user = requireUser()
        require(groupName.isNotBlank() && groupName.length <= 80) { "Invalid group name" }
        require(contributionAmountTzs in 500L..10_000_000L) { "Contribution must be 500 - 10,000,000 TZS" }
        require(deadlineHour in 0L..23L) { "Deadline hour must be 0 - 23" }
        require(finePerDayTzs in 0L..1_000_000L) { "Fine per day must be 0 - 1,000,000 TZS" }

        val batch = db.batch()
        batch.set(
            db.collection("group_config").document("rules"),
            mapOf(
                "groupName" to groupName.trim(),
                "currency" to "TZS",
                "contributionAmountTzs" to contributionAmountTzs,
                "deadlineDayOfWeek" to 7L,
                "deadlineHour" to deadlineHour,
                "finePerDayTzs" to finePerDayTzs,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "UPDATE_RULES",
                entityType = "group_config",
                entityId = "rules",
                summary = "Updated group rules: TZS $contributionAmountTzs/week, fine TZS $finePerDayTzs/day, deadline ${deadlineHour}:00",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
            )
        )
        batch.commit().await()
        recomputeAndPersistAggregates()
    }

    suspend fun addMember(fullName: String, phone: String, email: String): Result<Unit> =
        runCatchingFs(OperationType.CREATE, "members") {
            val user = requireUser()
            require(fullName.trim().length in 2..120) { "Name must be 2-120 characters" }
            val existingCount = db.collection("members").get().await().size()
            val code = String.format("KB-%02d", existingCount + 1)
            val id = KikobaCalculator.sanitizeId("m_${existingCount + 1}_${fullName.trim().lowercase().replace(" ", "_")}")
            val docRef = db.collection("members").document(id)
            require(!docRef.get().await().exists()) { "A member with this identifier already exists" }

            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "memberCode" to code,
                    "fullName" to fullName.trim(),
                    "phone" to phone.trim().take(40),
                    "email" to email.trim().take(200),
                    "linkedUid" to KikobaCalculator.UNLINKED_UID,
                    "status" to "ACTIVE",
                    "totalContributionsTzs" to 0L,
                    "outstandingFinesTzs" to 0L,
                    "paidFinesTzs" to 0L,
                    "totalLoansBorrowedTzs" to 0L,
                    "outstandingLoanBalanceTzs" to 0L,
                    "missedWeeksCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "ADD_MEMBER",
                    entityType = "members",
                    entityId = id,
                    summary = "Added member ${fullName.trim()} ($code)",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                )
            )
            batch.commit().await()
            recomputeAndPersistAggregates()
        }

    suspend fun updateMemberDetails(
        memberId: String,
        fullName: String,
        phone: String,
        email: String,
        status: String,
    ): Result<Unit> = runCatchingFs(OperationType.UPDATE, "members/$memberId") {
        val user = requireUser()
        require(memberId.isNotBlank()) { "Member ID required" }
        require(fullName.trim().length in 2..120) { "Name must be 2-120 characters" }

        // Check if a user_profile matches this email so we can link linkedUid automatically
        var linkedUid = KikobaCalculator.UNLINKED_UID
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isNotBlank()) {
            val profileMatches = db.collection("user_profiles").get().await().documents
                .firstOrNull { it.getString("email")?.equals(cleanEmail, ignoreCase = true) == true }
            if (profileMatches != null) {
                linkedUid = profileMatches.id
            }
        }

        val memberRef = db.collection("members").document(memberId)
        val snap = memberRef.get().await()
        val finalUid = if (linkedUid != KikobaCalculator.UNLINKED_UID) linkedUid else (snap.getString("linkedUid") ?: KikobaCalculator.UNLINKED_UID)

        val batch = db.batch()
        batch.update(
            memberRef,
            mapOf(
                "fullName" to fullName.trim(),
                "phone" to phone.trim().take(40),
                "email" to email.trim().take(200),
                "linkedUid" to finalUid,
                "status" to if (status == "INACTIVE") "INACTIVE" else "ACTIVE",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (linkedUid != KikobaCalculator.UNLINKED_UID) {
            batch.update(
                db.collection("user_profiles").document(linkedUid),
                mapOf(
                    "linkedMemberId" to memberId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "UPDATE_MEMBER",
                entityType = "members",
                entityId = memberId,
                summary = "Updated member ${fullName.trim()} (email=${email.trim()})",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
            )
        )
        batch.commit().await()
    }

    // --- CONTRIBUTIONS (DUPLICATE-SAFE & AUTO-FINE) ---
    suspend fun confirmContribution(
        member: Member,
        cycleWeek: String,
        deadlineMs: Long,
        amountDueTzs: Long,
        amountPaidTzs: Long,
        finePerDayTzs: Long,
        paymentMethod: String,
        referenceNote: String,
        paidAtMs: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "contributions") {
        val user = requireUser()
        require(amountPaidTzs > 0L) { "Amount paid must be greater than zero" }
        val contribId = KikobaCalculator.deterministicContributionId(cycleWeek, member.id)
        val contribRef = db.collection("contributions").document(contribId)
        val existingSnap = contribRef.get().await()
        if (existingSnap.exists() && existingSnap.getString("status") == "CONFIRMED") {
            error("Duplicate payment prevented: ${member.fullName} already paid for $cycleWeek.")
        }

        val (lateDays, autoFineTzs) = KikobaCalculator.calculateLateFineTzs(deadlineMs, paidAtMs, finePerDayTzs)
        val batch = db.batch()
        val txId = newId("tx")

        val contribPayload = mapOf(
            "memberId" to member.id,
            "memberName" to member.fullName,
            "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
            "cycleWeek" to cycleWeek,
            "dueDateMs" to deadlineMs,
            "amountDueTzs" to amountDueTzs,
            "amountPaidTzs" to amountPaidTzs,
            "lateDays" to lateDays.toLong(),
            "autoFineTzs" to autoFineTzs,
            "status" to "CONFIRMED",
            "paymentMethod" to paymentMethod.take(60),
            "referenceNote" to referenceNote.trim().take(300),
            "paidAtMs" to paidAtMs,
            "confirmedByUid" to user.uid,
            "reversalReason" to "",
            "createdAt" to (existingSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        batch.set(contribRef, contribPayload)

        // Automatically create separate fine entry if paid late past Sunday 6:00 PM EAT
        if (lateDays > 0 && autoFineTzs > 0L) {
            val fineId = KikobaCalculator.deterministicLateFineId(cycleWeek, member.id)
            val fineRef = db.collection("fines").document(fineId)
            val fineSnap = fineRef.get().await()
            if (!fineSnap.exists() || fineSnap.getString("status") == "REVERSED") {
                batch.set(
                    fineRef,
                    mapOf(
                        "memberId" to member.id,
                        "memberName" to member.fullName,
                        "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                        "sourceType" to "LATE_CONTRIBUTION",
                        "referenceId" to contribId,
                        "cycleWeek" to cycleWeek,
                        "reason" to "Late Sunday contribution ($cycleWeek) — $lateDays day(s) past 6:00 PM",
                        "daysLate" to lateDays.toLong(),
                        "amountTzs" to autoFineTzs,
                        "amountPaidTzs" to 0L,
                        "status" to "UNPAID",
                        "confirmedByUid" to user.uid,
                        "reversalReason" to "",
                        "createdAt" to (fineSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }

        batch.set(
            db.collection("transactions").document(txId),
            mapOf(
                "txType" to "CONTRIBUTION",
                "direction" to "IN",
                "memberId" to member.id,
                "memberName" to member.fullName,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "amountTzs" to amountPaidTzs,
                "referenceId" to contribId,
                "description" to "Sunday contribution ($cycleWeek) via $paymentMethod",
                "status" to "POSTED",
                "recordedByUid" to user.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        batch.set(
            db.collection("notifications").document(newId("notif")),
            mapOf(
                "titleEn" to "Contribution Confirmed",
                "titleSw" to "Mchango Umethibitishwa",
                "bodyEn" to "${member.fullName}: ${TzsFormatter.format(amountPaidTzs)} confirmed for $cycleWeek" + if (lateDays > 0) " (Late fine: ${TzsFormatter.format(autoFineTzs)})" else ".",
                "bodySw" to "${member.fullName}: ${TzsFormatter.format(amountPaidTzs)} imethibitishwa kwa $cycleWeek" + if (lateDays > 0) " (Faini: ${TzsFormatter.format(autoFineTzs)})" else ".",
                "category" to "PAYMENT_CONFIRMED",
                "memberId" to member.id,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "recipientScope" to "MEMBER",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )

        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "CONFIRM_CONTRIBUTION",
                entityType = "contributions",
                entityId = contribId,
                summary = "Confirmed ${TzsFormatter.format(amountPaidTzs)} for ${member.fullName} ($cycleWeek)" + if (lateDays > 0) " + auto fine ${TzsFormatter.format(autoFineTzs)}" else "",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
                newValue = "CONFIRMED ${amountPaidTzs} TZS",
            )
        )

        batch.commit().await()
        recomputeAndPersistAggregates()
    }

    suspend fun reverseContribution(contribution: Contribution, reason: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "contributions/${contribution.id}") {
            val user = requireUser()
            val cleanReason = reason.trim()
            require(cleanReason.length >= 3) { "Reversal reason is required" }
            require(contribution.status != "REVERSED") { "Already reversed" }

            val batch = db.batch()
            batch.update(
                db.collection("contributions").document(contribution.id),
                mapOf(
                    "status" to "REVERSED",
                    "reversalReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Also reverse linked auto-fine if still unpaid
            val fineId = KikobaCalculator.deterministicLateFineId(contribution.cycleWeek, contribution.memberId)
            val fineSnap = db.collection("fines").document(fineId).get().await()
            if (fineSnap.exists() && fineSnap.getString("status") == "UNPAID") {
                batch.update(
                    db.collection("fines").document(fineId),
                    mapOf(
                        "status" to "REVERSED",
                        "reversalReason" to "Linked contribution reversed: ${cleanReason.take(220)}",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.set(
                db.collection("transactions").document(newId("rev")),
                mapOf(
                    "txType" to "REVERSAL",
                    "direction" to "OUT",
                    "memberId" to contribution.memberId,
                    "memberName" to contribution.memberName,
                    "memberUid" to contribution.memberUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                    "amountTzs" to contribution.amountPaidTzs.coerceAtLeast(1L),
                    "referenceId" to contribution.id,
                    "description" to "REVERSAL of ${contribution.cycleWeek} contribution: $cleanReason",
                    "status" to "POSTED",
                    "recordedByUid" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "REVERSE_CONTRIBUTION",
                    entityType = "contributions",
                    entityId = contribution.id,
                    summary = "Reversed ${TzsFormatter.format(contribution.amountPaidTzs)} for ${contribution.memberName} (${contribution.cycleWeek})",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                    previousValue = "CONFIRMED ${contribution.amountPaidTzs}",
                    newValue = "REVERSED",
                    reason = cleanReason,
                )
            )
            batch.commit().await()
            recomputeAndPersistAggregates()
        }

    // --- FINES LEDGER ---
    suspend fun addManualFine(
        member: Member,
        cycleWeek: String,
        reason: String,
        amountTzs: Long,
        daysLate: Long = 0L,
        sourceType: String = "MANUAL_RULE",
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "fines") {
        val user = requireUser()
        require(amountTzs > 0L) { "Fine amount must be positive" }
        require(reason.trim().length in 3..300) { "Please provide a clear reason" }
        val fineId = newId("fine")

        val batch = db.batch()
        batch.set(
            db.collection("fines").document(fineId),
            mapOf(
                "memberId" to member.id,
                "memberName" to member.fullName,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "sourceType" to sourceType,
                "referenceId" to "",
                "cycleWeek" to cycleWeek,
                "reason" to reason.trim(),
                "daysLate" to daysLate,
                "amountTzs" to amountTzs,
                "amountPaidTzs" to 0L,
                "status" to "UNPAID",
                "confirmedByUid" to user.uid,
                "reversalReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("notifications").document(newId("notif")),
            mapOf(
                "titleEn" to "New Fine Recorded",
                "titleSw" to "Faini Mpya Imerekodiwa",
                "bodyEn" to "${member.fullName}: ${TzsFormatter.format(amountTzs)} — ${reason.trim()}",
                "bodySw" to "${member.fullName}: ${TzsFormatter.format(amountTzs)} — ${reason.trim()}",
                "category" to "FINE",
                "memberId" to member.id,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "recipientScope" to "MEMBER",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "ADD_FINE",
                entityType = "fines",
                entityId = fineId,
                summary = "Recorded fine ${TzsFormatter.format(amountTzs)} for ${member.fullName}",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
                reason = reason.trim(),
            )
        )
        batch.commit().await()
        recomputeAndPersistAggregates()
    }

    suspend fun recordFinePayment(fine: Fine, paymentAmountTzs: Long): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "fines/${fine.id}") {
            val user = requireUser()
            require(paymentAmountTzs > 0L) { "Payment amount must be greater than zero" }
            val remaining = fine.unpaidBalanceTzs
            require(paymentAmountTzs <= remaining) { "Payment exceeds unpaid fine balance (${TzsFormatter.format(remaining)})" }

            val newPaid = fine.amountPaidTzs + paymentAmountTzs
            val newStatus = if (newPaid >= fine.amountTzs) "PAID" else "PARTIAL"
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()

            batch.update(
                db.collection("fines").document(fine.id),
                mapOf(
                    "amountPaidTzs" to newPaid,
                    "status" to newStatus,
                    "paidAtMs" to nowMs,
                    "confirmedByUid" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("transactions").document(newId("tx")),
                mapOf(
                    "txType" to "FINE_PAYMENT",
                    "direction" to "IN",
                    "memberId" to fine.memberId,
                    "memberName" to fine.memberName,
                    "memberUid" to fine.memberUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                    "amountTzs" to paymentAmountTzs,
                    "referenceId" to fine.id,
                    "description" to "Fine payment (${fine.cycleWeek}): ${fine.reason}",
                    "status" to "POSTED",
                    "recordedByUid" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "PAY_FINE",
                    entityType = "fines",
                    entityId = fine.id,
                    summary = "Recorded fine payment ${TzsFormatter.format(paymentAmountTzs)} for ${fine.memberName} ($newStatus)",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                    previousValue = "Paid ${fine.amountPaidTzs} / ${fine.amountTzs}",
                    newValue = "Paid $newPaid / ${fine.amountTzs}",
                )
            )
            batch.commit().await()
            recomputeAndPersistAggregates()
        }

    suspend fun waiveFine(fine: Fine, reason: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "fines/${fine.id}") {
            val user = requireUser()
            val cleanReason = reason.trim()
            require(cleanReason.length >= 3) { "Reason is required to waive a fine" }
            val batch = db.batch()
            batch.update(
                db.collection("fines").document(fine.id),
                mapOf(
                    "status" to "WAIVED",
                    "reversalReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "WAIVE_FINE",
                    entityType = "fines",
                    entityId = fine.id,
                    summary = "Waived fine ${TzsFormatter.format(fine.unpaidBalanceTzs)} for ${fine.memberName}",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                    reason = cleanReason,
                )
            )
            batch.commit().await()
            recomputeAndPersistAggregates()
        }

    // --- GROUP LOANS & REPAYMENTS ---
    suspend fun issueLoan(
        member: Member,
        principalTzs: Long,
        interestRatePct: Double,
        purpose: String,
        dueDateMs: Long,
        availableCashTzs: Long,
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "loans") {
        val user = requireUser()
        require(principalTzs > 0L) { "Loan amount must be positive" }
        require(principalTzs <= availableCashTzs) {
            "Insufficient group cash balance (${TzsFormatter.format(availableCashTzs)} available)"
        }
        require(interestRatePct in 0.0..100.0) { "Interest rate must be 0 - 100%" }
        require(purpose.trim().length in 2..300) { "Please specify the loan purpose" }
        val nowMs = System.currentTimeMillis()
        require(dueDateMs > nowMs - KikobaCalculator.MS_PER_DAY) { "Invalid due date" }

        val totalPayable = KikobaCalculator.calculateTotalLoanPayable(principalTzs, interestRatePct)
        val loanId = newId("loan")
        val batch = db.batch()

        batch.set(
            db.collection("loans").document(loanId),
            mapOf(
                "memberId" to member.id,
                "memberName" to member.fullName,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "principalTzs" to principalTzs,
                "interestRatePct" to interestRatePct,
                "totalPayableTzs" to totalPayable,
                "amountRepaidTzs" to 0L,
                "outstandingBalanceTzs" to totalPayable,
                "purpose" to purpose.trim(),
                "issuedDateMs" to nowMs,
                "dueDateMs" to dueDateMs,
                "status" to "ACTIVE",
                "issuedByUid" to user.uid,
                "reversalReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("transactions").document(newId("tx")),
            mapOf(
                "txType" to "LOAN_DISBURSEMENT",
                "direction" to "OUT",
                "memberId" to member.id,
                "memberName" to member.fullName,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "amountTzs" to principalTzs,
                "referenceId" to loanId,
                "description" to "Group loan issued: ${purpose.trim()}",
                "status" to "POSTED",
                "recordedByUid" to user.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("notifications").document(newId("notif")),
            mapOf(
                "titleEn" to "Loan Issued",
                "titleSw" to "Mkopo Umetolewa",
                "bodyEn" to "${member.fullName} borrowed ${TzsFormatter.format(principalTzs)}. Due ${TzsFormatter.formatDate(dueDateMs)}.",
                "bodySw" to "${member.fullName} amekopa ${TzsFormatter.format(principalTzs)}. Mwisho ${TzsFormatter.formatDate(dueDateMs)}.",
                "category" to "LOAN_DUE",
                "memberId" to member.id,
                "memberUid" to member.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "recipientScope" to "MEMBER",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "ISSUE_LOAN",
                entityType = "loans",
                entityId = loanId,
                summary = "Issued loan ${TzsFormatter.format(principalTzs)} to ${member.fullName} (payable ${TzsFormatter.format(totalPayable)})",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
                newValue = "ACTIVE ${TzsFormatter.format(totalPayable)}",
            )
        )
        batch.commit().await()
        recomputeAndPersistAggregates()
    }

    suspend fun recordLoanRepayment(
        loan: Loan,
        amountTzs: Long,
        paymentMethod: String,
        note: String,
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "repayments") {
        val user = requireUser()
        require(loan.status != "REVERSED" && loan.status != "PAID") { "Loan is already closed" }
        require(amountTzs > 0L) { "Repayment amount must be greater than zero" }
        require(amountTzs <= loan.outstandingBalanceTzs) {
            "Repayment exceeds balance (${TzsFormatter.format(loan.outstandingBalanceTzs)})"
        }

        val newRepaid = loan.amountRepaidTzs + amountTzs
        val newBalance = (loan.totalPayableTzs - newRepaid).coerceAtLeast(0L)
        val newStatus = when {
            newBalance == 0L -> "PAID"
            System.currentTimeMillis() > loan.dueDateMs -> "OVERDUE"
            else -> "PARTIAL"
        }
        val repaymentId = newId("rep")
        val nowMs = System.currentTimeMillis()
        val batch = db.batch()

        batch.set(
            db.collection("repayments").document(repaymentId),
            mapOf(
                "loanId" to loan.id,
                "memberId" to loan.memberId,
                "memberName" to loan.memberName,
                "memberUid" to loan.memberUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "amountTzs" to amountTzs,
                "paymentMethod" to paymentMethod.take(60),
                "note" to note.trim().take(300),
                "paidAtMs" to nowMs,
                "status" to "CONFIRMED",
                "confirmedByUid" to user.uid,
                "reversalReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.update(
            db.collection("loans").document(loan.id),
            mapOf(
                "amountRepaidTzs" to newRepaid,
                "outstandingBalanceTzs" to newBalance,
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("transactions").document(newId("tx")),
            mapOf(
                "txType" to "LOAN_REPAYMENT",
                "direction" to "IN",
                "memberId" to loan.memberId,
                "memberName" to loan.memberName,
                "memberUid" to loan.memberUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "amountTzs" to amountTzs,
                "referenceId" to repaymentId,
                "description" to "Loan repayment (${loan.purpose}) via $paymentMethod",
                "status" to "POSTED",
                "recordedByUid" to user.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "LOAN_REPAYMENT",
                entityType = "loans",
                entityId = loan.id,
                summary = "Repayment ${TzsFormatter.format(amountTzs)} by ${loan.memberName} (remaining ${TzsFormatter.format(newBalance)})",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
                previousValue = "Balance ${loan.outstandingBalanceTzs}",
                newValue = "Balance $newBalance ($newStatus)",
            )
        )
        batch.commit().await()
        recomputeAndPersistAggregates()
    }

    suspend fun reverseLoan(loan: Loan, reason: String): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "loans/${loan.id}") {
            val user = requireUser()
            val cleanReason = reason.trim()
            require(cleanReason.length >= 3) { "Reversal reason is required" }
            val batch = db.batch()
            batch.update(
                db.collection("loans").document(loan.id),
                mapOf(
                    "status" to "REVERSED",
                    "outstandingBalanceTzs" to 0L,
                    "reversalReason" to cleanReason.take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("transactions").document(newId("rev")),
                mapOf(
                    "txType" to "REVERSAL",
                    "direction" to "IN",
                    "memberId" to loan.memberId,
                    "memberName" to loan.memberName,
                    "memberUid" to loan.memberUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                    "amountTzs" to loan.principalTzs,
                    "referenceId" to loan.id,
                    "description" to "REVERSAL of loan (${loan.purpose}): $cleanReason",
                    "status" to "POSTED",
                    "recordedByUid" to user.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "REVERSE_LOAN",
                    entityType = "loans",
                    entityId = loan.id,
                    summary = "Reversed loan ${TzsFormatter.format(loan.principalTzs)} for ${loan.memberName}",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                    reason = cleanReason,
                )
            )
            batch.commit().await()
            recomputeAndPersistAggregates()
        }

    // --- PEER-TO-PEER (MEMBER-TO-MEMBER) LOANS ---
    suspend fun recordPeerLoan(
        lender: Member,
        borrower: Member,
        amountTzs: Long,
        dueDateMs: Long,
        note: String,
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "peer_loans") {
        val user = requireUser()
        require(lender.id != borrower.id) { "Lender and borrower must be different members" }
        require(amountTzs > 0L) { "Amount must be greater than zero" }
        val peerId = newId("peer")
        val batch = db.batch()
        batch.set(
            db.collection("peer_loans").document(peerId),
            mapOf(
                "lenderMemberId" to lender.id,
                "lenderName" to lender.fullName,
                "lenderUid" to lender.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "borrowerMemberId" to borrower.id,
                "borrowerName" to borrower.fullName,
                "borrowerUid" to borrower.linkedUid.ifBlank { KikobaCalculator.UNLINKED_UID },
                "amountTzs" to amountTzs,
                "amountRepaidTzs" to 0L,
                "outstandingTzs" to amountTzs,
                "dueDateMs" to dueDateMs,
                "note" to note.trim().take(300),
                "status" to "ACTIVE",
                "recordedByUid" to user.uid,
                "reversalReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "RECORD_PEER_LOAN",
                entityType = "peer_loans",
                entityId = peerId,
                summary = "Peer loan: ${lender.fullName} → ${borrower.fullName} (${TzsFormatter.format(amountTzs)})",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
            )
        )
        batch.commit().await()
    }

    suspend fun repayPeerLoan(peerLoan: PeerLoan, amountTzs: Long): Result<Unit> =
        runCatchingFs(OperationType.UPDATE, "peer_loans/${peerLoan.id}") {
            val user = requireUser()
            require(amountTzs > 0L && amountTzs <= peerLoan.outstandingTzs) {
                "Invalid repayment amount"
            }
            val newRepaid = peerLoan.amountRepaidTzs + amountTzs
            val newOutstanding = (peerLoan.amountTzs - newRepaid).coerceAtLeast(0L)
            val newStatus = if (newOutstanding == 0L) "PAID" else "PARTIAL"
            val batch = db.batch()
            batch.update(
                db.collection("peer_loans").document(peerLoan.id),
                mapOf(
                    "amountRepaidTzs" to newRepaid,
                    "outstandingTzs" to newOutstanding,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("audit_logs").document(newId("audit")),
                auditPayload(
                    action = "REPAY_PEER_LOAN",
                    entityType = "peer_loans",
                    entityId = peerLoan.id,
                    summary = "Peer loan repayment ${TzsFormatter.format(amountTzs)} (${peerLoan.borrowerName} → ${peerLoan.lenderName})",
                    actorUid = user.uid,
                    actorEmail = user.email ?: "",
                )
            )
            batch.commit().await()
        }

    // --- NOTIFICATIONS ---
    suspend fun sendGroupReminder(
        titleEn: String,
        titleSw: String,
        bodyEn: String,
        bodySw: String,
        category: String = "SUNDAY_REMINDER",
    ): Result<Unit> = runCatchingFs(OperationType.CREATE, "notifications") {
        val user = requireUser()
        val id = newId("notif")
        val batch = db.batch()
        batch.set(
            db.collection("notifications").document(id),
            mapOf(
                "titleEn" to titleEn.take(160),
                "titleSw" to titleSw.take(160),
                "bodyEn" to bodyEn.take(500),
                "bodySw" to bodySw.take(500),
                "category" to category,
                "memberId" to "GROUP",
                "memberUid" to KikobaCalculator.UNLINKED_UID,
                "recipientScope" to "GROUP",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.set(
            db.collection("audit_logs").document(newId("audit")),
            auditPayload(
                action = "SEND_REMINDER",
                entityType = "notifications",
                entityId = id,
                summary = "Sent group reminder: $titleEn",
                actorUid = user.uid,
                actorEmail = user.email ?: "",
            )
        )
        batch.commit().await()
    }

    // --- FULL DETERMINISTIC RECOMPUTATION OF MEMBER & GROUP BALANCES ---
    suspend fun recomputeAndPersistAggregates() {
        val config = db.collection("group_config").document("rules").get().await()
            .toObject(GroupConfig::class.java, est) ?: GroupConfig()
        val members = db.collection("members").get().await().toObjects(Member::class.java, est)
        val contributions = db.collection("contributions").get().await().toObjects(Contribution::class.java, est)
        val fines = db.collection("fines").get().await().toObjects(Fine::class.java, est)
        val loans = db.collection("loans").get().await().toObjects(Loan::class.java, est)

        val currentCycle = KikobaCalculator.currentAndRecentSundays(1, config.deadlineHour.toInt()).first()
        val recentCycles = KikobaCalculator.currentAndRecentSundays(4, config.deadlineHour.toInt())
        val nowMs = System.currentTimeMillis()

        val activeContributions = contributions.filter { it.status == "CONFIRMED" }
        val activeFines = fines.filter { it.status != "REVERSED" }
        val activeLoans = loans.filter { it.status != "REVERSED" }

        val totalContrib = activeContributions.sumOf { it.amountPaidTzs }
        val totalFinesCollected = activeFines.sumOf { it.amountPaidTzs }
        val outstandingFines = activeFines
            .filter { it.status == "UNPAID" || it.status == "PARTIAL" }
            .sumOf { it.unpaidBalanceTzs }
        val totalLoansIssued = activeLoans.sumOf { it.principalTzs }
        val totalLoansRepaid = activeLoans.sumOf { it.amountRepaidTzs }
        val outstandingLoanBal = activeLoans.sumOf { it.outstandingBalanceTzs }
        val availableCash = (totalContrib + totalFinesCollected + totalLoansRepaid) - totalLoansIssued

        val currentWeekContribs = activeContributions.filter { it.cycleWeek == currentCycle.cycleWeek }
        val currentWeekCollected = currentWeekContribs.sumOf { it.amountPaidTzs }
        val currentWeekPaidCount = currentWeekContribs.map { it.memberId }.distinct().size.toLong()
        val activeMemberCount = members.count { it.status == "ACTIVE" }.toLong().coerceAtLeast(1L)

        val batch = db.batch()
        batch.set(
            db.collection("group_summary").document("current"),
            mapOf(
                "totalContributionsTzs" to totalContrib,
                "totalFinesCollectedTzs" to totalFinesCollected,
                "outstandingFinesTzs" to outstandingFines,
                "totalLoansIssuedTzs" to totalLoansIssued,
                "totalLoansRepaidTzs" to totalLoansRepaid,
                "outstandingLoanBalanceTzs" to outstandingLoanBal,
                "availableCashBalanceTzs" to availableCash,
                "currentWeekTargetTzs" to (activeMemberCount * config.contributionAmountTzs),
                "currentWeekCollectedTzs" to currentWeekCollected,
                "currentWeekPaidCount" to currentWeekPaidCount,
                "totalMembers" to members.size.toLong(),
                "currentCycleWeek" to currentCycle.cycleWeek,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )

        members.forEach { m ->
            val mContribs = activeContributions.filter { it.memberId == m.id }
            val mFines = activeFines.filter { it.memberId == m.id }
            val mLoans = activeLoans.filter { it.memberId == m.id }
            val paidWeeks = mContribs.map { it.cycleWeek }.toSet()
            val missedPast = recentCycles.count { it.deadlineMs < nowMs && it.cycleWeek !in paidWeeks }.toLong()

            batch.update(
                db.collection("members").document(m.id),
                mapOf(
                    "totalContributionsTzs" to mContribs.sumOf { it.amountPaidTzs },
                    "outstandingFinesTzs" to mFines.filter { it.status == "UNPAID" || it.status == "PARTIAL" }.sumOf { it.unpaidBalanceTzs },
                    "paidFinesTzs" to mFines.sumOf { it.amountPaidTzs },
                    "totalLoansBorrowedTzs" to mLoans.sumOf { it.principalTzs },
                    "outstandingLoanBalanceTzs" to mLoans.sumOf { it.outstandingBalanceTzs },
                    "missedWeeksCount" to missedPast,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.commit().await()
    }

    private fun auditPayload(
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        actorUid: String,
        actorEmail: String,
        previousValue: String = "",
        newValue: String = "",
        reason: String = "",
    ): Map<String, Any> = mapOf(
        "action" to action.take(80),
        "entityType" to entityType.take(60),
        "entityId" to entityId.take(128),
        "summary" to summary.take(400),
        "actorUid" to actorUid,
        "actorEmail" to actorEmail.take(200),
        "previousValue" to previousValue.take(500),
        "newValue" to newValue.take(500),
        "reason" to reason.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
    )

    private suspend fun runCatchingFs(
        op: OperationType,
        path: String,
        block: suspend () -> Unit,
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "goodluckhermes08@gmail.com"
    }
}
