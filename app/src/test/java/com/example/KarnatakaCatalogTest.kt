package com.example

import com.example.data.model.InStoreBarcodeDecoder
import com.example.data.model.KarnatakaCatalog
import com.example.data.model.OfferDateUtils
import com.example.data.model.OfferStatus
import com.example.data.model.formatInr
import com.example.data.repository.AisleSpendRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KarnatakaCatalogTest {

    @Test
    fun catalog_returnsStoreSpecificKarnatakaPricing() {
        val milk = KarnatakaCatalog.findByBarcode("8901436000123")
        assertNotNull(milk)
        assertEquals(28.0, milk!!.regularPriceForStore("dmart"), 0.01)
        assertEquals(30.0, milk.regularPriceForStore("nilgiris"), 0.01)
    }

    @Test
    fun catalog_appliesActiveOfferAndRevertsWhenEnded() {
        val milk = KarnatakaCatalog.findByBarcode("8901436000123")!!
        val activePricing = milk.effectivePricingForStore("dmart", todayIso = "2026-11-30")
        assertTrue(activePricing.isOfferActive)
        assertEquals(OfferStatus.ACTIVE, activePricing.offerStatus)
        assertEquals(26.0, activePricing.effectivePriceInr, 0.01)

        val endedPricing = milk.effectivePricingForStore("dmart", todayIso = "2026-12-10")
        assertFalse(endedPricing.isOfferActive)
        assertEquals(OfferStatus.ENDED, endedPricing.offerStatus)
        assertEquals(28.0, endedPricing.effectivePriceInr, 0.01)

        val upcomingPricing = milk.effectivePricingForStore("dmart", todayIso = "2026-11-20")
        assertFalse(upcomingPricing.isOfferActive)
        assertEquals(OfferStatus.UPCOMING, upcomingPricing.offerStatus)
        assertEquals(28.0, upcomingPricing.effectivePriceInr, 0.01)
    }

    @Test
    fun storeOfferSchedule_exposesPastActiveAndUpcomingDates() {
        val dmart = KarnatakaCatalog.findStore("dmart")!!
        val active = dmart.offerSchedule.activeWindow("2026-11-30")
        val past = dmart.offerSchedule.latestPastWindow("2026-11-30")
        val upcoming = dmart.offerSchedule.nextUpcomingWindow("2026-11-30")

        assertNotNull(active)
        assertNotNull(past)
        assertNotNull(upcoming)
        assertEquals("2026-11-27", active!!.validFrom)
        assertEquals("2026-11-17", past!!.validUntil)
        assertEquals("2026-12-05", upcoming!!.validFrom)
    }

    @Test
    fun inStoreBarcodeDecoder_parsesPriceAndWeightEmbeddedBarcodes() {
        val priced = InStoreBarcodeDecoder.parseVariableMeasureBarcode("2100145045500")
        assertNotNull(priced)
        assertEquals("00145", priced!!.pluCode)
        assertEquals(45.50, priced.embeddedPriceInr!!, 0.01)

        val weighed = InStoreBarcodeDecoder.parseVariableMeasureBarcode("2000312012500")
        assertNotNull(weighed)
        assertEquals("00312", weighed!!.pluCode)
        assertEquals("1.25 kg", weighed.embeddedWeightLabel)
    }

    @Test
    fun catalog_searchMatchesProductAndCategory() {
        val mtrResults = KarnatakaCatalog.search("MTR")
        assertTrue(mtrResults.any { it.name.contains("Rava Idli") })

        val dairyResults = KarnatakaCatalog.search("Dairy")
        assertTrue(dairyResults.isNotEmpty())
    }

    @Test
    fun formatInr_formatsIndianRupeesCleanly() {
        val formatted = formatInr(1250.5)
        assertTrue(formatted.contains("₹"))
        assertTrue(formatted.contains("1,250.5"))
    }

    @Test
    fun sanitizeDocumentId_stripsInvalidFirestoreIdCharacters() {
        val sanitized = AisleSpendRepository.sanitizeDocumentId("dmart_890/123:abc*99")
        assertTrue(sanitized.matches(Regex("^[a-zA-Z0-9_\\-]+$")))
        assertEquals("dmart_890_123_abc_99", sanitized)
    }

    @Test
    fun scannerPipeline_sampleBarcodesResolveExpectedOffersPricesAndHints() {
        // 1. Nandini Milk (Active Offer at DMart)
        val milk = KarnatakaCatalog.findByBarcode("8901436000123")!!
        val milkOffer = milk.effectivePricingForStore("dmart", todayIso = "2026-11-30")
        assertTrue(milkOffer.isOfferActive)
        assertEquals(26.0, milkOffer.effectivePriceInr, 0.01)

        // 2. Aashirvaad Atta 5kg (Store-specific offers & MRP comparison)
        val atta = KarnatakaCatalog.findByBarcode("8901725121105")!!
        val attaDmart = atta.effectivePricingForStore("dmart", todayIso = "2026-11-30")
        assertTrue(attaDmart.isOfferActive)
        assertEquals(242.0, attaDmart.effectivePriceInr, 0.01)
        assertEquals(259.0, attaDmart.regularPriceInr, 0.01)
        assertEquals(310.0, attaDmart.mrpInr!!, 0.01)

        val attaMore = atta.effectivePricingForStore("more", todayIso = "2026-11-30")
        assertTrue(attaMore.isOfferActive)
        assertEquals(254.0, attaMore.effectivePriceInr, 0.01)

        // 3. Variable-price store label (₹45.50)
        val label = InStoreBarcodeDecoder.parseVariableMeasureBarcode("2100145045500")
        assertNotNull(label)
        assertEquals(45.50, label!!.embeddedPriceInr!!, 0.01)

        // 4. Good Day Cookies (Regular store price without active offer)
        val cookies = KarnatakaCatalog.findByBarcode("8901063092105")!!
        val cookiesDmart = cookies.effectivePricingForStore("dmart", todayIso = "2026-11-30")
        assertFalse(cookiesDmart.isOfferActive)
        assertEquals(38.0, cookiesDmart.effectivePriceInr, 0.01)
        assertEquals(45.0, cookiesDmart.mrpInr!!, 0.01)

        // 5. Global EAN barcode fallback classification
        assertEquals("Standard EAN retail barcode", InStoreBarcodeDecoder.gs1RegionHint("5449000000996"))
        assertEquals("India (GS1 890 retail barcode)", InStoreBarcodeDecoder.gs1RegionHint("8909999999999"))
    }
}

