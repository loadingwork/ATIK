package com.kelompok7.atik.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.kelompok7.atik.PosterImageLoader
import com.kelompok7.atik.R
import com.kelompok7.atik.auth.data.AtikProfile
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.auth.data.ProfileRepository
import com.kelompok7.atik.eo.IndonesiaRegionRepository
import com.kelompok7.atik.eo.RegionItem
import java.util.concurrent.Executors

class ProfileActivity : AppCompatActivity() {

    private lateinit var viewModel: ProfileViewModel

    private lateinit var backButton: ImageButton
    private lateinit var avatarView: TextView
    private lateinit var photoView: ImageView
    private lateinit var changePhotoView: TextView

    private val profileRepo = ProfileRepository()
    private val regionRepo = IndonesiaRegionRepository()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var provincesCache: List<RegionItem> = emptyList()
    private var selectedProvinceId: String? = null

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        photoView.setImageURI(uri)
        photoView.visibility = View.VISIBLE
        avatarView.visibility = View.GONE
        statusView.text = "Mengunggah foto profil..."
        ioExecutor.execute {
            runCatching {
                profileRepo.uploadProfilePhoto(applicationContext, uri)
            }.onSuccess { url ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    PosterImageLoader.load(photoView, url, 0, 80, 80)
                    statusView.text = "Foto profil berhasil diperbarui."
                    Toast.makeText(this, "Foto profil berhasil diunggah.", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    statusView.text = err.message ?: "Gagal mengunggah foto."
                    Toast.makeText(this, statusView.text, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private lateinit var nameInput: TextInputEditText
    private lateinit var nicknameInput: TextInputEditText
    private lateinit var emailInput: TextInputEditText
    private lateinit var phoneInput: TextInputEditText
    private lateinit var provinceInput: TextInputEditText
    private lateinit var cityInput: TextInputEditText

    private lateinit var saveButton: MaterialButton
    private lateinit var cancelButton: MaterialButton
    private lateinit var statusView: TextView

    private var accountRole = ""
    private var hasLoadedProfile = false
    private var hasFilledInputs = false

    private val canEditProfile: Boolean
        get() = accountRole == "buyer" || accountRole == "eo"

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Atik_Login)
        super.onCreate(savedInstanceState)

        if (
            runCatching {
                AuthSessionStore.requireValidSession()
            }.isFailure
        ) {
            openLogin()
            return
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        bindViews()
        applyWindowInsets()

        hasFilledInputs = savedInstanceState != null

        viewModel = ViewModelProvider(this)[ProfileViewModel::class.java]

        setupActions()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finish()
                }
            }
        )

        observeProfile()
        viewModel.load()
    }

    private fun bindViews() {
        backButton = findViewById(R.id.btnBackProfile)
        avatarView = findViewById(R.id.tvProfileAvatar)
        photoView = findViewById(R.id.ivProfilePhoto)
        changePhotoView = findViewById(R.id.tvChangePhoto)

        nameInput = findViewById(R.id.etProfileName)
        nicknameInput = findViewById(R.id.etProfileNickname)
        emailInput = findViewById(R.id.etProfileEmail)
        phoneInput = findViewById(R.id.etProfilePhone)
        provinceInput = findViewById(R.id.etProfileProvince)
        cityInput = findViewById(R.id.etProfileCity)

        saveButton = findViewById(R.id.btnSaveProfile)
        cancelButton = findViewById(R.id.btnCancelProfile)
        statusView = findViewById(R.id.tvProfileStatus)
    }

    private fun setupActions() {
        backButton.setOnClickListener {
            finish()
        }

        cancelButton.setOnClickListener {
            finish()
        }

        changePhotoView.setOnClickListener {
            photoPickerLauncher.launch("image/*")
        }
        photoView.setOnClickListener {
            photoPickerLauncher.launch("image/*")
        }
        avatarView.setOnClickListener {
            photoPickerLauncher.launch("image/*")
        }

        provinceInput.setOnClickListener { showProvincePicker() }
        cityInput.setOnClickListener { showCityPicker() }

        saveButton.setOnClickListener {
            val currentState = viewModel.state.value
            when {
                currentState is ProfileState.Saved -> finish()

                !hasLoadedProfile -> viewModel.retryLoad()

                canEditProfile -> viewModel.save(
                    fullName = nameInput.text?.toString().orEmpty(),
                    nickname = nicknameInput.text?.toString().orEmpty(),
                    phone = phoneInput.text?.toString().orEmpty(),
                    province = provinceInput.text?.toString().orEmpty(),
                    city = cityInput.text?.toString().orEmpty()
                )
            }
        }
    }

