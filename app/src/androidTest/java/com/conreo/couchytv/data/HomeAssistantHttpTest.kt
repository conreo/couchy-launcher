package com.conreo.couchytv.data

import android.graphics.Bitmap
import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class HomeAssistantHttpTest {
    @Test fun exchangesAndRefreshesCredentialsAndControlsDeviceOverHttp() = runBlocking<Unit> {
        assertFalse(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted("example.org"))
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5_000
            val server = requireNotNull(homeAssistantUrl("http://127.0.0.1:${listener.localPort}/ha"))
            val executor = Executors.newSingleThreadExecutor()
            try {
                val fixture = executor.submit {
                    respond(listener, "POST /ha/auth/token", contains = "grant_type=authorization_code",
                        json = """{"access_token":"first","refresh_token":"refresh"}""")
                    respond(listener, "POST /ha/auth/token", contains = "refresh_token=refresh",
                        json = """{"access_token":"access","expires_in":1800}""")
                    respond(listener, "GET /ha/api/states", bearer = "access",
                        json = """[
                            {"entity_id":"light.test","state":"off","attributes":{"icon":"mdi:ceiling-light"}},
                            {"entity_id":"climate.hall","state":"heat","attributes":{"current_temperature":20,"temperature":21,"min_temp":10,"max_temp":30,"target_temp_step":0.5,"temperature_unit":"°C"}},
                            {"entity_id":"climate.range","state":"heat_cool","attributes":{"target_temp_low":19,"target_temp_high":24,"min_temp":10,"max_temp":30,"target_temp_step":0.5,"supported_features":3,"hvac_modes":["off","heat","cool","heat_cool"]}},
                            {"entity_id":"light.dimmer","state":"on","attributes":{"supported_color_modes":["brightness"],"brightness":128}},
                            {"entity_id":"light.onoff","state":"on","attributes":{"supported_color_modes":["onoff"]}},
                            {"entity_id":"switch.outlet","state":"off","attributes":{"device_class":"outlet"}},
                            {"entity_id":"cover.curtain","state":"open","attributes":{"device_class":"curtain","supported_features":11,"current_position":65}},
                            {"entity_id":"cover.shade","state":"closed","attributes":{"device_class":"shade","supported_features":3}},
                            {"entity_id":"cover.garage","state":"closed","attributes":{"device_class":"garage","supported_features":11}},
                            {"entity_id":"sensor.outlet_power","state":"12.5","attributes":{"unit_of_measurement":"W"}},
                            {"entity_id":"binary_sensor.motion","state":"on","attributes":{"device_class":"motion"}}
                        ]""")
                    respond(listener, "POST /ha/api/services/light/turn_on", bearer = "access",
                        contains = """{"entity_id":"light.test"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/climate/set_temperature", bearer = "access",
                        contains = """{"entity_id":"climate.hall","temperature":21.5}""", json = "[]")
                    respond(listener, "POST /ha/api/services/climate/set_temperature", bearer = "access",
                        contains = """{"entity_id":"climate.range","target_temp_low":19.5,"target_temp_high":25.0}""", json = "[]")
                    respond(listener, "POST /ha/api/services/climate/set_hvac_mode", bearer = "access",
                        contains = """{"entity_id":"climate.range","hvac_mode":"cool"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/light/turn_on", bearer = "access",
                        contains = """{"entity_id":"light.dimmer","brightness_pct":60}""", json = "[]")
                    respond(listener, "POST /ha/api/services/light/turn_off", bearer = "access",
                        contains = """{"entity_id":"light.dimmer"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/light/turn_on", bearer = "access",
                        contains = """{"entity_id":"light.dimmer"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/switch/turn_on", bearer = "access",
                        contains = """{"entity_id":"switch.outlet"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/switch/turn_off", bearer = "access",
                        contains = """{"entity_id":"switch.outlet"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/cover/open_cover", bearer = "access",
                        contains = """{"entity_id":"cover.curtain"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/cover/stop_cover", bearer = "access",
                        contains = """{"entity_id":"cover.curtain"}""", json = "[]")
                    respond(listener, "POST /ha/api/services/cover/close_cover", bearer = "access",
                        contains = """{"entity_id":"cover.shade"}""", json = "[]")
                }
                val credential = HomeAssistant.exchange(server, "http://127.0.0.1/", "code", "verifier")
                assertEquals(server.toString(), credential.server)
                val home = HomeAssistant(server, credential)
                val entities = home.entities().associateBy(HomeEntity::id)
                val light = entities.getValue("light.test")
                assertEquals("ceiling-light", light.iconName)
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                val icons = IconLibrary.loadHomeAssistant(context)
                val icon = requireNotNull(icons.find(requireNotNull(light.iconName)))
                assertEquals(96, icon.render(96).width)
                home.operate(light)
                val thermostat = entities.getValue("climate.hall")
                assertEquals(20.0, thermostat.currentTemperature)
                assertEquals("°C", thermostat.temperatureUnit)
                val control = requireNotNull(thermostat.temperatureControl)
                assertEquals(30.0, control.adjust(30.0, 1), 0.0)
                home.setTemperature(thermostat, control.adjust(control.target, 1))
                val dualThermostat = entities.getValue("climate.range")
                assertEquals(null, dualThermostat.temperatureControl)
                assertTrue(dualThermostat.temperatureRange != null)
                assertTrue(runCatching { home.setTemperatureRange(dualThermostat, 26.0, 25.0) }.exceptionOrNull() is IllegalArgumentException)
                home.setTemperatureRange(dualThermostat, 19.5, 25.0)
                home.setHvacMode(dualThermostat, HomeHvacMode.Cool)
                val dimmer = entities.getValue("light.dimmer")
                assertEquals(50, dimmer.brightnessPercent)
                assertFalse(entities.getValue("light.onoff").supportsBrightness)
                assertTrue(runCatching { home.setLightBrightness(dimmer, 65) }.exceptionOrNull() is IllegalArgumentException)
                home.setLightBrightness(dimmer, 60)
                home.operate(dimmer)
                home.operate(dimmer.copy(state = "off"))
                val outlet = entities.getValue("switch.outlet")
                assertEquals("outlet", outlet.deviceClass)
                assertEquals(96, requireNotNull(icons.find("power-socket")).render(96).width)
                home.operate(outlet)
                home.operate(outlet.copy(state = "on"))
                val curtain = entities.getValue("cover.curtain")
                val shade = entities.getValue("cover.shade")
                assertEquals(65, curtain.coverPosition)
                assertFalse(shade.supportsCoverAction(HomeCoverAction.Stop))
                assertFalse(entities.containsKey("cover.garage"))
                home.operateCover(curtain, HomeCoverAction.Open)
                home.operateCover(curtain, HomeCoverAction.Stop)
                home.operateCover(shade, HomeCoverAction.Close)
                val sensor = entities.getValue("sensor.outlet_power")
                assertEquals("12.5", sensor.reading)
                assertEquals("W", sensor.unitOfMeasurement)
                val binary = entities.getValue("binary_sensor.motion")
                assertTrue(binary.isSensor && binary.isOn)
                for (readOnly in listOf(sensor, binary)) {
                    val error = runCatching { home.operate(readOnly) }.exceptionOrNull()
                    assertTrue(error is IllegalArgumentException)
                }
                fixture.get(5, TimeUnit.SECONDS)
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test fun roomNamesAreOptionalCachedAndFallBackWhenUnavailable() = runBlocking<Unit> {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5_000
            val url = requireNotNull(homeAssistantUrl("http://127.0.0.1:${listener.localPort}"))
            val home = HomeAssistant(url, HomeAssistantCredential(url.toString(), "http://127.0.0.1/", "refresh"))
            val executor = Executors.newSingleThreadExecutor()
            val states = """[
                {"entity_id":"light.ceiling","state":"on","attributes":{"friendly_name":"Ceiling light"}},
                {"entity_id":"light.lamp","state":"off","attributes":{"friendly_name":"Kitchen lamp"}},
                {"entity_id":"switch.plug","state":"off","attributes":{"friendly_name":"Plug"}}
            ]"""
            try {
                val fixture = executor.submit {
                    respond(listener, "POST /auth/token", json = """{"access_token":"access"}""")
                    respond(listener, "GET /api/states", bearer = "access", json = states)
                    respond(listener, "GET /api/states", bearer = "access", json = states)
                    respond(listener, "POST /api/template", bearer = "access", contains = "area_name(id)",
                        json = """{"light.ceiling":"Kitchen","light.lamp":"Kitchen","switch.plug":null}""")
                    respond(listener, "GET /api/states", bearer = "access", json = states)
                    respond(listener, "GET /api/states", bearer = "access", json = states)
                    val added = states.trimEnd().dropLast(1) + """, {"entity_id":"light.hall","state":"on"}]"""
                    respond(listener, "GET /api/states", bearer = "access", json = added)
                    respond(listener, "POST /api/template", bearer = "access", json = "{}", status = "403 Forbidden")
                }
                assertEquals("Ceiling light", home.entities().first { it.id == "light.ceiling" }.displayName)
                val names = home.entities(includeRoomName = true).associate { it.id to it.displayName }
                assertEquals("Kitchen · Ceiling light", names["light.ceiling"])
                assertEquals("Kitchen lamp", names["light.lamp"])
                assertEquals("Plug", names["switch.plug"])
                assertEquals(names, home.entities(includeRoomName = true).associate { it.id to it.displayName })
                val grouped = home.entities(loadRooms = true).first { it.id == "light.ceiling" }
                assertEquals("Kitchen", grouped.roomName)
                assertEquals("Ceiling light", grouped.displayName)
                assertEquals("Ceiling light", home.entities(includeRoomName = true).first { it.id == "light.ceiling" }.displayName)
                fixture.get(5, TimeUnit.SECONDS)
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test fun cameraSnapshotsUseThePairedConnectionAndDecodeImages() = runBlocking<Unit> {
        val image = ByteArrayOutputStream().use { output ->
            val bitmap = Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888)
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
            output.toByteArray()
        }
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            listener.soTimeout = 5_000
            val server = requireNotNull(homeAssistantUrl("http://127.0.0.1:${listener.localPort}/ha"))
            val home = HomeAssistant(server, HomeAssistantCredential(server.toString(), "http://127.0.0.1/", "refresh"))
            val executor = Executors.newSingleThreadExecutor()
            try {
                val fixture = executor.submit {
                    respond(listener, "POST /ha/auth/token", json = """{"access_token":"access"}""")
                    respond(listener, "GET /ha/api/states", bearer = "access",
                        json = """[{"entity_id":"camera.porch","state":"idle"}]""")
                    respond(listener, "POST /ha/api/template", bearer = "access", contains = "device_entities(device)",
                        json = """{"camera.porch":["camera.porch","event.doorbell"]}""")
                    respond(listener, "GET /ha/api/states/event.doorbell", bearer = "access",
                        json = """{"entity_id":"event.doorbell","state":"2026-11-30T21:00:00Z","attributes":{"event_type":"ring"}}""")
                    respond(listener, "GET /ha/api/camera_proxy/camera.porch", bearer = "access",
                        json = "", body = image, contentType = "image/png")
                    val stream = "--frame\r\nContent-Type: image/png\r\n\r\n".encodeToByteArray() +
                        image + "\r\n--frame--\r\n".encodeToByteArray()
                    respond(listener, "GET /ha/api/camera_proxy_stream/camera.porch", bearer = "access",
                        json = "", body = stream, contentType = "multipart/x-mixed-replace; boundary=frame")
                }
                val camera = home.entities().single()
                assertTrue(camera.isCamera)
                assertTrue(runCatching { home.operate(camera) }.exceptionOrNull() is IllegalArgumentException)
                assertTrue(runCatching { home.cameraImage("light.porch", 480) }.exceptionOrNull() is IllegalArgumentException)
                assertEquals(setOf("camera.porch", "event.doorbell"), home.cameraTriggerSources(setOf(camera.id))[camera.id])
                val event = home.cameraTriggerState("event.doorbell")
                assertEquals("ring", event.cameraTriggerType("2026-11-30T20:59:00Z"))
                val frame = home.cameraImage(camera.id, 480)
                assertEquals(32, frame.width)
                assertEquals(18, frame.height)
                frame.recycle()
                val streamed = home.cameraPreviewFrames(camera.id, 480).toList().single()
                assertEquals(32, streamed.width)
                streamed.recycle()
                fixture.get(5, TimeUnit.SECONDS)
            } finally {
                executor.shutdownNow()
            }
        }
    }

    private fun respond(
        listener: ServerSocket,
        request: String,
        bearer: String? = null,
        contains: String? = null,
        json: String,
        status: String = "200 OK",
        body: ByteArray = json.encodeToByteArray(),
        contentType: String = "application/json",
    ) {
        listener.accept().use { socket ->
            socket.soTimeout = 5_000
            val reader = socket.getInputStream().bufferedReader()
            assertEquals("$request HTTP/1.1", reader.readLine())
            val headers = generateSequence(reader::readLine).takeWhile(String::isNotEmpty).toList()
            if (bearer != null) assertTrue(headers.any { it.equals("Authorization: Bearer $bearer", ignoreCase = true) })
            if (contains != null) {
                val length = headers.first { it.startsWith("Content-Length:", ignoreCase = true) }
                    .substringAfter(':').trim().toInt()
                val body = buildString { repeat(length) { append(reader.read().toChar()) } }
                assertTrue(body.contains(contains))
            }
            val response = "HTTP/1.1 $status\r\nContent-Type: $contentType\r\n" +
                "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            socket.getOutputStream().write(response.encodeToByteArray())
            socket.getOutputStream().write(body)
        }
    }
}
