package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ShoppingTrip
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.NumericHeroStyle
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.viewmodel.MonthlySpendBucket
import com.example.ui.viewmodel.StoreSpendSummary

@Composable
fun AnalyticsScreen(
    userProfile: UserProfile?,
    tripsState: UiState<List<ShoppingTrip>>,
    monthlySpendBuckets: (List<ShoppingTrip>) -> List<MonthlySpendBucket>,
    storeBreakdown: (List<ShoppingTrip>) -> List<StoreSpendSummary>,
    currentMonthSpend: (List<ShoppingTrip>) -> Double,
    modifier: Modifier = Modifier
) {
    val monthlyBudget = userProfile?.monthlyBudgetInr ?: 15000.0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "Spend Analytics",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Monthly Karnataka household grocery trends & store totals",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (tripsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = tripsState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is UiState.Success -> {
                    val trips = tripsState.data
                    val completed = remember(trips) { trips.filter { it.status == "completed" } }
                    val thisMonth = remember(trips) { currentMonthSpend(trips) }
                    val buckets = remember(trips) { monthlySpendBuckets(trips) }
                    val stores = remember(trips) { storeBreakdown(trips) }
                    val avgBasket = remember(completed) {
                        if (completed.isEmpty()) 0.0
                        else completed.sumOf { it.totalSpentInr } / completed.size
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "month_card") {
                            val ratio = (thisMonth / monthlyBudget.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "THIS MONTH'S HOUSEHOLD SPEND",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Text(
                                            text = formatInr(thisMonth),
                                            style = NumericHeroStyle,
                                            color = if (thisMonth > monthlyBudget) BudgetDanger else BudgetSafe
                                        )
                                        Text(
                                            text = "Budget ${formatInr(monthlyBudget)}",
                                            style = NumericSmallStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        color = if (thisMonth > monthlyBudget) BudgetDanger else MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${completed.size} completed trips",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Avg basket ${formatInr(avgBasket)}",
                                            style = NumericSmallStyle,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "trend_chart") {
                            MonthlySpendTrendCard(
                                buckets = buckets,
                                monthlyBudget = monthlyBudget
                            )
                        }

                        item(key = "store_breakdown") {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Spend by Karnataka Supermarket",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (stores.isEmpty()) {
                                        Text(
                                            text = "Complete trips to compare how much you spend across DMart, Reliance Smart, More, and others.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        val topTotal = stores.first().totalSpentInr.coerceAtLeast(1.0)
                                        stores.forEach { summary ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "${summary.storeName} (${summary.tripCount})",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = formatInr(summary.totalSpentInr),
                                                        style = NumericSmallStyle,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                LinearProgressIndicator(
                                                    progress = { (summary.totalSpentInr / topTotal).toFloat().coerceIn(0f, 1f) },
                                                    color = MaterialTheme.colorScheme.primary,
                                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(8.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                )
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

@Composable
private fun MonthlySpendTrendCard(
    buckets: List<MonthlySpendBucket>,
    monthlyBudget: Double
) {
    val barColor = MaterialTheme.colorScheme.primary
    val overColor = BudgetDanger
    val guideColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val maxScale = remember(buckets, monthlyBudget) {
        val maxVal = buckets.maxOfOrNull { it.totalSpentInr } ?: 0.0
        maxOf(maxVal, monthlyBudget, 1000.0) * 1.1
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "6-Month Spend Trend",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Dashed = ${formatInr(monthlyBudget)}",
                    style = NumericSmallStyle,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                val count = buckets.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.48f).coerceAtMost(44.dp.toPx())

                val budgetY = size.height - ((monthlyBudget / maxScale).toFloat() * size.height)
                drawLine(
                    color = guideColor,
                    start = Offset(0f, budgetY),
                    end = Offset(size.width, budgetY),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )

                buckets.forEachIndexed { index, bucket ->
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    // Subtle full-height track
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.5f),
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                    val barHeight = ((bucket.totalSpentInr / maxScale).toFloat() * size.height)
                        .coerceAtLeast(if (bucket.totalSpentInr > 0) 6.dp.toPx() else 0f)
                    if (barHeight > 0f) {
                        drawRoundRect(
                            color = if (bucket.totalSpentInr > monthlyBudget) overColor else barColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                buckets.forEach { bucket ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (bucket.totalSpentInr > 0) "₹${(bucket.totalSpentInr / 1000.0).let { if (it >= 1) String.format("%.1fk", it) else bucket.totalSpentInr.toInt().toString() }}" else "—",
                            style = NumericSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
