package com.intentpay.ui.insights

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.intentpay.data.insights.CategoryChange
import com.intentpay.data.insights.Insights
import com.intentpay.data.insights.MerchantInsight
import com.intentpay.ui.components.GroupedCard
import com.intentpay.ui.components.ListDivider
import com.intentpay.ui.components.LocalCategoryCatalog
import com.intentpay.ui.components.ScreenTitle
import com.intentpay.ui.components.SectionLabel
import com.intentpay.ui.components.displayMerchant
import com.intentpay.ui.components.formatInr
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun InsightsScreen(viewModel: InsightsViewModel) {
    val insights by viewModel.insights.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)
    ) {
        ScreenTitle("Insights", modifier = Modifier.padding(bottom = 24.dp))

        val data = insights ?: return@Column

        if (!data.hasData) {
            EmptyInsights()
            return@Column
        }

        Pace(data)
        Spacer(Modifier.height(32.dp))
        Comparisons(data)
        Spacer(Modifier.height(32.dp))
        ByWeekday(data)
        if (data.topMerchants.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            TopMerchants(data.topMerchants)
        }
        if (data.categoryChanges.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            CategoryChanges(data.categoryChanges)
        }
        if (data.expenseCount > 0) {
            Spacer(Modifier.height(32.dp))
            Habits(data)
        }
    }
}

@Composable
private fun EmptyInsights() {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            "Not enough yet",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Insights appear after a few payments: your pace for the month, how this week compares, " +
                "where the money goes and what changed.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The headline: where this month is heading, and what can be spent per day to stay inside the budget. */
@Composable
private fun Pace(data: Insights) {
    val monthName = data.monthStart.format(DateTimeFormatter.ofPattern("LLLL", Locale.getDefault()))
    val projected = data.projected

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (projected != null) "Projected for $monthName" else "Spent so far in $monthName",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = formatInr(projected ?: data.monthSpent),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))

        if (projected == null) {
            Text(
                "A projection appears from the third day of the month.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (data.monthlyBudget > 0) {
            val diff = projected - data.monthlyBudget
            val over = diff > 0
            Text(
                text = if (over) {
                    "${formatInr(diff)} over your ${formatInr(data.monthlyBudget)} budget at this pace"
                } else {
                    "${formatInr(-diff)} under your ${formatInr(data.monthlyBudget)} budget at this pace"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val safe = data.safeDailySpend
        if (safe != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "You can spend about ${formatInr(safe)} a day for the rest of the month.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (data.monthlyBudget > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                "This month's budget is used up.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun Comparisons(data: Insights) {
    Column {
        SectionLabel("Compared with before")
        GroupedCard {
            InsightRow(
                title = "Last 7 days",
                comparison = InsightsText.comparison(data.weekChangePercent, "the 7 days before")
                    ?: Comparison("No spending in the 7 days before to compare", 0),
                value = formatInr(data.last7Days)
            )
            ListDivider()
            InsightRow(
                title = "This month so far",
                comparison = InsightsText.comparison(
                    data.monthChangePercent,
                    "the same days last month (${formatInr(data.sameDaysLastMonth)})"
                ) ?: Comparison("No spending in the same days last month to compare", 0),
                value = formatInr(data.monthSpent)
            )
        }
    }
}

@Composable
private fun ByWeekday(data: Insights) {
    val busiest = data.busiestWeekday
    val busiestName = busiest?.getDisplayName(TextStyle.FULL, Locale.getDefault())

    Column {
        SectionLabel("By day of the week")
        GroupedCard {
            Column(modifier = Modifier.padding(16.dp)) {
                WeekdayBars(data.weekdayTotals, busiest, busiestName)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (busiestName != null) {
                        "Last 8 weeks. You spend the most on ${busiestName}s."
                    } else {
                        "Last 8 weeks."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeekdayBars(totals: List<Double>, busiest: DayOfWeek?, busiestName: String?) {
    val max = totals.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val letters = listOf("M", "T", "W", "T", "F", "S", "S")
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier.semantics {
            contentDescription = "Spending by day of the week over the last 8 weeks" +
                if (busiestName != null) ", highest on $busiestName" else ""
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            totals.forEachIndexed { index, value ->
                val barHeight = (value / max * 88.0).toFloat().coerceAtLeast(4f).dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (busiest?.value == index + 1) accent else quiet)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            letters.forEachIndexed { index, letter ->
                Text(
                    text = letter,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (busiest?.value == index + 1) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun TopMerchants(merchants: List<MerchantInsight>) {
    Column {
        SectionLabel("Top merchants this month")
        GroupedCard {
            merchants.forEachIndexed { index, merchant ->
                InsightRow(
                    title = displayMerchant(merchant.name),
                    subtitle = InsightsText.paymentCount(merchant.count),
                    value = formatInr(merchant.amount)
                )
                if (index != merchants.lastIndex) ListDivider()
            }
        }
    }
}

@Composable
private fun CategoryChanges(changes: List<CategoryChange>) {
    val catalog = LocalCategoryCatalog.current
    Column {
        SectionLabel("What changed")
        GroupedCard {
            changes.forEachIndexed { index, change ->
                InsightRow(
                    title = catalog.label(change.categoryKey),
                    subtitle = "${formatInr(change.thisMonth)} so far, ${formatInr(change.lastMonth)} at this point last month",
                    value = InsightsText.signed(change.delta, formatInr(abs(change.delta))),
                    valueColor = if (change.delta > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    dotColor = Color(catalog.color(change.categoryKey))
                )
                if (index != changes.lastIndex) ListDivider()
            }
        }
    }
}

@Composable
private fun Habits(data: Insights) {
    Column {
        SectionLabel("Your habits")
        GroupedCard {
            InsightRow(
                title = "Reasons noted",
                subtitle = "Payments where you wrote what it was for",
                value = InsightsText.ratio(data.withReason, data.expenseCount)
            )
            ListDivider()
            InsightRow(
                title = "Caught automatically",
                subtitle = "Payments detected from SMS, notifications or the payment screen",
                value = InsightsText.ratio(data.autoDetected, data.expenseCount)
            )
            data.biggest?.let { biggest ->
                ListDivider()
                val date = java.text.SimpleDateFormat("d MMM", Locale.getDefault()).format(java.util.Date(biggest.dateMillis))
                InsightRow(
                    title = "Biggest payment",
                    subtitle = "${displayMerchant(biggest.merchant)}, $date",
                    value = formatInr(biggest.amount)
                )
            }
            if (data.income > 0) {
                ListDivider()
                InsightRow(
                    title = "Income this month",
                    value = formatInr(data.income),
                    valueColor = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * One line of a card: title and optional detail on the left, a figure on the right. Past 1.3x text
 * size the figure moves under the text so neither is squeezed.
 */
@Composable
private fun InsightRow(
    title: String,
    value: String,
    subtitle: String? = null,
    comparison: Comparison? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    dotColor: Color? = null
) {
    val stacked = LocalDensity.current.fontScale > 1.3f

    @Composable
    fun Texts(modifier: Modifier) {
        Column(modifier = modifier) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (comparison != null) {
                Text(
                    comparison.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (comparison.direction) {
                        1 -> MaterialTheme.colorScheme.error
                        -1 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }

    @Composable
    fun Figure() {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    @Composable
    fun Dot() {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(12.dp))
        }
    }

    if (stacked) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Texts(Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Figure()
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dot()
            Texts(Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Figure()
        }
    }
}
