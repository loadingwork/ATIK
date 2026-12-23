package com.kelompok7.atik.eo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EoPresentationTest {

    @Test
    fun isValidName_validNames() {
        assertTrue(EoPresentation.isValidName("ATIK Event"))
        assertTrue(EoPresentation.isValidName("  Kampus   EO  "))
        assertTrue(EoPresentation.isValidName("Festival"))
    }

    @Test
    fun isValidName_invalidNames() {
        assertFalse(EoPresentation.isValidName(null))
        assertFalse(EoPresentation.isValidName(""))
        assertFalse(EoPresentation.isValidName("   "))
        assertFalse(EoPresentation.isValidName("null"))
        assertFalse(EoPresentation.isValidName("NULL"))
        assertFalse(EoPresentation.isValidName("Null"))
        assertFalse(EoPresentation.isValidName("undefined"))
        assertFalse(EoPresentation.isValidName("UNDEFINED"))
        assertFalse(EoPresentation.isValidName("Undefined"))
    }

    @Test
    fun parseName_validTwoWords() {
        val parsed = EoPresentation.parseName("ATIK Event")
        assertTrue(parsed is EoNameState.Valid)
        val valid = parsed as EoNameState.Valid
        assertEquals("ATIK Event", valid.displayName)
        assertEquals("AE", valid.initials)
    }

    @Test
    fun parseName_validMultipleSpaces() {
        val parsed = EoPresentation.parseName("  Kampus   EO  ")
        assertTrue(parsed is EoNameState.Valid)
        val valid = parsed as EoNameState.Valid
        assertEquals("Kampus EO", valid.displayName)
        assertEquals("KE", valid.initials)
    }

    @Test
    fun parseName_validSingleWord() {
        val parsed = EoPresentation.parseName("Festival")
        assertTrue(parsed is EoNameState.Valid)
        val valid = parsed as EoNameState.Valid
        assertEquals("Festival", valid.displayName)
        assertEquals("F", valid.initials)
    }

    @Test
    fun parseName_invalidNamesReturnInvalidEmpty() {
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName(null))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName(""))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName("   "))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName("null"))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName("NULL"))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName("undefined"))
        assertEquals(EoNameState.InvalidEmpty, EoPresentation.parseName("UNDEFINED"))
    }

    @Test
    fun approvedMeansVerified() {
        assertTrue(EoPresentation.isVerified("approved"))
        assertTrue(EoPresentation.isVerified(" APPROVED "))
    }

    @Test
    fun nonApprovedStatesNotVerified() {
        assertFalse(EoPresentation.isVerified(null))
        assertFalse(EoPresentation.isVerified("pending"))
        assertFalse(EoPresentation.isVerified("rejected"))
        assertFalse(EoPresentation.isVerified("unknown"))
        assertFalse(EoPresentation.isVerified("Semarang"))
    }

    @Test
    fun labelsReflectRealReviewStates() {
        assertEquals("Terverifikasi", EoPresentation.verificationLabel("approved"))
        assertEquals("Menunggu peninjauan", EoPresentation.verificationLabel("pending"))
        assertEquals("Perlu perbaikan pengajuan", EoPresentation.verificationLabel("rejected"))
        assertEquals("Status verifikasi belum tersedia", EoPresentation.verificationLabel(null))
        assertEquals("Status verifikasi belum tersedia", EoPresentation.verificationLabel("unknown"))
    }
}
