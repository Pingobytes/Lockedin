package com.lockedin.morning.core

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import com.google.android.gms.common.internal.safeparcel.SafeParcelReader

/**
 * Opens the barcode scanner of Google Play services and gets the code back. An invisible screen, because only a screen can
 * get an answer. These are the same calls as in Google's play-services-code-scanner 16.1.0, without its 0.5 MB of usage logs.
 */
class ScanActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (b != null) return
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent("com.google.android.gms.mlkit.ACTION_SCAN_BARCODE").setPackage("com.google.android.gms")
                .putExtra("extra_calling_app_name", applicationInfo.loadLabel(packageManager).toString())
                .putExtra("extra_supported_formats", 0).putExtra("extra_allow_manual_input", false).putExtra("extra_enable_auto_zoom", false), 1)
        } catch (_: Exception) { end(null, NONE) }
    }

    @Deprecated("Android's own screens still use this")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        val code = data?.getByteArrayExtra("extra_barcode_result")
        when {
            result == RESULT_OK && code != null -> end(try { raw(code) } catch (_: Exception) { null }, 0)
            else -> end(null, data?.getIntExtra("extra_error_code", CANCELLED) ?: CANCELLED)
        }
    }

    private fun end(code: String?, error: Int) {
        finish()
        answer.also { answer = null }?.invoke(code, error)
    }

    companion object {
        const val CANCELLED = 201
        const val NONE = -1
        /** Gets the code, or an error number. */
        var answer: ((String?, Int) -> Unit)? = null

        /** The text of the code is part 3 of the answer. */
        private fun raw(b: ByteArray): String? {
            val p = Parcel.obtain()
            try {
                p.unmarshall(b, 0, b.size); p.setDataPosition(0)
                val end = SafeParcelReader.validateObjectHeader(p)
                while (p.dataPosition() < end) {
                    val h = SafeParcelReader.readHeader(p)
                    if (SafeParcelReader.getFieldId(h) == 3) return SafeParcelReader.createString(p, h)
                    SafeParcelReader.skipUnknownField(p, h)
                }
                return null
            } finally { p.recycle() }
        }
    }
}
