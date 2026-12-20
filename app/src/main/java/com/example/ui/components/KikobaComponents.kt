package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.KikobaCalculator
import com.example.core.KikobaStrings
import com.example.core.TzsFormatter
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Gold500
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import com.example.ui.theme.Navy100
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose100
import com.example.ui.theme.Rose600
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate600

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun FinancialStatusBadge(status: String, strings: KikobaStrings) {
    val (label, bg, fg) = when (status.uppercase()) {
        "CONFIRMED", "PAID", "ACTIVE", "POSTED" -> Triple(
            when (status.uppercase()) {
                "CONFIRMED" -> strings.statusConfirmed
                "PAID" -> strings.statusPaid
                "ACTIVE" -> strings.statusActive
                else -> status
            },
            Emerald100,
            Emerald700,
        )
        "PARTIAL", "PENDING" -> Triple(
            if (status.uppercase() == "PARTIAL") strings.statusPartial else status,
            Amber100,
            Amber600,
        )
        "UNPAID", "OVERDUE" -> Triple(
            if (status.uppercase() == "UNPAID") strings.statusUnpaid else strings.statusOverdue,
            Rose100,
            Rose600,
        )
        "REVERSED", "WAIVED", "INACTIVE" -> Triple(
            when (status.uppercase()) {
                "REVERSED" -> strings.statusReversed
                "WAIVED" -> strings.statusWaived
                else -> strings.statusInactive
            },
            Slate100,
            Slate600,
        )
        else -> Triple(status, Navy100, Navy900)
    }
    StatusPill(label = label, containerColor = bg, contentColor = fg)
}

@Composable
fun MemberAvatar(
    name: String,
    accentColor: Color = Emerald600,
    sizeDp: Int = 44,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Navy900),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size((sizeDp - 4).dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = KikobaCalculator.initials(name),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MoneyMediumStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(actionLabel, color = Emerald600, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector = Icons.Rounded.Inbox,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Emerald100.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Emerald700, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun WeeklyBarChart(
    labels: List<String>,
    values: List<Long>,
    target: Long,
    modifier: Modifier = Modifier,
) {
    var selectedIdx by remember(values) { mutableIntStateOf((values.lastIndex).coerceAtLeast(0)) }
    val maxVal = (values.maxOrNull() ?: 0L).coerceAtLeast(target).coerceAtLeast(5_000L)
    val barColor = Emerald500
    val selectedColor = Navy900
    val gridColor = Slate400.copy(alpha = 0.2f)

    Column(modifier = modifier) {
        if (values.isNotEmpty()) {
            val safeIdx = selectedIdx.coerceIn(0, values.lastIndex)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = labels.getOrElse(safeIdx) { "" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusPill(
                    label = TzsFormatter.format(values.getOrElse(safeIdx) { 0L }),
                    containerColor = Emerald100,
                    contentColor = Emerald700,
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        if (values.isNotEmpty()) {
                            val slotW = size.width.toFloat() / values.size.toFloat()
                            selectedIdx = (offset.x / slotW).toInt().coerceIn(0, values.lastIndex)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                val h = size.height
                val w = size.width
                // Horizontal guidelines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ratio ->
                    val y = h * (1f - ratio)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                }
                if (values.isNotEmpty()) {
                    val slotW = w / values.size.toFloat()
                    val barW = (slotW * 0.52f).coerceAtMost(28.dp.toPx())
                    values.forEachIndexed { idx, v ->
                        val frac = (v.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
                        val barH = frac * (h - 10.dp.toPx())
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = h - barH
                        drawRoundRect(
                            color = if (idx == selectedIdx) selectedColor else barColor,
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            labels.forEachIndexed { idx, label ->
                Text(
                    text = label.removePrefix("Sun ").take(6),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIdx) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun FundAllocationDonut(
    cashBalance: Long,
    loansOutstanding: Long,
    finesOutstanding: Long,
    cashLabel: String,
    loansLabel: String,
    finesLabel: String,
) {
    val safeCash = cashBalance.coerceAtLeast(0L)
    val safeLoans = loansOutstanding.coerceAtLeast(0L)
    val safeFines = finesOutstanding.coerceAtLeast(0L)
    val total = (safeCash + safeLoans + safeFines).coerceAtLeast(1L)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(modifier = Modifier.size(118.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(118.dp)) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                val inset = 10.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                if (safeCash == 0L && safeLoans == 0L && safeFines == 0L) {
                    drawArc(Slate100, 0f, 360f, false, topLeft, arcSize, style = stroke)
                } else {
                    val cashSweep = 360f * safeCash / total
                    val loanSweep = 360f * safeLoans / total
                    val fineSweep = 360f * safeFines / total
                    var start = -90f
                    if (cashSweep > 0f) {
                        drawArc(Emerald500, start, cashSweep, false, topLeft, arcSize, style = stroke)
                        start += cashSweep
                    }
                    if (loanSweep > 0f) {
                        drawArc(Navy700, start, loanSweep, false, topLeft, arcSize, style = stroke)
                        start += loanSweep
                    }
                    if (fineSweep > 0f) {
                        drawArc(Gold500, start, fineSweep, false, topLeft, arcSize, style = stroke)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    TzsFormatter.formatCompact(safeCash + safeLoans + safeFines),
                    style = MoneySmallStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text("TZS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LegendItem(Emerald500, cashLabel, TzsFormatter.format(safeCash))
            LegendItem(Navy700, loansLabel, TzsFormatter.format(safeLoans))
            LegendItem(Gold500, finesLabel, TzsFormatter.format(safeFines))
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, amount: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(amount, style = MoneySmallStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
fun ReasonReversalDialog(
    title: String,
    subtitle: String,
    reasonLabel: String,
    confirmLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(reasonLabel) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("reversal_reason_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = Rose600, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_reversal_button"),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        },
    )
}

@Composable
fun PaymentMethodChips(
    selected: String,
    onSelect: (String) -> Unit,
) {
    val methods = listOf("M-Pesa", "Tigo Pesa", "Airtel Money", "Cash", "Bank")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        methods.take(3).forEach { m ->
            SelectablePill(m, selected == m, { onSelect(m) }, Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        methods.drop(3).forEach { m ->
            SelectablePill(m, selected == m, { onSelect(m) }, Modifier.weight(1f))
        }
    }
}

@Composable
fun SelectablePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Navy900 else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AmountInputDialog(
    title: String,
    subtitle: String,
    defaultAmount: Long,
    maxAmount: Long? = null,
    amountLabel: String,
    confirmLabel: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(defaultAmount.toString()) }
    val parsed = text.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val valid = parsed > 0L && (maxAmount == null || parsed <= maxAmount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { ch -> ch.isDigit() } },
                    label = { Text(amountLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("amount_dialog_input"),
                )
                if (maxAmount != null && parsed > maxAmount) {
                    Text(
                        "Max: ${TzsFormatter.format(maxAmount)}",
                        color = Rose600,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsed) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600, contentColor = Color.White),
                modifier = Modifier.testTag("amount_dialog_confirm"),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(cancelLabel) }
        },
    )
}

@Composable
fun SheetHeaderRow(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Close")
        }
    }
}
