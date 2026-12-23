package com.kelompok7.atik.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/**
 * Judul, deskripsi, dan ilustrasi untuk satu slide.
 */
data class OnboardingPage(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:DrawableRes val illustrationRes: Int
)