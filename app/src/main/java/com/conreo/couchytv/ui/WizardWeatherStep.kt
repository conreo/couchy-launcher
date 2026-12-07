package com.conreo.couchytv.ui

import android.text.BidiFormatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.WEATHER_SRC_GEOIP
import com.conreo.couchytv.data.WEATHER_SRC_LATLONG
import com.conreo.couchytv.data.WEATHER_SRC_ZIP
import com.conreo.couchytv.data.WeatherLocation
import com.conreo.couchytv.data.WeatherRepository
import com.conreo.couchytv.data.WeatherRequest
import com.conreo.couchytv.data.withWeatherLocation
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class WizardWeatherDraft(
    val enabled: Boolean,
    val source: Int,
    val latitude: Double?,
    val longitude: Double?,
    val city: String,
    val zip: String,
    val country: String,
    val display: Int,
    val unit: Int? = null,
    val ipLocation: WeatherLocation? = null,
    val ipFailed: Boolean = false,
) {
    val location: WeatherLocation?
        get() = when (source) {
            WEATHER_SRC_GEOIP -> ipLocation
            WEATHER_SRC_LATLONG -> {
                if (latitude == null || longitude == null) null
                else WeatherLocation(latitude, longitude, city).takeIf(WeatherLocation::isValid)
            }
            else -> null
        }

    fun applyTo(config: LauncherConfig): LauncherConfig {
        if (!enabled) return config.copy(weatherEnabled = false)
        val updated = config.copy(
            weatherEnabled = true,
            weatherLocationSource = source,
            weatherCityLabel = if (source == WEATHER_SRC_ZIP) "" else config.weatherCityLabel,
            weatherZip = zip,
            weatherCountry = country,
            weatherDisplay = display,
            weatherUnit = unit ?: config.weatherUnit,
        )
        // An IP lookup supplies a confirmed fixed location for subsequent forecast requests.
        return location?.let(updated::withWeatherLocation) ?: updated
    }

    fun canContinue(config: LauncherConfig): Boolean = !enabled || when (source) {
        WEATHER_SRC_ZIP -> WeatherRequest.from(applyTo(config)) != null
        else -> location != null
    }

    companion object {
        fun from(config: LauncherConfig, useInitialIpLocation: Boolean): WizardWeatherDraft {
            val hasCoordinates = config.weatherCityLabel.isNotBlank() ||
                config.weatherLat != 0.0 || config.weatherLon != 0.0 ||
                (config.weatherEnabled && config.weatherLocationSource == WEATHER_SRC_LATLONG)
            return WizardWeatherDraft(
                config.weatherEnabled,
                if (useInitialIpLocation && !config.weatherEnabled) WEATHER_SRC_GEOIP
                else config.weatherLocationSource.coerceIn(WEATHER_SRC_GEOIP, WEATHER_SRC_ZIP),
                config.weatherLat.takeIf { hasCoordinates },
                config.weatherLon.takeIf { hasCoordinates },
                config.weatherCityLabel,
                config.weatherZip,
                config.weatherCountry,
                config.weatherDisplay,
            )
        }
    }
}

private enum class WeatherField(val label: Int) {
    Latitude(R.string.weather_lat), Longitude(R.string.weather_lon),
    PostalCode(R.string.weather_zip), Country(R.string.weather_country),
}

