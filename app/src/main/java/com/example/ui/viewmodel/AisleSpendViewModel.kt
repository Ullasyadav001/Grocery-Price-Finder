package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.InStoreBarcodeDecoder
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.OfferStatus
import com.example.data.model.ShoppingTrip
import com.example.data.model.StoreCatalogEntry
import com.example.data.model.TripItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.formatInr
import com.example.data.remote.BarcodeApiLookup
import com.example.data.repository.AisleSpendRepository
import com.example.data.repository.BackendHealthStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

sealed interface BarcodeLookupResult {
    data class FoundAtStore(
        val barcode: String,
        val name: String,
        val packSize: String,
        val category: String,
        val unitPriceInr: Double,
        val regularPriceInr: Double,
        val mrpInr: Double?,
        val isOfferActive: Boolean,
        val offerStatus: OfferStatus,
        val offerTitle: String,
        val offerDateRange: String,
        val sourceLabel: String,
        val offerStatusMessage: String
    ) : BarcodeLookupResult

    data class FoundAtOtherStore(
        val barcode: String,
        val name: String,
        val packSize: String,
        val category: String,
        val otherStoreName: String,
        val otherPriceInr: Double,
        val estimatedStorePriceInr: Double,
        val mrpInr: Double?
    ) : BarcodeLookupResult

    data class FoundInStoreLabel(
        val barcode: String,
        val suggestedName: String,
        val packSize: String,
        val category: String,
        val embeddedPriceInr: Double?,
        val sourceLabel: String
    ) : BarcodeLookupResult

    data class FoundOnline(
        val barcode: String,
        val name: String,
        val packSize: String,
        val category: String,
        val sourceLabel: String
    ) : BarcodeLookupResult

    data class UnknownBarcode(
        val barcode: String,
        val regionHint: String? = null
    ) : BarcodeLookupResult
}

data class MonthlySpendBucket(
    val monthKey: String,
    val label: String,
    val totalSpentInr: Double,
    val tripCount: Int
)

data class StoreSpendSummary(
    val storeName: String,
    val totalSpentInr: Double,
    val tripCount: Int
)

