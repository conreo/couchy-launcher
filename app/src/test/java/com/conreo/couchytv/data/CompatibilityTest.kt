package com.conreo.couchytv.data

import androidx.compose.ui.unit.dp
import com.conreo.couchytv.R
import com.conreo.couchytv.ui.smartHomeWidgetGrid
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json
import okio.Buffer

class CompatibilityTest {
    @Test fun hiddenWidgetsKeepTheirConfigurationInBackups() {
        val widgets = HomeWidgetConfig(slots = mapOf(0 to WidgetSpec(WidgetKind.Network)))
        assertTrue(widgets.hasWidgets)

        val hidden = widgets.copy(enabled = false)
        assertFalse(hidden.hasWidgets)
        val restored = ConfigBackup.decode(ConfigBackup.encode(LauncherConfig(widgets = hidden))).widgets
        assertEquals(hidden, restored)
        assertTrue(restored.copy(enabled = true).hasWidgets)
    }

    @Test fun widgetSlotsKeepTheirPositionsAcrossResizeAndRestore() {
        val tile = WidgetSpec(WidgetKind.TopShelf, "org.example.streaming")
        val widgets = HomeWidgetConfig(rows = 2, columns = 3, height = 2, belowTray = true, slots = mapOf(6 to tile),
            background = WidgetBackground.Transparent, glassTintPercent = 70, textColor = 4, textSize = WidgetTextSize.Large)
        val homeAssistant = HomeAssistantConfig("https://home.example/", true, setOf("light.living_room"), includeRoomName = true, groupOverlayByRoom = true)
        val original = LauncherConfig(widgets = widgets, homeAssistant = homeAssistant, glassTintPercent = 30)
        val encoded = ConfigBackup.encode(original)
        val restored = ConfigBackup.decode(encoded)
        assertEquals(widgets, restored.widgets)
        assertEquals(30, restored.glassTintPercent)
        val legacyWidgets = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}],"widgets":{"dimming":3}}""").widgets
        assertEquals(WidgetBackground.Display, legacyWidgets.background)
        assertEquals(10, legacyWidgets.glassTintPercent)
        assertEquals(10, LauncherConfig().glassTintPercent)
        assertEquals(0, legacyWidgets.textColor)
        assertEquals(WidgetTextSize.Medium, legacyWidgets.textSize)
        assertEquals(homeAssistant, restored.homeAssistant)
        assertFalse(ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}],"homeAssistant":{"server":"http://ha.local:8123"}}""").homeAssistant.includeRoomName)
        assertFalse(encoded.contains("refreshToken"))
        val smaller = restored.widgets.copy(columns = 2)
        assertFalse(smaller.hasWidgets)
        assertEquals(tile, smaller.copy(columns = 4).visibleSlots[6])
    }

    @Test fun smartHomeWidgetUsesOneViewAtEachLayoutSize() {
        val widgets = HomeWidgetConfig(columns = 2, height = 2)
        assertEquals(4, widgets.smartHomeWidgetGrid(960.dp).capacity)
        assertEquals(2, widgets.copy(height = 1).smartHomeWidgetGrid(960.dp).capacity)
        assertEquals(2, widgets.copy(columns = 3).smartHomeWidgetGrid(960.dp).capacity)
        assertEquals(4, widgets.copy(columns = 3).smartHomeWidgetGrid(1200.dp).capacity)
        assertEquals(10, widgets.copy(columns = 1).smartHomeWidgetGrid(960.dp).capacity)

        val server = requireNotNull(homeAssistantUrl("http://homeassistant.local:8123"))
        val ids = linkedSetOf("light.first", "switch.second", "climate.third", "cover.fourth", "light.fifth")
        val selection = WidgetHomeDevices(server.toString(), ids)
        val widget = WidgetSpec(WidgetKind.SmartHome, homeDevices = selection)
        val visible = widget.homeDeviceIds(server, ids, widgets.smartHomeWidgetGrid(960.dp).capacity)
        assertEquals(ids.take(4), visible.toList())
        assertEquals(ids, widget.homeDeviceIds(server, ids))
        assertEquals(ids.drop(1).toSet(), widget.homeDeviceIds(server, ids - "light.first"))
        assertEquals(
            setOf("light.first"),
            WidgetSpec(WidgetKind.SmartHome).homeDeviceIds(server, linkedSetOf("camera.front", "light.first"), 1),
        )
    }

    @Test fun restoredHomeAssistantRecognizesPriorPairingIndependentlyOfTrayVisibility() {
        val server = "http://homeassistant.local:8123/"
        val configured = LauncherConfig(homeAssistant = HomeAssistantConfig(server = server))
        assertNull(configured.restoredHomeAssistantServer())
        val paired = configured.copy(homeAssistant = configured.homeAssistant.copy(wasPaired = true))
        val restored = ConfigBackup.decode(ConfigBackup.encode(paired))
        assertEquals(server, restored.restoredHomeAssistantServer().toString())
        assertFalse(restored.homeAssistant.enabled)
        val legacy = configured.copy(homeAssistant = configured.homeAssistant.copy(favorites = setOf("light.kitchen")))
        assertEquals(server, legacy.restoredHomeAssistantServer().toString())
        val disconnected = legacy.copy(homeAssistant = legacy.homeAssistant.copy(wasPaired = false))
        assertNull(disconnected.restoredHomeAssistantServer())
        val widget = WidgetSpec(WidgetKind.SmartHome, homeDevices = WidgetHomeDevices(server, setOf("light.kitchen")))
        val widgetOnly = configured.copy(widgets = HomeWidgetConfig(slots = mapOf(0 to widget)))
        assertEquals(server, widgetOnly.restoredHomeAssistantServer().toString())
    }

    @Test fun smartHomeWidgetsRestoreIndependentSelectionsAndRespectTheirServer() {
        val server = requireNotNull(homeAssistantUrl("http://homeassistant.local:8123"))
        val favorites = setOf("light.living_room")
        val first = setOf("switch.plug", "sensor.energy")
        val second = setOf("climate.hall", "cover.curtain")
        val legacy = WidgetSpec(WidgetKind.SmartHome)
        val config = LauncherConfig(widgets = HomeWidgetConfig(slots = mapOf(
            0 to WidgetSpec(WidgetKind.SmartHome, homeDevices = WidgetHomeDevices(server.toString(), first)),
            1 to WidgetSpec(WidgetKind.SmartHome, homeDevices = WidgetHomeDevices(server.toString(), second)),
            2 to legacy,
        )))
        val restored = ConfigBackup.decode(ConfigBackup.encode(config)).widgets.slots
        assertEquals(first, restored.getValue(0).homeDeviceIds(server, favorites + first + second))
        assertEquals(second, restored.getValue(1).homeDeviceIds(server, favorites + first + second))
        assertEquals(setOf("sensor.energy"), restored.getValue(0).homeDeviceIds(server, favorites + "sensor.energy"))
        assertTrue(restored.getValue(1).homeDeviceIds(server, favorites).isEmpty())
        assertEquals(favorites, restored.getValue(2).homeDeviceIds(server, favorites))
        val other = requireNotNull(homeAssistantUrl("https://somewhere.example"))
        assertTrue(restored.getValue(0).homeDeviceIds(other, favorites + first).isEmpty())
        assertFalse(WidgetHomeDevices(server.toString(), setOf("lock.entry")).isValid())
    }

    @Test fun widgetGlassCanFollowOrOverrideLauncherGlass() {
        for (launcherLiquid in listOf(false, true)) {
            assertEquals(launcherLiquid, WidgetBackground.Display.usesLiquidGlass(launcherLiquid))
            assertTrue(WidgetBackground.Liquid.usesLiquidGlass(launcherLiquid))
            assertFalse(WidgetBackground.Transparent.usesLiquidGlass(launcherLiquid))
        }
    }

    @Test fun glassTintIsClampedToTenPercentSteps() {
        assertEquals(0f, glassTintAlpha(-20), 0.001f)
        assertEquals(0.1f, glassTintAlpha(DEFAULT_GLASS_TINT_PERCENT), 0.001f)
        assertEquals(0.3f, glassTintAlpha(27), 0.001f)
        assertEquals(1f, glassTintAlpha(110), 0.001f)
    }

    @Test fun backupsKeepWidgetFoldersAndIndependentVpnActions() {
        val folder = WidgetSpec(WidgetKind.Photos, "couchy-video-folder://external_primary/Pictures%2FFamily%2F")
        val networkFolder = WidgetSpec(WidgetKind.Photos, "couchy-smb://profile/photos")
        val systemVpn = WidgetSpec(WidgetKind.Vpn, VPN_WIDGET_SYSTEM)
        val appVpn = WidgetSpec(WidgetKind.Vpn, "org.example.wireguard")
        val original = LauncherConfig(
            vpnApp = "org.example.statusvpn",
            widgets = HomeWidgetConfig(rows = 2, slots = mapOf(0 to folder, 1 to networkFolder, 4 to systemVpn, 5 to appVpn)),
        )
        val restored = ConfigBackup.decode(ConfigBackup.encode(original))
        assertEquals(original.widgets, restored.widgets)
        assertTrue(restored.widgets.needsIndexedPhotoAccess)
        assertFalse(restored.widgets.copy(slots = mapOf(0 to networkFolder)).needsIndexedPhotoAccess)
        assertEquals("", systemVpn.vpnPackage(restored.vpnApp))
        assertEquals(appVpn.target, appVpn.vpnPackage(restored.vpnApp))
        assertEquals(restored.vpnApp, WidgetSpec(WidgetKind.Vpn).vpnPackage(restored.vpnApp))
    }

    @Test fun cameraWorkflowRestoresAndMatchesOnlyFreshConfiguredEvents() {
        val event = Json.decodeFromString<HomeEntity>(
            """{"entity_id":"event.doorbell","state":"2026-11-30T21:00:00.123+00:00",
                "attributes":{"event_types":["ring","motion"],"event_type":"ring"}}""",
        )
        assertEquals(listOf("ring", "motion"), event.cameraTriggerTypes())
        assertEquals("ring", event.cameraTriggerType("2026-11-30T20:59:00Z"))
        assertNull(event.cameraTriggerType(event.state))
        assertNull(event.cameraTriggerType("2026-11-30T21:01:00Z"))
        val pressed = HomeEntity("binary_sensor.button", "on")
        assertEquals("on", pressed.cameraTriggerType("off"))
        assertNull(pressed.cameraTriggerType("unknown"))

        val favorites = setOf(event.id, "camera.porch")
        val workflow = HomeCameraWorkflow(event.id, "ring", "camera.porch", 40)
        assertTrue(workflow.isReady(favorites))
        assertFalse(workflow.isReady(setOf(event.id)))
        assertFalse(workflow.copy(cameraEntity = "light.porch").isValid())
        assertFalse(workflow.copy(sizePercent = 75).isValid())
        val config = LauncherConfig(homeAssistant = HomeAssistantConfig(
            server = "http://homeassistant.local:8123", favorites = favorites, cameraWorkflow = workflow,
        ))
        assertEquals(workflow, ConfigBackup.decode(ConfigBackup.encode(config)).homeAssistant.cameraWorkflow)
        val doorbellDevice = "camera.front_door"
        val selected = workflow.selectTriggerDevice(doorbellDevice)
        assertEquals(doorbellDevice, selected.selectedTriggerDevice)
        assertEquals("", selected.triggerType)
        val linked = selected.copy(triggerEntity = event.id, triggerType = "ring")
        val linkedFavorites = setOf(doorbellDevice, "camera.porch")
        assertTrue(linked.isReady(linkedFavorites))
        assertFalse(linked.isReady(setOf(event.id, "camera.porch")))
        val configured = config.copy(homeAssistant = config.homeAssistant.copy(
            favorites = linkedFavorites, cameraWorkflow = linked,
        ))
        assertEquals(linked, ConfigBackup.decode(ConfigBackup.encode(configured)).homeAssistant.cameraWorkflow)
        assertEquals(30, HomeAssistantConfig().cameraWorkflow.sizePercent)
    }

    @Test fun cameraWorkflowCanTriggerOnLightPowerChanges() {
        val on = HomeEntity("light.bedroom", "on")
        val off = on.copy(state = "off")
        assertEquals(listOf("on", "off"), on.cameraTriggerTypes())
        assertEquals("on", on.cameraTriggerType(off.state))
        assertEquals("off", off.cameraTriggerType(on.state))
        assertNull(on.cameraTriggerType(on.state))
        assertNull(off.cameraTriggerType("unknown"))
        assertNull(on.copy(state = "unavailable").cameraTriggerType(off.state))
        val camera = "camera.porch"
        val workflow = HomeCameraWorkflow(triggerEntity = on.id, triggerType = "on", cameraEntity = camera, triggerDevice = on.id)
        val favorites = setOf(on.id, camera)
        assertTrue(workflow.isReady(favorites))
        assertTrue(workflow.copy(triggerType = "off").isReady(favorites))
        val config = LauncherConfig(homeAssistant = HomeAssistantConfig(
            server = "http://homeassistant.local:8123", favorites = favorites, cameraWorkflow = workflow,
        ))
        assertEquals(workflow, ConfigBackup.decode(ConfigBackup.encode(config)).homeAssistant.cameraWorkflow)
    }

    @Test fun cameraWorkflowAcceptsSwitchAndMotionSensorTransitions() {
        for (id in listOf("switch.socket", "binary_sensor.motion")) {
            val active = HomeEntity(id, "on")
            assertTrue(isCameraTriggerEntity(id))
            assertEquals(listOf("on", "off"), active.cameraTriggerTypes())
            assertEquals("on", active.cameraTriggerType("off"))
            assertEquals("off", active.copy(state = "off").cameraTriggerType("on"))
            assertNull(active.cameraTriggerType("on"))
            assertNull(active.cameraTriggerType("unavailable"))
        }
    }

    @Test fun homeAssistantCameraProxyParsesMultipartFrames() {
        val stream = Buffer().writeUtf8(
            "--frameboundary\r\nContent-Type: image/jpeg\r\nContent-Length: 3\r\n\r\nabc\r\n" +
                "--frameboundary\r\nContent-Type: image/jpeg\r\n\r\nde\r\n--frameboundary-suffix\r\nfg\r\n" +
                "--frameboundary\r\nContent-Length: 2\r\n\r\nhi\r\n--frameboundary--\r\n",
        )
        assertArrayEquals("abc".encodeToByteArray(), readHomeCameraPart(stream))
        assertArrayEquals("de\r\n--frameboundary-suffix\r\nfg".encodeToByteArray(), readHomeCameraPart(stream))
        assertArrayEquals("hi".encodeToByteArray(), readHomeCameraPart(stream))
        assertNull(readHomeCameraPart(stream))
        val oversized = Buffer().writeUtf8("--frame\r\nContent-Length: 9000000\r\n\r\n")
        assertThrows(java.io.IOException::class.java) { readHomeCameraPart(oversized) }
    }

    @Test fun cameraWidgetRestoresOneCameraOnItsPairedServer() {
        val server = "http://homeassistant.local:8123/"
        val camera = WidgetCamera("camera.porch", "Porch camera", server)
        val tile = WidgetSpec(WidgetKind.HomeCamera, camera = camera)
        val config = LauncherConfig(
            homeAssistant = HomeAssistantConfig(server = server),
            widgets = HomeWidgetConfig(slots = mapOf(0 to tile)),
        )
        val restored = ConfigBackup.decode(ConfigBackup.encode(config))
        assertEquals(tile, restored.widgets.slots[0])
        assertEquals(server, restored.restoredHomeAssistantServer().toString())
        assertFalse(camera.copy(entityId = "light.porch").isValid())
        assertFalse(camera.copy(server = "file:///porch").isValid())
    }

    @Test fun legacySceneWidgetRestoresIntoTheCombinedWidgetAndFavorites() {
        val scene = WidgetScene("scene.movie_night", "Movie night", "http://homeassistant.local:8123/")
        val widget = WidgetSpec(WidgetKind.HomeScene, scene = scene)
        val config = LauncherConfig(
            homeAssistant = HomeAssistantConfig(scene.server, enabled = true, favorites = setOf("climate.hall", "switch.outlet", "cover.curtain", "sensor.outlet_power", "binary_sensor.motion")),
            widgets = HomeWidgetConfig(slots = mapOf(0 to widget)),
        )
        val restored = ConfigBackup.decode(ConfigBackup.encode(config))
        assertEquals(config.homeAssistant.favorites + scene.entityId, restored.homeAssistant.favorites)
        val converted = WidgetSpec(WidgetKind.SmartHome, homeDevices = WidgetHomeDevices(scene.server, setOf(scene.entityId)))
        assertEquals(converted, restored.widgets.slots[0])
        assertEquals(restored, config.withUnifiedSceneWidgets())
        assertEquals(restored, ConfigBackup.decode(ConfigBackup.encode(restored)))
        assertTrue(HomeEntity(scene.entityId, "unknown").available)
        assertFalse(HomeEntity(scene.entityId, "unavailable").available)
        assertFalse(scene.copy(entityId = "switch.movie_night").isValid())
        assertFalse(scene.copy(server = "ftp://home.example/").isValid())
    }

    @Test fun homeAssistantAcceptsHttpAndHttpsAndRestrictsControllableEntityDomains() {
        assertEquals("http://homeassistant.local:8123/", homeAssistantUrl(" http://homeassistant.local:8123 ").toString())
        assertNotNull(homeAssistantUrl("http://[fd00::1]:8123"))
        assertNull(homeAssistantUrl("ftp://home.example/"))
        assertNull(homeAssistantUrl("http://home.example/#fragment"))
        assertNull(homeAssistantUrl("https://user:secret@home.example/"))
        assertNull(homeAssistantUrl("https://home.example/?token=value"))
        val root = requireNotNull(homeAssistantUrl("https://home.example/"))
        assertEquals("https://home.example/auth/token", HomeAssistant.endpoint(root, "auth", "token").toString())
        val subpath = requireNotNull(homeAssistantUrl("https://home.example/ha/"))
        assertEquals("https://home.example/ha/api/states", HomeAssistant.endpoint(subpath, "api", "states").toString())
        for (id in listOf("light.living_room", "switch.office", "fan.bedroom", "scene.movie_night", "climate.hall")) {
            assertTrue(supportedHomeEntity(id))
        }
        for (id in listOf("lock.front_door", "cover.garage/entry", "light.living/room", "light.")) {
            assertFalse(supportedHomeEntity(id))
        }
    }

    @Test
    fun appContentPreviewAndWallpaperAreBackedUpIndependently() {
        val chosenWallpaper = LauncherConfig(useBuiltinAerials = true, builtinSource = 2)
        for (enabled in listOf(false, true)) {
            val original = chosenWallpaper.copy(
                appContentPreviewEnabled = enabled,
                appContentPreviewTrailers = enabled,
                appContentPreviewMuted = !enabled,
            )
            val restored = ConfigBackup.read(ConfigBackup.encode(original).byteInputStream())
            assertEquals(original, restored)
        }
    }

    @Test fun moodSettingsAreOptInMutedByDefaultAndBackedUp() {
        val legacy = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        assertFalse(legacy.showMoodButton)
        assertTrue(legacy.moodMuted)
        assertEquals("", legacy.moodSelection)
        assertEquals("", legacy.moodSearchQuery)
        val selected = legacy.copy(
            showMoodButton = true,
            moodSelection = "aquarium",
            moodMuted = false,
            moodSearchQuery = "Cozy café ambience",
        )
        assertEquals(selected, ConfigBackup.decode(ConfigBackup.encode(selected)))
    }

    @Test
    fun legacyBackupsPreserveTopShelfAndDefaultMissingPreviewToOff() {
        val categories = """ "categories":[{"id":"apps","name":"Apps"}] """
        val legacy = ConfigBackup.decode("""{$categories,"useTopShelf":true,"wallpaper":3}""")
        assertTrue(legacy.appContentPreviewEnabled)
        assertFalse(legacy.appContentPreviewTrailers)
        assertTrue(legacy.appContentPreviewMuted)
        assertEquals(3, legacy.wallpaper)
        assertEquals(false, ConfigBackup.decode("""{$categories}""").appContentPreviewEnabled)
    }

    @Test fun freshSectionsMatchOfficeDefaultsAndStayLocalizableThroughBackup() {
        val fresh = newInstallDefaults()
        assertEquals(listOf("streaming", "games", "music", "apps", "settings"), fresh.categories.map { it.id })
        assertEquals(listOf("movie", "videogame-asset", "music-note", "apps", "settings"), fresh.categories.map { it.visibleIcon })
        assertTrue(fresh.order.isEmpty())
        assertTrue(fresh.dockOrder.isEmpty())
        assertTrue(fresh.sections.isEmpty())

        val restored = ConfigBackup.decode(ConfigBackup.encode(fresh))
        val names = mapOf(
            R.string.cat_streaming to "סטרימינג",
            R.string.cat_games to "משחקים",
            R.string.cat_music to "מוזיקה",
            R.string.cat_apps to "אפליקציות",
            R.string.settings_title to "הגדרות",
        )
        assertEquals(names.values.toList(), restored.withLocalizedSectionNames(names::getValue).categories.map { it.name })
    }

    @Test fun existingAndRenamedSectionsKeepTheirNames() {
        val custom = CategoryCfg("streaming", "My favorites", "movie", iconEnabled = true)
        val original = LauncherConfig(categories = listOf(custom))
        val restored = ConfigBackup.decode(ConfigBackup.encode(original))
        assertEquals(listOf(custom), restored.withLocalizedSectionNames { "Translated" }.categories)
        assertFalse(LauncherConfig().categories.any { it.useDefaultName })
    }

    @Test fun freshInstallAndWizardDefaultsUseFixedDockDisplaySettings() {
        val custom = LauncherConfig(
            layout = LAYOUT_GRID, fixedDockOverflowPercent = 100, focusRingWidth = 2,
            showAppLabels = false, glassTintPercent = 60,
        )
        for (config in listOf(newInstallDefaults(), custom.withWizardDefaults())) {
            assertEquals(LAYOUT_FIXED_DOCK, config.layout)
            assertEquals(20, config.fixedDockOverflowPercent)
            assertEquals(1, config.focusRingWidth)
            assertTrue(config.showAppLabels)
            assertEquals(20, config.glassTintPercent)
            assertEquals(13, config.accent)
            assertTrue(config.appContentPreviewEnabled)
            assertEquals(30, config.appContentPreviewFullScreenDelaySeconds)
            assertFalse(config.appContentPreviewTrailers)
            assertTrue(config.appContentPreviewFallback)
            assertTrue(config.appContentPreviewTmdbCredential.isEmpty())
            assertTrue(config.showMoodButton)
            assertEquals(config, ConfigBackup.decode(ConfigBackup.encode(config)))
        }
    }

    @Test fun originalBackupsGetSafeDefaultsForNewFeatures() {
        val old = """{"categories":[{"id":"apps","name":"Apps"}],"layout":2,"setupDone":true,"futureOption":true}"""
        val config = ConfigBackup.decode(old)
        assertFalse(config.weatherEnabled); assertTrue(config.labelOverrides.isEmpty()); assertEquals("", config.iconPackPkg)
        assertTrue(config.setupDone); assertEquals(2, config.layout)
        assertFalse(config.recommendedAppsEnabled); assertEquals("", config.recommendedAppsUrl)
        assertEquals(GLASS_STYLE_AUTOMATIC, config.glassStyle)
        assertEquals(0, config.accent)
        assertEquals(0, config.focusRingWidth)
        assertTrue(config.showAppLabels)
        assertEquals(10, config.glassTintPercent)
        assertEquals(10, config.fixedDockOverflowPercent)
    }

    @Test fun glassDefaultsMatchShaderSupportAndExplicitChoicesOverrideThem() {
        val fresh = newInstallDefaults()
        assertEquals(GLASS_STYLE_TRANSPARENT, resolveGlassStyle(fresh.glassStyle, 28))
        assertEquals(GLASS_STYLE_TRANSPARENT, resolveGlassStyle(fresh.glassStyle, 32))
        assertEquals(GLASS_STYLE_LIQUID, resolveGlassStyle(fresh.glassStyle, 33))
        assertEquals(GLASS_STYLE_LIQUID, resolveGlassStyle(GLASS_STYLE_LIQUID, 32))
        assertEquals(GLASS_STYLE_TRANSPARENT, resolveGlassStyle(GLASS_STYLE_TRANSPARENT, 35))
    }
    @Test fun portableSettingsRoundTripThroughTheTelegramDocumentCodec() {
        val config = LauncherConfig(
            categories = listOf(CategoryCfg("home", "Home"), CategoryCfg("video", "Video")),
            sections = mapOf("test.app" to setOf("home", "video")),
            order = mapOf("video" to listOf("test.other", "test.app")),
            hidden = setOf("test.hidden"),
            knownApps = setOf("test.app"),
            wallpaper = 2, useCustomWallpaper = true, videoUri = "content://test/video",
            useVideoWallpaper = true, useBuiltinAerials = true, builtinSource = 1,
            videoSpeed = 2, accent = 1, focusRingWidth = 2, h24 = false, showHidden = true, setupDone = true,
            showStatusBar = false, vpnApp = "test.vpn", showVpnButton = false,
            statusBarGlass = false, dateFormat = 2, scrimMode = 2, showCategoryNames = false,
            showAppLabels = false, spacing = 3, iconScale = 2, cornerRadius = 1,
            uiScale = 3, language = "fr", layout = LAYOUT_GRID, glassStyle = GLASS_STYLE_TRANSPARENT,
            weatherEnabled = true, weatherLocationSource = WEATHER_SRC_ZIP, weatherGeoJsEnabled = true, weatherLat = 40.7,
            weatherLon = -74.0, weatherCityLabel = "New York, United States", weatherZip = "07030", weatherCountry = "US", weatherUnit = 1,
            weatherDisplay = WEATHER_DISPLAY_LOWHIGH, weatherClickAction = WEATHER_CLICK_APP,
            weatherForecastView = WEATHER_FORECAST_DAILY, weatherForecastIconStyle = WEATHER_ICONS_ANIMATED,
            weatherApp = "test.weather", labelOverrides = mapOf("test.app" to "My TV"),
            iconPackPkg = "test.pack",
            recommendedAppsEnabled = true, recommendedAppsUrl = "https://example.org/catalog.json",
        )
        assertEquals(config, ConfigBackup.read(ConfigBackup.encode(config).byteInputStream()))
    }

    @Test fun installingAppsAfterRestoreKeepsTheirBackedUpPlacement() {
        val cfg = LauncherConfig(
            knownApps = setOf("test.existing"),
            sections = mapOf("test.assigned" to setOf("games", "music")),
            order = mapOf("apps" to listOf("test.ordered")),
        )
        val scanned = cfg.reconcileInstalledApps(
            cfg.knownApps + setOf("test.assigned", "test.ordered", "test.new"),
        )
        assertEquals(setOf("games", "music"), scanned.sections["test.assigned"])
        assertEquals(cfg.order, scanned.order)
        assertFalse("test.ordered" in scanned.sections)
        assertEquals(setOf("streaming"), scanned.sections["test.new"])
    }

    @Test fun badBackupsAreRejectedBeforeReplacingSettings() {
        for (bad in listOf("{}", "not json", """{"categories":[]}""",
            """{"categories":[{"id":"a","name":"One"},{"id":"a","name":"Two"}]}""",
            "[".repeat(20) + "]".repeat(20))) {
            assertTrue(bad, runCatching { ConfigBackup.decode(bad) }.isFailure)
        }
    }
    @Test fun oversizedStreamsAreRejected() {
        assertTrue(runCatching { ConfigBackup.read(ByteArray(ConfigBackup.MAX_BYTES + 1) { 32 }.inputStream()) }.isFailure)
    }
    @Test fun panoramicImagesAreSampledBeforeDecode() {
        assertEquals(32, ImageSizing.sampleSize(40000, 1000, 720))
        assertEquals(720 to 18, ImageSizing.fit(40000, 1000, 720))
        assertEquals(18 to 720, ImageSizing.fit(1000, 40000, 720))
        assertEquals(32 to 32, ImageSizing.fit(32, 32, 720))
        assertTrue(runCatching { ImageSizing.sampleSize(-1, -1, 720) }.isFailure)
    }
    @Test fun cacheBudgetAdaptsToMemoryAndFreeSpace() {
        val mib = 1024L * 1024L
        assertEquals(0L, AerialCachePolicy.budgetBytes(false, 511 * mib))
        assertEquals(64 * mib, AerialCachePolicy.budgetBytes(false, 512 * mib))
        assertEquals(128 * mib, AerialCachePolicy.budgetBytes(true, 4096 * mib))
        assertEquals(256 * mib, AerialCachePolicy.budgetBytes(false, 4096 * mib))
    }
}
