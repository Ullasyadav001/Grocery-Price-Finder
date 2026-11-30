package com.example.data.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class OfferStatus {
    ACTIVE,
    UPCOMING,
    ENDED,
    NONE
}

data class OfferWindow(
    val title: String,
    val summary: String,
    val validFrom: String, // ISO yyyy-MM-dd
    val validUntil: String // ISO yyyy-MM-dd
)

data class StoreOfferSchedule(
    val recurringDays: String,
    val windows: List<OfferWindow>
) {
    fun activeWindow(todayIso: String = OfferDateUtils.todayIsoDate()): OfferWindow? =
        windows.firstOrNull {
            OfferDateUtils.evaluateOfferStatus(it.validFrom, it.validUntil, todayIso) == OfferStatus.ACTIVE
        }

    fun latestPastWindow(todayIso: String = OfferDateUtils.todayIsoDate()): OfferWindow? =
        windows.filter {
            OfferDateUtils.evaluateOfferStatus(it.validFrom, it.validUntil, todayIso) == OfferStatus.ENDED
        }.maxByOrNull { it.validUntil }

    fun nextUpcomingWindow(todayIso: String = OfferDateUtils.todayIsoDate()): OfferWindow? =
        windows.filter {
            OfferDateUtils.evaluateOfferStatus(it.validFrom, it.validUntil, todayIso) == OfferStatus.UPCOMING
        }.minByOrNull { it.validFrom }
}

data class ProductStoreOffer(
    val storeId: String, // Store ID or "all"
    val offerTitle: String,
    val offerPriceInr: Double,
    val validFrom: String,
    val validUntil: String
)

data class EffectiveStorePricing(
    val effectivePriceInr: Double,
    val regularPriceInr: Double,
    val mrpInr: Double,
    val isOfferActive: Boolean,
    val offerStatus: OfferStatus,
    val offerTitle: String,
    val offerDateRange: String,
    val statusMessage: String,
    val savingsFromMrpInr: Double,
    val discountPercent: Int
)

data class DecodedInStoreBarcode(
    val barcode: String,
    val pluCode: String,
    val embeddedPriceInr: Double?,
    val embeddedWeightLabel: String?,
    val description: String
)

object OfferDateUtils {
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun todayIsoDate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date())
    }

    fun evaluateOfferStatus(
        validFrom: String,
        validUntil: String,
        todayIso: String = todayIsoDate()
    ): OfferStatus {
        val from = validFrom.trim()
        val until = validUntil.trim()
        if (from.isEmpty() && until.isEmpty()) return OfferStatus.NONE
        if (from.isNotEmpty() && isoRegex.matches(from) && todayIso < from) {
            return OfferStatus.UPCOMING
        }
        if (until.isNotEmpty() && isoRegex.matches(until) && todayIso > until) {
            return OfferStatus.ENDED
        }
        return OfferStatus.ACTIVE
    }

    fun formatShortDate(iso: String): String {
        val clean = iso.trim()
        if (!isoRegex.matches(clean)) return clean
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(clean) ?: return clean
            SimpleDateFormat("d MMM yyyy", Locale.US).format(date)
        } catch (_: Exception) {
            clean
        }
    }

    fun formatDateRange(validFrom: String, validUntil: String): String {
        val from = validFrom.trim()
        val until = validUntil.trim()
        return when {
            from.isNotEmpty() && until.isNotEmpty() -> {
                val shortFrom = try {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(from)
                    if (date != null) SimpleDateFormat("d MMM", Locale.US).format(date) else from
                } catch (_: Exception) {
                    from
                }
                "$shortFrom – ${formatShortDate(until)}"
            }
            until.isNotEmpty() -> "Valid until ${formatShortDate(until)}"
            from.isNotEmpty() -> "Starts ${formatShortDate(from)}"
            else -> "Ongoing store offer"
        }
    }
}

object InStoreBarcodeDecoder {
    fun parseVariableMeasureBarcode(rawBarcode: String): DecodedInStoreBarcode? {
        val digits = rawBarcode.trim()
        if (digits.length != 13 || !digits.all { it.isDigit() }) return null
        val prefix = digits.substring(0, 2).toIntOrNull() ?: return null
        if (prefix !in 20..29) return null

        val plu = digits.substring(2, 7)
        val valueDigits = digits.substring(7, 12).toIntOrNull() ?: return null
        return when (prefix) {
            21, 22, 24 -> {
                val priceInr = (valueDigits / 100.0).let { (it * 100.0).roundToLong() / 100.0 }
                DecodedInStoreBarcode(
                    barcode = digits,
                    pluCode = plu,
                    embeddedPriceInr = priceInr,
                    embeddedWeightLabel = null,
                    description = "In-store priced label (PLU $plu • ${formatInr(priceInr)})"
                )
            }
            else -> {
                val grams = valueDigits
                val weightLabel = if (grams >= 1000) {
                    val kg = (grams / 1000.0 * 100.0).roundToLong() / 100.0
                    "$kg kg"
                } else {
                    "$grams g"
                }
                DecodedInStoreBarcode(
                    barcode = digits,
                    pluCode = plu,
                    embeddedPriceInr = null,
                    embeddedWeightLabel = weightLabel,
                    description = "In-store weighed label (PLU $plu • $weightLabel)"
                )
            }
        }
    }

