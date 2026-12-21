package com.lockedin.morning.guard

import android.app.Activity
import android.content.Intent
import com.lockedin.morning.App
import com.lockedin.morning.core.PlayModule
import com.lockedin.morning.core.ScanActivity
import com.lockedin.morning.core.Time
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Scans one barcode with the scanner of Google Play services. The app never gets the camera or the picture. */
object Scan {
    /** [onResult] gets the code, or null and a message. A cancel gives null and null. */
    fun start(a: Activity, onResult: (String?, String?) -> Unit) {
        Morning.scanUntil = Time.now() + 60_000L
        fun end(code: String?, msg: String?) { Morning.scanUntil = 0L; onResult(code, msg) }
        App.scope.launch(Dispatchers.Main) {
            try {
                // The first time, Google Play services downloads the scanner.
                if (!PlayModule.SCANNER.here(a)) {
                    if (!PlayModule.SCANNER.get(a, 20_000)) return@launch end(null, "The scanner is downloading. Try again in a minute.")
                }
                ScanActivity.answer = { code, error ->
                    when {
                        !code.isNullOrBlank() -> end(code, null)
                        error == ScanActivity.CANCELLED -> end(null, null)
                        error == 0 -> end(null, "That code is empty. Try a different one.")
                        else -> { android.util.Log.w("LockedIn", "scanner: $error"); end(null, "The scanner did not start.") }
                    }
                }
                a.startActivity(Intent(a, ScanActivity::class.java))
            } catch (_: Exception) { end(null, "This phone has no scanner.") }
        }
    }
}
