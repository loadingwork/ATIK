package com.kelompok7.atik.eo

import android.content.Context
import android.net.Uri
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.data.remote.SupabaseConfig
import com.kelompok7.atik.data.remote.SupabaseHttp
import com.kelompok7.atik.data.remote.SupabaseResponse
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

class EoRegistrationRepository {

    companion object {
        val identityFields = listOf(
            "entity_type",
            "public_name",
            "legal_name",
            "description",
            "support_email",
            "support_phone",
            "responsible_name",
            "responsible_position"
        )

        val addressFields = listOf(
            "province",
            "city",
            "district",
            "village",
            "street_address",
            "postal_code"
        )

        val bankFields = listOf(
            "bank_name",
            "account_number",
            "account_holder"
        )

        val documentTypes = listOf(
            "ktp",
            "selfie_ktp",
            "bank_proof"
        )

        val entityTypes = listOf(
            "individual",
            "community",
            "campus",
            "company",
            "institution"
        )
    }

    private fun token(): String =
        AuthSessionStore.requireValidSession().accessToken

    private fun userId(): String =
        UUID.fromString(
            AuthSessionStore.requireValidSession().userId
        ).toString()

    private fun checked(response: SupabaseResponse): String {
        if (!response.isSuccessful) {
            val message = runCatching {
                JSONObject(response.body).optString("message")
            }.getOrDefault("")

            throw IllegalStateException(
                when (response.statusCode) {
                    401 -> "Sesi berakhir. Silakan masuk kembali."
                    403 -> "Akses ditolak. Periksa status pengajuan EO."
                    else -> message.ifBlank {
                        "Permintaan gagal: HTTP ${response.statusCode}."
                    }
                }
            )
        }
        return response.body
    }

    private fun rows(table: String, filter: String): JSONArray {
        val response = SupabaseHttp.get(
            path = "/rest/v1/$table?$filter",
            accessToken = token()
        )
        return JSONArray(checked(response))
    }

    fun load(): JSONObject {
        val owner = userId()

        var organizations = rows(
            "eo_organizations",
            "owner_id=eq.$owner&select=*"
        )

        if (organizations.length() == 0) {
            val response = SupabaseHttp.post(
                path = "/rest/v1/eo_organizations",
                payload = JSONObject().put("owner_id", owner),
                accessToken = token()
            )
            checked(response)

            organizations = rows(
                "eo_organizations",
                "owner_id=eq.$owner&select=*"
            )
        }

        check(organizations.length() == 1) {
            "Profil organisasi belum dapat dimuat."
        }

        val org = organizations.getJSONObject(0)
        val id = UUID.fromString(org.getString("id")).toString()

        val data = JSONObject()
            .put("_id", id)
            .put("_status", org.getString("review_status"))
            .put("_note", org.value("review_note"))

        identityFields.forEach {
            data.put(it, org.value(it))
        }

        val addresses = rows(
            "eo_addresses",
            "organization_id=eq.$id&select=*"
        )

        for (index in 0 until addresses.length()) {
            val address = addresses.getJSONObject(index)
            val type = address.getString("address_type")

            addressFields.forEach {
                data.put("$type.$it", address.value(it))
            }

            if (!address.isNull("latitude")) {
                data.put("$type.latitude", address.optDouble("latitude").toString())
            } else {
                data.put("$type.latitude", "")
            }

            if (!address.isNull("longitude")) {
                data.put("$type.longitude", address.optDouble("longitude").toString())
            } else {
                data.put("$type.longitude", "")
            }
        }

        val banks = rows(
            "eo_bank_accounts",
            "organization_id=eq.$id&select=*"
        )

        if (banks.length() > 0) {
            val bank = banks.getJSONObject(0)
            bankFields.forEach {
                data.put(it, bank.value(it))
            }
        }

        val documents = rows(
            "eo_documents",
            "organization_id=eq.$id&select=document_type,file_path"
        )

        for (index in 0 until documents.length()) {
            val document = documents.getJSONObject(index)
            val type = document.getString("document_type")
            if (type in documentTypes) {
                data.put("doc.$type", "tersimpan")
                data.put(
                    "doc.$type.path",
                    if (document.isNull("file_path")) "" else document.getString("file_path")
                )
            }
        }

        return data
    }

    fun saveStep(data: JSONObject, step: Int) {
        val id = UUID.fromString(data.getString("_id")).toString()

        when (step) {
            0 -> {
                val payload = JSONObject()

                identityFields.forEach { key ->
                    val value = data.value(key).trim()
                    require(value.isNotBlank()) {
                        "Lengkapi seluruh kolom identitas organisasi."
                    }
                    payload.put(key, value)
                }

                require(
                    data.value("entity_type") in entityTypes
                ) {
                    "Pilih jenis penyelenggara yang tersedia."
                }

                require(
                    android.util.Patterns.EMAIL_ADDRESS.matcher(
                        data.value("support_email").trim()
                    ).matches()
                ) {
                    "Email layanan belum valid."
                }

                val response = SupabaseHttp.patch(
                    path = "/rest/v1/eo_organizations?id=eq.$id",
                    payload = payload,
                    accessToken = token()
                )

                check(JSONArray(checked(response)).length() == 1) {
                    "Identitas tidak tersimpan. Periksa status pengajuan."
                }
            }

            1 -> {
                listOf("identity", "operational").forEach { type ->
                    addressFields.forEach { key ->
                        val value = data.value("$type.$key").trim()
                        require(value.isNotBlank()) {
                            "Lengkapi seluruh kolom alamat."
                        }
                    }
                    require(
                        Regex("^[0-9]{5}$").matches(
                            data.value("$type.postal_code").trim()
                        )
                    ) {
                        "Kode pos harus terdiri dari 5 angka."
                    }
                }

                listOf("identity", "operational").forEach { type ->
                    val payload = JSONObject()
                        .put("organization_id", id)
                        .put("address_type", type)

                    addressFields.forEach { key ->
                        payload.put(key, data.value("$type.$key").trim())
                    }

                    saveRow(
                        table = "eo_addresses",
                        filter = "organization_id=eq.$id" +
                                "&address_type=eq.$type",
                        payload = payload
                    )
                }
            }

            2 -> {
                val payload = JSONObject()
                    .put("organization_id", id)

                bankFields.forEach { key ->
                    val value = data.value(key).trim()
                    require(value.isNotBlank()) {
                        "Lengkapi data rekening."
                    }
                    payload.put(key, value)
                }

                require(
                    Regex("^[0-9]{5,30}$").matches(
                        payload.getString("account_number")
                    )
                ) {
                    "Nomor rekening harus terdiri dari 5–30 angka."
                }

                saveRow(
                    table = "eo_bank_accounts",
                    filter = "organization_id=eq.$id",
                    payload = payload
                )
            }
        }
    }

