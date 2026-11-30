package com.example.data.remote

import android.util.Log
import com.example.data.model.KarnatakaCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OnlineBarcodeProduct(
    val barcode: String,
    val name: String,
    val packSize: String,
    val category: String,
    val brand: String
)

object BarcodeApiLookup {
    private const val TAG = "BarcodeApiLookup"

    suspend fun lookupGlobalCatalog(rawBarcode: String): OnlineBarcodeProduct? {
        val barcode = rawBarcode.trim()
        if (barcode.length < 8 || barcode.length > 14 || !barcode.all { it.isDigit() }) {
            return null
        }

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(
                    "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                        "?fields=product_name,product_name_en,brands,quantity,categories_tags"
                )
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3500
                    readTimeout = 4000
                    setRequestProperty("User-Agent", "GroceryPriceFinder-Karnataka/1.0")
                }

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext null
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                if (root.optInt("status", 0) != 1) {
                    return@withContext null
                }

                val product = root.optJSONObject("product") ?: return@withContext null
                val rawName = product.optString("product_name_en").ifBlank {
                    product.optString("product_name")
                }.trim()
                if (rawName.isBlank()) {
                    return@withContext null
                }

                val brand = product.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
                val displayName = if (brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true)) {
                    "$brand $rawName"
                } else {
                    rawName
                }.take(100)

                val packSize = product.optString("quantity").trim().take(40)
                val category = mapCategory(product.optJSONArray("categories_tags")?.toString().orEmpty())

                OnlineBarcodeProduct(
                    barcode = barcode,
                    name = displayName,
                    packSize = packSize,
                    category = category,
                    brand = brand
                )
            } catch (e: Exception) {
                Log.d(TAG, "Global barcode lookup skipped/failed for $barcode: ${e.message}")
                null
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun mapCategory(rawTags: String): String {
        val lower = rawTags.lowercase()
        return when {
            lower.contains("dairy") || lower.contains("milk") || lower.contains("cheese") || lower.contains("yogurt") || lower.contains("butter") || lower.contains("ghee") -> "Dairy"
            lower.contains("beverage") || lower.contains("drink") || lower.contains("juice") || lower.contains("coffee") || lower.contains("tea") || lower.contains("water") || lower.contains("soda") -> "Beverages"
            lower.contains("snack") || lower.contains("biscuit") || lower.contains("cookie") || lower.contains("chocolate") || lower.contains("chip") || lower.contains("noodle") -> "Snacks"
            lower.contains("fruit") || lower.contains("vegetable") || lower.contains("produce") -> "Produce"
            lower.contains("soap") || lower.contains("shampoo") || lower.contains("toothpaste") || lower.contains("cosmetic") || lower.contains("hygiene") -> "Personal Care"
            lower.contains("clean") || lower.contains("detergent") || lower.contains("household") || lower.contains("dish") -> "Household"
            else -> KarnatakaCatalog.groceryCategories.getOrElse(1) { "Staples" }
        }
    }
}
