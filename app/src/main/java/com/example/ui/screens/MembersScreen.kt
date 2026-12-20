package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.KikobaStrings
import com.example.core.TzsFormatter
import com.example.data.Contribution
import com.example.data.Fine
import com.example.data.GroupSummary
import com.example.data.Loan
import com.example.data.Member
import com.example.reports.ReportExporter
import com.example.reports.ReportType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialStatusBadge
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SheetHeaderRow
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
fun MembersScreen(
    isAdmin: Boolean,
    summary: GroupSummary,
    members: List<Member>,
    contributions: List<Contribution>,
    fines: List<Fine>,
    loans: List<Loan>,
    currentCycleWeek: String,
    strings: KikobaStrings,
    onAddMember: (String, String, String) -> Unit,
    onUpdateMember: (String, String, String, String, String) -> Unit,
    onExportFeedback: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedMember by remember { mutableStateOf<Member?>(null) }
    var editingMember by remember { mutableStateOf<Member?>(null) }

    val paidThisWeekIds = remember(contributions, currentCycleWeek) {
        contributions
            .filter { it.cycleWeek == currentCycleWeek && it.status == "CONFIRMED" }
            .map { it.memberId }
            .toSet()
    }

    val filtered = remember(members, search, filter, paidThisWeekIds) {
        members.filter { m ->
            val matchesQuery = search.isBlank() || m.fullName.contains(search, ignoreCase = true) || m.memberCode.contains(search, ignoreCase = true)
            val matchesFilter = when (filter) {
                "PAID" -> m.id in paidThisWeekIds
                "OVERDUE" -> m.id !in paidThisWeekIds
                "LOAN" -> m.outstandingLoanBalanceTzs > 0L
                "FINES" -> m.outstandingFinesTzs > 0L
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Emerald600,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_member_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.addMember)
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Text(
                "${strings.membersTitle} (${members.size})",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.searchMembers) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("search_members_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "ALL" to strings.filterAll,
                    "PAID" to strings.filterPaid,
                    "OVERDUE" to strings.filterOverdue,
                    "LOAN" to strings.filterHasLoan,
                    "FINES" to strings.filterHasFines,
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    title = strings.noDataYet,
                    subtitle = if (!isAdmin) strings.unlinkedMemberBanner else null,
                    icon = Icons.Rounded.Groups,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                ) {
                    items(filtered, key = { it.id }) { member ->
                        val hasIssue = member.outstandingFinesTzs > 0L || member.outstandingLoanBalanceTzs > 0L
                        val paidThisWeek = member.id in paidThisWeekIds
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { selectedMember = member }
                                .testTag("member_card_${member.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MemberAvatar(
                                    name = member.fullName,
                                    accentColor = if (paidThisWeek) Emerald600 else Amber600,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(member.fullName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(member.memberCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${strings.totalContributions}: ${TzsFormatter.format(member.totalContributionsTzs)}",
                                        style = MoneySmallStyle,
                                        color = Emerald700,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = if (paidThisWeek) strings.statusPaid else strings.filterOverdue,
                                            containerColor = if (paidThisWeek) Emerald100 else Amber100,
                                            contentColor = if (paidThisWeek) Emerald700 else Amber600,
                                        )
                                        if (member.outstandingFinesTzs > 0L) {
                                            StatusPill(
                                                label = "Fine ${TzsFormatter.formatCompact(member.outstandingFinesTzs)}",
                                                containerColor = Rose100,
                                                contentColor = Rose600,
                                            )
                                        }
                                        if (member.outstandingLoanBalanceTzs > 0L) {
                                            StatusPill(
                                                label = "Loan ${TzsFormatter.formatCompact(member.outstandingLoanBalanceTzs)}",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = Navy900,
                                            )
                                        }
                                    }
                                }
                                if (isAdmin) {
                                    IconButton(onClick = { editingMember = member }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else {
                                    StatusPill(
                                        label = if (hasIssue) "!" else "OK",
                                        containerColor = if (hasIssue) Amber100 else Emerald100,
                                        contentColor = if (hasIssue) Amber600 else Emerald700,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MemberFormDialog(
            title = strings.addMember,
            initialName = "",
            initialPhone = "",
            initialEmail = "",
            strings = strings,
            onDismiss = { showAddDialog = false },
            onSubmit = { name, phone, email ->
                onAddMember(name, phone, email)
                showAddDialog = false
            },
        )
    }

    editingMember?.let { m ->
        MemberFormDialog(
            title = "${m.memberCode} — ${m.fullName}",
            initialName = m.fullName,
            initialPhone = m.phone,
            initialEmail = m.email,
            strings = strings,
            onDismiss = { editingMember = null },
            onSubmit = { name, phone, email ->
                onUpdateMember(m.id, name, phone, email, m.status)
                editingMember = null
            },
        )
    }

    selectedMember?.let { member ->
        val context = LocalContext.current
        val mContribs = contributions.filter { it.memberId == member.id }
        val mFines = fines.filter { it.memberId == member.id }
        val mLoans = loans.filter { it.memberId == member.id }

        ModalBottomSheet(onDismissRequest = { selectedMember = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SheetHeaderRow("${member.memberCode} • ${member.fullName}") { selectedMember = null }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinancialStatusBadge(
                        if (member.outstandingFinesTzs == 0L && member.outstandingLoanBalanceTzs == 0L) "ACTIVE" else "PARTIAL",
                        strings,
                    )
                    Text(
                        if (member.outstandingFinesTzs == 0L) strings.goodStanding else strings.attentionNeeded,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (member.email.isNotBlank() || member.phone.isNotBlank()) {
                    Text(
                        listOf(member.phone, member.email).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Personal KPI Summary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailRow(strings.totalContributions, TzsFormatter.format(member.totalContributionsTzs), Emerald700)
                        DetailRow(strings.outstandingFines, TzsFormatter.format(member.outstandingFinesTzs), Rose600)
                        DetailRow(strings.totalBorrowed, TzsFormatter.format(member.totalLoansBorrowedTzs), MaterialTheme.colorScheme.onSurface)
                        DetailRow(strings.outstandingLoans, TzsFormatter.format(member.outstandingLoanBalanceTzs), Navy900)
                        DetailRow(strings.missedWeeks, member.missedWeeksCount.toString(), Amber600)
                    }
                }

                // Export Statement Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val report = ReportExporter.buildReport(
                                ReportType.MEMBER_STATEMENT, summary, members, contributions, fines, loans, emptyList(), currentCycleWeek, member
                            )
                            ReportExporter.exportAndSharePdf(context, report)
                                .onFailure { onExportFeedback(it.localizedMessage ?: "PDF export failed") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                    OutlinedButton(
                        onClick = {
                            val report = ReportExporter.buildReport(
                                ReportType.MEMBER_STATEMENT, summary, members, contributions, fines, loans, emptyList(), currentCycleWeek, member
                            )
                            ReportExporter.exportAndShareCsv(context, report)
                                .onFailure { onExportFeedback(it.localizedMessage ?: "CSV export failed") }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportExcel)
                    }
                }

                // Recent member history summary
                Text(strings.paymentHistory, style = MaterialTheme.typography.titleMedium)
                val historyLines = buildList {
                    mContribs.take(4).forEach {
                        add("${it.cycleWeek} • ${TzsFormatter.format(it.amountPaidTzs)} (${it.status})")
                    }
                    mFines.take(3).forEach {
                        add("Fine ${it.cycleWeek} • ${TzsFormatter.format(it.amountTzs)} (${it.status})")
                    }
                    mLoans.take(3).forEach {
                        add("Loan • ${TzsFormatter.format(it.principalTzs)} bal ${TzsFormatter.format(it.outstandingBalanceTzs)} (${it.status})")
                    }
                }
                if (historyLines.isEmpty()) {
                    Text(strings.noDataYet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    historyLines.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MoneySmallStyle, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MemberFormDialog(
    title: String,
    initialName: String,
    initialPhone: String,
    initialEmail: String,
    strings: KikobaStrings,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var email by remember { mutableStateOf(initialEmail) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.memberLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (+255...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(strings.linkEmail) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(name, phone, email) },
                enabled = name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                modifier = Modifier.testTag("member_save_button"),
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}
