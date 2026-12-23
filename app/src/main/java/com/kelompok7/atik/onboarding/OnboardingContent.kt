package com.kelompok7.atik.onboarding

import com.kelompok7.atik.R

/**
 * Isi dan urutan slide pengenalan ATIK.
 */
object OnboardingContent {

    val pages: List<OnboardingPage> = listOf(
        OnboardingPage(
            titleRes = R.string.onboarding_title_discover,
            descriptionRes = R.string.onboarding_body_discover,
            illustrationRes = R.drawable.onboarding_discover
        ),
        OnboardingPage(
            titleRes = R.string.onboarding_title_booking,
            descriptionRes = R.string.onboarding_body_booking,
            illustrationRes = R.drawable.onboarding_booking
        ),
        OnboardingPage(
            titleRes = R.string.onboarding_title_ticket,
            descriptionRes = R.string.onboarding_body_ticket,
            illustrationRes = R.drawable.onboarding_scan
        )
    )
}