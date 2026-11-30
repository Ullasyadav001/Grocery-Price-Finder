package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.CatalogProduct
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
import com.example.ui.viewmodel.BarcodeLookupResult
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private enum class EntryMode(val label: String) {
    CAMERA("Camera Scan"),
    MANUAL("Manual & Catalog")
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerAndEntrySheet(
    startInCameraMode: Boolean,
    storeId: String,
    storeName: String,
    savedStoreCatalog: List<StoreCatalogEntry>,
    onLookupBarcode: suspend (String) -> BarcodeLookupResult,
    onAddItem: (
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        quantity: Long,
        saveToStoreCatalog: Boolean,
        mrpInr: Double?,
        offerPriceInr: Double?,
        offerLabel: String,
        offerValidFrom: String,
        offerValidUntil: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    var mode by remember {
        mutableStateOf(if (startInCameraMode) EntryMode.CAMERA else EntryMode.MANUAL)
    }
    var pendingLookup by remember { mutableStateOf<BarcodeLookupResult?>(null) }
    var isResolving by remember { mutableStateOf(false) }

    val triggerLookup: (String) -> Unit = { rawCode ->
        if (!isResolving) {
            isResolving = true
            coroutineScope.launch {
                val result = onLookupBarcode(rawCode)
                isResolving = false
                pendingLookup = result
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (pendingLookup != null) "Confirm Scanned Item" else "Add to Aisle Cart",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Live pricing & offers for $storeName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isResolving) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Checking store offers, saved barcodes & global catalog...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (pendingLookup == null) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    EntryMode.entries.forEachIndexed { index, entryMode ->
                        SegmentedButton(
                            selected = mode == entryMode,
                            onClick = { mode = entryMode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = EntryMode.entries.size
                            ),
                            modifier = Modifier.testTag("entry_mode_${entryMode.name.lowercase()}")
                        ) {
                            Text(entryMode.label)
                        }
                    }
                }

                when (mode) {
                    EntryMode.CAMERA -> {
                        CameraBarcodeScannerPane(
                            isResolving = isResolving,
                            onBarcodeDetected = { rawCode ->
                                triggerLookup(rawCode)
                            },
                            onSwitchToManual = { mode = EntryMode.MANUAL }
                        )
                    }

                    EntryMode.MANUAL -> {
                        ManualAndCatalogPane(
                            storeId = storeId,
                            storeName = storeName,
                            savedStoreCatalog = savedStoreCatalog,
                            onLookupBarcode = { code -> triggerLookup(code) },
                            onQuickAddProduct = { product -> triggerLookup(product.barcode) },
                            onQuickAddCustom = { name, pack, cat, price, qty ->
                                onAddItem("", name, pack, cat, price, qty, false, null, null, "", "", "")
                                onDismiss()
                            }
                        )
                    }
                }
            } else {
                BarcodeConfirmationPane(
                    lookupResult = pendingLookup!!,
                    storeName = storeName,
                    onCancel = { pendingLookup = null },
                    onConfirm = { barcode, name, packSize, category, unitPrice, qty, saveToCatalog, mrp, offerPrice, offerLabel, validFrom, validUntil ->
                        onAddItem(
                            barcode,
                            name,
                            packSize,
                            category,
                            unitPrice,
                            qty,
                            saveToCatalog,
                            mrp,
                            offerPrice,
                            offerLabel,
                            validFrom,
                            validUntil
                        )
                        onDismiss()
                    }
                )
            }
        }
    }
}

private data class SampleTestBarcode(
    val label: String,
    val barcode: String
)

private val sampleTestBarcodes = listOf(
    SampleTestBarcode("Nandini Milk (Offer)", "8901436000123"),
    SampleTestBarcode("Aashirvaad Atta 5kg", "8901725121105"),
    SampleTestBarcode("Priced Label ₹45.50", "2100145045500"),
    SampleTestBarcode("Good Day Cookies", "8901063092105"),
    SampleTestBarcode("Global Barcode API", "5449000000996")
)

