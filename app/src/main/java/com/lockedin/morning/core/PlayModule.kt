package com.lockedin.morning.core

import android.content.Context
import com.google.android.gms.common.Feature
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A part of Google Play services that the phone downloads once and shares between apps. */
class PlayModule(name: String) : OptionalModuleApi {
    private val features = arrayOf(Feature(name, 1))
    override fun getOptionalFeatures() = features

    suspend fun here(ctx: Context): Boolean = ModuleInstall.getClient(ctx).areModulesAvailable(this).await().areModulesAvailable()

    /** Downloads it when that suits the phone. */
    fun later(ctx: Context) { try { ModuleInstall.getClient(ctx).deferredInstall(this) } catch (_: Exception) {} }

    /** Downloads it now and waits. False if it did not work. */
    suspend fun get(ctx: Context, maxMs: Long): Boolean {
        val mods = ModuleInstall.getClient(ctx)
        val done = CompletableDeferred<Boolean>()
        val watch = InstallStatusListener { u ->
            when (u.installState) {
                InstallState.STATE_COMPLETED -> done.complete(true)
                InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> done.complete(false)
            }
        }
        return try {
            here(ctx) || mods.installModules(ModuleInstallRequest.newBuilder().addApi(this).setListener(watch).build()).await().areModulesAlreadyInstalled() ||
                withTimeoutOrNull(maxMs) { done.await() } == true
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { android.util.Log.w("LockedIn", "module ${features[0].name}", e); false }
        finally { mods.unregisterListener(watch) }
    }

    companion object {
        val SCANNER = PlayModule("mlkit.barcode.ui")
        val READER = PlayModule("vision.ocr")
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
