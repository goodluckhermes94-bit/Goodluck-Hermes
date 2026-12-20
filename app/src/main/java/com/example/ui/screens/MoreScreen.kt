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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLang
import com.example.core.KikobaStrings
import com.example.core.TzsFormatter
import com.example.data.AuditLog
import com.example.data.Contribution
import com.example.data.Fine
import com.example.data.GroupConfig
import com.example.data.GroupSummary
import com.example.data.Loan
import com.example.data.Member
import com.example.data.NotificationItem
import com.example.data.PeerLoan
import com.example.data.UserProfile
import com.example.reports.ReportExporter
import com.example.reports.ReportType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose600

@Composable
fun MoreScreen(
    initialTab: Int = 0,
    profile: UserProfile,
    config: GroupConfig,
    summary: GroupSummary,
    members: List<Member>,
    contributions: List<Contribution>,
    fines: List<Fine>,
    loans: List<Loan>,
    peerLoans: List<PeerLoan>,
    notifications: List<NotificationItem>,
    auditLogs: List<AuditLog>,
    currentCycleWeek: String,
    strings: KikobaStrings,
    onToggleLang: (AppLang) -> Unit,
    onUpdateRules: (String, Long, Long, Long) -> Unit,
    onSendSundayReminder: () -> Unit,
    onSendCustomNotification: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    onExportFeedback: (String) -> Unit,
) {
    val isAdmin = profile.isAdminRole
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showEditRules by remember { mutableStateOf(false) }
    var showCustomNotif by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val tabs = remember(isAdmin, strings) {
        buildList {
            add(strings.reportsTitle)
            add(strings.notificationsTitle)
            if (isAdmin) add(strings.auditLogTitle)
            add(strings.settingsTitle)
        }
    }
    val safeTab = selectedTab.coerceIn(0, tabs.lastIndex)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(strings.moreTitle, style = MaterialTheme.typography.headlineMedium)
            Text("${profile.displayName} • ${profile.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        PrimaryScrollableTabRow(
            selectedTabIndex = safeTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(selected = safeTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
            }
        }

        val currentSection = tabs[safeTab]
        when (currentSection) {
            strings.reportsTitle -> {
                val reportItems = listOf(
                    ReportType.WEEKLY_CONTRIBUTIONS to strings.reportWeekly,
                    ReportType.MONTHLY_FINANCIAL to strings.reportMonthly,
                    ReportType.MEMBER_STATEMENT to strings.reportMember,
                    ReportType.LOANS to strings.reportLoans,
                    ReportType.FINES to strings.reportFines,
                    ReportType.COMPLETE_STATEMENT to strings.reportComplete,
                )
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(reportItems) { (type, label) ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Assessment, contentDescription = null, tint = Emerald600, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val report = ReportExporter.buildReport(
                                                type, summary, members, contributions, fines, loans, peerLoans, currentCycleWeek, members.firstOrNull()
                                            )
                                            ReportExporter.exportAndSharePdf(context, report)
                                                .onFailure { onExportFeedback(it.localizedMessage ?: "PDF failed") }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("export_pdf_${type.name.lowercase()}"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.exportPdf)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val report = ReportExporter.buildReport(
                                                type, summary, members, contributions, fines, loans, peerLoans, currentCycleWeek, members.firstOrNull()
                                            )
                                            ReportExporter.exportAndShareCsv(context, report)
                                                .onFailure { onExportFeedback(it.localizedMessage ?: "CSV failed") }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).testTag("export_csv_${type.name.lowercase()}"),
                                    ) {
                                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.exportExcel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            strings.notificationsTitle -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isAdmin) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSendSundayReminder,
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("send_sunday_reminder_btn"),
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.sendReminder)
                                }
                                OutlinedButton(
                                    onClick = { showCustomNotif = true },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("Custom") }
                            }
                        }
                    }
                    if (notifications.isEmpty()) {
                        item { EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.Notifications) }
                    } else {
                        items(notifications, key = { it.id }) { n ->
                            val isSw = strings.lang == AppLang.SW
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (isSw) n.titleSw else n.titleEn, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            label = n.category.replace("_", " "),
                                            containerColor = if (n.category == "FINE" || n.category == "OVERDUE") Amber100 else Emerald100,
                                            contentColor = if (n.category == "FINE" || n.category == "OVERDUE") Amber600 else Emerald700,
                                        )
                                    }
                                    Text(if (isSw) n.bodySw else n.bodyEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        n.createdAt?.toDate()?.time?.let { TzsFormatter.formatDateTime(it) } ?: "-",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            strings.auditLogTitle -> {
                if (auditLogs.isEmpty()) {
                    Column(Modifier.padding(16.dp)) {
                        EmptyStateCard(title = strings.noDataYet, icon = Icons.Rounded.HistoryEdu)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(auditLogs, key = { it.id }) { log ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        StatusPill(log.action, Emerald100, Emerald700)
                                        Text(
                                            log.createdAt?.toDate()?.time?.let { TzsFormatter.formatDateTime(it) } ?: "-",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(log.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("By ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (log.reason.isNotBlank()) {
                                        Text("Reason: ${log.reason}", style = MaterialTheme.typography.labelSmall, color = Rose600)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Role badge card
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Navy900,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text(profile.email, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                                }
                                StatusPill(
                                    label = if (isAdmin) strings.roleAdmin else strings.roleMember,
                                    containerColor = Emerald600,
                                    contentColor = Color.White,
                                )
                            }
                        }
                    }

                    // Language Switcher
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Language, contentDescription = null, tint = Emerald600)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val isEn = strings.lang == AppLang.EN
                                    Button(
                                        onClick = { onToggleLang(AppLang.EN) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isEn) Navy900 else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isEn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.weight(1f).testTag("lang_en_btn"),
                                    ) { Text("English") }
                                    Button(
                                        onClick = { onToggleLang(AppLang.SW) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (!isEn) Navy900 else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (!isEn) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        ),
                                        modifier = Modifier.weight(1f).testTag("lang_sw_btn"),
                                    ) { Text("Kiswahili") }
                                }
                            }
                        }
                    }

                    // Group Rules Card
                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Rule, contentDescription = null, tint = Navy900)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.groupRulesTitle, style = MaterialTheme.typography.titleMedium)
                                    }
                                    if (isAdmin) {
                                        TextButton(onClick = { showEditRules = true }) { Text(strings.editRules) }
                                    }
                                }
                                RuleLine(strings.weeklyAmountLabel, TzsFormatter.format(config.contributionAmountTzs))
                                RuleLine(strings.deadlineHourLabel, "Sunday ${config.deadlineHour}:00 EAT")
                                RuleLine(strings.finePerDayLabel, "${TzsFormatter.format(config.finePerDayTzs)} / day")
                            }
                        }
                    }

                    // Sign Out Button
                    item {
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Rose600)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.signOut, color = Rose600, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showEditRules) {
        var name by remember { mutableStateOf(config.groupName) }
        var weekly by remember { mutableStateOf(config.contributionAmountTzs.toString()) }
        var hour by remember { mutableStateOf(config.deadlineHour.toString()) }
        var fine by remember { mutableStateOf(config.finePerDayTzs.toString()) }
        AlertDialog(
            onDismissRequest = { showEditRules = false },
            title = { Text(strings.editRules) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Group Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = weekly, onValueChange = { weekly = it.filter { c -> c.isDigit() } }, label = { Text(strings.weeklyAmountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hour, onValueChange = { hour = it.filter { c -> c.isDigit() } }, label = { Text(strings.deadlineHourLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fine, onValueChange = { fine = it.filter { c -> c.isDigit() } }, label = { Text(strings.finePerDayLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRules(
                            name,
                            weekly.toLongOrNull() ?: 5_000L,
                            (hour.toLongOrNull() ?: 18L).coerceIn(0L, 23L),
                            fine.toLongOrNull() ?: 500L,
                        )
                        showEditRules = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEditRules = false }) { Text(strings.cancel) } },
        )
    }

    if (showCustomNotif) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomNotif = false },
            title = { Text(strings.sendReminder) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendCustomNotification(title, body, "SUNDAY_REMINDER")
                        showCustomNotif = false
                    },
                    enabled = title.isNotBlank() && body.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                ) { Text(strings.submit) }
            },
            dismissButton = { TextButton(onClick = { showCustomNotif = false }) { Text(strings.cancel) } },
        )
    }
}

@Composable
private fun RuleLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
