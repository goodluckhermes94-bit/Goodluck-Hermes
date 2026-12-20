package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLang
import com.example.core.KikobaCalculator
import com.example.core.KikobaStrings
import com.example.core.TzsFormatter
import com.example.data.Contribution
import com.example.data.FinancialTransaction
import com.example.data.GroupConfig
import com.example.data.GroupSummary
import com.example.data.Member
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FinancialStatusBadge
import com.example.ui.components.FundAllocationDonut
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Gold500
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneySmallStyle
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.Rose600

@Composable
fun DashboardScreen(
    profile: UserProfile,
    config: GroupConfig,
    summary: GroupSummary,
    members: List<Member>,
    contributions: List<Contribution>,
    transactions: List<FinancialTransaction>,
    notificationCount: Int,
    strings: KikobaStrings,
    onToggleLang: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSeedMembers: () -> Unit,
    onNavigateToContributions: () -> Unit,
    onNavigateToLoans: () -> Unit,
    onNavigateToFines: () -> Unit,
    onSendReminder: () -> Unit,
) {
    val isAdmin = profile.isAdminRole
    val cycles = remember(config.deadlineHour) {
        KikobaCalculator.currentAndRecentSundays(6, config.deadlineHour.toInt()).reversed()
    }
    val weeklyLabels = cycles.map { it.label }
    val weeklyValues = cycles.map { cycle ->
        contributions
            .filter { it.cycleWeek == cycle.cycleWeek && it.status == "CONFIRMED" }
            .sumOf { it.amountPaidTzs }
    }
    val currentWeekProgress = if (summary.currentWeekTargetTzs > 0L) {
        (summary.currentWeekCollectedTzs.toFloat() / summary.currentWeekTargetTzs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val myMember = if (!isAdmin) members.firstOrNull() else null
    val heroBitmap = rememberAsyncDrawableBitmap(R.drawable.img_hero_vault_1797766032140)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Vault Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Navy900),
            ) {
                if (heroBitmap != null) {
                    Image(
                        bitmap = heroBitmap,
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                        alpha = 0.72f,
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Navy950.copy(alpha = 0.88f), Navy900.copy(alpha = 0.48f))
                            )
                        )
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = if (isAdmin) strings.roleAdmin else strings.roleMember,
                                containerColor = if (isAdmin) Emerald500 else Navy700,
                                contentColor = if (isAdmin) Navy950 else Color.White,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Navy800.copy(alpha = 0.9f),
                                onClick = onToggleLang,
                                modifier = Modifier.testTag("dashboard_lang_button"),
                            ) {
                                Text(
                                    text = if (strings.lang == AppLang.EN) "EN / SW" else "SW / EN",
                                    color = Emerald400,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("notifications_bell_button"),
                        ) {
                            Box {
                                Icon(
                                    if (notificationCount > 0) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                    contentDescription = strings.notificationsTitle,
                                    tint = Color.White,
                                )
                                if (notificationCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Emerald400)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = strings.availableCash.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = TzsFormatter.format(summary.availableCashBalanceTzs),
                        style = MoneyLargeStyle,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(strings.totalCollected, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(TzsFormatter.format(summary.totalMoneyCollectedTzs), style = MoneySmallStyle, color = Emerald400)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.outstandingLoans, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                            Text(TzsFormatter.format(summary.outstandingLoanBalanceTzs), style = MoneySmallStyle, color = Color.White)
                        }
                    }
                }
            }
        }

        // First-time Admin onboarding card to register the 12 founding members
        if (isAdmin && members.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Emerald100),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = Emerald700, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(strings.seedMembersPrompt, style = MaterialTheme.typography.titleMedium, color = Navy900)
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onSeedMembers,
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("seed_members_button"),
                        ) {
                            Text(strings.seedMembersBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Member read-only or unlinked notice
        if (!isAdmin) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (myMember == null) Amber600.copy(alpha = 0.14f) else Navy900.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (myMember == null) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (myMember == null) Amber600 else Navy900,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (myMember == null) strings.unlinkedMemberBanner else strings.memberReadOnlyBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            if (myMember != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${strings.myOverview} — ${myMember.fullName}", style = MaterialTheme.typography.titleMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MiniMetric(strings.totalContributions, TzsFormatter.format(myMember.totalContributionsTzs), Emerald600)
                                MiniMetric(strings.outstandingFines, TzsFormatter.format(myMember.outstandingFinesTzs), Rose600)
                                MiniMetric(strings.outstandingLoans, TzsFormatter.format(myMember.outstandingLoanBalanceTzs), Navy700)
                            }
                        }
                    }
                }
            }
        }

        // Weekly Sunday Collection Progress Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.weeklyProgress, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${summary.currentWeekPaidCount} ${strings.paidOfMembers} ${summary.totalMembers} • ${strings.sundayDeadline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            label = "${(currentWeekProgress * 100).toInt()}%",
                            containerColor = Emerald100,
                            contentColor = Emerald700,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { currentWeekProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Emerald500,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(TzsFormatter.format(summary.currentWeekCollectedTzs), style = MoneySmallStyle, color = Emerald700)
                        Text(TzsFormatter.format(summary.currentWeekTargetTzs), style = MoneySmallStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Admin Quick Actions Grid
        if (isAdmin) {
            item {
                SectionHeader(strings.quickActions)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(strings.confirmPayment, Icons.Rounded.AddCard, Emerald600, onNavigateToContributions, Modifier.weight(1f).testTag("qa_confirm_payment"))
                    QuickActionTile(strings.issueLoan, Icons.Rounded.AccountBalance, Navy900, onNavigateToLoans, Modifier.weight(1f).testTag("qa_issue_loan"))
                    QuickActionTile(strings.addFine, Icons.Rounded.Gavel, Amber600, onNavigateToFines, Modifier.weight(1f).testTag("qa_add_fine"))
                    QuickActionTile(strings.sendReminder, Icons.Rounded.NotificationsActive, Emerald700, onSendReminder, Modifier.weight(1f).testTag("qa_send_reminder"))
                }
            }
        }

        // 2x2 KPI Financial Summary Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiMetricCard(
                        title = strings.totalContributions,
                        value = TzsFormatter.formatCompact(summary.totalContributionsTzs),
                        subtitle = TzsFormatter.format(summary.totalContributionsTzs),
                        icon = Icons.Rounded.Savings,
                        accentColor = Emerald600,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        title = strings.finesCollected,
                        value = TzsFormatter.formatCompact(summary.totalFinesCollectedTzs),
                        subtitle = "${strings.outstandingFines}: ${TzsFormatter.formatCompact(summary.outstandingFinesTzs)}",
                        icon = Icons.Rounded.Gavel,
                        accentColor = Amber600,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiMetricCard(
                        title = strings.loansIssued,
                        value = TzsFormatter.formatCompact(summary.totalLoansIssuedTzs),
                        subtitle = "${strings.loansRepaid}: ${TzsFormatter.formatCompact(summary.totalLoansRepaidTzs)}",
                        icon = Icons.Rounded.Payments,
                        accentColor = Navy700,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        title = strings.outstandingLoans,
                        value = TzsFormatter.formatCompact(summary.outstandingLoanBalanceTzs),
                        subtitle = TzsFormatter.format(summary.outstandingLoanBalanceTzs),
                        icon = Icons.Rounded.TrendingUp,
                        accentColor = Rose600,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Interactive Weekly Contributions Bar Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(strings.weeklyTrend, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    WeeklyBarChart(
                        labels = weeklyLabels,
                        values = weeklyValues,
                        target = summary.currentWeekTargetTzs.coerceAtLeast(60_000L),
                    )
                }
            }
        }

        // Fund Allocation Donut Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(strings.fundAllocation, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    FundAllocationDonut(
                        cashBalance = summary.availableCashBalanceTzs,
                        loansOutstanding = summary.outstandingLoanBalanceTzs,
                        finesOutstanding = summary.outstandingFinesTzs,
                        cashLabel = strings.availableCash,
                        loansLabel = strings.outstandingLoans,
                        finesLabel = strings.outstandingFines,
                    )
                }
            }
        }

        // Recent Activity Feed
        item {
            SectionHeader(strings.recentActivity)
        }
        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    title = strings.noDataYet,
                    subtitle = if (isAdmin) strings.confirmPayment else strings.memberReadOnlyBanner,
                    icon = Icons.Rounded.ReceiptLong,
                )
            }
        } else {
            items(transactions.take(8), key = { it.id }) { tx ->
                TransactionRowCard(tx, strings)
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MoneySmallStyle, color = color)
    }
}

@Composable
fun TransactionRowCard(tx: FinancialTransaction, strings: KikobaStrings) {
    val isIn = tx.direction == "IN"
    val color = when {
        tx.txType == "REVERSAL" -> Rose600
        isIn -> Emerald600
        else -> Navy700
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.memberName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tx.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    tx.createdAt?.toDate()?.time?.let { TzsFormatter.formatDateTime(it) } ?: "-",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isIn) "+" else "-"}${TzsFormatter.format(tx.amountTzs, false)}",
                    style = MoneySmallStyle,
                    color = color,
                )
                FinancialStatusBadge(tx.txType, strings)
            }
        }
    }
}
