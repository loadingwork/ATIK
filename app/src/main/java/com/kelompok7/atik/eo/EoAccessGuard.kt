package com.kelompok7.atik.eo

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import com.kelompok7.atik.MainActivity
import com.kelompok7.atik.auth.data.AuthSessionStore
import com.kelompok7.atik.auth.data.ProfileRepository
import com.kelompok7.atik.auth.data.SessionCheckResult
import com.kelompok7.atik.auth.data.SessionCoordinator
import java.util.concurrent.Executors

object EoAccessGuard {

    private val executor = Executors.newSingleThreadExecutor()

    fun checkAndGuard(activity: Activity, onPassed: (() -> Unit)? = null) {
        executor.execute {
            val session = runCatching { AuthSessionStore.requireValidSession() }.getOrNull()
            if (session == null || SessionCoordinator.check(activity.applicationContext) != SessionCheckResult.Ready) {
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        reject(activity, "Akses ditolak. Silakan login terlebih dahulu.")
                    }
                }
                return@execute
            }

            try {
                val profile = ProfileRepository().load()
                if (profile.accountRole != "eo") {
                    activity.runOnUiThread {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            reject(activity, "Akses ditolak. Halaman ini khusus akun Penyelenggara (EO).")
                        }
                    }
                } else {
                    activity.runOnUiThread {
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            onPassed?.invoke()
                        }
                    }
                }
            } catch (_: Exception) {
                activity.runOnUiThread {
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        reject(activity, "Akses ditolak. Halaman ini khusus akun Penyelenggara (EO).")
                    }
                }
            }
        }
    }

    private fun reject(activity: Activity, message: String) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
        val intent = Intent(activity, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        activity.startActivity(intent)
        activity.finish()
    }
}
