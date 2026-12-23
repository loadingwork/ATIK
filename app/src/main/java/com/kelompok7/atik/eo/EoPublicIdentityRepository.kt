package com.kelompok7.atik.eo

import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import org.json.JSONArray
import java.util.UUID

/** Read-only UI projection; unlike EoRegistrationRepository.load(), never creates rows. */
data class EoPublicIdentity(
    val publicName: String?,
    val reviewStatus: String?
)

sealed interface EoLoadResult {
    object NotFound : EoLoadResult
    data class Success(val identity: EoPublicIdentity) : EoLoadResult
    data class Error(val message: String) : EoLoadResult
}

class EoPublicIdentityRepository {
    /** Must be called from a background thread. Server RLS remains authoritative. */
    fun loadResult(): EoLoadResult {
        return try {
            val session = AuthSessionStore.requireValidSession()
            val ownerId = UUID.fromString(session.userId).toString()
            val response = SupabaseHttp.get(
                path = "/rest/v1/eo_organizations" +
                    "?owner_id=eq.$ownerId&select=public_name,review_status&limit=1",
                accessToken = session.accessToken
            )
            if (!response.isSuccessful) {
                return EoLoadResult.Error("Gagal memuat data organisasi (HTTP ${response.statusCode}).")
            }
            val rows = JSONArray(response.body)
            if (rows.length() == 0) return EoLoadResult.NotFound
            val row = rows.getJSONObject(0)

            val rawName = if (row.isNull("public_name")) null else row.optString("public_name")
            val rawStatus = if (row.isNull("review_status")) null else row.optString("review_status")

            EoLoadResult.Success(
                EoPublicIdentity(
                    publicName = rawName,
                    reviewStatus = rawStatus?.trim()?.lowercase()
                )
            )
        } catch (e: Exception) {
            EoLoadResult.Error(e.message ?: "Data organisasi belum dapat dimuat.")
        }
    }

    @Deprecated("Use loadResult() to distinguish NotFound from Error")
    fun load(): EoPublicIdentity? {
        return when (val res = loadResult()) {
            is EoLoadResult.Success -> res.identity
            else -> null
        }
    }
}

sealed interface EoNameState {
    object InvalidEmpty : EoNameState
    data class Valid(val displayName: String, val initials: String) : EoNameState
}

/** Pure decisions, directly unit-testable without an Android device. */
object EoPresentation {

    fun isValidName(name: String?): Boolean {
        if (name == null) return false
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.equals("null", ignoreCase = true)) return false
        if (trimmed.equals("undefined", ignoreCase = true)) return false
        return true
    }

    fun parseName(rawName: String?): EoNameState {
        if (!isValidName(rawName)) {
            return EoNameState.InvalidEmpty
        }
        val words = rawName!!.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            return EoNameState.InvalidEmpty
        }
        val displayName = words.joinToString(" ")
        val initials = words.take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifEmpty { "EO" }
        return EoNameState.Valid(displayName, initials)
    }

    fun isVerified(status: String?): Boolean =
        status?.trim()?.lowercase() == "approved"

    fun verificationLabel(status: String?): String = when (status?.trim()?.lowercase()) {
        "approved" -> "Terverifikasi"
        "pending" -> "Menunggu peninjauan"
        "rejected" -> "Perlu perbaikan pengajuan"
        else -> "Status verifikasi belum tersedia"
    }
}
