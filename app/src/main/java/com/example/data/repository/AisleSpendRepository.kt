package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.data.model.ShoppingTrip
import com.example.data.model.StoreCatalogEntry
import com.example.data.model.TripItem
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

data class BackendHealthStatus(
    val isConnected: Boolean,
    val projectId: String,
    val databaseId: String,
    val latencyMs: Long,
    val message: String
)

class AisleSpendRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Karnataka Shopper" }.take(80),
                    email = email?.take(120) ?: "",
                    defaultCity = "Bengaluru",
                    defaultStoreId = "dmart",
                    defaultStoreName = "DMart",
                    defaultTripBudgetInr = 2500.0,
                    monthlyBudgetInr = 15000.0
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        userId: String,
        displayName: String,
        defaultCity: String,
        defaultStoreId: String,
        defaultStoreName: String,
        defaultTripBudgetInr: Double,
        monthlyBudgetInr: Double
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(displayName.trim().isNotEmpty()) { "Display name required" }
            require(defaultTripBudgetInr > 0.0 && defaultTripBudgetInr <= 1_000_000.0) { "Invalid trip budget" }
            require(monthlyBudgetInr > 0.0 && monthlyBudgetInr <= 5_000_000.0) { "Invalid monthly budget" }

            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(80),
                        "defaultCity" to defaultCity.trim().ifBlank { "Bengaluru" }.take(50),
                        "defaultStoreId" to defaultStoreId.trim().ifBlank { "dmart" }.take(64),
                        "defaultStoreName" to defaultStoreName.trim().ifBlank { "DMart" }.take(80),
                        "defaultTripBudgetInr" to defaultTripBudgetInr.roundToTwoDecimals(),
                        "monthlyBudgetInr" to monthlyBudgetInr.roundToTwoDecimals(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.trim().take(80),
                    email = auth.currentUser?.email?.take(120) ?: "",
                    defaultCity = defaultCity.trim().ifBlank { "Bengaluru" }.take(50),
                    defaultStoreId = defaultStoreId.trim().ifBlank { "dmart" }.take(64),
                    defaultStoreName = defaultStoreName.trim().ifBlank { "DMart" }.take(80),
                    defaultTripBudgetInr = defaultTripBudgetInr.roundToTwoDecimals(),
                    monthlyBudgetInr = monthlyBudgetInr.roundToTwoDecimals()
                )
                docRef.set(profile.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeStoreCatalog(userId: String): Flow<List<StoreCatalogEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/storeCatalog"
        emitAll(
            db.collection("users").document(uid).collection("storeCatalog")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StoreCatalogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveStoreCatalogEntry(
        userId: String,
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
    ): Result<Unit> {
        val cleanBarcode = barcode.trim().take(64)
        val cleanStoreId = storeId.trim().ifBlank { "custom" }.take(64)
        val entryId = sanitizeDocumentId("${cleanStoreId}_${cleanBarcode}")
        val path = "users/$userId/storeCatalog/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(cleanBarcode.isNotEmpty()) { "Barcode cannot be empty" }
            require(productName.trim().isNotEmpty()) { "Product name required" }
            require(unitPriceInr in 0.0..1_000_000.0) { "Invalid unit price" }
            mrpInr?.let { require(it in 0.0..1_000_000.0) { "Invalid MRP" } }
            offerPriceInr?.let { require(it in 0.0..1_000_000.0) { "Invalid offer price" } }

            val cleanMrp = mrpInr?.roundToTwoDecimals()
            val cleanOfferPrice = offerPriceInr?.roundToTwoDecimals()
            val cleanOfferLabel = offerLabel.trim().take(60)
            val cleanOfferFrom = offerValidFrom.trim().take(20)
            val cleanOfferUntil = offerValidUntil.trim().take(20)

            val docRef = db.collection("users").document(uid)
                .collection("storeCatalog").document(entryId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "storeName" to storeName.trim().ifBlank { "Store" }.take(80),
                    "productName" to productName.trim().take(100),
                    "category" to category.trim().ifBlank { "Staples" }.take(40),
                    "unitPriceInr" to unitPriceInr.roundToTwoDecimals(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (packSize.trim().isNotEmpty()) {
                    updates["packSize"] = packSize.trim().take(40)
                }
                if (cleanMrp != null) {
                    updates["mrpInr"] = cleanMrp
                }
                if (cleanOfferPrice != null) {
                    updates["offerPriceInr"] = cleanOfferPrice
                }
                if (cleanOfferLabel.isNotEmpty()) {
                    updates["offerLabel"] = cleanOfferLabel
                }
                if (cleanOfferFrom.isNotEmpty()) {
                    updates["offerValidFrom"] = cleanOfferFrom
                }
                if (cleanOfferUntil.isNotEmpty()) {
                    updates["offerValidUntil"] = cleanOfferUntil
                }
                docRef.update(updates).await()
            } else {
                val entry = StoreCatalogEntry(
                    userId = uid,
                    barcode = cleanBarcode,
                    storeId = cleanStoreId,
                    storeName = storeName.trim().ifBlank { "Store" }.take(80),
                    productName = productName.trim().take(100),
                    packSize = packSize.trim().take(40),
                    category = category.trim().ifBlank { "Staples" }.take(40),
                    unitPriceInr = unitPriceInr.roundToTwoDecimals(),
                    mrpInr = cleanMrp,
                    offerPriceInr = cleanOfferPrice,
                    offerLabel = cleanOfferLabel,
                    offerValidFrom = cleanOfferFrom,
                    offerValidUntil = cleanOfferUntil
                )
                docRef.set(entry.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoreCatalogEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/storeCatalog/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(entryId.isNotBlank()) { "Entry ID blank" }
            db.collection("users").document(uid)
                .collection("storeCatalog").document(entryId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTrips(userId: String): Flow<List<ShoppingTrip>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/trips"
        emitAll(
            db.collection("users").document(uid).collection("trips")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShoppingTrip::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTripItems(userId: String, tripId: String): Flow<List<TripItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(tripId.isNotBlank()) { "Trip ID blank" }
        val path = "users/$uid/trips/$tripId/items"
        emitAll(
            db.collection("users").document(uid)
                .collection("trips").document(tripId)
                .collection("items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TripItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun getTripItemsOnce(userId: String, tripId: String): Result<List<TripItem>> {
        val path = "users/$userId/trips/$tripId/items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val snap = db.collection("users").document(uid)
                .collection("trips").document(tripId)
                .collection("items")
                .get().await()
            val items = snap.toObjects(
                TripItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun startNewTrip(
        userId: String,
        storeId: String,
        storeName: String,
        city: String,
        locality: String,
        budgetInr: Double
    ): Result<String> {
        val path = "users/$userId/trips"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(budgetInr > 0.0 && budgetInr <= 1_000_000.0) { "Budget must be between ₹1 and ₹10,00,000" }

            val tripRef = db.collection("users").document(uid).collection("trips").document()
            val trip = ShoppingTrip(
                userId = uid,
                storeId = storeId.trim().ifBlank { "dmart" }.take(64),
                storeName = storeName.trim().ifBlank { "DMart" }.take(80),
                city = city.trim().ifBlank { "Bengaluru" }.take(50),
                locality = locality.trim().take(60),
                budgetInr = budgetInr.roundToTwoDecimals(),
                totalSpentInr = 0.0,
                itemCount = 0L,
                status = "active"
            )
            tripRef.set(trip.toCreateMap()).await()
            Result.success(tripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveTripStoreAndBudget(
        userId: String,
        tripId: String,
        storeId: String,
        storeName: String,
        city: String,
        locality: String,
        budgetInr: Double
    ): Result<Unit> {
        val path = "users/$userId/trips/$tripId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(tripId.isNotBlank()) { "Trip ID blank" }
            require(budgetInr > 0.0 && budgetInr <= 1_000_000.0) { "Budget must be positive" }

            val updates = mutableMapOf<String, Any>(
                "storeId" to storeId.trim().ifBlank { "dmart" }.take(64),
                "storeName" to storeName.trim().ifBlank { "DMart" }.take(80),
                "city" to city.trim().ifBlank { "Bengaluru" }.take(50),
                "locality" to locality.trim().take(60),
                "budgetInr" to budgetInr.roundToTwoDecimals(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("trips").document(tripId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addOrIncrementTripItem(
        userId: String,
        tripId: String,
        currentItems: List<TripItem>,
        barcode: String,
        name: String,
        packSize: String,
        category: String,
        unitPriceInr: Double,
        quantityToAdd: Long = 1L,
        mrpInr: Double? = null,
        offerLabel: String = ""
    ): Result<Unit> {
        val path = "users/$userId/trips/$tripId/items"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(tripId.isNotBlank()) { "Trip ID blank" }
            require(name.trim().isNotEmpty()) { "Item name required" }
            require(unitPriceInr in 0.0..1_000_000.0) { "Invalid price" }
            require(quantityToAdd in 1L..999L) { "Invalid quantity" }

            val cleanBarcode = barcode.trim().take(64)
            val cleanName = name.trim().take(100)
            val cleanPrice = unitPriceInr.roundToTwoDecimals()
            val cleanMrp = mrpInr?.roundToTwoDecimals()
            val cleanOffer = offerLabel.trim().take(60)

            val existingMatch = currentItems.firstOrNull { item ->
                (cleanBarcode.isNotEmpty() && item.barcode == cleanBarcode && item.unitPriceInr == cleanPrice) ||
                    (cleanBarcode.isEmpty() && item.name.equals(cleanName, ignoreCase = true) && item.unitPriceInr == cleanPrice)
            }

            val tripRef = db.collection("users").document(uid).collection("trips").document(tripId)
            val batch = db.batch()

            val updatedTotalSpent: Double
            val updatedItemCount: Long

            if (existingMatch != null) {
                val newQty = (existingMatch.quantity + quantityToAdd).coerceIn(1L, 999L)
                val newLineTotal = (existingMatch.unitPriceInr * newQty).roundToTwoDecimals()
                val itemRef = tripRef.collection("items").document(existingMatch.id)
                batch.update(
                    itemRef,
                    mapOf(
                        "quantity" to newQty,
                        "lineTotalInr" to newLineTotal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedTotalSpent = currentItems.sumOf {
                    if (it.id == existingMatch.id) newLineTotal else it.lineTotalInr
                }.roundToTwoDecimals()
                updatedItemCount = currentItems.sumOf {
                    if (it.id == existingMatch.id) newQty else it.quantity
                }.coerceIn(0L, 10_000L)
            } else {
                val itemRef = tripRef.collection("items").document()
                val newItem = TripItem(
                    userId = uid,
                    tripId = tripId,
                    barcode = cleanBarcode,
                    name = cleanName,
                    packSize = packSize.trim().take(40),
                    category = category.trim().ifBlank { "Staples" }.take(40),
                    unitPriceInr = cleanPrice,
                    mrpInr = cleanMrp,
                    offerLabel = cleanOffer,
                    quantity = quantityToAdd,
                    lineTotalInr = (cleanPrice * quantityToAdd).roundToTwoDecimals()
                )
                batch.set(itemRef, newItem.toCreateMap())
                updatedTotalSpent = (currentItems.sumOf { it.lineTotalInr } + newItem.lineTotalInr).roundToTwoDecimals()
                updatedItemCount = (currentItems.sumOf { it.quantity } + quantityToAdd).coerceIn(0L, 10_000L)
            }

            batch.update(
                tripRef,
                mapOf(
                    "totalSpentInr" to updatedTotalSpent,
                    "itemCount" to updatedItemCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateItemQuantity(
        userId: String,
        tripId: String,
        currentItems: List<TripItem>,
        itemId: String,
        newQuantity: Long
    ): Result<Unit> {
        val path = "users/$userId/trips/$tripId/items/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val target = currentItems.firstOrNull { it.id == itemId }
                ?: return Result.success(Unit)

            val tripRef = db.collection("users").document(uid).collection("trips").document(tripId)
            val itemRef = tripRef.collection("items").document(itemId)
            val batch = db.batch()

            val updatedTotalSpent: Double
            val updatedItemCount: Long

            if (newQuantity <= 0L) {
                batch.delete(itemRef)
                updatedTotalSpent = currentItems.filter { it.id != itemId }
                    .sumOf { it.lineTotalInr }.roundToTwoDecimals()
                updatedItemCount = currentItems.filter { it.id != itemId }
                    .sumOf { it.quantity }.coerceIn(0L, 10_000L)
            } else {
                val safeQty = newQuantity.coerceIn(1L, 999L)
                val newLineTotal = (target.unitPriceInr * safeQty).roundToTwoDecimals()
                batch.update(
                    itemRef,
                    mapOf(
                        "quantity" to safeQty,
                        "lineTotalInr" to newLineTotal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedTotalSpent = currentItems.sumOf {
                    if (it.id == itemId) newLineTotal else it.lineTotalInr
                }.roundToTwoDecimals()
                updatedItemCount = currentItems.sumOf {
                    if (it.id == itemId) safeQty else it.quantity
                }.coerceIn(0L, 10_000L)
            }

            batch.update(
                tripRef,
                mapOf(
                    "totalSpentInr" to updatedTotalSpent,
                    "itemCount" to updatedItemCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeTrip(
        userId: String,
        tripId: String,
        finalItems: List<TripItem>
    ): Result<Unit> {
        val path = "users/$userId/trips/$tripId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(tripId.isNotBlank()) { "Trip ID blank" }
            val totalSpent = finalItems.sumOf { it.lineTotalInr }.roundToTwoDecimals()
            val itemCount = finalItems.sumOf { it.quantity }.coerceIn(0L, 10_000L)

            db.collection("users").document(uid).collection("trips").document(tripId)
                .update(
                    mapOf(
                        "status" to "completed",
                        "totalSpentInr" to totalSpent,
                        "itemCount" to itemCount,
                        "completedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun duplicateTripAsNew(
        userId: String,
        sourceTrip: ShoppingTrip,
        sourceItems: List<TripItem>
    ): Result<String> {
        val path = "users/$userId/trips"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val tripsCol = db.collection("users").document(uid).collection("trips")
            val newTripRef = tripsCol.document()
            val batch = db.batch()

            val totalSpent = sourceItems.sumOf { it.lineTotalInr }.roundToTwoDecimals()
            val totalItems = sourceItems.sumOf { it.quantity }.coerceIn(0L, 10_000L)

            val newTrip = ShoppingTrip(
                userId = uid,
                storeId = sourceTrip.storeId,
                storeName = sourceTrip.storeName,
                city = sourceTrip.city,
                locality = sourceTrip.locality,
                budgetInr = sourceTrip.budgetInr,
                totalSpentInr = totalSpent,
                itemCount = totalItems,
                status = "active"
            )
            batch.set(newTripRef, newTrip.toCreateMap())

            sourceItems.forEach { src ->
                val newItemRef = newTripRef.collection("items").document()
                val copied = src.copy(
                    id = "",
                    userId = uid,
                    tripId = newTripRef.id,
                    createdAt = null,
                    updatedAt = null
                )
                batch.set(newItemRef, copied.toCreateMap())
            }

            batch.commit().await()
            Result.success(newTripRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrip(userId: String, tripId: String): Result<Unit> {
        val path = "users/$userId/trips/$tripId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val tripRef = db.collection("users").document(uid).collection("trips").document(tripId)
            val itemsSnap = tripRef.collection("items").get().await()
            val batch = db.batch()
            itemsSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(tripRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfSignedIn(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    fun observeSyncStatus(userId: String): Flow<String> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/trips"
        emitAll(
            db.collection("users").document(uid).collection("trips")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    when {
                        snapshot.metadata.hasPendingWrites() -> "Syncing"
                        snapshot.metadata.isFromCache() -> "Offline"
                        else -> "Synced"
                    }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, OperationType.LIST, path, uid)
                    emit("Offline")
                }
        )
    }

    suspend fun runBackendHealthCheck(userId: String): BackendHealthStatus {
        val projectId = try {
            FirebaseApp.getInstance().options.projectId ?: "unknown"
        } catch (_: Exception) {
            "unknown"
        }
        val databaseId = try {
            db.app.applicationContext.getString(R.string.firestore_database_id)
        } catch (_: Exception) {
            "(default)"
        }
        val path = "users/$userId"
        val started = System.currentTimeMillis()
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            db.collection("users").document(uid).get(Source.SERVER).await()
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            BackendHealthStatus(
                isConnected = true,
                projectId = projectId,
                databaseId = databaseId,
                latencyMs = latency,
                message = "Connected to Cloud Firestore (${latency}ms)"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            val code = (e as? FirebaseFirestoreException)?.code?.name ?: "ERROR"
            BackendHealthStatus(
                isConnected = false,
                projectId = projectId,
                databaseId = databaseId,
                latencyMs = latency,
                message = "$code: ${e.localizedMessage ?: "Unable to reach Cloud Firestore"}"
            )
        }
    }

    fun setFirestoreDebugLogging(enabled: Boolean) {
        FirebaseFirestore.setLoggingEnabled(enabled)
    }

    companion object {
        fun sanitizeDocumentId(raw: String): String {
            val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .trim('_')
                .ifBlank { "entry" }
            return cleaned.take(120)
        }

        private fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            FirebaseFirestore.setLoggingEnabled(BuildConfig.DEBUG)
            val dbId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: IllegalStateException) {
                // Settings already frozen after first Firestore operation
            }
            return instance
        }
    }
}

private fun Double.roundToTwoDecimals(): Double = (this * 100.0).roundToLong() / 100.0
