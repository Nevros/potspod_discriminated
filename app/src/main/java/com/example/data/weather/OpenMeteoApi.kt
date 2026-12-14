package com.example.data.weather

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    @Json(name = "current") val current: OpenMeteoCurrent? = null,
    @Json(name = "hourly") val hourly: OpenMeteoHourly? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrent(
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Double? = null,
    @Json(name = "pressure_msl") val pressureMsl: Double? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoHourly(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: List<Double?> = emptyList(),
    @Json(name = "pressure_msl") val pressureMsl: List<Double?> = emptyList()
)

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun fetchForecast(
        @Query("latitude") latitude: String,
        @Query("longitude") longitude: String,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,pressure_msl",
        @Query("hourly") hourly: String = "temperature_2m,relative_humidity_2m,pressure_msl",
        @Query("temperature_unit") temperatureUnit: String = "fahrenheit",
        @Query("past_days") pastDays: Int = 7,
        @Query("forecast_days") forecastDays: Int = 1
    ): OpenMeteoResponse
}
