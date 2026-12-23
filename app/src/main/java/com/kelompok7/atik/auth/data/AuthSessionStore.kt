package com.kelompok7.atik.auth.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Tidak menggunakan data class agar token tidak otomatis
 * ditampilkan oleh toString().
 */
class AuthSession(
    val userId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtSeconds: Long
) {
    fun isAccessTokenValid(): Boolean {
        val nowSeconds = System.currentTimeMillis() / 1000L
        return nowSeconds < expiresAtSeconds - 30L
    }
}

/**
 * Sesi di memori dan penyimpanan privat terenkripsi.
 *
 * File sesi berada dalam noBackupFilesDir.
 * Password tidak disimpan.
 *
 * initialize() wajib dipanggil sebelum fungsi lain digunakan.
 * Operasi jaringan dan refresh token tidak dilakukan di file ini.
 */
object AuthSessionStore {

    private const val KEY_ALIAS = "atik_auth_session_key_v1"
    private const val FILE_NAME = "atik_auth_session_v1.json"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    @Volatile
    private var currentSession: AuthSession? = null

    private var sessionFile: AtomicFile? = null

    /**
     * Dipanggil sekali ketika aplikasi mulai.
     *
     * Mengembalikan false jika sesi lokal tidak dapat dipulihkan.
     * Tidak menghubungi Supabase.
     */
    @Synchronized
    fun initialize(context: Context): Boolean {
        if (sessionFile != null) {
            return true
        }

        val file = AtomicFile(
            File(context.applicationContext.noBackupFilesDir, FILE_NAME)
        )

        sessionFile = file

        val encryptedText = try {
            file.openRead().bufferedReader(Charsets.UTF_8).use {
                it.readText()
            }
        } catch (_: FileNotFoundException) {
            return true
        } catch (_: Exception) {
            currentSession = null
            return false
        }

        return try {
            val stored = JSONObject(encryptedText)

            val iv = Base64.decode(
                stored.getString("iv"),
                Base64.NO_WRAP
            )

            val ciphertext = Base64.decode(
                stored.getString("ciphertext"),
                Base64.NO_WRAP
            )

            val key = loadExistingKey()
                ?: error("Kunci sesi tidak tersedia.")

            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key,
                GCMParameterSpec(128, iv)
            )

            val plaintext = cipher.doFinal(ciphertext)
                .toString(Charsets.UTF_8)

            // Masa berlaku yang tersimpan digunakan kembali.
            // Membuka APK tidak memperpanjang umur token.
            currentSession = parseStoredSession(
                JSONObject(plaintext)
            )

            true
        } catch (_: Exception) {
            // Data yang tidak dapat diverifikasi tidak digunakan.
            // Login berikutnya akan mengganti file dengan sesi baru.
            currentSession = null
            false
        }
    }

    /**
     * Panggil hanya setelah respons login, verifikasi OTP,
     * atau refresh token berhasil.
     *
     * Sesi baru dipasang di memori setelah penulisan berhasil.
     */
    @Synchronized
    fun saveFromAuthResponse(response: JSONObject) {
        val file = requireInitialized()

        val accessToken = response.getString("access_token")
        val refreshToken = response.getString("refresh_token")
        val userId = response.getJSONObject("user").getString("id")
        val expiresIn = response.optLong("expires_in", 0L)

        require(expiresIn in 1L..31_536_000L) {
            "Masa berlaku sesi tidak valid."
        }

        val nowSeconds = System.currentTimeMillis() / 1000L

        val session = AuthSession(
            userId = userId,
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtSeconds = nowSeconds + expiresIn
        )

        validateSession(session)

        val plaintext = JSONObject()
            .put("user_id", session.userId)
            .put("access_token", session.accessToken)
            .put("refresh_token", session.refreshToken)
            .put("expires_at", session.expiresAtSeconds)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)

        // IV baru dibuat otomatis pada setiap penulisan.
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())

        val ciphertext = cipher.doFinal(plaintext)

        val encrypted = JSONObject()
            .put(
                "iv",
                Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            )
            .put(
                "ciphertext",
                Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            )
            .toString()
            .toByteArray(Charsets.UTF_8)

        val output = file.startWrite()

        try {
            output.write(encrypted)
            file.finishWrite(output)
        } catch (exception: Exception) {
            file.failWrite(output)
            throw exception
        }

        currentSession = session
    }

    /**
     * Tidak melakukan jaringan.
     * Hak akses final tetap diperiksa oleh backend.
     */
    fun requireValidSession(): AuthSession {
        val session = currentSession
            ?: throw IllegalStateException(
                "Silakan login terlebih dahulu."
            )

        check(session.isAccessTokenValid()) {
            "Sesi perlu diperbarui. Silakan login kembali."
        }

        return session
    }

    /**
     * Untuk pengelola refresh pada langkah berikutnya.
     * Boleh mengembalikan sesi yang access token-nya kedaluwarsa.
     */
    fun getSessionForRefresh(): AuthSession? {
        return currentSession
    }

    /**
     * Menghapus sesi lokal.
     * Pencabutan sesi di server ditangani terpisah.
     */
    @Synchronized
    fun clear() {
        val file = requireInitialized()

        // Simpan catatan kosong secara atomik.
        // Setelah proses dimulai ulang, ini dibaca sebagai tanpa sesi.
        val output = file.startWrite()

        try {
            output.write("{}".toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (exception: Exception) {
            file.failWrite(output)
            throw exception
        } finally {
            currentSession = null
        }
    }

    private fun requireInitialized(): AtomicFile {
        return checkNotNull(sessionFile) {
            "AuthSessionStore belum diinisialisasi."
        }
    }

    private fun parseStoredSession(json: JSONObject): AuthSession? {
        if (!json.has("access_token")) {
            return null
        }

        return AuthSession(
            userId = json.getString("user_id"),
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token"),
            expiresAtSeconds = json.getLong("expires_at")
        ).also {
            validateSession(it)
        }
    }

    private fun validateSession(session: AuthSession) {
        require(session.userId.isNotBlank()) {
            "ID pengguna tidak tersedia."
        }

        require(
            session.accessToken.isNotBlank() &&
                    session.refreshToken.isNotBlank()
        ) {
            "Token autentikasi tidak lengkap."
        }

        require(session.expiresAtSeconds > 0L) {
            "Masa berlaku sesi tidak valid."
        }
    }

    private fun loadExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
        keyStore.load(null)

        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        loadExistingKey()?.let {
            return it
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )

        val specification = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setRandomizedEncryptionRequired(true)
            .build()

        generator.init(specification)
        return generator.generateKey()
    }
}