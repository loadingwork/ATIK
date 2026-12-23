package com.kelompok7.atik.auth

import androidx.lifecycle.ViewModel

enum class RegistrationInput {
    TEXT,
    EMAIL,
    PHONE,
    PASSWORD
}

data class RegistrationField(
    val key: String,
    val label: String,
    val required: Boolean = true,
    val input: RegistrationInput = RegistrationInput.TEXT
)

data class RegistrationStep(
    val title: String,
    val description: String,
    val fields: List<RegistrationField>
)

/**
 * State hanya di memori.
 * Bertahan saat rotasi, tidak ditulis ke file atau Bundle.
 */
class RegistrationDraft : ViewModel() {
    val values = mutableMapOf<String, String>()
    var currentStep = 0
    var acceptedTerms = false
    var emailVerified = false
}

/**
 * Definisi formulir dipisahkan dari kode tampilan dan navigasi.
 */
object RegistrationForm {

    fun steps(isOrganizer: Boolean): List<RegistrationStep> {
        return if (isOrganizer) organizerSteps else buyerSteps
    }

    private val securityFields = listOf(
        RegistrationField(
            "password",
            "Kata sandi",
            input = RegistrationInput.PASSWORD
        ),
        RegistrationField(
            "confirmation",
            "Ulangi kata sandi",
            input = RegistrationInput.PASSWORD
        )
    )

    private val buyerSteps = listOf(
        RegistrationStep(
            title = "Kenalan dulu, yuk",
            description = "Isi identitas untuk akun dan pesanan tiketmu.",
            fields = listOf(
                RegistrationField("fullName", "Nama lengkap"),
                RegistrationField(
                    "nickname",
                    "Nama panggilan",
                    required = false
                )
            )
        ),
        RegistrationStep(
            title = "Kontak dan domisili",
            description = "Gunakan email dan nomor kontak yang aktif.",
            fields = listOf(
                RegistrationField(
                    "email",
                    "Email",
                    input = RegistrationInput.EMAIL
                ),
                RegistrationField(
                    "phone",
                    "WhatsApp",
                    input = RegistrationInput.PHONE
                ),
                RegistrationField("province", "Provinsi"),
                RegistrationField("city", "Kota/kabupaten")
            )
        ),
        RegistrationStep(
            title = "Amankan akunmu",
            description = "Gunakan minimal 10 karakter, termasuk huruf dan angka.",
            fields = securityFields
        )
    )

    private val organizerSteps = listOf(
        RegistrationStep(
            title = "Buat akun penyelenggara",
            description =
                "Gunakan identitas pemilik akun. Profil organisasi " +
                    "dilengkapi setelah email terverifikasi dan Anda masuk.",
            fields = listOf(
                RegistrationField(
                    key = "fullName",
                    label = "Nama lengkap pemilik akun"
                ),
                RegistrationField(
                    key = "email",
                    label = "Email pemilik akun",
                    input = RegistrationInput.EMAIL
                )
            )
        ),
        RegistrationStep(
            title = "Amankan akun EO",
            description =
                "Gunakan 10–128 karakter, termasuk huruf dan angka. " +
                    "Jaga kerahasiaan kata sandi Anda.",
            fields = securityFields
        )
    )
}