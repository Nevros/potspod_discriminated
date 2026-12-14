package com.example.data.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class WeatherPoint(
    val outTempF: Double,
    val humidity: Double,
    val pressure: Double
)

data class CurrentWeatherState(
    val tempF: Double? = null,
    val humidity: Double? = null,
    val pressureHpa: Double? = null,
    val pressureDelta6h: Double? = null,
    val pressureDelta24h: Double? = null,
    val lastUpdatedMs: Long? = null,
    val statusNote: String = "Tap weather card to enable local pressure"
)

class WeatherRepository(private val context: Context) {

    private val api: OpenMeteoApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)
    }

    private val hourlyWxMap = ConcurrentHashMap<Long, WeatherPoint>()

    private val _currentWeather = MutableStateFlow(CurrentWeatherState())
    val currentWeather: StateFlow<CurrentWeatherState> = _currentWeather.asStateFlow()

    fun lookupForTimestamp(tsMs: Long): WeatherPoint? {
        val hourKey = tsMs / 3_600_000L
        return hourlyWxMap[hourKey] ?: hourlyWxMap[hourKey - 1L]
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchLocalWeather(hasLocationPermission: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!hasLocationPermission) {
            _currentWeather.value = _currentWeather.value.copy(
                statusNote = "Enable Location for barometric weather"
            )
            return@withContext false
        }

        val location = resolveLocation()
        if (location == null) {
            _currentWeather.value = _currentWeather.value.copy(
                statusNote = "Waiting for device location fix…"
            )
            return@withContext false
        }

        return@withContext try {
            val lat = String.format(Locale.US, "%.4f", location.latitude)
            val lon = String.format(Locale.US, "%.4f", location.longitude)
            val response = api.fetchForecast(latitude = lat, longitude = lon)

            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }

            response.hourly?.let { hourly ->
                hourly.time.forEachIndexed { idx, isoStr ->
                    val parsedMs = runCatching { isoFormat.parse(isoStr)?.time }.getOrNull()
                    val t = hourly.temperature2m.getOrNull(idx)
                    val h = hourly.relativeHumidity2m.getOrNull(idx)
                    val p = hourly.pressureMsl.getOrNull(idx)
                    if (parsedMs != null && t != null && h != null && p != null) {
                        val hrEpoch = parsedMs / 3_600_000L
                        hourlyWxMap[hrEpoch] = WeatherPoint(outTempF = t, humidity = h, pressure = p)
                    }
                }
            }

            val nowHr = System.currentTimeMillis() / 3_600_000L
            val currentP = response.current?.pressureMsl ?: hourlyWxMap[nowHr]?.pressure
            val p6hAgo = hourlyWxMap[nowHr - 6L]?.pressure
            val p24hAgo = hourlyWxMap[nowHr - 24L]?.pressure

            _currentWeather.value = CurrentWeatherState(
                tempF = response.current?.temperature2m,
                humidity = response.current?.relativeHumidity2m,
                pressureHpa = currentP,
                pressureDelta6h = if (currentP != null && p6hAgo != null) currentP - p6hAgo else null,
                pressureDelta24h = if (currentP != null && p24hAgo != null) currentP - p24hAgo else null,
                lastUpdatedMs = System.currentTimeMillis(),
                statusNote = if (currentP != null) {
                    String.format(Locale.US, "Pressure: %.1f hPa", currentP)
                } else {
                    "Weather updated"
                }
            )
            true
        } catch (e: Exception) {
            _currentWeather.value = _currentWeather.value.copy(
                statusNote = "Weather sync paused (${e.localizedMessage ?: "offline"})"
            )
            false
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveLocation(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        val lastKnown = providers
            .mapNotNull { provider ->
                runCatching {
                    if (manager.isProviderEnabled(provider)) manager.getLastKnownLocation(provider) else null
                }.getOrNull()
            }
            .maxByOrNull { it.time }

        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 30 * 60 * 1000L) {
            return lastKnown
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = providers.firstOrNull { p ->
                runCatching { manager.isProviderEnabled(p) }.getOrDefault(false)
            }
            if (activeProvider != null) {
                val fresh = withTimeoutOrNull(6_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        runCatching {
                            manager.getCurrentLocation(
                                activeProvider,
                                null,
                                context.mainExecutor
                            ) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }
        return lastKnown
    }
}
