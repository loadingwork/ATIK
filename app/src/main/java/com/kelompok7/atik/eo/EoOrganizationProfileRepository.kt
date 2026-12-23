package com.kelompok7.atik.eo

import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.data.remote.SupabaseResponse
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class EoOrganizationProfileRepository {

    private fun rows(
        table: String,
        query: String
    ): JSONArray {
        val session = AuthSessionStore.requireValidSession()

        val response: SupabaseResponse = SupabaseHttp.get(
            path = "/rest/v1/$table?$query",
            accessToken = session.accessToken
        )

        check(response.isSuccessful) {
            when (response.statusCode) {
                401 -> "Sesi berakhir. Silakan masuk kembali."
                403 -> "Anda tidak dapat mengakses profil organisasi ini."
                else -> "Profil organisasi belum dapat dimuat."
            }
        }

        return JSONArray(response.body)
    }

    fun loadExisting(): JSONObject? {
        val owner = UUID.fromString(
            AuthSessionStore.requireValidSession().userId
        ).toString()

        val organizations = rows(
            "eo_organizations",
            "owner_id=eq.$owner" +
                "&select=id,owner_id,entity_type,public_name," +
                "legal_name,description,support_email," +
                "support_phone,responsible_name," +
                "responsible_position,review_status" +
                "&limit=2"
        )

        if (organizations.length() == 0) return null

        check(organizations.length() == 1) {
            "Profil organisasi belum dapat dipastikan."
        }

        val organization = organizations.getJSONObject(0)

        check(
            UUID.fromString(
                organization.getString("owner_id")
            ).toString() == owner
        ) {
            "Profil organisasi tidak sesuai dengan akun."
        }

        val organizationId = UUID.fromString(
            organization.getString("id")
        ).toString()

        val addresses = rows(
            "eo_addresses",
            "organization_id=eq.$organizationId" +
                "&address_type=eq.operational" +
                "&select=province,city,district,village," +
                "street_address,postal_code" +
                "&limit=2"
        )

        check(addresses.length() <= 1) {
            "Alamat operasional belum dapat dipastikan."
        }

        val result = JSONObject(organization.toString())
        result.remove("owner_id")

        if (addresses.length() == 1) {
            result.put(
                "operational_address",
                addresses.getJSONObject(0)
            )
        }

        return result
    }

    fun beginRevision(expectedOrganizationId: String): JSONObject {
        val expectedId = UUID.fromString(
            expectedOrganizationId
        ).toString()

        val session = AuthSessionStore.requireValidSession()

        val response = SupabaseHttp.post(
            path = "/rest/v1/rpc/atik_eo_begin_revision_v1",
            payload = JSONObject(),
            accessToken = session.accessToken
        )

        check(response.isSuccessful) {
            when (response.statusCode) {
                401 -> "Sesi berakhir. Silakan masuk kembali."

                403 -> "Anda tidak dapat membuka perubahan data ini."

                else ->
                    "Perubahan belum dapat dikonfirmasi. " +
                        "Muat ulang profil untuk memeriksa status terbaru."
            }
        }

        val result = JSONObject(response.body)

        val returnedId = runCatching {
            UUID.fromString(
                result.getString("organization_id")
            ).toString()
        }.getOrNull()

        check(
            returnedId == expectedId &&
                result.optString("review_status") in listOf(
                    "draft",
                    "changes_requested"
                ) &&
                result.optBoolean("requires_verification", false)
        ) {
            "Status perubahan belum dapat dikonfirmasi. " +
                "Muat ulang profil sebelum melanjutkan."
        }

        return result
    }
}
