package com.example.updates

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object Current : UpdateStatus
    data object Unavailable : UpdateStatus
    class Available(val release: AndroidRelease) : UpdateStatus
}

// Only the Records screen calls onResume. No alarm, background service, or automatic download.
internal class UpdateViewModel @JvmOverloads constructor(
    application: Application,
    private val fetch: suspend () -> AndroidRelease = { withContext(Dispatchers.IO) { fetchAndroidRelease() } },
    private val now: () -> Long = System::currentTimeMillis
) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("release_checks", Context.MODE_PRIVATE)
    private var request: Job? = null
    var automatic by mutableStateOf(prefs.getBoolean("automatic", false))
        private set
    var status by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
        private set

    fun setAutomaticChecks(enabled: Boolean) {
        automatic = enabled
        prefs.edit().putBoolean("automatic", enabled).apply()
        if (enabled) {
            onResume()
        } else {
            request?.cancel()
            status = UpdateStatus.Idle
        }
    }

    fun onResume() {
        if (request?.isActive == true) return
        val last = prefs.getLong("checkedAt", 0L)
        if (last > 0 && now() - last in 0L until 86_400_000L) {
            if (automatic) status = resultFor(AndroidRelease.parse(prefs.getString("latest", null)))
            return
        }
        if (automatic) checkNow() else status = UpdateStatus.Idle
    }

    fun checkNow() {
        if (request?.isActive == true) return
        status = UpdateStatus.Checking
        request = viewModelScope.launch {
            val latest = try {
                fetch()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            // A failed retry must not revive an old link or claim the app is up to date.
            prefs.edit().putLong("checkedAt", now()).putString("latest", latest?.version).apply()
            status = resultFor(latest)
        }
    }

    private fun resultFor(latest: AndroidRelease?): UpdateStatus {
        val installed = AndroidRelease.parse(BuildConfig.VERSION_NAME) ?: return UpdateStatus.Unavailable
        return when {
            latest == null -> UpdateStatus.Unavailable
            latest > installed -> UpdateStatus.Available(latest)
            else -> UpdateStatus.Current
        }
    }
}
