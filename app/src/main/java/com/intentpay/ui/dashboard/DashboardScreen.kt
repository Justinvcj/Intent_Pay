package com.intentpay.ui.dashboard

import com.intentpay.ui.components.LocalCategoryCatalog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.intentpay.ui.components.IntentPayMark
import com.intentpay.ui.components.PrimaryButton
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.intentpay.data.local.TransactionEntity
import com.intentpay.ui.components.DetectedDot
import com.intentpay.ui.components.GroupedCard
import com.intentpay.ui.components.ListDivider
import com.intentpay.ui.components.ScreenTitle
import com.intentpay.ui.components.displayMerchant
import com.intentpay.ui.components.formatInr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToManualPayment: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPendingReview: () -> Unit,
    onNavigateToHistory: () -> Unit = {}
) {
    val transactions by viewModel.allTransactions.collectAsState()
    val budget by viewModel.budgetDetails.collectAsState()
    val todaySpending by viewModel.todaySpending.collectAsState()
    val monthSpending by viewModel.monthSpending.collectAsState()
    val pendingCount by viewModel.uncategorizedCount.collectAsState()

    val safeToday = todaySpending ?: 0.0
    val safeMonth = monthSpending ?: 0.0
    val monthlyBudget = budget?.monthlyBudget ?: 10000.0
    val progress = if (monthlyBudget > 0) (safeMonth / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f
    val overBudget = safeMonth > monthlyBudget
    val monthTitle = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(Date())

    val colors = MaterialTheme.colorScheme
    val amountParts = formatInr(safeMonth).split(".")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ScreenTitle("Overview")
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                IntentPayMark(color = colors.primary, size = 32.dp)
            }
        }

        // The one large figure on the screen, with a thin budget line under it.
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Spent this month",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = buildAnnotatedString {
                        append(amountParts[0])
                        withStyle(SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Normal)) {
                            append("." + amountParts.getOrElse(1) { "00" })
                        }
                    },
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.onBackground,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Monthly budget", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text(formatInr(monthlyBudget), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (overBudget) colors.error else colors.primary,
                    trackColor = colors.outlineVariant,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (overBudget) "${formatInr(safeMonth - monthlyBudget)} over budget" else "${formatInr(monthlyBudget - safeMonth)} remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overBudget) colors.error else colors.primary
                    )
                    Text(
                        text = "${(progress * 100).roundToInt()}% used",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        item {
            GroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Spent today", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Text(
                        text = formatInr(safeToday),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurface
                    )
                }
                if (pendingCount > 0) {
                    ListDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToPendingReview() }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$pendingCount",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.primary,
                            modifier = Modifier.width(32.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Payments to review", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                            Text(
                                "Choose a category for each payment",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent payments", style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
                if (transactions.isNotEmpty()) {
                    Text(
                        "View all",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClick = onNavigateToHistory)
                            .heightIn(min = 48.dp)
                            .wrapContentHeight(Alignment.CenterVertically)
                    )
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No payments yet", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Add a payment, or turn on detection in Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    PrimaryButton("Add payment", onClick = onNavigateToManualPayment)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onNavigateToSettings) { Text("Set up detection") }
                }
            }
        } else {
            item {
                GroupedCard {
                    transactions.forEachIndexed { index, tx ->
                        TransactionRow(tx)
                        if (index < transactions.size - 1) ListDivider(startInset = 68.dp)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DetectedDot()
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Detected automatically", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun TransactionRow(tx: TransactionEntity) {
    val catalog = LocalCategoryCatalog.current
    val dateStr = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(tx.dateMillis))
    val colors = MaterialTheme.colorScheme
    val isIncome = tx.isIncome
    val amountColor = if (isIncome) colors.tertiary else colors.onSurface
    val sign = if (isIncome) "+" else "−"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InitialAvatar(initial = displayMerchant(tx.merchant).take(1).uppercase())

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayMerchant(tx.merchant),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (tx.autoDetected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    DetectedDot()
                }
            }
            Text(
                text = "${tx.purpose ?: if (isIncome) "Income" else catalog.label(tx.categoryName)} · $dateStr",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = "$sign${formatInr(tx.amount)}",
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = amountColor
        )
    }
}

/** Flat initial avatar: a rounded square one surface step above the background. */
@Composable
private fun InitialAvatar(initial: String) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