class AisleSpendViewModel(
    private val repository: AisleSpendRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthStatus?>(null)
    val backendHealth: StateFlow<BackendHealthStatus?> = _backendHealth.asStateFlow()

    private val _isCheckingBackend = MutableStateFlow(false)
    val isCheckingBackend: StateFlow<Boolean> = _isCheckingBackend.asStateFlow()

    private val _debugLoggingEnabled = MutableStateFlow(BuildConfig.DEBUG)
    val debugLoggingEnabled: StateFlow<Boolean> = _debugLoggingEnabled.asStateFlow()

    private val _selectedTripItemsState = MutableStateFlow<UiState<List<TripItem>>>(UiState.Loading)
    val selectedTripItemsState: StateFlow<UiState<List<TripItem>>> = _selectedTripItemsState.asStateFlow()

    val syncStatus: StateFlow<String> =
        repository.observeSyncStatus(currentUserId)
            .catch { emit("Offline") }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = "Synced"
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val tripsState: StateFlow<UiState<List<ShoppingTrip>>> =
        repository.observeTrips(currentUserId)
            .toUiState("Failed to load shopping trips")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val storeCatalogState: StateFlow<UiState<List<StoreCatalogEntry>>> =
        repository.observeStoreCatalog(currentUserId)
            .toUiState("Failed to load store price catalog")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val activeTrip: StateFlow<ShoppingTrip?> = tripsState
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull { it.status == "active" }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeTripItemsState: StateFlow<UiState<List<TripItem>>> = activeTrip
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeTripItems(currentUserId, tripId)
                    .toUiState("Failed to load cart items")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    init {
        viewModelScope.launch {
            val res = repository.ensureUserProfile(currentUserId, initialDisplayName, initialEmail)
            if (res.isFailure) {
                _events.tryEmit("Could not initialize cloud profile: ${res.exceptionOrNull()?.localizedMessage ?: "error"}")
            }
            _backendHealth.value = repository.runBackendHealthCheck(currentUserId)
        }
    }

    fun testBackendConnection() {
        if (_isCheckingBackend.value) return
        viewModelScope.launch {
            _isCheckingBackend.value = true
            val status = repository.runBackendHealthCheck(currentUserId)
            _backendHealth.value = status
            _isCheckingBackend.value = false
            _events.tryEmit(status.message)
        }
    }

    fun toggleDebugLogging(enabled: Boolean) {
        _debugLoggingEnabled.value = enabled
        repository.setFirestoreDebugLogging(enabled)
        _events.tryEmit(
            if (enabled) "Firestore debug logging enabled (Logcat)"
            else "Firestore debug logging disabled"
        )
    }

    fun startNewTrip(
        storeId: String,
        storeName: String,
        city: String,
        locality: String,
        budgetInr: Double
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.startNewTrip(
                userId = currentUserId,
                storeId = storeId,
                storeName = storeName,
                city = city,
                locality = locality,
                budgetInr = budgetInr
            )
            _isBusy.value = false
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to start trip")
            } else {
                _events.tryEmit("Started trip at $storeName, $city")
            }
        }
    }

    fun updateActiveTripStoreAndBudget(
        tripId: String,
        storeId: String,
        storeName: String,
        city: String,
        locality: String,
        budgetInr: Double
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateActiveTripStoreAndBudget(
                userId = currentUserId,
                tripId = tripId,
                storeId = storeId,
                storeName = storeName,
                city = city,
                locality = locality,
                budgetInr = budgetInr
            )
            _isBusy.value = false
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to update store/budget")
            } else {
                _events.tryEmit("Updated trip to $storeName ($city)")
            }
        }
    }

    fun lookupBarcode(barcode: String, storeId: String, storeName: String): BarcodeLookupResult {
        val clean = barcode.trim()
        val savedEntries = (storeCatalogState.value as? UiState.Success)?.data.orEmpty()

        val exactSaved = savedEntries.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true) && it.storeId == storeId
        }
        if (exactSaved != null) {
            val today = OfferDateUtils.todayIsoDate()
            val offerStatus = if (exactSaved.offerPriceInr != null) {
                val evaluated = OfferDateUtils.evaluateOfferStatus(
                    exactSaved.offerValidFrom,
                    exactSaved.offerValidUntil,
                    today
                )
                if (evaluated == OfferStatus.NONE) OfferStatus.ACTIVE else evaluated
            } else {
                OfferStatus.NONE
            }
            val isOfferActive = exactSaved.offerPriceInr != null && offerStatus == OfferStatus.ACTIVE
            val effectivePrice = if (isOfferActive) exactSaved.offerPriceInr!! else exactSaved.unitPriceInr
            val dateRange = OfferDateUtils.formatDateRange(exactSaved.offerValidFrom, exactSaved.offerValidUntil)
            val statusMessage = when {
                isOfferActive -> "${exactSaved.offerLabel.ifBlank { "Store Offer" }} ($dateRange)"
                offerStatus == OfferStatus.ENDED ->
                    "Offer ended ${OfferDateUtils.formatShortDate(exactSaved.offerValidUntil)} • Regular price"
                offerStatus == OfferStatus.UPCOMING ->
                    "Offer starts ${OfferDateUtils.formatShortDate(exactSaved.offerValidFrom)} (${formatInr(exactSaved.offerPriceInr ?: effectivePrice)})"
                exactSaved.mrpInr != null && exactSaved.mrpInr > effectivePrice ->
                    "Saved store price vs MRP ${formatInr(exactSaved.mrpInr)}"
                else -> "Your saved price at $storeName"
            }

            return BarcodeLookupResult.FoundAtStore(
                barcode = exactSaved.barcode,
                name = exactSaved.productName,
                packSize = exactSaved.packSize,
                category = exactSaved.category,
                unitPriceInr = effectivePrice,
                regularPriceInr = exactSaved.unitPriceInr,
                mrpInr = exactSaved.mrpInr,
                isOfferActive = isOfferActive,
                offerStatus = offerStatus,
                offerTitle = exactSaved.offerLabel,
                offerDateRange = dateRange,
                sourceLabel = if (isOfferActive) "Active offer saved at $storeName" else "Your saved price at $storeName",
                offerStatusMessage = statusMessage
            )
        }

        val regionalMatch = KarnatakaCatalog.findByBarcode(clean)
        if (regionalMatch != null) {
            val pricing = regionalMatch.effectivePricingForStore(storeId)
            return BarcodeLookupResult.FoundAtStore(
                barcode = regionalMatch.barcode,
                name = regionalMatch.name,
                packSize = regionalMatch.packSize,
                category = regionalMatch.category,
                unitPriceInr = pricing.effectivePriceInr,
                regularPriceInr = pricing.regularPriceInr,
                mrpInr = pricing.mrpInr,
                isOfferActive = pricing.isOfferActive,
                offerStatus = pricing.offerStatus,
                offerTitle = pricing.offerTitle,
                offerDateRange = pricing.offerDateRange,
                sourceLabel = if (pricing.isOfferActive) {
                    "$storeName active offer price"
                } else {
                    "$storeName catalog price"
                },
                offerStatusMessage = pricing.statusMessage
            )
        }

        val inStoreDecoded = InStoreBarcodeDecoder.parseVariableMeasureBarcode(clean)
        if (inStoreDecoded != null) {
            return BarcodeLookupResult.FoundInStoreLabel(
                barcode = inStoreDecoded.barcode,
                suggestedName = "Fresh Store Pack (PLU ${inStoreDecoded.pluCode})",
                packSize = inStoreDecoded.embeddedWeightLabel ?: "",
                category = "Produce",
                embeddedPriceInr = inStoreDecoded.embeddedPriceInr,
                sourceLabel = "$storeName • ${inStoreDecoded.description}"
            )
        }

        val otherStoreSaved = savedEntries.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true)
        }
        if (otherStoreSaved != null) {
            val otherFactor = KarnatakaCatalog.findStore(otherStoreSaved.storeId)?.priceFactor ?: 0.96
            val currentFactor = KarnatakaCatalog.findStore(storeId)?.priceFactor ?: 0.96
            val estimated = ((otherStoreSaved.unitPriceInr * (currentFactor / otherFactor)) * 100.0)
                .roundToLong() / 100.0
            return BarcodeLookupResult.FoundAtOtherStore(
                barcode = otherStoreSaved.barcode,
                name = otherStoreSaved.productName,
                packSize = otherStoreSaved.packSize,
                category = otherStoreSaved.category,
                otherStoreName = otherStoreSaved.storeName,
                otherPriceInr = otherStoreSaved.unitPriceInr,
                estimatedStorePriceInr = estimated,
                mrpInr = otherStoreSaved.mrpInr
            )
        }

        return BarcodeLookupResult.UnknownBarcode(
            barcode = clean,
            regionHint = InStoreBarcodeDecoder.gs1RegionHint(clean)
        )
    }

    suspend fun resolveBarcodeWithFallback(
        barcode: String,
        storeId: String,
        storeName: String
    ): BarcodeLookupResult {
        val local = lookupBarcode(barcode, storeId, storeName)
        if (local !is BarcodeLookupResult.UnknownBarcode) {
            return local
        }
        val online = BarcodeApiLookup.lookupGlobalCatalog(barcode)
        return if (online != null) {
            BarcodeLookupResult.FoundOnline(
                barcode = online.barcode,
                name = online.name,
                packSize = online.packSize,
                category = online.category,
                sourceLabel = "Identified via Global Product Catalog — enter $storeName shelf/offer price"
            )
        } else {
            local
        }
    }

    fun addItemToActiveTrip(
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        quantity: Long = 1L,
        saveToStoreCatalog: Boolean = false,
        mrpInr: Double? = null,
        offerPriceInr: Double? = null,
        offerLabel: String = "",
        offerValidFrom: String = "",
        offerValidUntil: String = ""
    ) {
        val trip = activeTrip.value
        val items = (activeTripItemsState.value as? UiState.Success)?.data.orEmpty()
        val profile = (userProfileState.value as? UiState.Success)?.data
        val targetStoreId = trip?.storeId ?: profile?.defaultStoreId ?: "dmart"
        val targetStoreName = trip?.storeName ?: profile?.defaultStoreName ?: "DMart"
        val targetCity = profile?.defaultCity ?: "Bengaluru"
        val targetBudget = profile?.defaultTripBudgetInr ?: 2500.0
        viewModelScope.launch {
            val targetTripId = if (trip == null) {
                val created = repository.startNewTrip(
                    userId = currentUserId,
                    storeId = targetStoreId,
                    storeName = targetStoreName,
                    city = targetCity,
                    locality = "",
                    budgetInr = targetBudget
                )
                created.getOrElse {
                    _events.tryEmit(it.localizedMessage ?: "Failed to create trip")
                    return@launch
                }
            } else {
                trip.id
            }

            if (saveToStoreCatalog && barcode.isNotBlank()) {
                repository.saveStoreCatalogEntry(
                    userId = currentUserId,
                    barcode = barcode,
                    storeId = targetStoreId,
                    storeName = targetStoreName,
                    productName = name,
                    packSize = packSize,
                    category = category,
                    unitPriceInr = unitPriceInr,
                    mrpInr = mrpInr,
                    offerPriceInr = offerPriceInr,
                    offerLabel = offerLabel,
                    offerValidFrom = offerValidFrom,
                    offerValidUntil = offerValidUntil
                )
            }

            val res = repository.addOrIncrementTripItem(
                userId = currentUserId,
                tripId = targetTripId,
                currentItems = items,
                barcode = barcode,
                name = name,
                packSize = packSize,
                category = category,
                unitPriceInr = unitPriceInr,
                quantityToAdd = quantity,
                mrpInr = mrpInr,
                offerLabel = offerLabel
            )
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to add item")
            }
        }
    }

    fun updateItemQuantity(itemId: String, newQuantity: Long) {
        val trip = activeTrip.value ?: return
        val items = (activeTripItemsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val res = repository.updateItemQuantity(
                userId = currentUserId,
                tripId = trip.id,
                currentItems = items,
                itemId = itemId,
                newQuantity = newQuantity
            )
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to update quantity")
            }
        }
    }

    fun completeActiveTrip(onCompleted: () -> Unit = {}) {
        val trip = activeTrip.value ?: return
        val items = (activeTripItemsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.completeTrip(currentUserId, trip.id, items)
            _isBusy.value = false
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to complete trip")
            } else {
                _events.tryEmit("Trip saved to history")
                onCompleted()
            }
        }
    }

    fun loadTripDetailItems(tripId: String) {
        viewModelScope.launch {
            _selectedTripItemsState.value = UiState.Loading
            val res = repository.getTripItemsOnce(currentUserId, tripId)
            _selectedTripItemsState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load receipt items") }
            )
        }
    }

    fun duplicateTrip(sourceTrip: ShoppingTrip, onDuplicated: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val itemsRes = repository.getTripItemsOnce(currentUserId, sourceTrip.id)
            val sourceItems = itemsRes.getOrElse {
                _isBusy.value = false
                _events.tryEmit(it.localizedMessage ?: "Could not load items from past trip")
                return@launch
            }
            val res = repository.duplicateTripAsNew(currentUserId, sourceTrip, sourceItems)
            _isBusy.value = false
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to duplicate trip")
            } else {
                _events.tryEmit("Duplicated ${sourceItems.size} items to a new trip at ${sourceTrip.storeName}")
                onDuplicated()
            }
        }
    }

    fun deleteTrip(tripId: String) {
        viewModelScope.launch {
            val res = repository.deleteTrip(currentUserId, tripId)
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to delete trip")
            } else {
                _events.tryEmit("Trip removed")
            }
        }
    }

    fun updatePreferences(
        displayName: String,
        defaultCity: String,
        defaultStoreId: String,
        defaultStoreName: String,
        defaultTripBudgetInr: Double,
        monthlyBudgetInr: Double
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUserPreferences(
                userId = currentUserId,
                displayName = displayName,
                defaultCity = defaultCity,
                defaultStoreId = defaultStoreId,
                defaultStoreName = defaultStoreName,
                defaultTripBudgetInr = defaultTripBudgetInr,
                monthlyBudgetInr = monthlyBudgetInr
            )
            _isBusy.value = false
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to save settings")
            } else {
                _events.tryEmit("Preferences saved")
            }
        }
    }

    fun saveCatalogPrice(
        barcode: String,
        storeId: String,
        storeName: String,
        productName: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        mrpInr: Double? = null,
        offerPriceInr: Double? = null,
        offerLabel: String = "",
        offerValidFrom: String = "",
        offerValidUntil: String = ""
    ) {
        viewModelScope.launch {
            val res = repository.saveStoreCatalogEntry(
                userId = currentUserId,
                barcode = barcode,
                storeId = storeId,
                storeName = storeName,
                productName = productName,
                packSize = packSize,
                category = category,
                unitPriceInr = unitPriceInr,
                mrpInr = mrpInr,
                offerPriceInr = offerPriceInr,
                offerLabel = offerLabel,
                offerValidFrom = offerValidFrom,
                offerValidUntil = offerValidUntil
            )
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to update store price")
            } else {
                _events.tryEmit("Saved $productName price for $storeName")
            }
        }
    }

    fun deleteCatalogEntry(entryId: String) {
        viewModelScope.launch {
            val res = repository.deleteStoreCatalogEntry(currentUserId, entryId)
            if (res.isFailure) {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to delete entry")
            }
        }
    }

    fun computeCurrentMonthSpend(trips: List<ShoppingTrip>): Double {
        val nowCal = Calendar.getInstance()
        val targetYear = nowCal.get(Calendar.YEAR)
        val targetMonth = nowCal.get(Calendar.MONTH)
        val tripCal = Calendar.getInstance()
        return trips.sumOf { trip ->
            val date = (trip.completedAt ?: trip.createdAt)?.toDate() ?: Date()
            tripCal.time = date
            if (tripCal.get(Calendar.YEAR) == targetYear && tripCal.get(Calendar.MONTH) == targetMonth) {
                trip.totalSpentInr
            } else {
                0.0
            }
        }
    }

    fun computeMonthlyTrends(trips: List<ShoppingTrip>): List<MonthlySpendBucket> {
        val completed = trips.filter { it.status == "completed" }
        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFormat = SimpleDateFormat("MMM", Locale("en", "IN"))
        val now = Calendar.getInstance()
        val buckets = LinkedHashMap<String, MonthlySpendBucket>()

        for (i in 5 downTo 0) {
            val cal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
            val key = keyFormat.format(cal.time)
            val label = labelFormat.format(cal.time)
            buckets[key] = MonthlySpendBucket(key, label, 0.0, 0)
        }

        completed.forEach { trip ->
            val date = (trip.completedAt ?: trip.createdAt)?.toDate() ?: return@forEach
            val key = keyFormat.format(date)
            val existing = buckets[key]
            if (existing != null) {
                buckets[key] = existing.copy(
                    totalSpentInr = existing.totalSpentInr + trip.totalSpentInr,
                    tripCount = existing.tripCount + 1
                )
            }
        }
        return buckets.values.toList()
    }

    fun computeStoreBreakdown(trips: List<ShoppingTrip>): List<StoreSpendSummary> {
        return trips.filter { it.status == "completed" }
            .groupBy { it.storeName }
            .map { (storeName, list) ->
                StoreSpendSummary(
                    storeName = storeName,
                    totalSpentInr = list.sumOf { it.totalSpentInr },
                    tripCount = list.size
                )
            }
            .sortedByDescending { it.totalSpentInr }
    }

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }

    private companion object {
        const val TAG = "AisleSpendVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
