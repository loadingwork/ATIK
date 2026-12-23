package com.kelompok7.atik.eo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EoLocationPickerTest {

    @Test
    fun parseGmapsLink_validExplicitCoordinates() {
        val link = "https://www.google.com/maps?q=-6.200000,106.816666"
        val parsed = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(link)
        assertNotNull(parsed)
        assertEquals(-6.200000, parsed!!.latitude, 0.0001)
        assertEquals(106.816666, parsed.longitude, 0.0001)
    }

    @Test
    fun parseGmapsLink_rejectSpoofedHost() {
        val fakeLink = "https://google.com.attacker.com/maps?q=-6.200000,106.816666"
        val parsed = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(fakeLink)
        assertNull(parsed)
    }

    @Test
    fun parseGmapsLink_distinguishAmbiguousCameraCenter() {
        val cameraCenterOnly = "https://www.google.com/maps/@-6.200000,106.816666,17z"
        val parsedExplicit = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(cameraCenterOnly)
        assertNull("Camera viewport @lat,lon must not be treated as explicit place coordinate", parsedExplicit)

        val isAmbiguous = EoGmapsUrlValidator.isAmbiguousCameraCenter(cameraCenterOnly)
        assertTrue(isAmbiguous)
    }

    @Test
    fun parseGmapsLink_outOfRangeCoordinatesRejected() {
        val outOfRange = "https://www.google.com/maps?q=-195.0,200.0"
        val parsed = EoGmapsUrlValidator.parseExplicitPlaceCoordinates(outOfRange)
        assertNull(parsed)
    }

    @Test
    fun hostValidation_allowedGoogleHostsOnly() {
        assertTrue(EoGmapsUrlValidator.isAllowedHost("maps.google.com"))
        assertTrue(EoGmapsUrlValidator.isAllowedHost("www.google.com"))
        assertTrue(EoGmapsUrlValidator.isAllowedHost("maps.app.goo.gl"))
        assertTrue(EoGmapsUrlValidator.isAllowedHost("goo.gl"))

        assertFalse(EoGmapsUrlValidator.isAllowedHost("google.com.attacker.com"))
        assertFalse(EoGmapsUrlValidator.isAllowedHost("fake-maps.com"))
    }
}
