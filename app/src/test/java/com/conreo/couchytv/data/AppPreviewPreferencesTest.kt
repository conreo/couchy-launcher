package com.conreo.couchytv.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppPreviewPreferencesTest {
    @Test fun fullScreenAutoSwitchIsDisabledInOlderBackups() {
        val backup = """{"appContentPreviewEnabled":true,"categories":[{"id":"apps","name":"Apps"}]}"""
        assertEquals(0, ConfigBackup.decode(backup).appContentPreviewFullScreenDelaySeconds)
    }

    @Test fun fullScreenAutoSwitchRoundTripsEachDelay() {
        for ((index, seconds) in APP_PREVIEW_FULL_SCREEN_DELAYS.withIndex()) {
            val config = LauncherConfig(appContentPreviewEnabled = true, appContentPreviewFullScreenDelaySeconds = seconds)
            assertEquals(seconds, ConfigBackup.decode(ConfigBackup.encode(config)).appContentPreviewFullScreenDelaySeconds)
            assertEquals(index, appPreviewFullScreenDelayIndex(seconds))
        }
        assertEquals(0, appPreviewFullScreenDelayIndex(-1))
    }
}
