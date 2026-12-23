package com.kelompok7.atik.checkout

import com.kelompok7.atik.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PublishReadinessTest {

    @Test
    fun supabaseBuildConfig_isConfigured() {
        assertTrue(
            "ATIK_SUPABASE_URL harus diisi di local.properties",
            BuildConfig.ATIK_SUPABASE_URL.startsWith("https://")
        )
        assertTrue(
            "ATIK_SUPABASE_PUBLISHABLE_KEY harus diisi di local.properties",
            BuildConfig.ATIK_SUPABASE_PUBLISHABLE_KEY.isNotBlank()
        )
    }

    @Test
    fun midtransCheckoutResult_storesRequiredFields() {
        val result = MidtransCheckoutResult(
            orderId = "ord-123",
            orderCode = "ATIK-001",
            snapToken = "snap-tok",
            redirectUrl = "https://app.midtrans.com/snap/v2/vtweb/snap-tok"
        )
        assertEquals("ord-123", result.orderId)
        assertTrue(result.redirectUrl.startsWith("https://"))
    }
}
