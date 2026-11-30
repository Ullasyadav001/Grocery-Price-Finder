package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.formatInr
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetDangerContainer
import com.example.ui.theme.BudgetDangerOnContainer
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.BudgetSafeContainer
import com.example.ui.theme.BudgetSafeOnContainer
import com.example.ui.theme.BudgetWarning
import com.example.ui.theme.BudgetWarningContainer
import com.example.ui.theme.BudgetWarningOnContainer
import com.example.ui.theme.NumericHeroStyle
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import kotlin.math.abs

@Composable
fun BudgetGaugeCard(
    totalSpentInr: Double,
    tripBudgetInr: Double,
    monthlySpentInr: Double,
    monthlyBudgetInr: Double,
    onEditBudgetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeBudget = tripBudgetInr.coerceAtLeast(1.0)
    val ratio = (totalSpentInr / safeBudget).toFloat()
    val clampedProgress by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "budgetProgress"
    )
    val remaining = tripBudgetInr - totalSpentInr
    val pct = (ratio * 100f).toInt()

    val isOverBudget = ratio >= 1.0f
    val isWarning = ratio >= 0.8f && ratio < 1.0f

    val accentColor by animateColorAsState(
        targetValue = when {
            isOverBudget -> BudgetDanger
            isWarning -> BudgetWarning
            else -> BudgetSafe
        },
        label = "gaugeAccent"
    )
    val bannerBg = when {
        isOverBudget -> BudgetDangerContainer
        isWarning -> BudgetWarningContainer
        else -> BudgetSafeContainer
    }
    val bannerFg = when {
        isOverBudget -> BudgetDangerOnContainer
        isWarning -> BudgetWarningOnContainer
        else -> BudgetSafeOnContainer
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isOverBudget || isWarning) 1.5.dp else 1.dp,
            color = if (isOverBudget || isWarning) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("budget_gauge_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LIVE CART TOTAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatInr(totalSpentInr),
                        style = NumericHeroStyle,
                        color = if (isOverBudget) BudgetDanger else MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (remaining >= 0) "Remaining" else "Over by",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = onEditBudgetClick,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("edit_trip_budget_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit trip store or budget",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = formatInr(abs(remaining)),
                        style = NumericMediumStyle,
                        color = accentColor
                    )
                    Text(
                        text = "of ${formatInr(tripBudgetInr)} trip budget",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // High-contrast progress bar with 80% tick marker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status Banner (80% / 100% Alert)
            Surface(
                color = bannerBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isOverBudget -> Icons.Rounded.ErrorOutline
                            isWarning -> Icons.Rounded.WarningAmber
                            else -> Icons.Rounded.CheckCircle
                        },
                        contentDescription = null,
                        tint = bannerFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            isOverBudget -> stringResource(R.string.budget_alert_100)
                            isWarning -> stringResource(R.string.budget_warning_80)
                            else -> stringResource(R.string.budget_on_track)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = bannerFg,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$pct%",
                        style = NumericSmallStyle,
                        fontWeight = FontWeight.Bold,
                        color = bannerFg
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val monthTotal = monthlySpentInr + totalSpentInr
            val monthPct = ((monthTotal / monthlyBudgetInr.coerceAtLeast(1.0)) * 100).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Monthly household spend (incl. cart)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${formatInr(monthTotal)} / ${formatInr(monthlyBudgetInr)} ($monthPct%)",
                    style = NumericSmallStyle,
                    color = if (monthTotal > monthlyBudgetInr) BudgetDanger else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
