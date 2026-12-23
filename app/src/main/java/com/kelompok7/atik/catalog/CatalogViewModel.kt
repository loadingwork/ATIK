package com.kelompok7.atik.catalog

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.kelompok7.atik.Event
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import com.kelompok7.atik.data.events.EventRepository
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executors
import javax.net.ssl.SSLException

sealed class CatalogState {

    object Idle : CatalogState()

    object Loading : CatalogState()

    object LoginRequired : CatalogState()

    data class Loaded(
        val events: List<Event>
    ) : CatalogState()

    data class Failed(
        val message: String
    ) : CatalogState()
}

class CatalogViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = EventRepository()
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val mutableState =
        MutableLiveData<CatalogState>(CatalogState.Idle)

    val state: LiveData<CatalogState> = mutableState

    private var isLoading = false

    @Volatile
    private var isCleared = false

    fun load() {
        if (mutableState.value !is CatalogState.Idle) {
            return
        }

        requestCatalog()
    }

    fun retry() {
        requestCatalog()
    }

    private fun requestCatalog() {
        if (isLoading || isCleared) {
            return
        }

        isLoading = true
        mutableState.value = CatalogState.Loading

        executor.execute {
            val result = try {
                when (
                    val sessionResult = SessionCoordinator.check(
                        getApplication<Application>()
                    )
                ) {
                    SessionCheckResult.Ready ->
                        CatalogState.Loaded(
                            events = repository.loadPublishedEvents()
                        )

                    SessionCheckResult.LoginRequired ->
                        CatalogState.LoginRequired

                    is SessionCheckResult.Retry ->
                        CatalogState.Failed(
                            message = sessionResult.message
                        )
                }
            } catch (exception: IOException) {
                CatalogState.Failed(
                    message = describeConnectionFailure(exception)
                )
            } catch (exception: IllegalStateException) {
                CatalogState.Failed(
                    message = exception.message
                        ?: "Katalog belum dapat dimuat."
                )
            } catch (_: Exception) {
                CatalogState.Failed(
                    message = "Data acara belum dapat dibaca. " +
                            "Periksa struktur tabel dan format datanya."
                )
            }

            mainHandler.post {
                if (!isCleared) {
                    isLoading = false
                    mutableState.value = result
                }
            }
        }
    }

    /**
     * Memeriksa jenis exception sampai ke penyebabnya.
     * Tidak membaca pesan mentah yang mungkin memuat URL atau data sensitif.
     */
    private fun describeConnectionFailure(
        exception: IOException
    ): String {
        val causes = mutableListOf<Throwable>()
        var current: Throwable? = exception

        // Batasi penelusuran untuk menghindari rantai cause berulang.
        repeat(12) {
            val item = current ?: return@repeat

            if (causes.any { it === item }) {
                current = null
            } else {
                causes.add(item)
                current = item.cause
            }
        }

        return when {
            causes.any { it is UnknownHostException } ->
                "NET_DNS: alamat server tidak dapat ditemukan. " +
                        "Periksa hostname pada Project URL, koneksi, " +
                        "atau pengaturan DNS jaringan."

            causes.any { it is SSLException } ->
                "NET_TLS: koneksi HTTPS tidak berhasil diverifikasi. " +
                        "Periksa tanggal dan waktu otomatis HP, " +
                        "serta coba jaringan lain."

            causes.any { it is SocketTimeoutException } ->
                "NET_TIMEOUT: server tidak merespons dalam batas waktu. " +
                        "Coba lagi atau gunakan jaringan lain."

            causes.any { it is ConnectException } ->
                "NET_CONNECT: sambungan ke server tidak berhasil. " +
                        "Periksa akses jaringan atau VPN yang digunakan."

            else ->
                "NET_IO: terjadi kegagalan komunikasi " +
                        "(${causes.lastOrNull()?.javaClass?.simpleName ?: "IOException"}). " +
                        "Coba lagi dan laporkan kode ini."
        }
    }

    override fun onCleared() {
        isCleared = true
        executor.shutdown()
        mainHandler.removeCallbacksAndMessages(null)
        super.onCleared()
    }
}