package com.example.domain

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class DailyGpsFix(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val address: String = "",
    val capturedAt: Long = System.currentTimeMillis(),
    val provider: String = ""
)

object DailyLocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(
        context: Context,
        fallbackAreaLabel: String = "",
        timeoutMs: Long = 5500L
    ): DailyGpsFix? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null

        val now = System.currentTimeMillis()
        val bestLastKnown = findBestLastKnown(lm)

        // If last known fix is very fresh (< 45 seconds) and accurate (< 65m), use immediately
        val freshLocation: Location? = if (
            bestLastKnown != null &&
            (now - bestLastKnown.time) in 0L..45_000L &&
            (!bestLastKnown.hasAccuracy() || bestLastKnown.accuracy <= 65f)
        ) {
            bestLastKnown
        } else {
            val providersToTry = buildList {
                if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    runCatching { lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
                ) {
                    add(0, LocationManager.FUSED_PROVIDER)
                }
            }

            var liveFix: Location? = null
            for (provider in providersToTry) {
                val candidate = withTimeoutOrNull(timeoutMs / providersToTry.size.coerceAtLeast(1)) {
                    requestSingleFix(context, lm, provider)
                }
                if (candidate != null) {
                    liveFix = candidate
                    break
                }
            }
            liveFix ?: bestLastKnown
        }

        if (freshLocation == null) return@withContext null

        val compass = withTimeoutOrNull(850L) { captureCompassHeading(context) }
        val resolvedAddress = reverseGeocodeAddress(
            context = context,
            lat = freshLocation.latitude,
            lng = freshLocation.longitude
        ).ifBlank { fallbackAreaLabel.trim() }

        DailyGpsFix(
            lat = freshLocation.latitude,
            lng = freshLocation.longitude,
            accuracyMeters = if (freshLocation.hasAccuracy()) freshLocation.accuracy else null,
            altitudeMeters = if (freshLocation.hasAltitude() && freshLocation.altitude.isFinite()) {
                freshLocation.altitude
            } else {
                null
            },
            compassDegrees = compass,
            address = resolvedAddress,
            capturedAt = System.currentTimeMillis(),
            provider = freshLocation.provider.orEmpty()
        )
    }

    /**
     * Reads a one-shot magnetic/rotation compass heading (0..359 deg clockwise from North).
     * Uses Android SensorManager without requiring any runtime permissions.
     */
    suspend fun captureCompassHeading(context: Context): Float? = suspendCancellableCoroutine { cont ->
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sm == null) {
            if (cont.isActive) cont.resume(null)
            return@suspendCancellableCoroutine
        }

        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotSensor == null && (accelSensor == null || magSensor == null)) {
            if (cont.isActive) cont.resume(null)
            return@suspendCancellableCoroutine
        }

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeo = false
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (!cont.isActive) return
                val azimuthDeg: Float? = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        normalizeAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasGeo && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            normalizeAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        } else null
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasGeo = true
                        if (hasGravity && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            normalizeAzimuth(Math.toDegrees(orientation[0].toDouble()).toFloat())
                        } else null
                    }
                    else -> null
                }
                if (azimuthDeg != null && azimuthDeg.isFinite()) {
                    runCatching { sm.unregisterListener(this) }
                    if (cont.isActive) cont.resume(azimuthDeg)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        cont.invokeOnCancellation {
            runCatching { sm.unregisterListener(listener) }
        }

        val registered = if (rotSensor != null) {
            runCatching { sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_FASTEST) }.getOrDefault(false)
        } else {
            val a = runCatching { sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_FASTEST) }.getOrDefault(false)
            val m = runCatching { sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_FASTEST) }.getOrDefault(false)
            a && m
        }

        if (!registered) {
            runCatching { sm.unregisterListener(listener) }
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun normalizeAzimuth(deg: Float): Float {
        val m = deg % 360f
        return if (m < 0f) m + 360f else m
    }

    @SuppressLint("MissingPermission")
    private fun findBestLastKnown(lm: LocationManager): Location? {
        val providers = runCatching { lm.getProviders(true) }.getOrNull().orEmpty()
            .ifEmpty { listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER) }
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null) {
                best = loc
            } else {
                val timeDelta = loc.time - best.time
                val isSignificantlyNewer = timeDelta > 60_000L
                val isSignificantlyOlder = timeDelta < -60_000L
                val isMoreAccurate = loc.hasAccuracy() && (!best.hasAccuracy() || loc.accuracy < best.accuracy)
                if (isSignificantlyNewer || (!isSignificantlyOlder && isMoreAccurate)) {
                    best = loc
                }
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val signal = CancellationSignal()
        cont.invokeOnCancellation { runCatching { signal.cancel() } }
        try {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                signal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeAddress(context: Context, lat: Double, lng: Double): String {
        if (!Geocoder.isPresent()) return ""
        return runCatching {
            val geocoder = Geocoder(context, Locale("id", "ID"))
            val results = geocoder.getFromLocation(lat, lng, 1)
            val addr = results?.firstOrNull() ?: return@runCatching ""
            val parts = buildList {
                val thoroughfare = addr.thoroughfare?.trim().orEmpty()
                val subThoroughfare = addr.subThoroughfare?.trim().orEmpty()
                val street = listOf(thoroughfare, subThoroughfare).filter { it.isNotBlank() }.joinToString(" ")
                if (street.isNotBlank()) add(street)
                val subLocality = addr.subLocality?.trim().orEmpty()
                if (subLocality.isNotBlank() && !street.contains(subLocality, ignoreCase = true)) add(subLocality)
                val locality = addr.locality?.trim().orEmpty()
                if (locality.isNotBlank()) add(locality)
                val subAdmin = addr.subAdminArea?.trim().orEmpty()
                if (subAdmin.isNotBlank() && !subAdmin.equals(locality, ignoreCase = true)) add(subAdmin)
                val admin = addr.adminArea?.trim().orEmpty()
                if (admin.isNotBlank() && size < 4) add(admin)
            }
            if (parts.isNotEmpty()) {
                parts.joinToString(", ")
            } else {
                addr.getAddressLine(0)?.trim().orEmpty()
            }
        }.getOrDefault("")
    }

    fun formatCoordinates(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lng)

    fun formatDecimalHemisphere(lat: Double, lng: Double): String {
        val latHem = if (lat >= 0.0) "N" else "S"
        val lngHem = if (lng >= 0.0) "E" else "W"
        return String.format(Locale.US, "%.6f°%s, %.6f°%s", abs(lat), latHem, abs(lng), lngHem)
    }

    fun formatAltitude(altitudeMeters: Double?): String {
        if (altitudeMeters == null || !altitudeMeters.isFinite()) return "—"
        return String.format(Locale.US, "%.1f m", altitudeMeters)
    }

    fun formatCompass(compassDegrees: Float?): String {
        if (compassDegrees == null || !compassDegrees.isFinite()) return "—"
        val norm = normalizeAzimuth(compassDegrees)
        val deg = norm.roundToInt() % 360
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((norm + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
        return "${deg}° ${dirs[idx]}"
    }

    fun buildVerificationCode(capturedAt: Long, lat: Double?, lng: Double?): String {
        val seed = "M245|${capturedAt}|${lat ?: 0.0}|${lng ?: 0.0}"
        return runCatching {
            val bytes = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
            val alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
            buildString(14) {
                for (i in 0 until 14) {
                    val idx = (bytes[i].toInt() and 0xFF) % alphabet.length
                    append(alphabet[idx])
                }
            }
        }.getOrDefault("M245VERIFIED01")
    }

    fun formatDms(lat: Double, lng: Double): String {
        fun toDms(value: Double, posHem: String, negHem: String): String {
            val hem = if (value >= 0) posHem else negHem
            val absVal = abs(value)
            val deg = absVal.toInt()
            val minFull = (absVal - deg) * 60.0
            val min = minFull.toInt()
            val sec = ((minFull - min) * 60.0).toInt()
            return "${deg}°${min}'${sec}\"$hem"
        }
        return "${toDms(lat, "N", "S")} ${toDms(lng, "E", "W")}"
    }

    fun googleMapsUrl(lat: Double, lng: Double): String =
        String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)

    fun formatAccuracy(accuracyMeters: Float?): String {
        if (accuracyMeters == null || !accuracyMeters.isFinite() || accuracyMeters <= 0f) return ""
        return "±${accuracyMeters.toInt().coerceAtLeast(1)}m"
    }

    fun formatStampDateTime(
        capturedAt: Long,
        fallbackIsoDate: String,
        fallbackTimeHm: String
    ): String {
        val tzShort = shortIndonesianZone()
        if (capturedAt > 0L) {
            return runCatching {
                val fmt = SimpleDateFormat("EEE, dd MMM yyyy • HH:mm", Locale("id", "ID"))
                "${fmt.format(Date(capturedAt))} $tzShort".trim()
            }.getOrElse {
                "${DailyActivityAnalytics.formatDateIndo(fallbackIsoDate)} • ${fallbackTimeHm.ifBlank { "--:--" }}"
            }
        }
        val dateStr = DailyActivityAnalytics.formatDateIndo(fallbackIsoDate)
        val timeStr = fallbackTimeHm.ifBlank { "--:--" }
        return "$dateStr • $timeStr $tzShort".trim()
    }

    private fun shortIndonesianZone(): String {
        val offsetHours = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3_600_000
        return when (offsetHours) {
            7 -> "WIB"
            8 -> "WITA"
            9 -> "WIT"
            else -> TimeZone.getDefault().getDisplayName(false, TimeZone.SHORT, Locale.US)
        }
    }
}
