package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.formatInr
import com.example.ui.theme.BudgetSafe

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreSelectorSheet(
    initialStoreId: String,
    initialStoreName: String,
    initialCity: String,
    initialLocality: String,
    initialBudgetInr: Double,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (storeId: String, storeName: String, city: String, locality: String, budgetInr: Double) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStoreId by remember { mutableStateOf(initialStoreId.ifBlank { "dmart" }) }
    var customStoreName by remember {
        mutableStateOf(
            if (initialStoreId == "custom") initialStoreName else ""
        )
    }
    var selectedCity by remember { mutableStateOf(initialCity.ifBlank { "Bengaluru" }) }
    var locality by remember { mutableStateOf(initialLocality) }
    var budgetText by remember {
        mutableStateOf(
            if (initialBudgetInr % 1.0 == 0.0) initialBudgetInr.toInt().toString()
            else initialBudgetInr.toString()
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val cityObject = remember(selectedCity) { KarnatakaCatalog.findCity(selectedCity) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Karnataka Store & Trip Budget",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Prices & saved barcodes adapt to your selected store",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Supermarket Grid / Cards
            Text(
                text = "Supermarket",
                style = MaterialTheme.typography.labelLarge
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KarnatakaCatalog.stores.forEach { store ->
                    val isSelected = selectedStoreId == store.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedStoreId = store.id }
                            .testTag("store_option_${store.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = store.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = store.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val activeOffer = store.offerSchedule.activeWindow()
                                val pastOffer = store.offerSchedule.latestPastWindow()
                                val nextOffer = store.offerSchedule.nextUpcomingWindow()
                                val offerLine = when {
                                    activeOffer != null ->
                                        "Live Offer: ${activeOffer.title} (${OfferDateUtils.formatDateRange(activeOffer.validFrom, activeOffer.validUntil)})"
                                    nextOffer != null ->
                                        "Next Offer: ${OfferDateUtils.formatDateRange(nextOffer.validFrom, nextOffer.validUntil)}"
                                    pastOffer != null ->
                                        "Last Offer: ${OfferDateUtils.formatDateRange(pastOffer.validFrom, pastOffer.validUntil)}"
                                    else -> store.offerSchedule.recurringDays
                                }
                                Text(
                                    text = offerLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeOffer != null) BudgetSafe else MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (selectedStoreId == "custom") {
                OutlinedTextField(
                    value = customStoreName,
                    onValueChange = { customStoreName = it.take(80) },
                    label = { Text("Custom Store Name") },
                    placeholder = { Text("e.g., MK Retail, Loyal World, Kirana") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_store_name_input")
                )
            }

            // Karnataka City Selection
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "City in Karnataka",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KarnatakaCatalog.cities.forEach { city ->
                    val selected = selectedCity == city.name
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedCity = city.name
                            if (locality.isNotBlank() && !city.localities.contains(locality)) {
                                locality = ""
                            }
                        },
                        label = { Text(city.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (cityObject != null) {
                Text(
                    text = "Locality in ${cityObject.name} (Optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cityObject.localities.forEach { area ->
                        FilterChip(
                            selected = locality == area,
                            onClick = { locality = if (locality == area) "" else area },
                            label = { Text(area) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = locality,
                onValueChange = { locality = it.take(60) },
                label = { Text("Branch / Locality") },
                placeholder = { Text("e.g., Indiranagar 100ft Rd") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Trip Budget Input + Quick Presets
            Text(
                text = "Trip Budget (₹)",
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(1000, 2000, 3500, 5000).forEach { preset ->
                    FilterChip(
                        selected = budgetText == preset.toString(),
                        onClick = { budgetText = preset.toString() },
                        label = { Text(formatInr(preset.toDouble())) }
                    )
                }
            }

            OutlinedTextField(
                value = budgetText,
                onValueChange = { raw ->
                    budgetText = raw.filter { it.isDigit() || it == '.' }.take(9)
                },
                label = { Text("Trip Budget Amount (INR)") },
                prefix = { Text("₹ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_budget_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val storeObj = KarnatakaCatalog.findStore(selectedStoreId)
                    val resolvedName = if (selectedStoreId == "custom") {
                        customStoreName.trim()
                    } else {
                        storeObj?.name ?: "DMart"
                    }
                    if (resolvedName.isEmpty()) {
                        validationError = "Please enter a store name"
                        return@Button
                    }
                    val parsedBudget = budgetText.toDoubleOrNull()
                    if (parsedBudget == null || parsedBudget <= 0.0 || parsedBudget > 1_000_000.0) {
                        validationError = "Enter a valid budget between ₹1 and ₹10,00,000"
                        return@Button
                    }
                    validationError = null
                    onConfirm(
                        selectedStoreId,
                        resolvedName,
                        selectedCity,
                        locality.trim(),
                        parsedBudget
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_store_button")
            ) {
                Text(text = confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
