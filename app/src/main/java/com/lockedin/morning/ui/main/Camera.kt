package com.lockedin.morning.ui.main

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.learn.Photo

internal fun cameraAllowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/**
 * One photo with the camera app. This app can also film a study session, so it has the camera permission in its list. Then
 * Android wants your yes for the camera app too, and this asks for it the first time.
 */
@Composable
internal fun rememberCamera(onError: (String) -> Unit, onPhoto: (Uri) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    var shot by rememberSaveable { mutableStateOf("") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = shot
        shot = ""
        if (ok && u.isNotEmpty()) onPhoto(Uri.parse(u)) else Photo.clear(ctx)
    }
    fun go() {
        val u = Photo.target(ctx)
        shot = u.toString()
        try { camera.launch(u) }
        catch (_: android.content.ActivityNotFoundException) { onError("This phone has no camera app. Choose a picture instead.") }
        catch (_: SecurityException) { onError("The camera is not allowed. Choose a picture instead.") }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) go() else onError("The camera is not allowed. Allow it in the phone settings of LockedIn, or choose a picture instead.")
    }
    return { if (cameraAllowed(ctx)) go() else ask.launch(Manifest.permission.CAMERA) }
}
