package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.OfferStatus
import com.example.data.model.StoreCatalogEntry
import com.example.data.model.formatInr
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.BudgetWarning
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import kotlin.math.roundToInt

private data class StoreOfferDisplayItem(
    val key: String,
    val barcode: String,
    val name: String,
    val packSize: String,
    val category: String,
    val effectivePriceInr: Double,
    val regularOrMrpInr: Double,
    val mrpInr: Double?,
    val status: OfferStatus,
    val offerTitle: String,
    val dateRange: String,
    val statusLabel: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreOffersSheet(
    initialStoreId: String,
    savedStoreCatalog: List<StoreCatalogEntry>,
    onAddOfferItem: (
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        mrpInr: Double?,
        offerLabel: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStoreId by remember { mutableStateOf(initialStoreId.ifBlank { "dmart" }) }
    val todayIso = remember { OfferDateUtils.todayIsoDate() }

    val selectedStore = remember(selectedStoreId) {
        KarnatakaCatalog.findStore(selectedStoreId) ?: KarnatakaCatalog.stores.first()
    }
    val activeWindow = remember(selectedStore, todayIso) {
        selectedStore.offerSchedule.activeWindow(todayIso)
    }
    val pastWindow = remember(selectedStore, todayIso) {
        selectedStore.offerSchedule.latestPastWindow(todayIso)
    }
    val upcomingWindow = remember(selectedStore, todayIso) {
        selectedStore.offerSchedule.nextUpcomingWindow(todayIso)
    }

    val offerItems = remember(selectedStoreId, savedStoreCatalog, todayIso) {
        val fromSaved = savedStoreCatalog
            .filter { it.storeId == selectedStoreId && it.offerPriceInr != null }
            .map { entry ->
                val status = OfferDateUtils.evaluateOfferStatus(
                    entry.offerValidFrom,
                    entry.offerValidUntil,
                    todayIso
                ).let { if (it == OfferStatus.NONE) OfferStatus.ACTIVE else it }
                val effective = if (status == OfferStatus.ACTIVE) entry.offerPriceInr!! else entry.unitPriceInr
                val dateRange = OfferDateUtils.formatDateRange(entry.offerValidFrom, entry.offerValidUntil)
                val statusLabel = when (status) {
                    OfferStatus.ACTIVE -> "ACTIVE • $dateRange"
                    OfferStatus.ENDED -> "ENDED • ${OfferDateUtils.formatShortDate(entry.offerValidUntil)}"
                    OfferStatus.UPCOMING -> "STARTS • ${OfferDateUtils.formatShortDate(entry.offerValidFrom)}"
                    OfferStatus.NONE -> "SAVED OFFER"
                }
                StoreOfferDisplayItem(
                    key = "saved_${entry.id}",
                    barcode = entry.barcode,
                    name = entry.productName,
                    packSize = entry.packSize,
                    category = entry.category,
                    effectivePriceInr = effective,
                    regularOrMrpInr = entry.mrpInr ?: entry.unitPriceInr,
                    mrpInr = entry.mrpInr,
                    status = status,
                    offerTitle = entry.offerLabel.ifBlank { "Saved Store Deal" },
                    dateRange = dateRange,
                    statusLabel = statusLabel
                )
            }

        val savedBarcodes = fromSaved.map { it.barcode }.toSet()
        val fromCatalog = KarnatakaCatalog.offerProductsForStore(selectedStoreId)
            .filter { !savedBarcodes.contains(it.barcode) }
            .map { product ->
                val pricing = product.effectivePricingForStore(selectedStoreId, todayIso)
                val offer = product.matchingOfferForStore(selectedStoreId)!!
                val statusLabel = when (pricing.offerStatus) {
                    OfferStatus.ACTIVE -> "ACTIVE • ${pricing.offerDateRange}"
                    OfferStatus.ENDED -> "ENDED • ${OfferDateUtils.formatShortDate(offer.validUntil)}"
                    OfferStatus.UPCOMING -> "STARTS • ${OfferDateUtils.formatShortDate(offer.validFrom)}"
                    OfferStatus.NONE -> "STORE OFFER"
                }
                StoreOfferDisplayItem(
                    key = "cat_${product.barcode}",
                    barcode = product.barcode,
                    name = product.name,
                    packSize = product.packSize,
                    category = product.category,
                    effectivePriceInr = pricing.effectivePriceInr,
                    regularOrMrpInr = pricing.mrpInr,
                    mrpInr = pricing.mrpInr,
                    status = pricing.offerStatus,
                    offerTitle = offer.offerTitle,
                    dateRange = pricing.offerDateRange,
                    statusLabel = statusLabel
                )
            }

        (fromSaved + fromCatalog).sortedBy {
            when (it.status) {
                OfferStatus.ACTIVE -> 0
                OfferStatus.UPCOMING -> 1
                OfferStatus.ENDED -> 2
                OfferStatus.NONE -> 3
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalOffer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Karnataka Store Offers & Dates",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Check when offers were active, live now, or upcoming",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(KarnatakaCatalog.stores.filter { it.id != "custom" }, key = { it.id }) { store ->
                    val hasActive = store.offerSchedule.activeWindow(todayIso) != null
                    FilterChip(
                        selected = selectedStoreId == store.id,
                        onClick = { selectedStoreId = store.id },
                        label = {
                            Text(
                                if (hasActive) "${store.shortLabel} • Live" else store.shortLabel
                            )
                        },
                        modifier = Modifier.testTag("offer_store_chip_${store.id}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(470.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Offer Timeline Card
                item(key = "schedule") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${selectedStore.name} Offer Calendar",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Usual offer days: ${selectedStore.offerSchedule.recurringDays}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (activeWindow != null) {
                                OfferTimelineBadge(
                                    badge = "ACTIVE NOW",
                                    title = activeWindow.title,
                                    dates = OfferDateUtils.formatDateRange(activeWindow.validFrom, activeWindow.validUntil),
                                    summary = activeWindow.summary,
                                    accentColor = BudgetSafe
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No store-wide offer active today (${OfferDateUtils.formatShortDate(todayIso)}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (pastWindow != null) {
                                OfferTimelineBadge(
                                    badge = "PREVIOUS OFFER",
                                    title = pastWindow.title,
                                    dates = OfferDateUtils.formatDateRange(pastWindow.validFrom, pastWindow.validUntil),
                                    summary = pastWindow.summary,
                                    accentColor = BudgetDanger
                                )
                            }

                            if (upcomingWindow != null) {
                                OfferTimelineBadge(
                                    badge = "UPCOMING OFFER",
                                    title = upcomingWindow.title,
                                    dates = OfferDateUtils.formatDateRange(upcomingWindow.validFrom, upcomingWindow.validUntil),
                                    summary = upcomingWindow.summary,
                                    accentColor = BudgetWarning
                                )
                            }
                        }
                    }
                }

                item(key = "items_header") {
                    Text(
                        text = "${selectedStore.shortLabel.uppercase()} OFFER ITEMS (${offerItems.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (offerItems.isEmpty()) {
                    item(key = "no_items") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No item-level offers listed for ${selectedStore.name} yet. Scan any product barcode to record its shelf or offer price.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(offerItems, key = { it.key }) { item ->
                        val badgeColor = when (item.status) {
                            OfferStatus.ACTIVE -> BudgetSafe
                            OfferStatus.UPCOMING -> BudgetWarning
                            OfferStatus.ENDED -> BudgetDanger
                            OfferStatus.NONE -> MaterialTheme.colorScheme.primary
                        }
                        val savings = (item.regularOrMrpInr - item.effectivePriceInr).coerceAtLeast(0.0)
                        val pct = if (item.regularOrMrpInr > 0.0) {
                            ((savings / item.regularOrMrpInr) * 100.0).roundToInt()
                        } else 0

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarMonth,
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = item.statusLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor
                                            )
                                        }
                                    }

                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.packSize.ifBlank { item.category }} • ${item.offerTitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatInr(item.effectivePriceInr),
                                            style = NumericMediumStyle,
                                            color = if (item.status == OfferStatus.ACTIVE) BudgetSafe else MaterialTheme.colorScheme.primary
                                        )
                                        if (savings > 0.0) {
                                            Text(
                                                text = formatInr(item.regularOrMrpInr),
                                                style = NumericSmallStyle.copy(
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Save ${formatInr(savings)} ($pct%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BudgetSafe
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Button(
                                    onClick = {
                                        onAddOfferItem(
                                            item.barcode,
                                            item.name,
                                            item.packSize,
                                            item.category,
                                            item.effectivePriceInr,
                                            item.mrpInr,
                                            if (item.status == OfferStatus.ACTIVE) {
                                                "${item.offerTitle} (${item.dateRange})"
                                            } else ""
                                        )
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("add_offer_item_${item.barcode}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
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
private fun OfferTimelineBadge(
    badge: String,
    title: String,
    dates: String,
    summary: String,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = dates,
                    style = NumericSmallStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
