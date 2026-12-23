package com.kelompok7.atik.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.kelompok7.atik.auth.data.AtikProfile
import com.kelompok7.atik.auth.data.ProfileRepository
import java.io.IOException
import java.util.concurrent.Executors

sealed class ProfileState {
    object Idle : ProfileState()
    object Loading : ProfileState()

    data class Loaded(val profile: AtikProfile) : ProfileState()
    data class Saved(val profile: AtikProfile) : ProfileState()
    data class Failed(val message: String) : ProfileState()
}

class ProfileViewModel : ViewModel() {

    private val repository = ProfileRepository()
    private val executor = Executors.newSingleThreadExecutor()

    private val mutableState =
        MutableLiveData<ProfileState>(ProfileState.Idle)

    val state: LiveData<ProfileState> = mutableState

    @Volatile
    private var loadedProfile: AtikProfile? = null

    @Volatile
    private var cleared = false

    val currentProfile: AtikProfile?
        get() = loadedProfile

    fun load() {
        if (cleared || mutableState.value != ProfileState.Idle) return

        mutableState.value = ProfileState.Loading

        executor.execute {
            val result = try {
                val profile = repository.load()
                loadedProfile = profile
                ProfileState.Loaded(profile)
            } catch (exception: Exception) {
                ProfileState.Failed(errorMessage(exception))
            }

            if (!cleared) {
                mutableState.postValue(result)
            }
        }
    }

    fun retryLoad() {
        if (cleared || mutableState.value == ProfileState.Loading) return

        mutableState.value = ProfileState.Idle
        load()
    }

    fun save(
        fullName: String,
        nickname: String,
        phone: String,
        province: String,
        city: String
    ) {
        if (cleared || mutableState.value == ProfileState.Loading) return

        val profile = loadedProfile

        if (profile == null) {
            mutableState.value = ProfileState.Failed(
                "Profil belum dimuat. Coba muat kembali."
            )
            return
        }

        if (
            profile.accountRole != "buyer" &&
            profile.accountRole != "eo"
        ) {
            mutableState.value = ProfileState.Failed(
                "Jenis akun tidak dikenali."
            )
            return
        }

        mutableState.value = ProfileState.Loading

        executor.execute {
            val result = try {
                // Repository hanya memperbarui data profil pribadi.
                // Peran akun dan status organisasi tidak dikirim.
                val updatedProfile = repository.save(
                    fullName = fullName,
                    nickname = nickname,
                    phone = phone,
                    province = province,
                    city = city
                )

                loadedProfile = updatedProfile
                ProfileState.Saved(updatedProfile)
            } catch (exception: Exception) {
                ProfileState.Failed(errorMessage(exception))
            }

            if (!cleared) {
                mutableState.postValue(result)
            }
        }
    }

    private fun errorMessage(exception: Exception): String {
        return when (exception) {
            is IOException ->
                "Koneksi gagal. Periksa internet dan coba kembali."

            is IllegalArgumentException,
            is IllegalStateException ->
                exception.message ?: "Profil belum dapat diproses."

            else ->
                "Profil belum dapat diproses. Periksa konfigurasi aplikasi."
        }
    }

    override fun onCleared() {
        cleared = true
        executor.shutdown()
        super.onCleared()
    }
}