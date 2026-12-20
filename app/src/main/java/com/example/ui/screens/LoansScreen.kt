package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.KikobaCalculator
import com.example.core.KikobaStrings
import com.example.core.TzsFormatter
import com.example.data.GroupSummary
import com.example.data.Loan
import com.example.data.Member
import com.example.data.PeerLoan
import com.example.data.Repayment
import com.example.ui.components.AmountInputDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialStatusBadge
import com.example.ui.components.PaymentMethodChips
import com.example.ui.components.ReasonReversalDialog
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MoneySmallStyle
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose600

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansScreen(
    isAdmin: Boolean,
    summary: GroupSummary,
    members: List<Member>,
    loans: List<Loan>,
    repayments: List<Repayment>,
    peerLoans: List<PeerLoan>,
    strings: KikobaStrings,
    onIssueLoan: (Member, Long, Double, String, Long) -> Unit,
    onRecordRepayment: (Loan, Long, String, String) -> Unit,
    onReverseLoan: (Loan, String) -> Unit,
    onRecordPeerLoan: (Member, Member, Long, Long, String) -> Unit,
    onRepayPeerLoan: (PeerLoan, Long) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showIssueLoanDialog by remember { mutableStateOf(false) }
    var showPeerLoanDialog by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<Loan?>(null) }
    var reverseLoanTarget by remember { mutableStateOf<Loan?>(null) }
    var repayPeerTarget by remember { mutableStateOf<PeerLoan?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (isAdmin && members.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { if (selectedTab == 0) showIssueLoanDialog = true else showPeerLoanDialog = true },
                    containerColor = Navy900,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("loans_fab"),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = if (selectedTab == 0) strings.issueLoan else strings.recordPeerLoan,
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(strings.loansTitle, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${strings.availableCash}: ${TzsFormatter.format(summary.availableCashBalanceTzs)}",
                    style = MoneySmallStyle,
                    color = Emerald700,
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.tabGroupLoans) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.tabPeerLoans) })
            }

            when (selectedTab) {
                0 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(10.dp))
                        // Summary Strip
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Navy900,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                LoanStripMetric(strings.loansIssued, TzsFormatter.formatCompact(summary.totalLoansIssuedTzs), Color.White)
                                LoanStripMetric(strings.loansRepaid, TzsFormatter.formatCompact(summary.totalLoansRepaidTzs), Emerald500)
                                LoanStripMetric(strings.outstandingLoans, TzsFormatter.formatCompact(summary.outstandingLoanBalanceTzs), Color(0xFFFDE047))
                            }
                        }
                        Spacer(Modifier.height(12.dp))

                        if (loans.isEmpty()) {
                            EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.AccountBalance)
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 84.dp),
                            ) {
                                items(loans, key = { it.id }) { loan ->
                                    val progress = if (loan.totalPayableTzs > 0L) {
                                        (loan.amountRepaidTzs.toFloat() / loan.totalPayableTzs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    val isOverdue = loan.status != "PAID" && loan.status != "REVERSED" && System.currentTimeMillis() > loan.dueDateMs
                                    val loanReps = repayments.filter { it.loanId == loan.id }

                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(loan.memberName, style = MaterialTheme.typography.titleMedium)
                                                    Text(loan.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                FinancialStatusBadge(if (isOverdue) "OVERDUE" else loan.status, strings)
                                            }
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                                color = if (progress >= 1f) Emerald500 else Navy900,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            )
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${strings.paidLabel}: ${TzsFormatter.format(loan.amountRepaidTzs)}", style = MoneySmallStyle, color = Emerald700)
                                                Text("${strings.remainingLabel}: ${TzsFormatter.format(loan.outstandingBalanceTzs)}", style = MoneySmallStyle, color = Rose600)
                                            }
                                            Text(
                                                "${strings.dueDate}: ${TzsFormatter.formatDate(loan.dueDateMs)} • Principal ${TzsFormatter.format(loan.principalTzs)} (${loan.interestRatePct}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOverdue) Rose600 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (loanReps.isNotEmpty()) {
                                                Text(
                                                    "${loanReps.size} repayment(s) recorded",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Emerald700,
                                                )
                                            }
                                            if (isAdmin && loan.status != "PAID" && loan.status != "REVERSED") {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { repayTarget = loan },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.weight(1f).testTag("repay_loan_${loan.id}"),
                                                    ) { Text(strings.recordRepayment) }
                                                    IconButton(onClick = { reverseLoanTarget = loan }) {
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

                1 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Separate ledger for private member-to-member loans. Does not change group cash balance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Navy900,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        if (peerLoans.isEmpty()) {
                            EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.SwapHoriz)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                                items(peerLoans, key = { it.id }) { p ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("${p.lenderName} → ${p.borrowerName}", style = MaterialTheme.typography.titleMedium)
                                                FinancialStatusBadge(p.status, strings)
                                            }
                                            if (p.note.isNotBlank()) {
                                                Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${TzsFormatter.format(p.amountTzs)}", style = MoneySmallStyle, color = Navy900)
                                                Text("${strings.remainingLabel}: ${TzsFormatter.format(p.outstandingTzs)}", style = MoneySmallStyle, color = Amber600)
                                            }
                                            Text("${strings.dueDate}: ${TzsFormatter.formatDate(p.dueDateMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (isAdmin && p.status != "PAID" && p.status != "REVERSED") {
                                                Button(
                                                    onClick = { repayPeerTarget = p },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) { Text(strings.recordRepayment) }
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

    if (showIssueLoanDialog && members.isNotEmpty()) {
        IssueLoanDialog(
            members = members,
            availableCashTzs = summary.availableCashBalanceTzs,
            strings = strings,
            onDismiss = { showIssueLoanDialog = false },
            onSubmit = { m, principal, rate, purpose, dueMs ->
                onIssueLoan(m, principal, rate, purpose, dueMs)
                showIssueLoanDialog = false
            },
        )
    }

    repayTarget?.let { loan ->
        RepayLoanDialog(
            loan = loan,
            strings = strings,
            onDismiss = { repayTarget = null },
            onConfirm = { amt, method, note ->
                onRecordRepayment(loan, amt, method, note)
                repayTarget = null
            },
        )
    }

    reverseLoanTarget?.let { loan ->
        ReasonReversalDialog(
            title = strings.reverseTx,
            subtitle = "${loan.memberName} • ${TzsFormatter.format(loan.principalTzs)}",
            reasonLabel = strings.reversalReasonLabel,
            confirmLabel = strings.submit,
            cancelLabel = strings.cancel,
            onDismiss = { reverseLoanTarget = null },
            onConfirm = { reason ->
                onReverseLoan(loan, reason)
                reverseLoanTarget = null
            },
        )
    }

    if (showPeerLoanDialog && members.size >= 2) {
        PeerLoanDialog(
            members = members,
            strings = strings,
            onDismiss = { showPeerLoanDialog = false },
            onSubmit = { lender, borrower, amt, dueMs, note ->
                onRecordPeerLoan(lender, borrower, amt, dueMs, note)
                showPeerLoanDialog = false
            },
        )
    }

    repayPeerTarget?.let { p ->
        AmountInputDialog(
            title = strings.recordRepayment,
            subtitle = "${p.borrowerName} → ${p.lenderName}",
            defaultAmount = p.outstandingTzs,
            maxAmount = p.outstandingTzs,
            amountLabel = strings.amountTzs,
            confirmLabel = strings.confirmBtn,
            cancelLabel = strings.cancel,
            onDismiss = { repayPeerTarget = null },
            onConfirm = { amt ->
                onRepayPeerLoan(p, amt)
                repayPeerTarget = null
            },
        )
    }
}

@Composable
private fun LoanStripMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
        Text(value, style = MoneySmallStyle, color = color, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueLoanDialog(
    members: List<Member>,
    availableCashTzs: Long,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onSubmit: (Member, Long, Double, String, Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedMember by remember { mutableStateOf(members.first()) }
    var principalText by remember { mutableStateOf("") }
    var interestText by remember { mutableStateOf("0") }
    var daysText by remember { mutableStateOf("30") }
    var purpose by remember { mutableStateOf("") }

    val principal = principalText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val rate = interestText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
    val days = (daysText.filter { it.isDigit() }.toLongOrNull() ?: 30L).coerceIn(1L, 730L)
    val valid = principal in 1L..availableCashTzs && purpose.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.issueLoan) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${strings.availableCash}: ${TzsFormatter.format(availableCashTzs)}", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedMember.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.borrower) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        members.forEach { m ->
                            DropdownMenuItem(text = { Text(m.fullName) }, onClick = { selectedMember = m; expanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.amountTzs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (principal > availableCashTzs && availableCashTzs >= 0L) {
                    Text("Exceeds available cash balance", color = Rose600, style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = interestText,
                        onValueChange = { interestText = it },
                        label = { Text(strings.interestRate) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text(strings.purpose) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedMember, principal, rate, purpose, System.currentTimeMillis() + days * KikobaCalculator.MS_PER_DAY) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
            ) { Text(strings.issueLoan) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

@Composable
private fun RepayLoanDialog(
    loan: Loan,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String) -> Unit,
) {
    var amountText by remember { mutableStateOf(loan.outstandingBalanceTzs.toString()) }
    var method by remember { mutableStateOf("M-Pesa") }
    var note by remember { mutableStateOf("") }
    val amt = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val valid = amt in 1L..loan.outstandingBalanceTzs

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.recordRepayment}: ${loan.memberName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${strings.remainingLabel}: ${TzsFormatter.format(loan.outstandingBalanceTzs)}", style = MaterialTheme.typography.labelSmall, color = Rose600)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(strings.amountTzs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                onClick = { onConfirm(amt, method, note) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
            ) { Text(strings.confirmBtn) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeerLoanDialog(
    members: List<Member>,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onSubmit: (Member, Member, Long, Long, String) -> Unit,
) {
    var lenderExp by remember { mutableStateOf(false) }
    var borrowerExp by remember { mutableStateOf(false) }
    var lender by remember { mutableStateOf(members[0]) }
    var borrower by remember { mutableStateOf(members[1]) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recordPeerLoan) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = lenderExp, onExpandedChange = { lenderExp = it }) {
                    OutlinedTextField(
                        value = lender.fullName, onValueChange = {}, readOnly = true,
                        label = { Text(strings.lender) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(lenderExp) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = lenderExp, onDismissRequest = { lenderExp = false }) {
                        members.forEach { m -> DropdownMenuItem(text = { Text(m.fullName) }, onClick = { lender = m; lenderExp = false }) }
                    }
                }
                ExposedDropdownMenuBox(expanded = borrowerExp, onExpandedChange = { borrowerExp = it }) {
                    OutlinedTextField(
                        value = borrower.fullName, onValueChange = {}, readOnly = true,
                        label = { Text(strings.borrower) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(borrowerExp) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = borrowerExp, onDismissRequest = { borrowerExp = false }) {
                        members.forEach { m -> DropdownMenuItem(text = { Text(m.fullName) }, onClick = { borrower = m; borrowerExp = false }) }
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
                onClick = { onSubmit(lender, borrower, amount, System.currentTimeMillis() + 30L * KikobaCalculator.MS_PER_DAY, note) },
                enabled = amount > 0L && lender.id != borrower.id,
                colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}
