package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.ShoppingTrip
import com.example.data.model.StoreCatalogEntry
import com.example.data.model.TripItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.ui.components.BudgetGaugeCard
import com.example.ui.components.ScannerAndEntrySheet
import com.example.ui.components.StoreOffersSheet
import com.example.ui.components.StoreSelectorSheet
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.viewmodel.BarcodeLookupResult
import kotlin.math.abs

@Composable
fun LiveTripScreen(
    userProfile: UserProfile?,
    activeTrip: ShoppingTrip?,
    activeTripItemsState: UiState<List<TripItem>>,
    savedStoreCatalog: List<StoreCatalogEntry>,
    monthlyCompletedSpendInr: Double,
    isBusy: Boolean,
    syncStatus: String,
    onStartTrip: (storeId: String, storeName: String, city: String, locality: String, budgetInr: Double) -> Unit,
    onUpdateActiveTripStore: (tripId: String, storeId: String, storeName: String, city: String, locality: String, budgetInr: Double) -> Unit,
    onLookupBarcode: suspend (barcode: String, storeId: String, storeName: String) -> BarcodeLookupResult,
    onAddItem: (
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        qty: Long,
        saveToCatalog: Boolean,
        mrpInr: Double?,
        offerPriceInr: Double?,
        offerLabel: String,
        offerValidFrom: String,
        offerValidUntil: String
    ) -> Unit,
    onUpdateItemQuantity: (itemId: String, newQty: Long) -> Unit,
    onCompleteTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStoreSelector by remember { mutableStateOf(false) }
    var showStoreOffers by remember { mutableStateOf(false) }
    var scannerStartInCamera by remember { mutableStateOf<Boolean?>(null) }
    var showCompleteDialog by remember { mutableStateOf(false) }

    val currentStoreId = activeTrip?.storeId ?: userProfile?.defaultStoreId ?: "dmart"
    val currentStoreName = activeTrip?.storeName ?: userProfile?.defaultStoreName ?: "DMart"
    val currentCity = activeTrip?.city ?: userProfile?.defaultCity ?: "Bengaluru"
    val currentLocality = activeTrip?.locality ?: ""
    val currentBudget = activeTrip?.budgetInr ?: userProfile?.defaultTripBudgetInr ?: 2500.0
    val monthlyBudget = userProfile?.monthlyBudgetInr ?: 15000.0

    val items = (activeTripItemsState as? UiState.Success)?.data.orEmpty()
    val liveTotal = remember(items) { items.sumOf { it.lineTotalInr } }
    val liveCount = remember(items) { items.sumOf { it.quantity } }
    val totalSavings = remember(items) {
        items.sumOf { item ->
            val mrp = item.mrpInr
            if (mrp != null && mrp > item.unitPriceInr) {
                (mrp - item.unitPriceInr) * item.quantity
            } else 0.0
        }
    }
    val currentStoreObj = remember(currentStoreId) { KarnatakaCatalog.findStore(currentStoreId) }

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
            // Top Store Header Pill
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clickable { showStoreSelector = true }
                    .testTag("store_selector_header")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = currentStoreName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Change store",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (currentLocality.isNotBlank()) "$currentLocality, $currentCity"
                                else "$currentCity, Karnataka",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val syncContainerColor = when (syncStatus) {
                        "Syncing" -> MaterialTheme.colorScheme.tertiaryContainer
                        "Offline" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    }
                    val syncContentColor = when (syncStatus) {
                        "Syncing" -> MaterialTheme.colorScheme.onTertiaryContainer
                        "Offline" -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    val syncIcon = when (syncStatus) {
                        "Syncing" -> Icons.Rounded.CloudSync
                        "Offline" -> Icons.Rounded.CloudOff
                        else -> Icons.Rounded.CloudDone
                    }
                    Surface(
                        color = syncContainerColor,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("sync_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = "Cloud sync status: $syncStatus",
                                tint = syncContentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = syncStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = syncContentColor
                            )
                        }
                    }
                }
            }

            // Store Offers & Offer Dates Strip
            val activeStoreOffer = currentStoreObj?.offerSchedule?.activeWindow()
            val pastStoreOffer = currentStoreObj?.offerSchedule?.latestPastWindow()
            val nextStoreOffer = currentStoreObj?.offerSchedule?.nextUpcomingWindow()
            val offerBannerHeadline = when {
                activeStoreOffer != null ->
                    "${activeStoreOffer.title} • ${OfferDateUtils.formatDateRange(activeStoreOffer.validFrom, activeStoreOffer.validUntil)}"
                nextStoreOffer != null ->
                    "Next offer: ${OfferDateUtils.formatDateRange(nextStoreOffer.validFrom, nextStoreOffer.validUntil)}"
                pastStoreOffer != null ->
                    "Last offer: ${OfferDateUtils.formatDateRange(pastStoreOffer.validFrom, pastStoreOffer.validUntil)}"
                else -> "View Karnataka Store Offer Dates"
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (activeStoreOffer != null) BudgetSafe.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(
                    1.dp,
                    if (activeStoreOffer != null) BudgetSafe.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                    .clickable { showStoreOffers = true }
                    .testTag("store_offers_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = if (activeStoreOffer != null) BudgetSafe else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = offerBannerHeadline,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Offers",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (activeStoreOffer != null) BudgetSafe else MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (activeTrip == null) {
                // No Active Trip Yet — Fast Trip Setup & Instant Scan Card
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BudgetGaugeCard(
                        totalSpentInr = 0.0,
                        tripBudgetInr = currentBudget,
                        monthlySpentInr = monthlyCompletedSpendInr,
                        monthlyBudgetInr = monthlyBudget,
                        onEditBudgetClick = { showStoreSelector = true }
                    )

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_cart),
                                contentDescription = "Empty grocery basket illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(128.dp)
                                    .clip(RoundedCornerShape(24.dp))
                            )
                            Text(
                                text = "Ready to Shop in $currentCity?",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = "Scan a grocery barcode right away to see live store prices and offers at $currentStoreName, or start a trip with a ${formatInr(currentBudget)} budget.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = { scannerStartInCamera = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("home_scan_barcode_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scan Barcode with Camera",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showStoreSelector = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("pick_store_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditLocationAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Store")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        onStartTrip(
                                            currentStoreId,
                                            currentStoreName,
                                            currentCity,
                                            currentLocality,
                                            currentBudget
                                        )
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(50.dp)
                                        .testTag("start_trip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingBasket,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.start_new_trip))
                                }
                            }
                        }
                    }
                }
            } else {
                // Active Trip Experience
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "gauge") {
                        BudgetGaugeCard(
                            totalSpentInr = liveTotal,
                            tripBudgetInr = activeTrip.budgetInr,
                            monthlySpentInr = monthlyCompletedSpendInr,
                            monthlyBudgetInr = monthlyBudget,
                            onEditBudgetClick = { showStoreSelector = true }
                        )
                    }

                    // Primary Thumb-Friendly Scan & Quick Add Action Bar
                    item(key = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { scannerStartInCamera = true },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(56.dp)
                                    .testTag("scan_barcode_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.scan_barcode),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            FilledTonalButton(
                                onClick = { scannerStartInCamera = false },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .testTag("quick_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.quick_add_item),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }

                    // Cart Header
                    item(key = "cart_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Aisle Cart ($liveCount ${if (liveCount == 1L) "unit" else "units"})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (totalSavings > 0.0) "Saved ${formatInr(totalSavings)} vs MRP"
                                else "${items.size} ${if (items.size == 1) "item" else "items"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (totalSavings > 0.0) BudgetSafe else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    when (activeTripItemsState) {
                        is UiState.Loading -> {
                            item(key = "loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        }

                        is UiState.Error -> {
                            item(key = "error") {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = activeTripItemsState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (items.isEmpty()) {
                                item(key = "empty_cart") {
                                    Card(
                                        shape = RoundedCornerShape(20.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_empty_cart),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(110.dp)
                                                    .clip(RoundedCornerShape(20.dp))
                                            )
                                            Text(
                                                text = stringResource(R.string.empty_cart_title),
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = stringResource(R.string.empty_cart_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(items, key = { it.id }) { item ->
                                    CartItemCard(
                                        item = item,
                                        onDecrement = {
                                            onUpdateItemQuantity(item.id, item.quantity - 1L)
                                        },
                                        onIncrement = {
                                            onUpdateItemQuantity(item.id, item.quantity + 1L)
                                        },
                                        onDelete = {
                                            onUpdateItemQuantity(item.id, 0L)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Sticky Complete Trip Bar
                AnimatedVisibility(visible = items.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "$liveCount units in cart",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatInr(liveTotal),
                                    style = NumericMediumStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Button(
                                onClick = { showCompleteDialog = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("complete_trip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.complete_trip))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStoreSelector) {
        StoreSelectorSheet(
            initialStoreId = currentStoreId,
            initialStoreName = currentStoreName,
            initialCity = currentCity,
            initialLocality = currentLocality,
            initialBudgetInr = currentBudget,
            confirmLabel = if (activeTrip == null) "Start Trip at Store" else "Update Active Trip",
            onDismiss = { showStoreSelector = false },
            onConfirm = { storeId, storeName, city, locality, budgetInr ->
                showStoreSelector = false
                if (activeTrip == null) {
                    onStartTrip(storeId, storeName, city, locality, budgetInr)
                } else {
                    onUpdateActiveTripStore(activeTrip.id, storeId, storeName, city, locality, budgetInr)
                }
            }
        )
    }

    val startCam = scannerStartInCamera
    if (startCam != null) {
        ScannerAndEntrySheet(
            startInCameraMode = startCam,
            storeId = currentStoreId,
            storeName = currentStoreName,
            savedStoreCatalog = savedStoreCatalog,
            onLookupBarcode = { code -> onLookupBarcode(code, currentStoreId, currentStoreName) },
            onAddItem = onAddItem,
            onDismiss = { scannerStartInCamera = null }
        )
    }

    if (showStoreOffers) {
        StoreOffersSheet(
            initialStoreId = currentStoreId,
            savedStoreCatalog = savedStoreCatalog,
            onAddOfferItem = { barcode, name, packSize, category, unitPrice, mrpInr, offerLabel ->
                onAddItem(
                    barcode,
                    name,
                    packSize,
                    category,
                    unitPrice,
                    1L,
                    false,
                    mrpInr,
                    null,
                    offerLabel,
                    "",
                    ""
                )
            },
            onDismiss = { showStoreOffers = false }
        )
    }

    if (showCompleteDialog && activeTrip != null) {
        val variance = activeTrip.budgetInr - liveTotal
        val isUnder = variance >= 0
        AlertDialog(
            onDismissRequest = { showCompleteDialog = false },
            title = { Text("Complete Shopping Trip?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${activeTrip.storeName} • ${activeTrip.city}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Total Spent: ${formatInr(liveTotal)} ($liveCount units)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Trip Budget: ${formatInr(activeTrip.budgetInr)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (isUnder) "Under budget by ${formatInr(abs(variance))}"
                        else "Over budget by ${formatInr(abs(variance))}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isUnder) BudgetSafe else BudgetDanger
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCompleteDialog = false
                        onCompleteTrip()
                    },
                    modifier = Modifier.testTag("confirm_complete_trip_button")
                ) {
                    Text("Save Trip")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCompleteDialog = false }) {
                    Text("Keep Shopping")
                }
            }
        )
    }
}

@Composable
private fun CartItemCard(
    item: TripItem,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cart_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (item.packSize.isNotBlank()) {
                            Text(
                                text = item.packSize,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "• ${formatInr(item.unitPriceInr)}/ea",
                            style = NumericSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val mrp = item.mrpInr
                        if (mrp != null && mrp > item.unitPriceInr) {
                            Text(
                                text = formatInr(mrp),
                                style = NumericSmallStyle.copy(textDecoration = TextDecoration.LineThrough),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (item.offerLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = BudgetSafe.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.offerLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = BudgetSafe,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_item_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${item.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Large thumb-friendly stepper (48dp touch targets)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onDecrement,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("decrement_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease quantity of ${item.name}"
                            )
                        }
                    }

                    Text(
                        text = item.quantity.toString(),
                        style = NumericMediumStyle,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onIncrement,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("increment_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase quantity of ${item.name}",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Line Total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatInr(item.lineTotalInr),
                        style = NumericMediumStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