    private fun observeProfile() {
        viewModel.state.observe(this) { state ->
            when (state) {
                ProfileState.Idle,
                ProfileState.Loading -> {
                    setFormEnabled(false)
                    saveButton.isEnabled = false
                    statusView.text = "Sedang memproses profil..."
                }

                is ProfileState.Loaded -> {
                    displayProfile(state.profile)
                }

                is ProfileState.Saved -> {
                    displayProfile(
                        profile = state.profile,
                        saved = true
                    )
                    Toast.makeText(this, "Profil berhasil diperbarui.", Toast.LENGTH_SHORT).show()
                    finish()
                }

                is ProfileState.Failed -> {
                    val profile = viewModel.currentProfile

                    if (profile != null) {
                        hasLoadedProfile = true
                        accountRole = profile.accountRole
                        fillInputsOnce(profile)
                    } else {
                        hasLoadedProfile = false
                        accountRole = ""
                    }

                    setFormEnabled(hasLoadedProfile && canEditProfile)

                    saveButton.isEnabled = !hasLoadedProfile || canEditProfile
                    saveButton.text = if (!hasLoadedProfile) "Coba muat kembali" else getString(R.string.profile_save_changes)

                    statusView.text = state.message
                }
            }
        }
    }

    private fun displayProfile(
        profile: AtikProfile,
        saved: Boolean = false
    ) {
        hasLoadedProfile = true
        accountRole = profile.accountRole

        if (!canEditProfile) {
            setFormEnabled(false)
            saveButton.isEnabled = false
            statusView.text = "Jenis akun tidak dikenali."
            return
        }

        fillInputsOnce(profile)

        setFormEnabled(true)
        saveButton.isEnabled = true
        saveButton.text = getString(R.string.profile_save_changes)

        if (saved) {
            statusView.text = "Profil berhasil diperbarui."
        }
    }

    private fun fillInputsOnce(profile: AtikProfile) {
        if (hasFilledInputs) return

        val displayName = profile.fullName.ifBlank { "Pengguna ATIK" }
        nameInput.setText(profile.fullName)
        nicknameInput.setText(profile.nickname)
        phoneInput.setText(profile.phone)
        provinceInput.setText(profile.province)
        cityInput.setText(profile.city)

        val initials = displayName.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifBlank { "AT" }

        avatarView.text = initials

        val savedPhotoUrl = profileRepo.getSavedPhotoUrl(this)
        if (!savedPhotoUrl.isNullOrBlank()) {
            photoView.visibility = View.VISIBLE
            avatarView.visibility = View.GONE
            PosterImageLoader.load(photoView, savedPhotoUrl, 0, 80, 80)
        } else {
            photoView.visibility = View.GONE
            avatarView.visibility = View.VISIBLE
        }

        val session = runCatching {
            AuthSessionStore.requireValidSession()
        }.getOrNull()

        emailInput.setText(session?.userId?.let { "Akun ID: ${it.take(8)}..." } ?: "Terhubung")

        hasFilledInputs = true
    }

    private fun setFormEnabled(enabled: Boolean) {
        listOf(
            nameInput,
            nicknameInput,
            phoneInput,
            provinceInput,
            cityInput
        ).forEach { input ->
            input.isEnabled = enabled
        }
    }

    private fun showProvincePicker() {
        if (provincesCache.isNotEmpty()) {
            displayProvinceDialog(provincesCache)
            return
        }
        statusView.text = "Memuat daftar provinsi..."
        ioExecutor.execute {
            runCatching { regionRepo.provinces() }
                .onSuccess { list ->
                    provincesCache = list
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        statusView.text = ""
                        displayProvinceDialog(list)
                    }
                }
                .onFailure {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        statusView.text = "Gagal memuat provinsi."
                        Toast.makeText(this, "Gagal memuat daftar provinsi. Periksa internet.", Toast.LENGTH_SHORT).show()
                    }
                }
        }
    }

    private fun displayProvinceDialog(list: List<RegionItem>) {
        val names = list.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Pilih Provinsi")
            .setItems(names) { _, idx ->
                val chosen = list[idx]
                if (chosen.id != selectedProvinceId) {
                    selectedProvinceId = chosen.id
                    provinceInput.setText(chosen.name)
                    cityInput.setText("")
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCityPicker() {
        val currentProvName = provinceInput.text?.toString().orEmpty().trim()
        if (currentProvName.isBlank()) {
            Toast.makeText(this, "Pilih provinsi terlebih dahulu.", Toast.LENGTH_SHORT).show()
            return
        }
        statusView.text = "Memuat daftar kota/kabupaten..."
        ioExecutor.execute {
            runCatching {
                val provs = if (provincesCache.isNotEmpty()) provincesCache else regionRepo.provinces().also { provincesCache = it }
                val provId = selectedProvinceId ?: provs.firstOrNull { it.name.equals(currentProvName, ignoreCase = true) }?.id
                if (provId == null) throw IllegalStateException("Pilih provinsi ulang dari dropdown.")
                selectedProvinceId = provId
                regionRepo.regencies(provId)
            }.onSuccess { cities ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    statusView.text = ""
                    val names = cities.map { it.name }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("Pilih Kota / Kabupaten")
                        .setItems(names) { _, idx ->
                            cityInput.setText(cities[idx].name)
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            }.onFailure { err ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    statusView.text = err.message ?: "Gagal memuat kota."
                    Toast.makeText(this, statusView.text, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        super.onDestroy()
    }

    private fun openLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )

        finish()
    }

    private fun applyWindowInsets() {
        val root = findViewById<View>(R.id.profileRoot)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout() or
                        WindowInsetsCompat.Type.ime()
            )

            view.setPadding(
                safe.left,
                safe.top,
                safe.right,
                safe.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }
}
