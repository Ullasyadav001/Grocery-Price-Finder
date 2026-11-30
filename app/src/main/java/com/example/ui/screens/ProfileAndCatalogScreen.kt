package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.OfferStatus
import com.example.data.model.StoreCatalogEntry
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.data.repository.BackendHealthStatus
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAndCatalogScreen(
    userId: String,
    userProfile: UserProfile?,
    userDisplayName: String,
    userEmail: String?,
    savedStoreCatalog: List<StoreCatalogEntry>,
    syncStatus: String,
    backendHealth: BackendHealthStatus?,
    isCheckingBackend: Boolean,
    debugLoggingEnabled: Boolean,
    isBusy: Boolean,
    onTestBackendConnection: () -> Unit,
    onToggleDebugLogging: (Boolean) -> Unit,
    onSavePreferences: (
        displayName: String,
        defaultCity: String,
        defaultStoreId: String,
        defaultStoreName: String,
        defaultTripBudgetInr: Double,
        monthlyBudgetInr: Double
    ) -> Unit,
    onUpdateCatalogEntry: (StoreCatalogEntry, Double) -> Unit,
    onDeleteCatalogEntry: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember(userProfile) {
        mutableStateOf(userProfile?.displayName ?: userDisplayName)
    }
    var defaultCity by remember(userProfile) {
        mutableStateOf(userProfile?.defaultCity ?: "Bengaluru")
    }
    var defaultStoreId by remember(userProfile) {
        mutableStateOf(userProfile?.defaultStoreId ?: "dmart")
    }
    var tripBudgetText by remember(userProfile) {
        val v = userProfile?.defaultTripBudgetInr ?: 2500.0
        mutableStateOf(if (v % 1.0 == 0.0) v.toInt().toString() else v.toString())
    }
    var monthlyBudgetText by remember(userProfile) {
        val v = userProfile?.monthlyBudgetInr ?: 15000.0
        mutableStateOf(if (v % 1.0 == 0.0) v.toInt().toString() else v.toString())
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var editingEntry by remember { mutableStateOf<StoreCatalogEntry?>(null) }
    var editingPriceText by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                Text(
                    text = "Settings & Store Catalog",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Account Card
            item(key = "account") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = userProfile?.displayName ?: userDisplayName.ifBlank { "Shopper" },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sign_out))
                        }
                    }
                }
            }

            // Firebase Backend & Debugging Card
            item(key = "firebase_backend") {
                val defaultDbId = stringResource(R.string.firestore_database_id)
                val statusLabel = when {
                    isCheckingBackend -> "Checking..."
                    backendHealth?.isConnected == true -> "Connected"
                    backendHealth != null -> "Offline / Error"
                    else -> "Not Tested"
                }
                val statusBg = when {
                    isCheckingBackend -> MaterialTheme.colorScheme.tertiaryContainer
                    backendHealth?.isConnected == true -> BudgetSafe.copy(alpha = 0.14f)
                    backendHealth != null -> BudgetDanger.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val statusFg = when {
                    isCheckingBackend -> MaterialTheme.colorScheme.onTertiaryContainer
                    backendHealth?.isConnected == true -> BudgetSafe
                    backendHealth != null -> BudgetDanger
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = when {
                                        backendHealth?.isConnected == true -> Icons.Rounded.CloudDone
                                        backendHealth != null -> Icons.Rounded.CloudOff
                                        else -> Icons.Rounded.CloudSync
                                    },
                                    contentDescription = null,
                                    tint = statusFg,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Firebase Backend & Debugging",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            Surface(
                                color = statusBg,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BackendInfoRow(label = "Sync Stream", value = syncStatus)
                            BackendInfoRow(
                                label = "Firebase Project",
                                value = backendHealth?.projectId ?: "gen-lang-client-0520521382"
                            )
                            BackendInfoRow(
                                label = "Firestore DB",
                                value = backendHealth?.databaseId ?: defaultDbId
                            )
                            BackendInfoRow(
                                label = "Signed-in UID",
                                value = userId
                            )
                        }

                        if (backendHealth != null) {
                            Surface(
                                color = statusBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = backendHealth.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onTestBackendConnection,
                            enabled = !isCheckingBackend,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("test_backend_button")
                        ) {
                            if (isCheckingBackend) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing Cloud Firestore...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Test Cloud Connection")
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Firestore Debug Logs (Logcat)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Logs Firestore queries, Auth state & rule errors.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = debugLoggingEnabled,
                                onCheckedChange = onToggleDebugLogging,
                                modifier = Modifier.testTag("debug_logging_switch")
                            )
                        }
                    }
                }
            }

            // Default Preferences Card
            item(key = "preferences") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Default Budgets & Store",
                            style = MaterialTheme.typography.titleMedium
                        )

                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(80) },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = tripBudgetText,
                                onValueChange = { raw ->
                                    tripBudgetText = raw.filter { it.isDigit() || it == '.' }.take(9)
                                },
                                label = { Text("Default Trip (₹)") },
                                prefix = { Text("₹ ") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = monthlyBudgetText,
                                onValueChange = { raw ->
                                    monthlyBudgetText = raw.filter { it.isDigit() || it == '.' }.take(9)
                                },
                                label = { Text("Monthly Goal (₹)") },
                                prefix = { Text("₹ ") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Default Karnataka City",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            KarnatakaCatalog.cities.forEach { city ->
                                FilterChip(
                                    selected = defaultCity == city.name,
                                    onClick = { defaultCity = city.name },
                                    label = { Text(city.name) }
                                )
                            }
                        }

                        Text(
                            text = "Favourite Supermarket",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            KarnatakaCatalog.stores.filter { it.id != "custom" }.forEach { store ->
                                FilterChip(
                                    selected = defaultStoreId == store.id,
                                    onClick = { defaultStoreId = store.id },
                                    label = { Text(store.shortLabel) }
                                )
                            }
                        }

                        if (errorMsg != null) {
                            Text(
                                text = errorMsg ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                val tripVal = tripBudgetText.toDoubleOrNull()
                                val monthVal = monthlyBudgetText.toDoubleOrNull()
                                val cleanName = name.trim()
                                if (cleanName.isEmpty()) {
                                    errorMsg = "Display name cannot be empty"
                                    return@Button
                                }
                                if (tripVal == null || tripVal <= 0.0 || tripVal > 1_000_000.0) {
                                    errorMsg = "Enter a valid default trip budget"
                                    return@Button
                                }
                                if (monthVal == null || monthVal <= 0.0 || monthVal > 5_000_000.0) {
                                    errorMsg = "Enter a valid monthly budget"
                                    return@Button
                                }
                                errorMsg = null
                                val storeName = KarnatakaCatalog.findStore(defaultStoreId)?.name ?: "DMart"
                                onSavePreferences(
                                    cleanName,
                                    defaultCity,
                                    defaultStoreId,
                                    storeName,
                                    tripVal,
                                    monthVal
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_preferences_button")
                        ) {
                            Text("Save Preferences")
                        }
                    }
                }
            }

            // Saved Store Prices Header
            item(key = "catalog_header") {
                Column {
                    Text(
                        text = stringResource(R.string.saved_store_prices),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Barcodes you added with Quick Add Price are saved per supermarket.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (savedStoreCatalog.isEmpty()) {
                item(key = "empty_catalog") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No custom barcode prices saved yet. Scan any unknown barcode during a trip to save its price for that store.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(savedStoreCatalog, key = { it.id }) { entry ->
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
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = entry.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${entry.storeName} • ${entry.barcode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (entry.offerPriceInr != null) {
                                    val status = OfferDateUtils.evaluateOfferStatus(
                                        entry.offerValidFrom,
                                        entry.offerValidUntil
                                    ).let { if (it == OfferStatus.NONE) OfferStatus.ACTIVE else it }
                                    val dateStr = OfferDateUtils.formatDateRange(entry.offerValidFrom, entry.offerValidUntil)
                                    Text(
                                        text = "${entry.offerLabel.ifBlank { "Offer" }} ${formatInr(entry.offerPriceInr)} • $dateStr (${status.name.lowercase()})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (status == OfferStatus.ACTIVE) BudgetSafe else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = formatInr(entry.unitPriceInr),
                                style = NumericMediumStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = {
                                    editingEntry = entry
                                    editingPriceText = if (entry.unitPriceInr % 1.0 == 0.0) {
                                        entry.unitPriceInr.toInt().toString()
                                    } else {
                                        entry.unitPriceInr.toString()
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit price")
                            }
                            IconButton(
                                onClick = { onDeleteCatalogEntry(entry.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete saved price",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetEntry = editingEntry
    if (targetEntry != null) {
        AlertDialog(
            onDismissRequest = { editingEntry = null },
            title = { Text("Update ${targetEntry.storeName} Price") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(targetEntry.productName, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = editingPriceText,
                        onValueChange = { raw ->
                            editingPriceText = raw.filter { it.isDigit() || it == '.' }.take(8)
                        },
                        label = { Text("Unit Price (₹)") },
                        prefix = { Text("₹ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editingPriceText.toDoubleOrNull()
                        if (updated != null && updated >= 0.0 && updated <= 1_000_000.0) {
                            onUpdateCatalogEntry(targetEntry, updated)
                            editingEntry = null
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BackendInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = NumericSmallStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp)
        )
    }
}