    fun gs1RegionHint(rawBarcode: String): String? {
        val code = rawBarcode.trim()
        if (code.length < 8 || !code.all { it.isDigit() }) return null
        return when {
            code.startsWith("890") -> "India (GS1 890 retail barcode)"
            code.startsWith("2") && code.length == 13 -> "Supermarket variable-weight/price label"
            code.startsWith("0") || code.startsWith("1") -> "UPC / Global retail barcode"
            else -> "Standard EAN retail barcode"
        }
    }
}

data class KarnatakaStore(
    val id: String,
    val name: String,
    val shortLabel: String,
    val priceFactor: Double,
    val tagline: String,
    val offerSchedule: StoreOfferSchedule
)

data class KarnatakaCity(
    val name: String,
    val localities: List<String>
)

data class CatalogProduct(
    val barcode: String,
    val name: String,
    val packSize: String,
    val category: String,
    val mrpInr: Double,
    val storePricesInr: Map<String, Double> = emptyMap(),
    val offers: List<ProductStoreOffer> = emptyList()
) {
    fun regularPriceForStore(storeId: String): Double {
        storePricesInr[storeId]?.let { return it }
        val factor = KarnatakaCatalog.findStore(storeId)?.priceFactor ?: 0.96
        val discounted = mrpInr * factor
        return (discounted * 100.0).roundToLong() / 100.0
    }

    fun matchingOfferForStore(storeId: String): ProductStoreOffer? =
        offers.firstOrNull { it.storeId == storeId } ?: offers.firstOrNull { it.storeId == "all" }

    fun effectivePricingForStore(
        storeId: String,
        todayIso: String = OfferDateUtils.todayIsoDate()
    ): EffectiveStorePricing {
        val regular = regularPriceForStore(storeId)
        val offer = matchingOfferForStore(storeId)
        val status = if (offer != null) {
            OfferDateUtils.evaluateOfferStatus(offer.validFrom, offer.validUntil, todayIso)
        } else {
            OfferStatus.NONE
        }

        val effective = if (offer != null && status == OfferStatus.ACTIVE) {
            offer.offerPriceInr
        } else {
            regular
        }
        val dateRange = if (offer != null) {
            OfferDateUtils.formatDateRange(offer.validFrom, offer.validUntil)
        } else {
            ""
        }
        val savings = (mrpInr - effective).coerceAtLeast(0.0)
        val pct = if (mrpInr > 0.0) (((mrpInr - effective) / mrpInr) * 100.0).roundToInt().coerceAtLeast(0) else 0

        val message = when (status) {
            OfferStatus.ACTIVE -> "${offer!!.offerTitle} active ($dateRange)"
            OfferStatus.ENDED -> "Offer ended ${OfferDateUtils.formatShortDate(offer!!.validUntil)} • Regular store price"
            OfferStatus.UPCOMING -> "Upcoming ${OfferDateUtils.formatShortDate(offer!!.validFrom)} at ${formatInr(offer.offerPriceInr)}"
            OfferStatus.NONE -> if (savings > 0.0) "Everyday store discount vs MRP ${formatInr(mrpInr)}" else "Standard MRP price"
        }

        return EffectiveStorePricing(
            effectivePriceInr = effective,
            regularPriceInr = regular,
            mrpInr = mrpInr,
            isOfferActive = status == OfferStatus.ACTIVE,
            offerStatus = status,
            offerTitle = offer?.offerTitle.orEmpty(),
            offerDateRange = dateRange,
            statusMessage = message,
            savingsFromMrpInr = (savings * 100.0).roundToLong() / 100.0,
            discountPercent = pct
        )
    }

    fun priceForStore(
        storeId: String,
        todayIso: String = OfferDateUtils.todayIsoDate()
    ): Double = effectivePricingForStore(storeId, todayIso).effectivePriceInr
}

object KarnatakaCatalog {

