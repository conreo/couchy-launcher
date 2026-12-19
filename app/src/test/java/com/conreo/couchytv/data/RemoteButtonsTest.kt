package com.conreo.couchytv.data

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteButtonsTest {
    @Test
    fun vendorEventsFollowTheNamedRemoteAcrossInputPaths() {
        val events = VendorRemoteEvents()
        events.parse("add device 1: /dev/input/event7")
        events.parse("  name:     \"RemoteG10 Keyboard\"")
        val button = RemoteButton(vendor = true, device = "RemoteG10 Keyboard", code = 398)
        assertEquals(button to true, events.parse("/dev/input/event7: EV_KEY KEY_RED DOWN"))
        assertNull(events.parse("/dev/input/event7: EV_KEY KEY_RED REPEAT"))
        assertNull(events.parse("/dev/input/event7: EV_KEY KEY_BACK DOWN"))
        assertNull(events.parse("/dev/input/event7: EV_KEY 001e DOWN"))
        assertEquals(button to false, events.parse("/dev/input/event7: EV_KEY 018e 00000000"))
        events.parse("remove device 1: /dev/input/event7")
        assertNull(events.parse("/dev/input/event7: EV_KEY KEY_RED DOWN"))
        events.parse("add device 2: /dev/input/event3")
        events.parse("  name: \"RemoteG10 Keyboard\"")
        assertEquals(button to true, events.parse("/dev/input/event3: EV_KEY KEY_RED DOWN"))
        events.parse("add device 3: /dev/input/event9")
        events.parse("  name: \"RemoteG10 Keyboard\"")
        assertNull(events.parse("/dev/input/event3: EV_KEY KEY_RED DOWN"))
    }

    @Test
    fun backupsRoundTripBothMappingTypesAndDefaultToOffForExistingUsers() {
        val legacy = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        assertEquals(RemoteButtonSettings(), legacy.remoteButtons)
        val remote = RemoteButtonSettings(
            enabled = true,
            vendorAdb = true,
            mappings = listOf(
                RemoteMapping(RemoteButton(device = "remote", code = KeyEvent.KEYCODE_PROG_RED), RemoteAction.Mood),
                RemoteMapping(RemoteButton(true, "raw remote", 398), RemoteAction.App, "com.example.tv"),
            ),
        )
        assertEquals(remote, ConfigBackup.decode(ConfigBackup.encode(legacy.copy(remoteButtons = remote))).remoteButtons)
        val duplicate = remote.copy(mappings = remote.mappings + remote.mappings.first())
        assertTrue(runCatching { ConfigBackup.decode(ConfigBackup.encode(legacy.copy(remoteButtons = duplicate))) }.isFailure)
        assertFalse(RemoteButton(device = "remote", code = KeyEvent.KEYCODE_BACK).valid())
        assertFalse(RemoteButton(vendor = true, device = "raw remote", code = 116).valid())
    }

    @Test
    fun namedButtonAndIndependentActionsRoundTripBackups() {
        val button = RemoteButton(true, "raw remote", 398)
        val idle = RemoteMapping(button = button, name = "Living room")
        val configured = idle
            .withAssignment(RemotePressType.Single, RemoteAssignment(RemoteAction.Mood))
            .withAssignment(RemotePressType.Double, RemoteAssignment(RemoteAction.App, "com.example.tv"))
            .withAssignment(RemotePressType.Long, RemoteAssignment(RemoteAction.Weather))
        val oldConfig = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        val remote = RemoteButtonSettings(enabled = true, vendorAdb = true, mappings = listOf(configured))
        val restored = ConfigBackup.decode(ConfigBackup.encode(oldConfig.copy(remoteButtons = remote)))
            .remoteButtons.mappings.single()
        assertEquals(configured, restored)
        assertTrue(idle.valid())
        assertFalse(idle.hasActions)
        val cleared = restored.withAssignment(RemotePressType.Double, null)
        assertNull(cleared.assignment(RemotePressType.Double))
        assertEquals(configured.assignment(RemotePressType.Single), cleared.assignment(RemotePressType.Single))
        assertEquals(configured.assignment(RemotePressType.Long), cleared.assignment(RemotePressType.Long))
    }

    @Test
    fun restoredMappingCanMoveToAnotherRemoteWithoutChangingItsActions() {
        val oldButton = RemoteButton(vendor = true, device = "old remote", code = 398)
        val newButton = RemoteButton(device = "new remote", code = KeyEvent.KEYCODE_PROG_RED)
        val otherButton = RemoteButton(device = "new remote", code = KeyEvent.KEYCODE_PROG_BLUE)
        val mapping = RemoteMapping(button = oldButton, name = "Favorites")
            .withAssignment(RemotePressType.Single, RemoteAssignment(RemoteAction.Mood, moodQuery = "ocean waves"))
            .withAssignment(RemotePressType.Double, RemoteAssignment(RemoteAction.App, app = "com.example.tv"))
            .withAssignment(RemotePressType.Long, RemoteAssignment(RemoteAction.AndroidActions, systemAction = RemoteSystemAction.TvInputs))
        val other = RemoteMapping(button = otherButton, name = "Blue")
        val settings = RemoteButtonSettings(enabled = true, vendorAdb = true, mappings = listOf(other, mapping))
        val config = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        val restored = ConfigBackup.decode(ConfigBackup.encode(config.copy(remoteButtons = settings))).remoteButtons

        assertNull(restored.withReplacementButton(oldButton, otherButton))
        assertEquals(restored, restored.withReplacementButton(oldButton, oldButton))
        val edited = requireNotNull(restored.withReplacementButton(oldButton, newButton))
        assertEquals(restored.copy(mappings = listOf(other, mapping.copy(button = newButton))), edited)
        assertEquals(edited, ConfigBackup.decode(ConfigBackup.encode(config.copy(remoteButtons = edited))).remoteButtons)
    }

    @Test
    fun singleClickWaitsOnlyWhenDoubleClickIsAssignedAndLongPressTakesPrecedence() {
        val existing = RemoteMapping(RemoteButton(true, "raw remote", 398), RemoteAction.Mood)
        assertEquals(RemotePressType.Single, existing.releaseType(100, 500, secondClick = false))
        val configured = existing.copy(
            doubleClick = RemoteAssignment(RemoteAction.Settings),
            longPress = RemoteAssignment(RemoteAction.Weather),
        )
        assertNull(configured.releaseType(100, 500, secondClick = false))
        assertEquals(RemotePressType.Double, configured.releaseType(100, 500, secondClick = true))
        assertEquals(RemotePressType.Long, configured.releaseType(500, 500, secondClick = true))
    }

    @Test
    fun moodTargetsRoundTripIndependentlyAndClearWithTheirAssignment() {
        val preset = RemoteAssignment(RemoteAction.Mood, moodId = "fireplace")
        val query = RemoteAssignment(RemoteAction.Mood, moodQuery = "rain on a cabin roof")
        val button = RemoteMapping(RemoteButton(true, "raw remote", 398))
            .withAssignment(RemotePressType.Single, query)
            .withAssignment(RemotePressType.Double, preset)
            .withAssignment(RemotePressType.Long, RemoteAssignment(RemoteAction.AndroidSettings))
        val config = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        val remote = RemoteButtonSettings(mappings = listOf(button))
        val restored = ConfigBackup.decode(ConfigBackup.encode(config.copy(remoteButtons = remote))).remoteButtons
        assertEquals(button, restored.mappings.single())
        val cleared = restored.mappings.single().withAssignment(RemotePressType.Single, null)
        assertTrue(cleared.valid())
        assertTrue(cleared.moodQuery.isEmpty())
        assertEquals(preset, cleared.assignment(RemotePressType.Double))
        assertFalse(query.copy(moodId = "fireplace").valid())
        assertFalse(query.copy(action = RemoteAction.Settings).valid())
    }

    @Test
    fun disablingClearsAssignmentsForAllPressTypesAndRemembersButtons() {
        val button = RemoteMapping(RemoteButton(true, "raw remote", 398), name = "Red shortcut")
            .withAssignment(RemotePressType.Single, RemoteAssignment(RemoteAction.Mood, moodQuery = "aquarium"))
            .withAssignment(RemotePressType.Double, RemoteAssignment(RemoteAction.AndroidSettings))
            .withAssignment(RemotePressType.Long, RemoteAssignment(RemoteAction.Settings))
        val disabled = RemoteButtonSettings(enabled = true, mappings = listOf(button)).disableAndClearAssignments()
        assertFalse(disabled.enabled)
        assertEquals(RemoteMapping(button.button, name = button.name), disabled.mappings.single())
        assertTrue(disabled.valid())
    }

    @Test
    fun androidActionsRoundTripAndAreClearedWithTheirPressType() {
        val tvInputs = RemoteAssignment(RemoteAction.AndroidActions, systemAction = RemoteSystemAction.TvInputs)
        val restart = RemoteAssignment(RemoteAction.AndroidActions, systemAction = RemoteSystemAction.Restart)
        val button = RemoteMapping(RemoteButton(true, "raw remote", 398))
            .withAssignment(RemotePressType.Single, tvInputs)
            .withAssignment(RemotePressType.Long, restart)
        val config = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        val remote = RemoteButtonSettings(mappings = listOf(button))
        val restored = ConfigBackup.decode(ConfigBackup.encode(config.copy(remoteButtons = remote))).remoteButtons.mappings.single()
        assertEquals(tvInputs, restored.assignment(RemotePressType.Single))
        assertEquals(restart, restored.assignment(RemotePressType.Long))
        val cleared = restored.withAssignment(RemotePressType.Single, null)
        assertNull(cleared.systemAction)
        assertTrue(cleared.valid())
        assertFalse(RemoteAssignment(RemoteAction.AndroidActions).valid())
        assertFalse(tvInputs.copy(action = RemoteAction.AndroidSettings).valid())
    }

    @Test
    fun restoredPowerActionsRequireAdbEvenWithoutVendorButtons() {
        val button = RemoteMapping(RemoteButton(true, "raw remote", 398))
            .withAssignment(RemotePressType.Long, RemoteAssignment(RemoteAction.AndroidActions, systemAction = RemoteSystemAction.TurnOff))
        val controls = RemoteButtonSettings(enabled = true, mappings = listOf(button))
        assertTrue(controls.requiresAdbForActions())
        assertFalse(controls.copy(enabled = false).requiresAdbForActions())
        assertFalse(controls.copy(mappings = listOf(button.withAssignment(RemotePressType.Long, null))).requiresAdbForActions())
    }
}
