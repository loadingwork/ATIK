package com.kelompok7.atik.data.remote

import com.kelompok7.atik.BuildConfig

/** Publishable credentials supplied locally at build time. Never bundle service_role. */
object SupabaseConfig {
    val PROJECT_URL: String = BuildConfig.ATIK_SUPABASE_URL
        .trim()
        .removePrefix("\"").removeSuffix("\"")
        .replace("\\", "")
        .trim()
        .let { url ->
            var clean = url.trimEnd('/')
            if (clean.endsWith("/rest/v1")) {
                clean = clean.substringBefore("/rest/v1").trimEnd('/')
            }
            clean
        }

    val PUBLISHABLE_KEY: String = BuildConfig.ATIK_SUPABASE_PUBLISHABLE_KEY
        .trim()
        .removePrefix("\"").removeSuffix("\"")
        .trim()

    val supabaseUrl: String get() = PROJECT_URL
}