    val groceryCategories = listOf(
        "Dairy",
        "Staples",
        "Produce",
        "Snacks",
        "Beverages",
        "Personal Care",
        "Household"
    )

    val stores: List<KarnatakaStore> = listOf(
        KarnatakaStore(
            id = "dmart",
            name = "DMart",
            shortLabel = "DMart",
            priceFactor = 0.88,
            tagline = "Everyday value & bulk staples",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Every Fri – Sun & Monthly 1st – 5th",
                windows = listOf(
                    OfferWindow(
                        title = "Mid-Month Pantry Saver",
                        summary = "Flat 12–22% off on rice, dals, atta & detergents",
                        validFrom = "2026-11-13",
                        validUntil = "2026-11-17"
                    ),
                    OfferWindow(
                        title = "DMart Maha Bachat Week",
                        summary = "Special deals on Sunflower oil, atta, coffee & snacks",
                        validFrom = "2026-11-27",
                        validUntil = "2026-12-03"
                    ),
                    OfferWindow(
                        title = "December First-Week Value Days",
                        summary = "Bulk pack offers on household cleaning & breakfast staples",
                        validFrom = "2026-12-05",
                        validUntil = "2026-12-09"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "reliance_smart",
            name = "Reliance Smart / Fresh",
            shortLabel = "Reliance Smart",
            priceFactor = 0.92,
            tagline = "Supermarket & fresh produce",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Smart Bazaar Days: Thu – Sun",
                windows = listOf(
                    OfferWindow(
                        title = "Full Paisa Vasool Weekend",
                        summary = "Up to 25% off on packaged snacks, beverages & oils",
                        validFrom = "2026-11-20",
                        validUntil = "2026-11-23"
                    ),
                    OfferWindow(
                        title = "Smart Super Saver Carnival",
                        summary = "Special Karnataka dairy, staples & detergent markdowns",
                        validFrom = "2026-11-28",
                        validUntil = "2026-12-04"
                    ),
                    OfferWindow(
                        title = "Fresh Produce & Breakfast Deals",
                        summary = "Weekend drops on fruits, veggies, oats & tea",
                        validFrom = "2026-12-06",
                        validUntil = "2026-12-09"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "more",
            name = "More Supermarket",
            shortLabel = "More",
            priceFactor = 0.95,
            tagline = "Neighbourhood daily essentials",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "More Super Value Days: Fri – Mon",
                windows = listOf(
                    OfferWindow(
                        title = "More Flash Groceries",
                        summary = "Savings on MTR mixes, biscuits & bath soaps",
                        validFrom = "2026-11-15",
                        validUntil = "2026-11-18"
                    ),
                    OfferWindow(
                        title = "Month-End Ration Deals",
                        summary = "Combo offers on Nandini ghee, atta & dishwash gels",
                        validFrom = "2026-11-27",
                        validUntil = "2026-12-02"
                    ),
                    OfferWindow(
                        title = "More Weekend Fresh Fest",
                        summary = "10–18% off on daily produce & bakery items",
                        validFrom = "2026-12-05",
                        validUntil = "2026-12-07"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "namdharis",
            name = "Namdhari's Fresh",
            shortLabel = "Namdhari's",
            priceFactor = 0.98,
            tagline = "Farm-fresh Karnataka produce & gourmet",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Farm Fresh Wed & Weekend Harvest Deals",
                windows = listOf(
                    OfferWindow(
                        title = "Organic Harvest Week",
                        summary = "15% off on organic millets, honey & cold-pressed oils",
                        validFrom = "2026-11-18",
                        validUntil = "2026-11-22"
                    ),
                    OfferWindow(
                        title = "Karnataka Farm-to-Basket Days",
                        summary = "Fresh deals on Yelakki bananas, Nati tomatoes & filter coffee",
                        validFrom = "2026-11-28",
                        validUntil = "2026-12-03"
                    ),
                    OfferWindow(
                        title = "Gourmet & Artisanal Weekend",
                        summary = "Offers on specialty breads, cheese & juices",
                        validFrom = "2026-12-06",
                        validUntil = "2026-12-08"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "nilgiris",
            name = "Nilgiris",
            shortLabel = "Nilgiris",
            priceFactor = 0.97,
            tagline = "South Indian dairy, bakery & groceries",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Nilgiris Bakery & Dairy Specials: Sat – Sun",
                windows = listOf(
                    OfferWindow(
                        title = "South Indian Tiffin & Coffee Fest",
                        summary = "12% off on filter coffee, MTR mixes & dairy",
                        validFrom = "2026-11-21",
                        validUntil = "2026-11-25"
                    ),
                    OfferWindow(
                        title = "December Bakery & Dairy Carnival",
                        summary = "Fresh deals on breads, paneer, butter & tea",
                        validFrom = "2026-12-04",
                        validUntil = "2026-12-07"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "star_bazaar",
            name = "Star Bazaar",
            shortLabel = "Star Bazaar",
            priceFactor = 0.91,
            tagline = "Tata hypermarket deals",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Star Days: 1st – 4th & Every Weekend",
                windows = listOf(
                    OfferWindow(
                        title = "Tata Sampann Pantry Fiesta",
                        summary = "Up to 20% off on pulses, spices & tea",
                        validFrom = "2026-11-14",
                        validUntil = "2026-11-18"
                    ),
                    OfferWindow(
                        title = "Star Super Saver Week",
                        summary = "Extra markdowns on Tata Sampann, Tetley & household essentials",
                        validFrom = "2026-11-28",
                        validUntil = "2026-12-04"
                    ),
                    OfferWindow(
                        title = "Star Weekend Bumper Deals",
                        summary = "Flat ₹40–₹75 off on family packs",
                        validFrom = "2026-12-06",
                        validUntil = "2026-12-08"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "spencers",
            name = "Spencer's",
            shortLabel = "Spencer's",
            priceFactor = 0.96,
            tagline = "Premium pantry & household",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Spencer's Smart Weekend: Fri – Sun",
                windows = listOf(
                    OfferWindow(
                        title = "Pantry Refresh Sale",
                        summary = "10–20% off on beverages, snacks & personal care",
                        validFrom = "2026-11-20",
                        validUntil = "2026-11-24"
                    ),
                    OfferWindow(
                        title = "Spencer's Value Fest",
                        summary = "Combo discounts on noodles, coffee & detergents",
                        validFrom = "2026-11-29",
                        validUntil = "2026-12-05"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "lulu",
            name = "Lulu Hypermarket",
            shortLabel = "Lulu",
            priceFactor = 0.90,
            tagline = "Hypermarket & fresh foods",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Lulu Weekend Price Drop: Thu – Sun",
                windows = listOf(
                    OfferWindow(
                        title = "Lulu Super Shopper Days",
                        summary = "Flat 25% off on select oils, rice & bakery",
                        validFrom = "2026-11-19",
                        validUntil = "2026-11-23"
                    ),
                    OfferWindow(
                        title = "Lulu Mega Price Drop",
                        summary = "Active hypermarket deals across staples, snacks & household",
                        validFrom = "2026-11-27",
                        validUntil = "2026-12-04"
                    ),
                    OfferWindow(
                        title = "Lulu Fresh Market Fiesta",
                        summary = "Weekend drops on produce, dairy & dry fruits",
                        validFrom = "2026-12-05",
                        validUntil = "2026-12-08"
                    )
                )
            )
        ),
        KarnatakaStore(
            id = "custom",
            name = "Other / Custom Store",
            shortLabel = "Custom Store",
            priceFactor = 0.96,
            tagline = "Local kirana or custom supermarket",
            offerSchedule = StoreOfferSchedule(
                recurringDays = "Store-specific barcode prices saved by you",
                windows = listOf(
                    OfferWindow(
                        title = "Custom Store Offer Tracking",
                        summary = "Save MRP, offer price & dates for any scanned barcode",
                        validFrom = "2026-11-01",
                        validUntil = "2026-12-31"
                    )
                )
            )
        )
    )

    val cities: List<KarnatakaCity> = listOf(
        KarnatakaCity(
            name = "Bengaluru",
            localities = listOf(
                "Indiranagar",
                "Koramangala",
                "Jayanagar",
                "Whitefield",
                "Malleshwaram",
                "HSR Layout",
                "Rajajinagar",
                "Yelahanka"
            )
        ),
        KarnatakaCity(
            name = "Mysuru",
            localities = listOf("Vijayanagar", "Kuvempunagar", "Saraswathipuram", "Gokulam")
        ),
        KarnatakaCity(
            name = "Mangaluru",
            localities = listOf("Bejai", "Kadri", "Hampankatta", "Derebail")
        ),
        KarnatakaCity(
            name = "Hubballi-Dharwad",
            localities = listOf("Vidyanagar", "Gokul Road", "Keshwapur", "Saptapur")
        ),
        KarnatakaCity(
            name = "Belagavi",
            localities = listOf("Tilakwadi", "Shahapur", "Camp", "Hanuman Nagar")
        ),
        KarnatakaCity(
            name = "Mandya",
            localities = listOf("V.V. Nagar", "Ashok Nagar", "Subhash Nagar")
        )
    )

    val products: List<CatalogProduct> = listOf(
        // Dairy
        CatalogProduct(
            barcode = "8901436000123",
            name = "Nandini GoodLife Toned Milk",
            packSize = "500 ml",
            category = "Dairy",
            mrpInr = 30.0,
            storePricesInr = mapOf("dmart" to 28.0, "reliance_smart" to 29.0, "more" to 29.0, "nilgiris" to 30.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Maha Bachat Dairy", 26.0, "2026-11-27", "2026-12-03"),
                ProductStoreOffer("nilgiris", "South Indian Tiffin Fest", 27.0, "2026-11-21", "2026-11-25")
            )
        ),
        CatalogProduct(
            barcode = "8901436000451",
            name = "Nandini Fresh Curd",
            packSize = "500 g",
            category = "Dairy",
            mrpInr = 32.0,
            storePricesInr = mapOf("dmart" to 30.0, "more" to 31.0, "namdharis" to 32.0)
        ),
        CatalogProduct(
            barcode = "8901436000895",
            name = "Nandini Pure Cow Ghee",
            packSize = "500 ml",
            category = "Dairy",
            mrpInr = 345.0,
            storePricesInr = mapOf("dmart" to 325.0, "reliance_smart" to 332.0, "more" to 338.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Maha Bachat Offer", 309.0, "2026-11-27", "2026-12-03"),
                ProductStoreOffer("more", "Month-End Ration Deal", 319.0, "2026-11-27", "2026-12-02")
            )
        ),
        CatalogProduct(
            barcode = "8901262010016",
            name = "Amul Pasteurised Butter",
            packSize = "100 g",
            category = "Dairy",
            mrpInr = 60.0,
            storePricesInr = mapOf("dmart" to 55.0, "reliance_smart" to 57.0, "more" to 58.0, "lulu" to 55.0),
            offers = listOf(
                ProductStoreOffer("lulu", "Lulu Mega Price Drop", 52.0, "2026-11-27", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8901262150118",
            name = "Amul Taaza Toned Milk",
            packSize = "1 L",
            category = "Dairy",
            mrpInr = 74.0,
            storePricesInr = mapOf("dmart" to 68.0, "reliance_smart" to 70.0, "more" to 71.0)
        ),
        CatalogProduct(
            barcode = "8901436001120",
            name = "Nandini Malai Paneer",
            packSize = "200 g",
            category = "Dairy",
            mrpInr = 95.0,
            storePricesInr = mapOf("dmart" to 88.0, "reliance_smart" to 90.0, "nilgiris" to 94.0),
            offers = listOf(
                ProductStoreOffer("nilgiris", "December Dairy Carnival", 86.0, "2026-12-04", "2026-12-07")
            )
        ),
        CatalogProduct(
            barcode = "8901063145108",
            name = "Britannia Whole Wheat Bread",
            packSize = "400 g",
            category = "Dairy",
            mrpInr = 55.0,
            storePricesInr = mapOf("dmart" to 52.0, "namdharis" to 55.0, "nilgiris" to 55.0)
        ),

        // Staples & Oils
        CatalogProduct(
            barcode = "8901042901015",
            name = "MTR Rava Idli Mix",
            packSize = "500 g",
            category = "Staples",
            mrpInr = 125.0,
            storePricesInr = mapOf("dmart" to 109.0, "reliance_smart" to 115.0, "more" to 118.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Maha Bachat Breakfast", 99.0, "2026-11-27", "2026-12-03"),
                ProductStoreOffer("reliance_smart", "Smart Carnival", 104.0, "2026-11-28", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8901042902128",
            name = "MTR Sambar Powder",
            packSize = "200 g",
            category = "Staples",
            mrpInr = 115.0,
            storePricesInr = mapOf("dmart" to 99.0, "reliance_smart" to 106.0, "more" to 110.0)
        ),
        CatalogProduct(
            barcode = "8901042903330",
            name = "MTR Bisibele Bhath Powder",
            packSize = "100 g",
            category = "Staples",
            mrpInr = 68.0,
            storePricesInr = mapOf("dmart" to 59.0, "reliance_smart" to 62.0)
        ),
        CatalogProduct(
            barcode = "8904043901012",
            name = "Tata Sampann Unpolished Toor Dal",
            packSize = "1 kg",
            category = "Staples",
            mrpInr = 215.0,
            storePricesInr = mapOf("dmart" to 184.0, "reliance_smart" to 192.0, "star_bazaar" to 189.0),
            offers = listOf(
                ProductStoreOffer("star_bazaar", "Star Super Saver Week", 169.0, "2026-11-28", "2026-12-04"),
                ProductStoreOffer("dmart", "Staples Value Drop", 174.0, "2026-11-27", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "8901725121105",
            name = "Aashirvaad Whole Wheat Atta",
            packSize = "5 kg",
            category = "Staples",
            mrpInr = 310.0,
            storePricesInr = mapOf("dmart" to 259.0, "reliance_smart" to 269.0, "more" to 279.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Maha Bachat 5kg Pack", 242.0, "2026-11-27", "2026-12-03"),
                ProductStoreOffer("more", "Month-End Ration Deal", 254.0, "2026-11-27", "2026-12-02")
            )
        ),
        CatalogProduct(
            barcode = "8901537010018",
            name = "India Gate Classic Basmati Rice",
            packSize = "1 kg",
            category = "Staples",
            mrpInr = 220.0,
            storePricesInr = mapOf("dmart" to 179.0, "reliance_smart" to 189.0, "lulu" to 182.0),
            offers = listOf(
                ProductStoreOffer("lulu", "Lulu Mega Price Drop", 165.0, "2026-11-27", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8901317500120",
            name = "Fortune Sunlite Refined Sunflower Oil",
            packSize = "1 L",
            category = "Staples",
            mrpInr = 165.0,
            storePricesInr = mapOf("dmart" to 139.0, "reliance_smart" to 144.0, "more" to 149.0),
            offers = listOf(
                ProductStoreOffer("reliance_smart", "Smart Carnival Oil Offer", 132.0, "2026-11-28", "2026-12-04"),
                ProductStoreOffer("dmart", "Maha Bachat Oil Deal", 129.0, "2026-11-27", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "8901719101021",
            name = "Tata Salt Vacuum Evaporated Iodised",
            packSize = "1 kg",
            category = "Staples",
            mrpInr = 28.0,
            storePricesInr = mapOf("dmart" to 24.0, "reliance_smart" to 25.0, "star_bazaar" to 24.0, "more" to 26.0)
        ),
        CatalogProduct(
            barcode = "8901888001125",
            name = "Dabur Pure Honey",
            packSize = "500 g",
            category = "Staples",
            mrpInr = 225.0,
            storePricesInr = mapOf("dmart" to 189.0, "reliance_smart" to 198.0),
            offers = listOf(
                ProductStoreOffer("namdharis", "Organic Harvest Week", 195.0, "2026-11-18", "2026-11-22")
            )
        ),
        CatalogProduct(
            barcode = "8901491101837",
            name = "Freedom Refined Sunflower Oil",
            packSize = "1 L",
            category = "Staples",
            mrpInr = 160.0,
            storePricesInr = mapOf("dmart" to 134.0, "reliance_smart" to 139.0, "star_bazaar" to 138.0)
        ),
        CatalogProduct(
            barcode = "8901499008114",
            name = "Quaker Rolled Oats",
            packSize = "1 kg",
            category = "Staples",
            mrpInr = 215.0,
            storePricesInr = mapOf("dmart" to 175.0, "reliance_smart" to 185.0, "spencers" to 192.0),
            offers = listOf(
                ProductStoreOffer("reliance_smart", "Breakfast Deals", 165.0, "2026-12-06", "2026-12-09")
            )
        ),

        // Beverages
        CatalogProduct(
            barcode = "8901030705113",
            name = "Bru Instant Coffee",
            packSize = "100 g",
            category = "Beverages",
            mrpInr = 210.0,
            storePricesInr = mapOf("dmart" to 182.0, "reliance_smart" to 189.0, "nilgiris" to 199.0),
            offers = listOf(
                ProductStoreOffer("spencers", "Spencer's Value Fest", 174.0, "2026-11-29", "2026-12-05")
            )
        ),
        CatalogProduct(
            barcode = "8906009560114",
            name = "Cothas Speciality Filter Coffee",
            packSize = "500 g",
            category = "Beverages",
            mrpInr = 285.0,
            storePricesInr = mapOf("dmart" to 255.0, "namdharis" to 275.0, "nilgiris" to 270.0),
            offers = listOf(
                ProductStoreOffer("namdharis", "Karnataka Farm-to-Basket", 249.0, "2026-11-28", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "8901030598111",
            name = "Brooke Bond Red Label Tea",
            packSize = "500 g",
            category = "Beverages",
            mrpInr = 275.0,
            storePricesInr = mapOf("dmart" to 238.0, "reliance_smart" to 246.0, "more" to 255.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Maha Bachat Tea Deal", 224.0, "2026-11-27", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "8901052002016",
            name = "Tata Tea Gold",
            packSize = "500 g",
            category = "Beverages",
            mrpInr = 320.0,
            storePricesInr = mapOf("star_bazaar" to 272.0, "dmart" to 269.0, "reliance_smart" to 285.0),
            offers = listOf(
                ProductStoreOffer("star_bazaar", "Star Super Saver Week", 252.0, "2026-11-28", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8906010501235",
            name = "Paper Boat Aamras Mango Drink",
            packSize = "250 ml",
            category = "Beverages",
            mrpInr = 35.0,
            storePricesInr = mapOf("dmart" to 30.0, "namdharis" to 35.0)
        ),
        CatalogProduct(
            barcode = "8901764012273",
            name = "Coca-Cola Original Taste",
            packSize = "750 ml",
            category = "Beverages",
            mrpInr = 45.0,
            storePricesInr = mapOf("dmart" to 40.0, "reliance_smart" to 42.0, "more" to 43.0)
        ),

        // Snacks
        CatalogProduct(
            barcode = "8901063092105",
            name = "Britannia Good Day Cashew Cookies",
            packSize = "200 g",
            category = "Snacks",
            mrpInr = 45.0,
            storePricesInr = mapOf("dmart" to 38.0, "reliance_smart" to 40.0, "more" to 42.0)
        ),
        CatalogProduct(
            barcode = "8901725113018",
            name = "Sunfeast Dark Fantasy Choco Fills",
            packSize = "300 g",
            category = "Snacks",
            mrpInr = 170.0,
            storePricesInr = mapOf("dmart" to 129.0, "reliance_smart" to 139.0),
            offers = listOf(
                ProductStoreOffer("reliance_smart", "Smart Super Saver", 119.0, "2026-11-28", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8901058851434",
            name = "Maggi 2-Minute Masala Noodles",
            packSize = "560 g (8-pack)",
            category = "Snacks",
            mrpInr = 112.0,
            storePricesInr = mapOf("dmart" to 99.0, "reliance_smart" to 104.0, "more" to 106.0),
            offers = listOf(
                ProductStoreOffer("spencers", "Spencer's Value Fest", 96.0, "2026-11-29", "2026-12-05")
            )
        ),
        CatalogProduct(
            barcode = "8901719110016",
            name = "Parle-G Original Gluco Biscuits",
            packSize = "800 g",
            category = "Snacks",
            mrpInr = 90.0,
            storePricesInr = mapOf("dmart" to 78.0, "reliance_smart" to 82.0)
        ),
        CatalogProduct(
            barcode = "8901491101813",
            name = "Lay's India's Magic Masala Chips",
            packSize = "90 g",
            category = "Snacks",
            mrpInr = 50.0,
            storePricesInr = mapOf("dmart" to 42.0, "reliance_smart" to 45.0, "more" to 48.0),
            offers = listOf(
                ProductStoreOffer("lulu", "Lulu Mega Price Drop", 38.0, "2026-11-27", "2026-12-04")
            )
        ),
        CatalogProduct(
            barcode = "8904063200075",
            name = "Haldiram's Aloo Bhujia",
            packSize = "400 g",
            category = "Snacks",
            mrpInr = 110.0,
            storePricesInr = mapOf("dmart" to 94.0, "reliance_smart" to 99.0, "lulu" to 95.0)
        ),
        CatalogProduct(
            barcode = "8901233015013",
            name = "Cadbury Dairy Milk Silk",
            packSize = "150 g",
            category = "Snacks",
            mrpInr = 190.0,
            storePricesInr = mapOf("dmart" to 169.0, "reliance_smart" to 175.0, "spencers" to 180.0)
        ),

        // Personal Care
        CatalogProduct(
            barcode = "8901207015012",
            name = "Mysore Sandal Gold Soap",
            packSize = "125 g (Pack of 3)",
            category = "Personal Care",
            mrpInr = 255.0,
            storePricesInr = mapOf("dmart" to 224.0, "reliance_smart" to 232.0, "more" to 239.0),
            offers = listOf(
                ProductStoreOffer("dmart", "Karnataka Heritage Offer", 209.0, "2026-11-27", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "8901314010025",
            name = "Colgate Strong Teeth Toothpaste",
            packSize = "500 g",
            category = "Personal Care",
            mrpInr = 260.0,
            storePricesInr = mapOf("dmart" to 215.0, "reliance_smart" to 229.0, "more" to 238.0)
        ),
        CatalogProduct(
            barcode = "8901396385103",
            name = "Dettol Original Antiseptic Liquid",
            packSize = "550 ml",
            category = "Personal Care",
            mrpInr = 235.0,
            storePricesInr = mapOf("dmart" to 205.0, "reliance_smart" to 214.0, "star_bazaar" to 210.0)
        ),
        CatalogProduct(
            barcode = "8901030835124",
            name = "Dove Cream Beauty Bathing Bar",
            packSize = "125 g (Pack of 4)",
            category = "Personal Care",
            mrpInr = 320.0,
            storePricesInr = mapOf("dmart" to 269.0, "reliance_smart" to 279.0, "spencers" to 295.0)
        ),

        // Household
        CatalogProduct(
            barcode = "8901030861222",
            name = "Surf Excel Easy Wash Detergent",
            packSize = "1.5 kg",
            category = "Household",
            mrpInr = 230.0,
            storePricesInr = mapOf("dmart" to 189.0, "reliance_smart" to 199.0),
            offers = listOf(
                ProductStoreOffer("reliance_smart", "Smart Carnival Wash Deal", 179.0, "2026-11-28", "2026-12-04"),
                ProductStoreOffer("spencers", "Spencer's Value Fest", 184.0, "2026-11-29", "2026-12-05")
            )
        ),
        CatalogProduct(
            barcode = "8901030715228",
            name = "Vim Dishwash Gel Lemon",
            packSize = "750 ml",
            category = "Household",
            mrpInr = 175.0,
            storePricesInr = mapOf("dmart" to 145.0, "reliance_smart" to 155.0),
            offers = listOf(
                ProductStoreOffer("more", "Month-End Ration Deal", 139.0, "2026-11-27", "2026-12-02")
            )
        ),
        CatalogProduct(
            barcode = "8901396115205",
            name = "Lizol Disinfectant Surface Cleaner Citrus",
            packSize = "1 L",
            category = "Household",
            mrpInr = 219.0,
            storePricesInr = mapOf("dmart" to 184.0, "reliance_smart" to 192.0, "star_bazaar" to 189.0)
        ),
        CatalogProduct(
            barcode = "8901396150114",
            name = "Harpic Power Plus Toilet Cleaner",
            packSize = "1 L",
            category = "Household",
            mrpInr = 215.0,
            storePricesInr = mapOf("dmart" to 179.0, "reliance_smart" to 188.0, "lulu" to 180.0)
        ),

        // Loose produce / common Karnataka items with quick-tap codes
        CatalogProduct(
            barcode = "PRODUCE_TOMATO",
            name = "Nati Tomatoes (Fresh)",
            packSize = "1 kg",
            category = "Produce",
            mrpInr = 48.0,
            storePricesInr = mapOf("dmart" to 38.0, "namdharis" to 46.0, "reliance_smart" to 40.0),
            offers = listOf(
                ProductStoreOffer("namdharis", "Farm-to-Basket Produce", 39.0, "2026-11-28", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "PRODUCE_ONION",
            name = "Red Onions",
            packSize = "1 kg",
            category = "Produce",
            mrpInr = 54.0,
            storePricesInr = mapOf("dmart" to 44.0, "namdharis" to 52.0, "reliance_smart" to 46.0)
        ),
        CatalogProduct(
            barcode = "PRODUCE_YELAKKI",
            name = "Yelakki Bananas",
            packSize = "1 kg",
            category = "Produce",
            mrpInr = 85.0,
            storePricesInr = mapOf("dmart" to 72.0, "namdharis" to 84.0, "more" to 78.0),
            offers = listOf(
                ProductStoreOffer("namdharis", "Farm-to-Basket Produce", 69.0, "2026-11-28", "2026-12-03")
            )
        ),
        CatalogProduct(
            barcode = "PRODUCE_CORIANDER",
            name = "Fresh Coriander & Curry Leaves",
            packSize = "1 bunch",
            category = "Produce",
            mrpInr = 20.0,
            storePricesInr = mapOf("dmart" to 15.0, "namdharis" to 20.0, "reliance_smart" to 18.0)
        )
    )

    fun findStore(storeId: String): KarnatakaStore? = stores.firstOrNull { it.id == storeId }

    fun findCity(cityName: String): KarnatakaCity? = cities.firstOrNull { it.name == cityName }

    fun findByBarcode(barcode: String): CatalogProduct? =
        products.firstOrNull { it.barcode.equals(barcode.trim(), ignoreCase = true) }

    fun offerProductsForStore(storeId: String): List<CatalogProduct> =
        products.filter { it.matchingOfferForStore(storeId) != null }

    fun search(query: String): List<CatalogProduct> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return products
        return products.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.category.lowercase(Locale.ROOT).contains(q) ||
                it.barcode.lowercase(Locale.ROOT).contains(q)
        }
    }
}

private val inrFormatter: NumberFormat by lazy {
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }
}

fun formatInr(amount: Double): String {
    val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
    return inrFormatter.format(safe)
}
