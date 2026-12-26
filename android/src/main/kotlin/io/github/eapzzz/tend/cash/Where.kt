package io.github.eapzzz.tend.cash

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** A position for the open screen only; nothing stores it. */
data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val at: Long) {
    /** Too vague for minutes: shown as an estimate. */
    val vague get() = accuracy > 150
}

object Where {
    fun allowed(context: Context) = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun precise(context: Context) = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun on(context: Context) = context.getSystemService(LocationManager::class.java).isLocationEnabled

    /** Position while collected, starting with a recent known one. Stops the receiver with the collector. */
    @SuppressLint("MissingPermission")
    fun fixes(context: Context): Flow<Fix> = callbackFlow {
        val manager = context.getSystemService(LocationManager::class.java)
        if (!allowed(context)) { close(); return@callbackFlow }
        fun send(l: Location) { trySend(Fix(l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else 500f, l.time)) }
        val names = manager.allProviders
        // The fused provider weighs satellites, Wi-Fi and cells itself; without it both are asked.
        val providers = if (LocationManager.FUSED_PROVIDER in names) listOf(LocationManager.FUSED_PROVIDER)
        else listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in names }
        providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            ?.takeIf { System.currentTimeMillis() - it.time < 5 * 60_000 }?.let(::send)
        val listener = LocationListener { send(it) }
        val request = LocationRequest.Builder(2_000).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).setMinUpdateDistanceMeters(3f).build()
        providers.forEach { runCatching { manager.requestLocationUpdates(it, request, context.mainExecutor, listener) } }
        awaitClose { manager.removeUpdates(listener) }
    }.conflate()

    /** Which way the phone points, in degrees from north, smoothed. */
    fun heading(context: Context): Flow<Float> = callbackFlow {
        val sensors = context.getSystemService(SensorManager::class.java)
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensor == null) { close(); return@callbackFlow }
        val matrix = FloatArray(9); val angles = FloatArray(3)
        var smooth: Float? = null; var sent = 999f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, e.values)
                SensorManager.getOrientation(matrix, angles)
                val now = Math.toDegrees(angles[0].toDouble()).toFloat()
                val before = smooth ?: now
                val next = before + turn(before, now) * 0.2f
                smooth = next
                if (kotlin.math.abs(turn(sent, next)) > 1.5f) { sent = next; trySend(next) }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sensors.unregisterListener(listener) }
    }.conflate()

    /** The shorter way round from one bearing to another. */
    fun turn(from: Float, to: Float): Float = ((to - from) % 360 + 540) % 360 - 180
}