    private fun saveRow(
        table: String,
        filter: String,
        payload: JSONObject
    ) {
        val editableFields = when (table) {
            "eo_addresses" -> addressFields + listOf("latitude", "longitude")
            "eo_bank_accounts" -> bankFields
            "eo_documents" -> listOf("file_path")

            else -> throw IllegalArgumentException(
                "Jenis data penyelenggara tidak didukung."
            )
        }

        val existing = rows(
            table,
            "$filter&select=organization_id"
        )

        check(existing.length() <= 1) {
            "Data penyelenggara tidak dapat dipastikan. " +
                "Muat ulang sebelum mencoba lagi."
        }

        if (existing.length() == 0) {
            checked(
                SupabaseHttp.post(
                    path = "/rest/v1/$table",
                    payload = payload,
                    accessToken = token()
                )
            )
        } else {
            val updatePayload = JSONObject()

            editableFields.forEach { key ->
                if (payload.has(key)) {
                    updatePayload.put(key, payload.get(key))
                }
            }

            check(updatePayload.length() > 0) {
                "Tidak ada data yang dapat diperbarui."
            }

            val response = SupabaseHttp.patch(
                path = "/rest/v1/$table?$filter",
                payload = updatePayload,
                accessToken = token()
            )

            check(JSONArray(checked(response)).length() == 1) {
                "Data tidak tersimpan. Periksa status pengajuan."
            }
        }
    }

    fun uploadDocument(
        context: Context,
        organizationId: String,
        type: String,
        uri: Uri
    ) {
        require(type in documentTypes) {
            "Jenis dokumen tidak valid."
        }

        val orgId = UUID.fromString(organizationId).toString()
        val maxSize = 5 * 1024 * 1024

        val bytes = context.contentResolver.openInputStream(uri)
            ?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0

                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break

                    total += count
                    require(total <= maxSize) {
                        "Ukuran dokumen maksimal 5 MB."
                    }

                    output.write(buffer, 0, count)
                }

                output.toByteArray()
            } ?: throw IllegalStateException("File tidak dapat dibaca.")

        val png = bytes.size >= 8 &&
                bytes.take(8) == listOf(
            137.toByte(), 80.toByte(), 78.toByte(), 71.toByte(),
            13.toByte(), 10.toByte(), 26.toByte(), 10.toByte()
        )

        val jpeg = bytes.size >= 3 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()

        require(png || jpeg) {
            "Gunakan gambar JPEG atau PNG."
        }

        val extension = if (png) "png" else "jpg"
        val mime = if (png) "image/png" else "image/jpeg"

        val path = "${userId()}/$orgId/$type/" +
                "${UUID.randomUUID()}.$extension"

        val base = URL(SupabaseConfig.PROJECT_URL)

        require(
            base.protocol == "https" &&
                    base.host.isNotBlank() &&
                    base.userInfo == null &&
                    base.query == null &&
                    base.ref == null &&
                    base.port == -1 &&
                    (base.path.isNullOrEmpty() || base.path == "/")
        ) {
            "Konfigurasi alamat Supabase tidak valid."
        }

        val url = URL(
            base.toString().trimEnd('/') +
                    "/storage/v1/object/eo-documents/$path"
        )

        val connection = url.openConnection() as HttpsURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true

            connection.setRequestProperty(
                "apikey",
                SupabaseConfig.PUBLISHABLE_KEY
            )
            connection.setRequestProperty(
                "Authorization",
                "Bearer ${token()}"
            )
            connection.setRequestProperty("Content-Type", mime)
            connection.setRequestProperty("x-upsert", "false")
            connection.setFixedLengthStreamingMode(bytes.size)

            connection.outputStream.use { it.write(bytes) }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            stream?.use { it.readBytes() }

            check(code in 200..299) {
                "Unggah dokumen gagal: HTTP $code."
            }
        } finally {
            connection.disconnect()
        }

        saveRow(
            table = "eo_documents",
            filter = "organization_id=eq.$orgId&document_type=eq.$type",
            payload = JSONObject()
                .put("organization_id", orgId)
                .put("document_type", type)
                .put("file_path", path)
        )
    }

    fun submit(organizationId: String) {
        val id = UUID.fromString(organizationId).toString()

        val response = SupabaseHttp.post(
            path = "/rest/v1/rpc/submit_eo_application",
            payload = JSONObject().put("target_organization", id),
            accessToken = token()
        )

        val result = JSONObject(checked(response))

        check(result.optString("review_status") == "pending") {
            "Status pengajuan belum dapat dikonfirmasi."
        }
    }
}

internal fun JSONObject.value(key: String): String =
    if (isNull(key)) "" else optString(key, "")