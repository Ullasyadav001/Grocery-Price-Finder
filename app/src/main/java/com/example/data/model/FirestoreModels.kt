package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val defaultCity: String = "Bengaluru",
    val defaultStoreId: String = "dmart",
    val defaultStoreName: String = "DMart",
    val defaultTripBudgetInr: Double = 2500.0,
    val monthlyBudgetInr: Double = 15000.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "displayName" to displayName.ifBlank { "Shopper" }.take(80),
            "defaultCity" to defaultCity.ifBlank { "Bengaluru" }.take(50),
            "defaultStoreId" to defaultStoreId.ifBlank { "dmart" }.take(64),
            "defaultStoreName" to defaultStoreName.ifBlank { "DMart" }.take(80),
            "defaultTripBudgetInr" to defaultTripBudgetInr.coerceIn(1.0, 1_000_000.0),
            "monthlyBudgetInr" to monthlyBudgetInr.coerceIn(1.0, 5_000_000.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (email.isNotBlank()) {
            map["email"] = email.take(120)
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class StoreCatalogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val barcode: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val productName: String = "",
    val packSize: String = "",
    val category: String = "Staples",
    val unitPriceInr: Double = 0.0,
    val mrpInr: Double? = null,
    val offerPriceInr: Double? = null,
    val offerLabel: String = "",
    val offerValidFrom: String = "",
    val offerValidUntil: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "barcode" to barcode.take(64),
            "storeId" to storeId.take(64),
            "storeName" to storeName.take(80),
            "productName" to productName.take(100),
            "category" to category.ifBlank { "Staples" }.take(40),
            "unitPriceInr" to unitPriceInr.coerceIn(0.0, 1_000_000.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (packSize.isNotBlank()) {
            map["packSize"] = packSize.take(40)
        }
        mrpInr?.let {
            map["mrpInr"] = it.coerceIn(0.0, 1_000_000.0)
        }
        offerPriceInr?.let {
            map["offerPriceInr"] = it.coerceIn(0.0, 1_000_000.0)
        }
        if (offerLabel.isNotBlank()) {
            map["offerLabel"] = offerLabel.take(60)
        }
        if (offerValidFrom.isNotBlank()) {
            map["offerValidFrom"] = offerValidFrom.take(20)
        }
        if (offerValidUntil.isNotBlank()) {
            map["offerValidUntil"] = offerValidUntil.take(20)
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class ShoppingTrip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storeId: String = "dmart",
    val storeName: String = "DMart",
    val city: String = "Bengaluru",
    val locality: String = "",
    val budgetInr: Double = 2500.0,
    val totalSpentInr: Double = 0.0,
    val itemCount: Long = 0L,
    val status: String = "active",
    val completedAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "storeId" to storeId.ifBlank { "dmart" }.take(64),
            "storeName" to storeName.ifBlank { "DMart" }.take(80),
            "city" to city.ifBlank { "Bengaluru" }.take(50),
            "budgetInr" to budgetInr.coerceIn(1.0, 1_000_000.0),
            "totalSpentInr" to totalSpentInr.coerceIn(0.0, 10_000_000.0),
            "itemCount" to itemCount.coerceIn(0L, 10_000L),
            "status" to "active",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (locality.isNotBlank()) {
            map["locality"] = locality.take(60)
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class TripItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tripId: String = "",
    val barcode: String = "",
    val name: String = "",
    val packSize: String = "",
    val category: String = "Staples",
    val unitPriceInr: Double = 0.0,
    val mrpInr: Double? = null,
    val offerLabel: String = "",
    val quantity: Long = 1L,
    val lineTotalInr: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val safeQty = quantity.coerceIn(1L, 999L)
        val safeUnitPrice = unitPriceInr.coerceIn(0.0, 1_000_000.0)
        val safeTotal = (safeUnitPrice * safeQty).coerceIn(0.0, 10_000_000.0)
        val map = mutableMapOf<String, Any>(
            "userId" to userId,
            "tripId" to tripId,
            "name" to name.ifBlank { "Grocery Item" }.take(100),
            "category" to category.ifBlank { "Staples" }.take(40),
            "unitPriceInr" to safeUnitPrice,
            "quantity" to safeQty,
            "lineTotalInr" to safeTotal,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (barcode.isNotBlank()) {
            map["barcode"] = barcode.take(64)
        }
        if (packSize.isNotBlank()) {
            map["packSize"] = packSize.take(40)
        }
        mrpInr?.let {
            map["mrpInr"] = it.coerceIn(0.0, 1_000_000.0)
        }
        if (offerLabel.isNotBlank()) {
            map["offerLabel"] = offerLabel.take(60)
        }
        return map
    }
}
