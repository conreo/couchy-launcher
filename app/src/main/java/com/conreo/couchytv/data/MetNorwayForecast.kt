package com.conreo.couchytv.data

import com.conreo.couchytv.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.Buffer
import java.io.File
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private const val MET_FORECAST = "https://api.met.no/weatherapi/locationforecast/2.0/compact"
private const val MIN_CACHE_SECONDS = 3L * 60 * 60
private const val MAX_RESPONSE_BYTES = 512L * 1024
private val metJson = Json { ignoreUnknownKeys = true }

internal class MetNorwayForecast(cacheDir: File) {
    private val client = OkHttpClient.Builder()
        .cache(Cache(cacheDir, 4L * 1024 * 1024))
        .callTimeout(8, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if ((!response.isSuccessful && response.code != 304) || response.cacheControl.noStore ||
                response.request.url.host != "api.met.no"
            ) return@addNetworkInterceptor response
            // The product requires at least three hours between identical requests outside the Nordics.
            val expires = metHttpDate(response.header("Expires"))
            val receivedAt = response.receivedResponseAtMillis
            val serverDate = metHttpDate(response.header("Date"))
            val ageSeconds = maxOf(0L, serverDate?.let { (receivedAt - it + 999) / 1000 } ?: 0L,
                response.header("Age")?.toLongOrNull()?.coerceIn(0, Int.MAX_VALUE.toLong()) ?: 0L)
            val freshness = maxOf(MIN_CACHE_SECONDS, expires?.let { (it - receivedAt + 999) / 1000 } ?: 0L)
            val maxAge = maxOf(freshness + ageSeconds, response.cacheControl.maxAgeSeconds.toLong())
            response.newBuilder().header("Cache-Control", "max-age=$maxAge")
                .removeHeader("Pragma")
                .apply { if (response.header("Last-Modified") != null) removeHeader("ETag") }
                .build()
        }.build()

    private var retryAt = 0L

    /** Serialized by WeatherClient. Cache keys are coordinate-only, so changing units reuses data. */
    fun fetch(lat: Double, lon: Double, unit: Int, now: Long, zone: ZoneId): WeatherData? {
        if (now < retryAt) return null
        val request = Request.Builder().url(metForecastUrl(lat, lon))
            .header("User-Agent", "CouchyLauncher/${BuildConfig.VERSION_NAME} github.com/dikodahan/couchy-launcher")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                BetaDiagnostics.event("MET Norway forecast HTTP ${response.code} network=${response.networkResponse != null}")
                if (!response.isSuccessful) {
                    val retryAfter = response.header("Retry-After")
                    val retrySeconds = retryAfter?.toLongOrNull()?.coerceIn(0, 86_400)
                        ?: metHttpDate(retryAfter)?.let { ((it - now) / 1000).coerceIn(0, 86_400) }
                    val minimum = if (response.code == 429) MIN_CACHE_SECONDS else 5 * 60L
                    retryAt = now + maxOf(minimum, retrySeconds ?: 0) * 1000
                    return@use null
                }
                val source = response.body?.source() ?: return@use null
                val buffer = Buffer()
                while (buffer.size <= MAX_RESPONSE_BYTES) {
                    if (source.read(buffer, minOf(8192, MAX_RESPONSE_BYTES + 1 - buffer.size)) == -1L) break
                }
                if (buffer.size > MAX_RESPONSE_BYTES) return@use null
                decodeMetForecast(buffer.readUtf8(), unit, now, zone, response.receivedResponseAtMillis)
            }
        }.getOrElse { error ->
            BetaDiagnostics.failure("MET Norway forecast", error)
            retryAt = now + 5 * 60_000L
            null
        }
    }
}

private fun metHttpDate(header: String?): Long? = header?.let {
    runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
}

internal fun metForecastUrl(lat: Double, lon: Double): String {
    fun coordinate(value: Double) = value.toBigDecimal().setScale(2, RoundingMode.DOWN)
        .stripTrailingZeros().toPlainString()
    return "$MET_FORECAST?lat=${coordinate(lat)}&lon=${coordinate(lon)}"
}