@Composable
internal fun WizardWeatherStep(
    config: LauncherConfig,
    useInitialIpLocation: Boolean,
    onBack: () -> Unit,
    onSave: suspend (WizardWeatherDraft) -> Unit,
    draft: WizardWeatherDraft?,
    onPreview: (WizardWeatherDraft) -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selection by remember { mutableStateOf(draft ?: WizardWeatherDraft.from(config, useInitialIpLocation)) }
    var findingCity by remember { mutableStateOf(false) }
    var editField by remember { mutableStateOf<WeatherField?>(null) }
    var saving by remember { mutableStateOf(false) }
    val lookupIp = selection.enabled && selection.source == WEATHER_SRC_GEOIP &&
        selection.ipLocation == null && !selection.ipFailed
    val canContinue = selection.canContinue(config)

    LaunchedEffect(selection) { onPreview(selection) }
    LaunchedEffect(lookupIp) {
        if (lookupIp) {
            val detected = withContext(Dispatchers.IO) { WeatherRepository.previewIpLocation() }
            selection = selection.copy(ipLocation = detected, ipFailed = detected == null)
        }
    }

    BackHandler(enabled = saving) {}
    val focus = initialFocus()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.item_weather), style = MaterialTheme.typography.titleLarge, color = Color.White)
        if (selection.enabled && selection.source == WEATHER_SRC_GEOIP) {
            Text(stringResource(R.string.weather_geoip_notice), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
        WizardOption(R.string.weather_enable, selection.enabled, Modifier.focusRequester(focus)) {
            if (!saving) selection = selection.copy(enabled = !selection.enabled)
        }
        if (selection.enabled) {
            WizardSelector(
                R.string.weather_source,
                listOf(R.string.weather_src_geoip, R.string.weather_src_latlong, R.string.weather_src_zip),
                selection.source,
            ) { if (!saving) selection = selection.copy(source = it) }
            SettingsItem(
                onClick = { findingCity = true },
                enabled = !saving,
                headlineContent = { Text(stringResource(R.string.weather_find_city)) },
                supportingContent = { Text(stringResource(R.string.weather_find_city_sub)) },
            )
            when (selection.source) {
                WEATHER_SRC_LATLONG -> {
                    WizardWeatherField(WeatherField.Latitude, selection.latitude?.toString().orEmpty(), saving) { editField = it }
                    WizardWeatherField(WeatherField.Longitude, selection.longitude?.toString().orEmpty(), saving) { editField = it }
                }
                WEATHER_SRC_ZIP -> {
                    WizardWeatherField(WeatherField.PostalCode, selection.zip, saving) { editField = it }
                    WizardWeatherField(WeatherField.Country, selection.country.ifBlank { "US" }, saving) { editField = it }
                }
            }
            val location = selection.location
            if (location != null) {
                val label = location.label.ifBlank { "${location.latitude}, ${location.longitude}" }
                val bidi = BidiFormatter.getInstance(context.resources.configuration.locales[0])
                Text(stringResource(R.string.weather_ip_city, bidi.unicodeWrap(label)), style = MaterialTheme.typography.bodyMedium)
            } else if (selection.source == WEATHER_SRC_GEOIP) {
                Text(
                    stringResource(if (lookupIp) R.string.wizard_weather_locating else R.string.wizard_weather_ip_missing),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            WizardSelector(
                R.string.weather_unit, listOf(R.string.weather_celsius, R.string.weather_fahrenheit),
                selection.unit ?: config.weatherUnit,
            ) { if (!saving) selection = selection.copy(unit = it) }
            WizardSelector(
                R.string.weather_display,
                listOf(R.string.weather_display_icon, R.string.weather_display_temp, R.string.weather_display_lowhigh),
                selection.display,
            ) { if (!saving) selection = selection.copy(display = it) }
        }
        WizardNavigation(back = { if (!saving) onBack() }, nextEnabled = !saving && canContinue) {
            if (!saving) {
                saving = true
                val confirmed = selection
                scope.launch {
                    try {
                        onSave(confirmed)
                        onNext()
                    } catch (_: IOException) {
                        Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                    } finally {
                        saving = false
                    }
                }
            }
        }
    }
    if (findingCity) {
        WeatherCityPicker(
            onDismiss = { findingCity = false },
            onSelect = { city ->
                val location = city.toLocation()
                selection = selection.copy(
                    source = WEATHER_SRC_LATLONG, latitude = location.latitude, longitude = location.longitude,
                    city = location.label,
                )
                findingCity = false
            },
        )
    }
    editField?.let { field ->
        TextEntryDialog(
            title = stringResource(field.label),
            initial = when (field) {
                WeatherField.Latitude -> selection.latitude?.toString().orEmpty()
                WeatherField.Longitude -> selection.longitude?.toString().orEmpty()
                WeatherField.PostalCode -> selection.zip
                WeatherField.Country -> selection.country.ifBlank { "US" }
            },
            onSave = { input ->
                val value = input.trim()
                val number = value.toDoubleOrNull()
                val updated = when (field) {
                    WeatherField.Latitude -> number?.takeIf { it in -90.0..90.0 }?.let { selection.copy(latitude = it, city = "") }
                    WeatherField.Longitude -> number?.takeIf { it in -180.0..180.0 }?.let { selection.copy(longitude = it, city = "") }
                    WeatherField.PostalCode -> value.takeIf { it.length in 1..32 && it.none(Char::isISOControl) }
                        ?.let { selection.copy(zip = it) }
                    WeatherField.Country -> value.takeIf { it.matches(Regex("[A-Za-z]{2}")) }
                        ?.let { selection.copy(country = it.uppercase(Locale.ROOT)) }
                }
                if (updated != null) {
                    selection = updated
                    editField = null
                } else Actions.toast(context, context.getString(R.string.weather_invalid_input))
            },
            onDismiss = { editField = null },
        )
    }
}

@Composable
private fun WizardWeatherField(field: WeatherField, value: String, saving: Boolean, onEdit: (WeatherField) -> Unit) {
    SettingsItem(
        onClick = { onEdit(field) },
        enabled = !saving,
        headlineContent = { Text(stringResource(field.label)) },
        supportingContent = { Text(value.ifBlank { stringResource(R.string.weather_not_set) }) },
    )
}
