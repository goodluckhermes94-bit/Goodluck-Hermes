package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.KikobaCalculator
import com.example.core.KikobaStrings
import com.example.core.SundayCycle
import com.example.core.TzsFormatter
import com.example.data.Contribution
import com.example.data.Fine
import com.example.data.GroupConfig
import com.example.data.Member
import com.example.ui.components.AmountInputDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialStatusBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.PaymentMethodChips
import com.example.ui.components.ReasonReversalDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MoneySmallStyle
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose600

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContributionsScreen(
    isAdmin: Boolean,
    initialTab: Int = 0,
    config: GroupConfig,
    recentCycles: List<SundayCycle>,
    selectedCycle: SundayCycle,
    members: List<Member>,
    contributions: List<Contribution>,
    fines: List<Fine>,
    strings: KikobaStrings,
    onSelectCycle: (SundayCycle) -> Unit,
    onConfirmContribution: (Member, SundayCycle, Long, String, String) -> Unit,
    onReverseContribution: (Contribution, String) -> Unit,
    onAddFine: (Member, String, Long) -> Unit,
    onPayFine: (Fine, Long) -> Unit,
    onWaiveFine: (Fine, String) -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var confirmTarget by remember { mutableStateOf<Member?>(null) }
    var reverseContribTarget by remember { mutableStateOf<Contribution?>(null) }
    var showAddFineDialog by remember { mutableStateOf(false) }
    var payFineTarget by remember { mutableStateOf<Fine?>(null) }
    var waiveFineTarget by remember { mutableStateOf<Fine?>(null) }
    var finesFilter by remember { mutableStateOf("UNPAID") }

    val (lateDaysNow, autoFineNow) = remember(selectedCycle, config.finePerDayTzs) {
        KikobaCalculator.calculateLateFineTzs(selectedCycle.deadlineMs, System.currentTimeMillis(), config.finePerDayTzs)
    }

    val cycleContribMap = remember(contributions, selectedCycle) {
        contributions
            .filter { it.cycleWeek == selectedCycle.cycleWeek && it.status == "CONFIRMED" }
            .associateBy { it.memberId }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (isAdmin && selectedTab == 1 && members.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { showAddFineDialog = true },
                    containerColor = Amber600,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_fine_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.addFine)
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(strings.contributionsTitle, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${TzsFormatter.format(config.contributionAmountTzs)} • ${strings.sundayDeadline} • ${TzsFormatter.format(config.finePerDayTzs)}/day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.tabRoster) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.tabFines) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.tabHistory) })
            }

            when (selectedTab) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(10.dp))
                        // Sunday cycle picker chips
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentCycles.forEach { cycle ->
                                FilterChip(
                                    selected = cycle.cycleWeek == selectedCycle.cycleWeek,
                                    onClick = { onSelectCycle(cycle) },
                                    label = { Text(cycle.label) },
                                )
                            }
                        }

                        // Late fine status banner for selected Sunday
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (lateDaysNow > 0) Rose100 else Emerald100,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (lateDaysNow > 0) Icons.Rounded.WarningAmber else Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (lateDaysNow > 0) Rose600 else Emerald700,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (lateDaysNow > 0) {
                                        "${strings.lateWarning} $lateDaysNow ${strings.daysLateSuffix} = ${TzsFormatter.format(autoFineNow)}"
                                    } else {
                                        "${strings.onTimeLabel} • ${TzsFormatter.formatDateTime(selectedCycle.deadlineMs)} EAT"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (lateDaysNow > 0) Rose600 else Emerald700,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (members.isEmpty()) {
                            EmptyStateCard(title = strings.noDataYet, subtitle = if (!isAdmin) strings.unlinkedMemberBanner else strings.seedMembersPrompt)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 28.dp),
                            ) {
                                items(members, key = { it.id }) { member ->
                                    val paidContrib = cycleContribMap[member.id]
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MemberAvatar(
                                                name = member.fullName,
                                                accentColor = if (paidContrib != null) Emerald600 else if (lateDaysNow > 0) Rose600 else Amber600,
                                                sizeDp = 40,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                                                if (paidContrib != null) {
                                                    Text(
                                                        "${TzsFormatter.format(paidContrib.amountPaidTzs)} • ${TzsFormatter.formatDateTime(paidContrib.paidAtMs)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Emerald700,
                                                    )
                                                    if (paidContrib.autoFineTzs > 0L) {
                                                        Text(
                                                            "Auto fine: ${TzsFormatter.format(paidContrib.autoFineTzs)} (${paidContrib.lateDays}d)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Rose600,
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        if (lateDaysNow > 0) "Unpaid • +${TzsFormatter.format(autoFineNow)} fine" else "${TzsFormatter.format(config.contributionAmountTzs)} due",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (lateDaysNow > 0) Rose600 else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                            if (paidContrib != null) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = strings.statusPaid, tint = Emerald600, modifier = Modifier.size(26.dp))
                                            } else if (isAdmin) {
                                                Button(
                                                    onClick = { confirmTarget = member },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    modifier = Modifier.testTag("confirm_contrib_${member.id}"),
                                                ) {
                                                    Text(strings.confirmBtn, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                }
                                            } else {
                                                StatusPill(
                                                    label = if (lateDaysNow > 0) strings.statusOverdue else strings.statusUnpaid,
                                                    containerColor = if (lateDaysNow > 0) Rose100 else Amber100,
                                                    contentColor = if (lateDaysNow > 0) Rose600 else Amber600,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val displayedFines = remember(fines, finesFilter) {
                        when (finesFilter) {
                            "UNPAID" -> fines.filter { it.status == "UNPAID" || it.status == "PARTIAL" }
                            "PAID" -> fines.filter { it.status == "PAID" }
                            else -> fines
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("UNPAID" to strings.statusUnpaid, "PAID" to strings.statusPaid, "ALL" to strings.filterAll).forEach { (k, label) ->
                                FilterChip(selected = finesFilter == k, onClick = { finesFilter = k }, label = { Text(label) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (displayedFines.isEmpty()) {
                            EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.Gavel)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 84.dp),
                            ) {
                                items(displayedFines, key = { it.id }) { fine ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(fine.memberName, style = MaterialTheme.typography.titleMedium)
                                                FinancialStatusBadge(fine.status, strings)
                                            }
                                            Text(fine.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${strings.paidLabel}: ${TzsFormatter.format(fine.amountPaidTzs)}", style = MoneySmallStyle, color = Emerald700)
                                                Text("${strings.remainingLabel}: ${TzsFormatter.format(fine.unpaidBalanceTzs)}", style = MoneySmallStyle, color = Rose600)
                                            }
                                            if (isAdmin && (fine.status == "UNPAID" || fine.status == "PARTIAL")) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                    Button(
                                                        onClick = { payFineTarget = fine },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f).testTag("pay_fine_${fine.id}"),
                                                    ) { Text(strings.recordFinePayment) }
                                                    OutlinedButton(
                                                        onClick = { waiveFineTarget = fine },
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f),
                                                    ) { Text(strings.waiveFine) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (contributions.isEmpty()) {
                            EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.History)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
                                items(contributions, key = { it.id }) { c ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(c.memberName, style = MaterialTheme.typography.titleSmall)
                                                    FinancialStatusBadge(c.status, strings)
                                                }
                                                Text("${c.cycleWeek} • ${c.paymentMethod} • ${TzsFormatter.formatDateTime(c.paidAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(TzsFormatter.format(c.amountPaidTzs), style = MoneySmallStyle, color = if (c.status == "REVERSED") Rose600 else Emerald700)
                                                if (c.reversalReason.isNotBlank()) {
                                                    Text("Reason: ${c.reversalReason}", style = MaterialTheme.typography.labelSmall, color = Rose600)
                                                }
                                            }
                                            if (isAdmin && c.status == "CONFIRMED") {
                                                IconButton(onClick = { reverseContribTarget = c }) {
                                                    Icon(Icons.Rounded.Undo, contentDescription = strings.reverseTx, tint = Rose600)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirm Contribution Dialog
    confirmTarget?.let { member ->
        ConfirmContributionDialog(
            member = member,
            cycle = selectedCycle,
            defaultAmount = config.contributionAmountTzs,
            lateDays = lateDaysNow,
            autoFine = autoFineNow,
            strings = strings,
            onDismiss = { confirmTarget = null },
            onConfirm = { amount, method, note ->
                onConfirmContribution(member, selectedCycle, amount, method, note)
                confirmTarget = null
            },
        )
    }

    // Reverse Contribution Dialog
    reverseContribTarget?.let { c ->
        ReasonReversalDialog(
            title = strings.reverseTx,
            subtitle = "${c.memberName} • ${c.cycleWeek} • ${TzsFormatter.format(c.amountPaidTzs)}",
            reasonLabel = strings.reversalReasonLabel,
            confirmLabel = strings.submit,
            cancelLabel = strings.cancel,
            onDismiss = { reverseContribTarget = null },
            onConfirm = { reason ->
                onReverseContribution(c, reason)
                reverseContribTarget = null
            },
        )
    }

    // Add Manual Fine Dialog
    if (showAddFineDialog && members.isNotEmpty()) {
        AddFineDialog(
            members = members,
            strings = strings,
            onDismiss = { showAddFineDialog = false },
            onSubmit = { m, reason, amount ->
                onAddFine(m, reason, amount)
                showAddFineDialog = false
            },
        )
    }

    // Pay Fine Dialog
    payFineTarget?.let { fine ->
        AmountInputDialog(
            title = strings.recordFinePayment,
            subtitle = "${fine.memberName} • ${fine.reason}",
            defaultAmount = fine.unpaidBalanceTzs,
            maxAmount = fine.unpaidBalanceTzs,
            amountLabel = strings.amountTzs,
            confirmLabel = strings.confirmBtn,
            cancelLabel = strings.cancel,
            onDismiss = { payFineTarget = null },
            onConfirm = { amt ->
                onPayFine(fine, amt)
                payFineTarget = null
            },
        )
    }

    // Waive Fine Dialog
    waiveFineTarget?.let { fine ->
        ReasonReversalDialog(
            title = strings.waiveFine,
            subtitle = "${fine.memberName} • ${TzsFormatter.format(fine.unpaidBalanceTzs)}",
            reasonLabel = strings.reversalReasonLabel,
            confirmLabel = strings.submit,
            cancelLabel = strings.cancel,
            onDismiss = { waiveFineTarget = null },
            onConfirm = { reason ->
                onWaiveFine(fine, reason)
                waiveFineTarget = null
            },
        )
    }
}

@Composable
private fun ConfirmContributionDialog(
    member: Member,
    cycle: SundayCycle,
    defaultAmount: Long,
    lateDays: Int,
    autoFine: Long,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String) -> Unit,
) {
    var amountText by remember { mutableStateOf(defaultAmount.toString()) }
    var method by remember { mutableStateOf("M-Pesa") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.confirmPayment}: ${member.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${cycle.label} (${cycle.cycleWeek})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (lateDays > 0) {
                    Surface(color = Rose100, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${strings.lateWarning} $lateDays d = ${TzsFormatter.format(autoFine)}",
                            color = Rose600,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.amountTzs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(strings.paymentMethod, style = MaterialTheme.typography.labelMedium)
                PaymentMethodChips(selected = method, onSelect = { method = it })
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.noteOptional) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, method, note) },
                enabled = amount > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                modifier = Modifier.testTag("dialog_confirm_contrib_btn"),
            ) { Text(strings.confirmBtn) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFineDialog(
    members: List<Member>,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onSubmit: (Member, String, Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedMember by remember { mutableStateOf(members.first()) }
    var reason by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("500") }
    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addFine) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedMember.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.memberLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        members.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.fullName) },
                                onClick = {
                                    selectedMember = m
                                    expanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.amountTzs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedMember, reason, amount) },
                enabled = amount > 0L && reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}
