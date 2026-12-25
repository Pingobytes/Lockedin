package com.lockedin.morning.core

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Morning
import com.lockedin.morning.guard.Night
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Places
import com.lockedin.morning.ui.main.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Google Play services watches the places and tells the app when you arrive or leave. The app never keeps where you were. */
object PlaceWatch {
    private const val ID = 70
    /** The start is late by this, so that you can walk past a place. */
    private const val STAY = 2 * 60_000
    private const val HOURS = 4

    private fun has(ctx: Context, p: String) = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    fun canSee(ctx: Context) = has(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
    fun canWatch(ctx: Context) = canSee(ctx) && (Build.VERSION.SDK_INT < 29 || has(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION))

    private fun intent(ctx: Context) = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, PlaceReceiver::class.java).setAction(PlaceReceiver.MOVED),
        PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)

    /** Tells Play services which places to watch. It forgets them at a restart, so the app does this at each start. Returns an error, or null. */
    @SuppressLint("MissingPermission")
    suspend fun sync(ctx: Context): String? {
        if (Practice.on) return null
        val list = Places.all(App.settings.places).filter { it.on }
        if (list.isEmpty() && App.settings.places.isEmpty()) return null
        val c = LocationServices.getGeofencingClient(ctx)
        return try {
            c.removeGeofences(intent(ctx)).await()
            if (list.isEmpty()) return null
            if (!canWatch(ctx)) return "Allow the location all the time."
            c.addGeofences(GeofencingRequest.Builder().setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_DWELL).addGeofences(list.map { p ->
                Geofence.Builder().setRequestId(p.id).setCircularRegion(p.lat, p.lng, p.radius.toFloat()).setExpirationDuration(Geofence.NEVER_EXPIRE)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_DWELL or Geofence.GEOFENCE_TRANSITION_EXIT).setLoiteringDelay(if (p.does == Places.Does.FOCUS) STAY else 15_000).build()
            }).build(), intent(ctx)).await()
            null
        } catch (e: Exception) { android.util.Log.w("LockedIn", "places", e); if (e.message?.startsWith("1000") == true) "Turn on the location of the phone, with Google location accuracy." else "The phone cannot watch places now." }
    }

    @SuppressLint("MissingPermission")
    suspend fun here(ctx: Context): Location? = if (Practice.on) (if (canSee(ctx)) Location("practice").apply { latitude = -27.4705; longitude = 153.0260 } else null) else try {
        if (!canSee(ctx)) null else LocationServices.getFusedLocationProviderClient(ctx).let { it.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await() ?: it.lastLocation.await() }
    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; null }

    /** Finds an address. The text goes to the map service of the phone. */
    suspend fun find(ctx: Context, text: String): List<Triple<String, Double, Double>> = withContext(Dispatchers.IO) {
        if (Practice.on) return@withContext listOf(Triple("City library, 1 River Street", -27.4730, 153.0310), Triple("Library cafe, Hill Road", -27.4660, 153.0190))
        @Suppress("DEPRECATION")
        Geocoder(ctx).getFromLocationName(text, 5).orEmpty().map { Triple(it.getAddressLine(0) ?: text, it.latitude, it.longitude) }
    }

    fun came(ctx: Context, id: String) {
        if(App.settings.travel || App.settings.isPaused() || !App.settings.enabled)return
        val s = App.settings; val l = App.lock
        val p = Places.all(s.places).firstOrNull { it.id == id } ?: return
        // After a restart Play services says it again for the place where you still are.
        val (last, at) = l.placeIn.split("|").let { it[0] to (it.getOrNull(1)?.toLongOrNull() ?: 0L) }
        if (last == id && Time.now() - at in 0..12 * 3_600_000L) return
        l.placeIn = "$id|${Time.now()}"
        val blocked = !s.enabled || !s.onboarded || s.isPaused() || Study.on() || Guard.lessonHolding() || Morning.holding() || Night.holding()
        when (Places.arrive(p, Guard.focusActive(), blocked)) {
            Places.Act.START -> { Guard.startFocus(HOURS * 60); l.placeFocus = p.id; tell(ctx, "🎯 Focus is on", "You are here: ${p.name}. It stops when you leave.", stop = true) }
            Places.Act.STOP -> { end(ctx); tell(ctx, "🎯 Focus is off", "You are here: ${p.name}.") }
            Places.Act.NOTHING -> {}
        }
    }

    fun left(ctx: Context, id: String) {
        val l = App.lock
        if (l.placeIn.startsWith("$id|")) l.placeIn = ""
        val p = Places.all(App.settings.places).firstOrNull { it.id == id } ?: return
        if (Places.leave(p, Guard.focusActive(), l.placeFocus) == Places.Act.STOP) { val min = ((Time.now() - l.focusStartedAt) / 60_000).toInt(); end(ctx); tell(ctx, "🎯 Focus is off", "You left ${p.name} after $min min.") }
    }

    /** Leaving after a good time there is a finished session, not one that you broke off. */
    fun end(ctx: Context) {
        val good = Time.now() - App.lock.focusStartedAt >= 25 * 60_000L
        App.lock.placeFocus = ""
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID)
        if (Guard.focusActive()) Guard.endFocus(good, alert = false)
    }

    private fun tell(ctx: Context, title: String, text: String, stop: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 33 && !has(ctx, Manifest.permission.POST_NOTIFICATIONS)) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel("places", "Places", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(ctx, ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_OPEN, "places"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(ctx, "places").setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true)
        if (stop) b.addAction(0, "Stop focus", PendingIntent.getBroadcast(ctx, ID, Intent(ctx, PlaceReceiver::class.java).setAction(PlaceReceiver.STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        nm.notify(ID, b.build())
    }
}

class PlaceReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == STOP) { PlaceWatch.end(ctx); return }
        val e = GeofencingEvent.fromIntent(i) ?: return
        if (e.hasError()) { android.util.Log.w("LockedIn", "places: error ${e.errorCode}"); return }
        e.triggeringGeofences.orEmpty().forEach { if (e.geofenceTransition == Geofence.GEOFENCE_TRANSITION_EXIT) PlaceWatch.left(ctx, it.requestId) else PlaceWatch.came(ctx, it.requestId) }
    }
    companion object { const val MOVED = "com.lockedin.morning.PLACE"; const val STOP = "com.lockedin.morning.PLACE_STOP" }
}