@Serializable
private data class MetResponse(val properties: Properties) {
    @Serializable data class Properties(val timeseries: List<Entry>)
    @Serializable data class Entry(val time: String, val data: Data)
    @Serializable data class Data(
        val instant: Snapshot,
        @SerialName("next_1_hours") val nextHour: Period? = null,
        @SerialName("next_6_hours") val nextSixHours: Period? = null,
        @SerialName("next_12_hours") val nextTwelveHours: Period? = null,
    )
    @Serializable data class Snapshot(val details: Details)
    @Serializable data class Details(@SerialName("air_temperature") val temperature: Double? = null)
    @Serializable data class Period(val summary: Summary? = null)
    @Serializable data class Summary(@SerialName("symbol_code") val symbol: String? = null)
}

private fun metIcon(symbol: String): WeatherIconKind = when {
    "thunder" in symbol -> WeatherIconKind.Storm
    "snow" in symbol || "sleet" in symbol -> WeatherIconKind.Snow
    "rain" in symbol -> WeatherIconKind.Rain
    symbol.startsWith("fog") -> WeatherIconKind.Fog
    symbol.startsWith("partlycloudy") || symbol.startsWith("fair") -> WeatherIconKind.PartlyCloudy
    symbol.startsWith("clearsky") -> WeatherIconKind.Clear
    else -> WeatherIconKind.Cloudy
}

internal fun decodeMetForecast(
    body: String,
    unit: Int,
    now: Long,
    zone: ZoneId,
    fetchedAt: Long = now,
): WeatherData? {
    val forecast = runCatching { metJson.decodeFromString<MetResponse>(body) }.getOrNull() ?: return null
    val clock = Instant.ofEpochMilli(now).atZone(zone)
    data class Point(val dateTime: ZonedDateTime, val temperature: Double, val kind: WeatherIconKind, val isDay: Boolean)
    val points = forecast.properties.timeseries.mapNotNull { entry ->
        val instant = runCatching { Instant.parse(entry.time) }.getOrNull() ?: return@mapNotNull null
        val celsius = entry.data.instant.details.temperature?.takeIf { it.isFinite() } ?: return@mapNotNull null
        val symbol = sequenceOf(entry.data.nextHour, entry.data.nextSixHours, entry.data.nextTwelveHours)
            .firstNotNullOfOrNull { it?.summary?.symbol }.orEmpty()
        val temp = if (unit == 1) celsius * 1.8 + 32.0 else celsius
        Point(instant.atZone(zone), temp, metIcon(symbol), !symbol.endsWith("_night"))
    }.sortedBy { it.dateTime }.distinctBy { it.dateTime }
    val current = points.lastOrNull { !it.dateTime.isAfter(clock) }
        ?: points.firstOrNull() ?: return null
    if (current.dateTime.isBefore(clock.minusHours(6)) || current.dateTime.isAfter(clock.plusHours(1))) return null
    val days = points.filter { !it.dateTime.toLocalDate().isBefore(clock.toLocalDate()) }
        .groupBy { it.dateTime.toLocalDate() }.entries.take(7).map { (date, samples) ->
            DailyForecast(date.toString(), samples.minOf { it.temperature }, samples.maxOf { it.temperature },
                samples.maxOf { it.kind })
        }
    val hours = points.asSequence().filter { it.dateTime.isAfter(clock) && !it.dateTime.isAfter(clock.plusHours(6)) }
        .take(6).map { HourlyForecast(it.dateTime.toLocalTime(), it.temperature, it.kind, -1, it.isDay) }.toList()
    val today = days.firstOrNull { it.date == clock.toLocalDate().toString() }
    return WeatherData(current.temperature, today?.low ?: current.temperature, today?.high ?: current.temperature,
        current.kind, fetchedAt, days, hours, current.isDay, current.dateTime.toLocalDateTime(), WeatherProvider.MetNorway)
}