@Composable
private fun CameraBarcodeScannerPane(
    isResolving: Boolean,
    onBarcodeDetected: (String) -> Unit,
    onSwitchToManual: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var lastScannedCode by remember { mutableStateOf("") }
    var lastScannedTimeMs by remember { mutableLongStateOf(0L) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraReady by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!hasCameraPermission) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = stringResource(R.string.camera_permission_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.camera_permission_rationale),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSwitchToManual,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Manual Entry")
                        }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("grant_camera_button")
                        ) {
                            Text(stringResource(R.string.grant_camera_permission))
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
            ) {
                if (cameraError == null) {
                    CameraPreviewWithBarcodeAnalyzer(
                        torchEnabled = torchEnabled,
                        onCameraReady = { cameraReady = true },
                        onCameraError = { msg -> cameraError = msg },
                        onBarcodeDetected = { code ->
                            if (!isResolving) {
                                val now = System.currentTimeMillis()
                                if (code != lastScannedCode || (now - lastScannedTimeMs) > 1800L) {
                                    lastScannedCode = code
                                    lastScannedTimeMs = now
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onBarcodeDetected(code)
                                }
                            }
                        }
                    )

                    // Viewfinder framing guide
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(width = 230.dp, height = 130.dp)
                            .border(2.5.dp, Color(0xFF34D399), RoundedCornerShape(16.dp))
                    )

                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    lastScannedCode.isNotBlank() -> "Detected: $lastScannedCode"
                                    cameraReady -> "Live Camera • Tap to focus"
                                    else -> "Starting CameraX..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .size(48.dp)
                            .testTag("torch_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                            tint = if (torchEnabled) Color(0xFFFBBF24) else Color.White
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = cameraError ?: "Camera unavailable on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(onClick = onSwitchToManual) {
                            Text("Use Manual Search", color = Color.White)
                        }
                    }
                }
            }
        }

        // Test Barcodes Strip (for emulator & instant pipeline testing)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Test Scanner Pipeline (1-Tap Sample Barcodes)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Tap a sample barcode to test live offer lookup, in-store priced labels, or global catalog resolution:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(sampleTestBarcodes, key = { it.barcode }) { sample ->
                        AssistChip(
                            onClick = {
                                if (!isResolving) {
                                    lastScannedCode = sample.barcode
                                    onBarcodeDetected(sample.barcode)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(sample.label) },
                            modifier = Modifier.testTag("test_scan_${sample.barcode}")
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Low light or damaged barcode?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onSwitchToManual,
                modifier = Modifier.height(44.dp)
            ) {
                Text("Type Barcode / Item")
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewWithBarcodeAnalyzer(
    torchEnabled: Boolean,
    onCameraReady: () -> Unit,
    onCameraError: (String) -> Unit,
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    DisposableEffect(torchEnabled, boundCamera) {
        try {
            if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                boundCamera?.cameraControl?.enableTorch(torchEnabled)
            }
        } catch (_: Exception) {
        }
        onDispose {}
    }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        val scanner = BarcodeScanning.getClient(options)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null

        previewView.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                val camera = boundCamera ?: return@setOnTouchListener false
                val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                val action = FocusMeteringAction.Builder(point).build()
                camera.cameraControl.startFocusAndMetering(action)
                view.performClick()
            }
            true
        }

        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                providerRef = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        val inputImage = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )
                        scanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val raw = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                if (!raw.isNullOrBlank()) {
                                    onBarcodeDetected(raw)
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                val selector = when {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                        CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }

                if (selector == null) {
                    onCameraError("No camera detected on this device or emulator. Use the test barcodes below or Manual Entry.")
                } else {
                    cameraProvider.unbindAll()
                    boundCamera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageAnalysis
                    )
                    onCameraReady()
                }
            } catch (e: Exception) {
                Log.w("Scanner", "Camera binding failed: ${e.message}", e)
                onCameraError("Could not start camera: ${e.localizedMessage ?: "Hardware unavailable"}")
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                providerRef?.unbindAll()
                scanner.close()
            } catch (_: Exception) {
            }
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualAndCatalogPane(
    storeId: String,
    storeName: String,
    savedStoreCatalog: List<StoreCatalogEntry>,
    onLookupBarcode: (String) -> Unit,
    onQuickAddProduct: (CatalogProduct) -> Unit,
    onQuickAddCustom: (name: String, pack: String, category: String, priceInr: Double, qty: Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showCustomForm by remember { mutableStateOf(false) }

    var customName by remember { mutableStateOf("") }
    var customPack by remember { mutableStateOf("") }
    var customPrice by remember { mutableStateOf("") }
    var customCategory by remember { mutableStateOf("Produce") }
    var customError by remember { mutableStateOf<String?>(null) }

    val matchingSaved = remember(query, savedStoreCatalog, storeId) {
        val q = query.trim().lowercase()
        savedStoreCatalog.filter { entry ->
            entry.storeId == storeId &&
                (q.isEmpty() || entry.productName.lowercase().contains(q) || entry.barcode.contains(q))
        }
    }
    val matchingCatalog = remember(query) { KarnatakaCatalog.search(query) }
    val todayIso = remember { OfferDateUtils.todayIsoDate() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(64) },
                label = { Text("Search item or enter barcode") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("manual_search_input")
            )
            if (query.trim().length >= 4 && query.trim().all { it.isLetterOrDigit() || it == '_' }) {
                Button(
                    onClick = { onLookupBarcode(query.trim()) },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("lookup_barcode_button")
                ) {
                    Text("Lookup")
                }
            }
        }

        OutlinedButton(
            onClick = { showCustomForm = !showCustomForm },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("toggle_custom_item_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (showCustomForm) "Hide Loose / Custom Item Form"
                else "Add Unbarcoded / Loose Item (e.g. Produce)"
            )
        }

        if (showCustomForm) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it.take(100) },
                        label = { Text("Item Name") },
                        placeholder = { Text("e.g., Fresh Methi Bunch / Loose Rice") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_item_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customPrice,
                            onValueChange = { raw ->
                                customPrice = raw.filter { it.isDigit() || it == '.' }.take(8)
                            },
                            label = { Text("Price (₹)") },
                            prefix = { Text("₹ ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_item_price_input")
                        )
                        OutlinedTextField(
                            value = customPack,
                            onValueChange = { customPack = it.take(40) },
                            label = { Text("Pack / Weight") },
                            placeholder = { Text("1 kg") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        KarnatakaCatalog.groceryCategories.forEach { cat ->
                            FilterChip(
                                selected = customCategory == cat,
                                onClick = { customCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    if (customError != null) {
                        Text(
                            text = customError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            val name = customName.trim()
                            val price = customPrice.toDoubleOrNull()
                            if (name.isEmpty()) {
                                customError = "Enter an item name"
                                return@Button
                            }
                            if (price == null || price < 0.0 || price > 1_000_000.0) {
                                customError = "Enter a valid ₹ price"
                                return@Button
                            }
                            onQuickAddCustom(name, customPack.trim(), customCategory, price, 1L)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_custom_item_submit")
                    ) {
                        Text("Add Item to Cart")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (matchingSaved.isNotEmpty()) {
                item {
                    Text(
                        text = "YOUR SAVED PRICES AT ${storeName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(matchingSaved, key = { "saved_${it.id}" }) { entry ->
                    val status = if (entry.offerPriceInr != null) {
                        OfferDateUtils.evaluateOfferStatus(entry.offerValidFrom, entry.offerValidUntil, todayIso)
                            .let { if (it == OfferStatus.NONE) OfferStatus.ACTIVE else it }
                    } else OfferStatus.NONE
                    val effective = if (status == OfferStatus.ACTIVE && entry.offerPriceInr != null) {
                        entry.offerPriceInr
                    } else {
                        entry.unitPriceInr
                    }
                    val offerBadge = if (status == OfferStatus.ACTIVE) {
                        "${entry.offerLabel.ifBlank { "Offer" }} • ${OfferDateUtils.formatDateRange(entry.offerValidFrom, entry.offerValidUntil)}"
                    } else null

                    CatalogListRow(
                        name = entry.productName,
                        subtitle = "${entry.packSize.ifBlank { entry.category }} • Saved barcode ${entry.barcode}",
                        priceInr = effective,
                        strikePriceInr = entry.mrpInr?.takeIf { it > effective },
                        offerBadge = offerBadge,
                        onClick = { onLookupBarcode(entry.barcode) }
                    )
                }
            }

            item {
                Text(
                    text = "KARNATAKA STORE CATALOG (${storeName.uppercase()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(matchingCatalog, key = { "cat_${it.barcode}" }) { product ->
                val pricing = product.effectivePricingForStore(storeId, todayIso)
                CatalogListRow(
                    name = product.name,
                    subtitle = "${product.packSize} • ${product.category}",
                    priceInr = pricing.effectivePriceInr,
                    strikePriceInr = pricing.mrpInr.takeIf { it > pricing.effectivePriceInr },
                    offerBadge = if (pricing.isOfferActive) {
                        "OFFER ${pricing.offerDateRange}"
                    } else null,
                    onClick = { onQuickAddProduct(product) }
                )
            }
        }
    }
}

@Composable
private fun CatalogListRow(
    name: String,
    subtitle: String,
    priceInr: Double,
    strikePriceInr: Double? = null,
    offerBadge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!offerBadge.isNullOrBlank()) {
                    Surface(
                        color = BudgetSafe.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = offerBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = BudgetSafe,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatInr(priceInr),
                    style = NumericMediumStyle,
                    color = if (offerBadge != null) BudgetSafe else MaterialTheme.colorScheme.primary
                )
                if (strikePriceInr != null && strikePriceInr > priceInr) {
                    Text(
                        text = "MRP ${formatInr(strikePriceInr)}",
                        style = NumericSmallStyle.copy(textDecoration = TextDecoration.LineThrough),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BarcodeConfirmationPane(
    lookupResult: BarcodeLookupResult,
    storeName: String,
    onCancel: () -> Unit,
    onConfirm: (
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        quantity: Long,
        saveToStoreCatalog: Boolean,
        mrpInr: Double?,
        offerPriceInr: Double?,
        offerLabel: String,
        offerValidFrom: String,
        offerValidUntil: String
    ) -> Unit
) {
    val needsPriceEntry = lookupResult is BarcodeLookupResult.UnknownBarcode ||
        lookupResult is BarcodeLookupResult.FoundOnline ||
        (lookupResult is BarcodeLookupResult.FoundInStoreLabel && lookupResult.embeddedPriceInr == null)
    val isFromOtherStore = lookupResult is BarcodeLookupResult.FoundAtOtherStore

    val barcode = when (lookupResult) {
        is BarcodeLookupResult.FoundAtStore -> lookupResult.barcode
        is BarcodeLookupResult.FoundAtOtherStore -> lookupResult.barcode
        is BarcodeLookupResult.FoundInStoreLabel -> lookupResult.barcode
        is BarcodeLookupResult.FoundOnline -> lookupResult.barcode
        is BarcodeLookupResult.UnknownBarcode -> lookupResult.barcode
    }

    var name by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore -> lookupResult.name
                is BarcodeLookupResult.FoundAtOtherStore -> lookupResult.name
                is BarcodeLookupResult.FoundInStoreLabel -> lookupResult.suggestedName
                is BarcodeLookupResult.FoundOnline -> lookupResult.name
                is BarcodeLookupResult.UnknownBarcode -> ""
            }
        )
    }
    var packSize by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore -> lookupResult.packSize
                is BarcodeLookupResult.FoundAtOtherStore -> lookupResult.packSize
                is BarcodeLookupResult.FoundInStoreLabel -> lookupResult.packSize
                is BarcodeLookupResult.FoundOnline -> lookupResult.packSize
                is BarcodeLookupResult.UnknownBarcode -> ""
            }
        )
    }
    var category by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore -> lookupResult.category
                is BarcodeLookupResult.FoundAtOtherStore -> lookupResult.category
                is BarcodeLookupResult.FoundInStoreLabel -> lookupResult.category
                is BarcodeLookupResult.FoundOnline -> lookupResult.category
                is BarcodeLookupResult.UnknownBarcode -> "Staples"
            }
        )
    }
    var priceText by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore -> formatPlainNumber(lookupResult.regularPriceInr)
                is BarcodeLookupResult.FoundAtOtherStore -> formatPlainNumber(lookupResult.estimatedStorePriceInr)
                is BarcodeLookupResult.FoundInStoreLabel ->
                    lookupResult.embeddedPriceInr?.let { formatPlainNumber(it) } ?: ""
                is BarcodeLookupResult.FoundOnline -> ""
                is BarcodeLookupResult.UnknownBarcode -> ""
            }
        )
    }

    var showOfferFields by remember(lookupResult) {
        mutableStateOf(lookupResult is BarcodeLookupResult.FoundAtStore && lookupResult.isOfferActive)
    }
    var mrpText by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore -> lookupResult.mrpInr?.let { formatPlainNumber(it) } ?: ""
                is BarcodeLookupResult.FoundAtOtherStore -> lookupResult.mrpInr?.let { formatPlainNumber(it) } ?: ""
                else -> ""
            }
        )
    }
    var offerPriceText by remember(lookupResult) {
        mutableStateOf(
            when (lookupResult) {
                is BarcodeLookupResult.FoundAtStore ->
                    if (lookupResult.isOfferActive) formatPlainNumber(lookupResult.unitPriceInr) else ""
                else -> ""
            }
        )
    }
    var offerLabelText by remember(lookupResult) {
        mutableStateOf(
            (lookupResult as? BarcodeLookupResult.FoundAtStore)?.offerTitle.orEmpty()
        )
    }
    var offerFromText by remember(lookupResult) { mutableStateOf("") }
    var offerUntilText by remember(lookupResult) { mutableStateOf("") }

    var quantity by remember(lookupResult) { mutableLongStateOf(1L) }
    var saveForFuture by remember(lookupResult) {
        mutableStateOf(needsPriceEntry || isFromOtherStore)
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedRegular = priceText.toDoubleOrNull() ?: 0.0
    val parsedMrp = mrpText.toDoubleOrNull()
    val parsedOffer = offerPriceText.toDoubleOrNull()
    val todayIso = remember { OfferDateUtils.todayIsoDate() }
    val customOfferStatus = remember(parsedOffer, offerFromText, offerUntilText, todayIso) {
        if (parsedOffer == null) {
            OfferStatus.NONE
        } else {
            val evaluated = OfferDateUtils.evaluateOfferStatus(offerFromText, offerUntilText, todayIso)
            if (evaluated == OfferStatus.NONE) OfferStatus.ACTIVE else evaluated
        }
    }

    val effectiveUnitPrice = when {
        parsedOffer != null && customOfferStatus == OfferStatus.ACTIVE -> parsedOffer
        else -> parsedRegular
    }
    val lineTotal = effectiveUnitPrice * quantity

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner describing match & offer validity
        val bannerBg = when (lookupResult) {
            is BarcodeLookupResult.FoundAtStore -> when {
                lookupResult.isOfferActive -> BudgetSafe.copy(alpha = 0.14f)
                lookupResult.offerStatus == OfferStatus.ENDED -> BudgetDanger.copy(alpha = 0.12f)
                lookupResult.offerStatus == OfferStatus.UPCOMING -> BudgetWarning.copy(alpha = 0.14f)
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            is BarcodeLookupResult.FoundAtOtherStore -> MaterialTheme.colorScheme.tertiaryContainer
            is BarcodeLookupResult.FoundInStoreLabel -> MaterialTheme.colorScheme.primaryContainer
            is BarcodeLookupResult.FoundOnline -> MaterialTheme.colorScheme.secondaryContainer
            is BarcodeLookupResult.UnknownBarcode -> MaterialTheme.colorScheme.secondaryContainer
        }

        Surface(
            color = bannerBg,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when (lookupResult) {
                        is BarcodeLookupResult.FoundAtStore -> lookupResult.sourceLabel
                        is BarcodeLookupResult.FoundAtOtherStore ->
                            "Saved at ${lookupResult.otherStoreName} (${formatInr(lookupResult.otherPriceInr)}) — estimated ${formatInr(lookupResult.estimatedStorePriceInr)} at $storeName"
                        is BarcodeLookupResult.FoundInStoreLabel -> lookupResult.sourceLabel
                        is BarcodeLookupResult.FoundOnline -> lookupResult.sourceLabel
                        is BarcodeLookupResult.UnknownBarcode -> stringResource(R.string.quick_add_price_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (lookupResult is BarcodeLookupResult.FoundAtStore) {
                    Text(
                        text = lookupResult.offerStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lookupResult.isOfferActive) BudgetSafe else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lookupResult.mrpInr != null && lookupResult.mrpInr > lookupResult.unitPriceInr) {
                        val saveAmt = lookupResult.mrpInr - lookupResult.unitPriceInr
                        val savePct = ((saveAmt / lookupResult.mrpInr) * 100.0).roundToInt()
                        Text(
                            text = "MRP ${formatInr(lookupResult.mrpInr)} -> ${formatInr(lookupResult.unitPriceInr)} (Save ${formatInr(saveAmt)} • $savePct% off)",
                            style = NumericSmallStyle,
                            color = BudgetSafe
                        )
                    }
                } else if (lookupResult is BarcodeLookupResult.UnknownBarcode) {
                    Text(
                        text = lookupResult.regionHint?.let { "$it • Barcode: $barcode" }
                            ?: stringResource(R.string.quick_add_price_subtitle),
                        style = NumericSmallStyle
                    )
                } else {
                    Text(
                        text = "Barcode: $barcode",
                        style = NumericSmallStyle
                    )
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(100) },
            label = { Text("Product Name") },
            placeholder = { Text("e.g., Nandini Paneer 200g") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_add_name_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { raw ->
                    priceText = raw.filter { it.isDigit() || it == '.' }.take(8)
                },
                label = { Text("Regular Price (₹)") },
                prefix = { Text("₹ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_price_input")
            )
            OutlinedTextField(
                value = packSize,
                onValueChange = { packSize = it.take(40) },
                label = { Text("Pack Size") },
                placeholder = { Text("500 g") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Expandable MRP & Store Offer Dates section
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showOfferFields = !showOfferFields }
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalOffer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Store Offer Price, MRP & Offer Dates",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Icon(
                    imageVector = if (showOfferFields) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showOfferFields) "Hide offer options" else "Show offer options"
                )
            }
        }

        if (showOfferFields) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = offerPriceText,
                        onValueChange = { raw ->
                            offerPriceText = raw.filter { it.isDigit() || it == '.' }.take(8)
                        },
                        label = { Text("Offer Price (₹)") },
                        prefix = { Text("₹ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("offer_price_input")
                    )
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { raw ->
                            mrpText = raw.filter { it.isDigit() || it == '.' }.take(8)
                        },
                        label = { Text("Printed MRP (₹)") },
                        prefix = { Text("₹ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = offerLabelText,
                    onValueChange = { offerLabelText = it.take(60) },
                    label = { Text("Offer Name (Optional)") },
                    placeholder = { Text("e.g., Weekend Saver / Buy 1 Get 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = offerFromText,
                        onValueChange = { offerFromText = it.take(10) },
                        label = { Text("Offer From") },
                        placeholder = { Text("2026-11-27") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = offerUntilText,
                        onValueChange = { offerUntilText = it.take(10) },
                        label = { Text("Offer Until") },
                        placeholder = { Text("2026-12-03") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (needsPriceEntry || isFromOtherStore) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KarnatakaCatalog.groceryCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        // Quantity Stepper & Live Line Total
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { if (quantity > 1L) quantity -= 1L },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                    }
                    Text(
                        text = quantity.toString(),
                        style = NumericMediumStyle,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = { if (quantity < 999L) quantity += 1L },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (parsedOffer != null && customOfferStatus == OfferStatus.ACTIVE) {
                            "Offer Line Total"
                        } else {
                            "Line Total"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatInr(lineTotal),
                        style = NumericMediumStyle,
                        color = if (parsedOffer != null && customOfferStatus == OfferStatus.ACTIVE) {
                            BudgetSafe
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }

        if (barcode.isNotBlank() && !barcode.startsWith("PRODUCE_")) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveForFuture = !saveForFuture }
            ) {
                Checkbox(
                    checked = saveForFuture,
                    onCheckedChange = { saveForFuture = it }
                )
                Text(
                    text = "Save barcode, price & offer dates for future trips at $storeName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (errorText != null) {
            Text(
                text = errorText ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
            ) {
                Text("Back")
            }
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val regularPrice = priceText.toDoubleOrNull()
                    if (cleanName.isEmpty()) {
                        errorText = "Please enter product name"
                        return@Button
                    }
                    if (regularPrice == null || regularPrice < 0.0 || regularPrice > 1_000_000.0) {
                        errorText = "Please enter a valid price in ₹"
                        return@Button
                    }
                    if (parsedOffer != null && (parsedOffer < 0.0 || parsedOffer > 1_000_000.0)) {
                        errorText = "Please enter a valid offer price in ₹"
                        return@Button
                    }
                    errorText = null
                    val finalOfferLabel = if (parsedOffer != null && customOfferStatus == OfferStatus.ACTIVE) {
                        val range = OfferDateUtils.formatDateRange(offerFromText, offerUntilText)
                        val title = offerLabelText.trim().ifBlank { "Store Offer" }
                        if (offerFromText.isNotBlank() || offerUntilText.isNotBlank()) "$title ($range)" else title
                    } else if (lookupResult is BarcodeLookupResult.FoundAtStore && lookupResult.isOfferActive) {
                        "${lookupResult.offerTitle} (${lookupResult.offerDateRange})"
                    } else {
                        ""
                    }

                    onConfirm(
                        barcode,
                        cleanName,
                        packSize.trim(),
                        category,
                        effectiveUnitPrice,
                        quantity,
                        saveForFuture,
                        parsedMrp,
                        parsedOffer,
                        offerLabelText.trim().ifBlank { finalOfferLabel },
                        offerFromText.trim(),
                        offerUntilText.trim()
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(2f)
                    .height(50.dp)
                    .testTag("confirm_add_item_button")
            ) {
                Text("Add • ${formatInr(lineTotal)}")
            }
        }
    }
}

private fun formatPlainNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.2f", value)
}
