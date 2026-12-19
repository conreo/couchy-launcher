package com.conreo.couchytv

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.conreo.couchytv.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CompatibilityDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun selectedLanguagesLoadTheirResourcesAndPreserveScriptAndDirection() {
        val originalLocale = Locale.getDefault()
        val rtl = setOf("ar", "he", "ur", "fa", "ps")
        try {
            val english = MainActivity.applyLocale(context, "en").getString(R.string.wizard_home_title)
            for (tag in LANGUAGES.filter { it.isNotEmpty() && it != "en" }) {
                val localized = MainActivity.applyLocale(context, tag)
                val configuration = localized.resources.configuration
                assertEquals(tag, Locale.forLanguageTag(tag).toLanguageTag(), configuration.locales[0].toLanguageTag())
                assertNotEquals(tag, english, localized.getString(R.string.wizard_home_title))
                val direction = if (tag in rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
                assertEquals(tag, direction, configuration.layoutDirection)
            }
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test fun invalidImportPreservesConfigAndValidImportPreservesKnownApps() = runBlocking {
        val store = ConfigStore(context)
        val original = store.flow.first()
        val file = File(context.cacheDir, "compatibility-test.json")
        val category = CategoryCfg("example-reorder", "Example", iconName = "movie", iconEnabled = true)
        try {
            store.update { it.copy(knownApps = setOf("test.seen"), weatherEnabled = true,
                weatherUnit = 1, labelOverrides = mapOf("test.app" to "My app"),
                recommendedAppsEnabled = true, recommendedAppsUrl = "https://example.org/catalog.json",
                categories = it.categories + category,
                sections = mapOf("example.first" to setOf(category.id)),
                order = mapOf(category.id to listOf("example.second", "example.first"))) }
            store.exportTo(file)
            val exported = store.flow.first()
            file.writeText("{}")
            assertFalse(store.importFrom(file)); assertEquals(exported, store.flow.first())
            store.exportTo(file)
            store.update { it.copy(knownApps = setOf("test.new"), weatherUnit = 0,
                recommendedAppsEnabled = false, recommendedAppsUrl = "",
                categories = it.categories.filterNot { it.id == category.id },
                sections = emptyMap(), order = emptyMap()) }
            assertTrue(store.importFrom(file))
            val imported = store.flow.first()
            assertEquals(1, imported.weatherUnit)
            assertEquals(setOf("test.new"), imported.knownApps)
            assertEquals("My app", imported.labelOverrides["test.app"])
            assertTrue(imported.recommendedAppsEnabled)
            assertEquals("https://example.org/catalog.json", imported.recommendedAppsUrl)
            assertEquals(category, imported.categories.last())
            assertEquals("movie", imported.categories.last().visibleIcon)
            assertEquals(setOf(category.id), imported.sections["example.first"])
            assertEquals(listOf("example.second", "example.first"), imported.order[category.id])
        } finally { store.update { original }; file.delete() }
    }

    @Test fun smbBackupRestoresTheSavedPasswordEvenWhenTheShareIsOffline() = runBlocking {
        val store = ConfigStore(context)
        val previousConfig = store.snapshot()
        val previousProfile = SmbProfiles.read(context)
        val originalBackup = File(context.cacheDir, "smb-restore-test.json")
        val exportedAgain = File(context.cacheDir, "smb-restore-reexport-test.json")
        val setup = SmbSetup("127.0.0.1:1/Media", "Offline test share", "viewer")
        val password = " synthetic-password "
        try {
            SmbProfiles.save(context, SmbProfile(setup, password))
            store.update { it.copy(smbSetup = setup) }
            store.exportTo(originalBackup)

            // The destination may already be configured for the same account with an old password.
            SmbProfiles.save(context, SmbProfile(setup, "old-synthetic-password"))
            assertTrue(store.importFrom(originalBackup))
            val restored = checkNotNull(SmbProfiles.matching(context, setup))
            assertTrue(restored.password == password)
            assertFalse(restored.verified)
            store.exportTo(exportedAgain)
            val exported = exportedAgain.inputStream().use(ConfigBackup::readDocument)
            assertEquals(setup, exported.config.smbSetup)
            assertTrue(exported.smbPassword == password)

            // Save and Test also persists credentials for a setup that is waiting for a server correction.
            val pendingSetup = setup.copy(server = "smb://pending.example")
            SmbProfiles.save(context, SmbProfile(pendingSetup, password, verified = false))
            store.update { it.copy(smbSetup = pendingSetup) }
            store.exportTo(originalBackup)
            SmbProfiles.remove(context)
            assertTrue(store.importFrom(originalBackup))
            val pending = checkNotNull(SmbProfiles.matching(context, pendingSetup))
            assertTrue(pending.password == password)
            assertFalse(pending.verified)
        } finally {
            store.storedConfig.first().pendingRestorePermissionReview?.let { store.finishRestorePermissionReview(it) }
            if (previousProfile == null) SmbProfiles.remove(context) else SmbProfiles.save(context, previousProfile)
            store.update { previousConfig }
            originalBackup.delete()
            exportedAgain.delete()
        }
    }

    @Test fun restoringSameAerialSettingsRefreshesPlaybackRevision() = runBlocking {
        val store = ConfigStore(context)
        val original = store.snapshot()
        val file = File(context.cacheDir, "aerial-restore-test.json")
        try {
            store.update { it.copy(setupDone = true, useBuiltinAerials = true, builtinSource = 2, aerialQuality = BuiltinAerials.QUALITY_720P, videoSpeed = 4) }
            store.exportTo(file)
            val before = store.storedConfig.first()
            assertTrue(store.importFrom(file))
            val restored = store.storedConfig.first()
            assertEquals(before.config, restored.config)
            assertEquals(before.restoreRevision + 1, restored.restoreRevision)
        } finally {
            store.update { original }
            file.delete()
        }
    }

    @Test fun lowerAerialQualityUsesOnlyLowerResolutionVariants() {
        val reduced = BuiltinAerials.load(context, sourceIndex = 1, quality = BuiltinAerials.QUALITY_720P)
        val standard = BuiltinAerials.load(context, sourceIndex = 1, quality = BuiltinAerials.QUALITY_1080P)
        assertTrue(reduced.isNotEmpty())
        assertTrue(reduced.all { "/content/HD/" in it })
        assertTrue(standard.isNotEmpty())
        assertTrue(standard.all { "apple.com/" in it })
    }

    @Test fun panoramaImportIsBoundedAndResetRestoresOriginalArt() = runBlocking {
        val pkg = "com.example.couchy.compatibility"
        val input = File(context.cacheDir, "test-panorama.png")
        val bitmap = Bitmap.createBitmap(8000, 200, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.GREEN)
        try {
            input.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            assertTrue(AppRepository.saveOverrideBanner(context, pkg, Uri.fromFile(input)))
            val saved = File(AppRepository.overridesDir(context), "$pkg-banner.webp")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(saved.path, bounds)
            assertEquals(720, bounds.outWidth); assertEquals(18, bounds.outHeight)
            val original = AppEntry(pkg, "Original", null, null, "apps", Color.Black, 0, 0)
            val config = LauncherConfig(labelOverrides = mapOf(pkg to "Renamed"))
            val custom = AppRepository.overlay(context, listOf(original), config).single()
            assertEquals("Renamed", custom.label); assertNotNull(custom.banner)
            AppRepository.clearOverrideImages(context, pkg)
            assertSame(original, AppRepository.overlay(context, listOf(original), LauncherConfig()).single())
        } finally {
            bitmap.recycle(); input.delete(); AppRepository.clearOverrideImages(context, pkg)
        }
    }
}
