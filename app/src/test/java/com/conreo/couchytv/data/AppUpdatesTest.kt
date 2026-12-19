package com.conreo.couchytv.data

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class AppUpdatesTest {
    @Test fun postUpdateWizardRequiresTheSelectedVersionAndAnUpgrade() {
        assertTrue(shouldRunUpdateWizard("1.4.4", 42, "1.4.4", 43))
        assertFalse(shouldRunUpdateWizard(null, 42, "1.4.4", 43))
        assertFalse(shouldRunUpdateWizard("1.4.4", 42, "1.4.3", 42))
        assertFalse(shouldRunUpdateWizard("1.4.4", 42, "1.4.4", 42))
        assertFalse(shouldRunUpdateWizard("1.4.4", 42, "1.4.5", 44))
        assertFalse(shouldRunUpdateWizard("1.4.4", -1, "1.4.4", 43))
    }

    private val sha = "2".repeat(64)

    private fun release(
        tag: String = "v1.10.0",
        prerelease: Boolean = false,
        draft: Boolean = false,
        target: String = "main",
        assetName: String = "Couchy-Launcher.apk",
        url: String = "https://github.com/dikodahan/couchy-launcher/releases/download/$tag/$assetName",
        digest: String = "sha256:$sha",
        size: Long = 99_387_302L,
    ) = """
        {
          "tag_name": "$tag", "draft": $draft, "prerelease": $prerelease, "target_commitish": "$target",
          "assets": [{"name": "$assetName", "state": "uploaded", "size": $size,
                      "browser_download_url": "$url", "digest": "$digest"}]
        }
    """.trimIndent()

    @Test
    fun parsesNumericReleaseVersionsAndUsesAVersionSpecificApk() {
        val expected = AppUpdate(
            "1.10.0", "https://github.com/dikodahan/couchy-launcher/releases/download/v1.10.0/Couchy-Launcher.apk",
            99_387_302L, sha,
        )
        assertEquals(expected, parseAppUpdate(release(), "1.9.9"))
        assertNull(parseAppUpdate(release(), "1.10.0"))
        assertNull(parseAppUpdate(release(), "2.0.0"))
    }

    @Test
    fun keepsOptionalNotesFromTheSameValidatedRelease() {
        val notes = "## Changes\n- One\n- Two"
        val withNotes = release().replace("\"assets\"", "\"body\": \"## Changes\\n- One\\n- Two\", \"assets\"")
        val nullNotes = release().replace("\"assets\"", "\"body\": null, \"assets\"")
        assertEquals(notes, parseAppUpdate(withNotes, "1.9.9")?.releaseNotes)
        assertEquals("", parseAppUpdate(nullNotes, "1.9.9")?.releaseNotes)
        assertEquals("", parseAppUpdate(release(), "1.9.9")?.releaseNotes)
    }

    @Test
    fun ignoresPreviewAndDraftReleases() {
        assertNull(parseAppUpdate(release(prerelease = true), "1.1.0"))
        assertNull(parseAppUpdate(release(draft = true), "1.1.0"))
        assertNull(parseAppUpdate(release(tag = "v2.0.0-rc.1"), "1.1.0"))
    }

    @Test
    fun selectsTheNewestDevelopmentBetaNumerically() {
        val first = release("v1.10.0-beta.9", prerelease = true, target = "Development")
        val next = release("v1.10.0-beta.10", prerelease = true, target = "Development")
        val otherBranch = release("v1.10.0-beta.11", prerelease = true, target = "main")
        val draft = release("v1.10.0-beta.12", prerelease = true, draft = true, target = "Development")
        assertEquals("1.10.0-beta.10", parseAppUpdate(null, "1.10.0-beta.8", "[$first,$next,$otherBranch,$draft]")?.version)
        assertNull(parseAppUpdate(null, "1.10.0", "[$next]"))
        assertNull(parseAppUpdate(first, "1.9.0"))
    }

    @Test
    fun stableReachesBetaSubscribersAndBetaInstallsCanReturnToStable() {
        val beta = release("v1.10.0-beta.3", prerelease = true, target = "Development")
        assertEquals("1.10.0", parseAppUpdate(release(), "1.10.0-beta.2", "[$beta]")?.version)
        assertEquals("1.10.0", parseAppUpdate(release(), "1.10.0-beta.3")?.version)
        assertEquals("1.10.0-beta.3", parseAppUpdate(release("v1.9.9"), "1.9.9", "[$beta]")?.version)
        assertNull(parseAppUpdate(release("v1.9.9"), "1.10.0-beta.3"))

        val nextBeta = release("v1.10.1-beta.1", prerelease = true, target = "Development")
        assertEquals("1.10.1-beta.1", parseAppUpdate(release(), "1.10.0", "[$beta,$nextBeta]")?.version)
    }

    @Test
    fun reportsMissingOrInvalidAssetsForANewerRelease() {
        assertThrows(IOException::class.java) { parseAppUpdate(release(assetName = "random.apk"), "1.1.0") }
        assertThrows(IOException::class.java) { parseAppUpdate(release(url = "https://example.org/Couchy-Launcher.apk"), "1.1.0") }
        assertThrows(IOException::class.java) { parseAppUpdate(release(digest = "sha256:corrupt"), "1.1.0") }
        assertThrows(IOException::class.java) { parseAppUpdate(release(size = 0), "1.1.0") }
        assertThrows(IOException::class.java) { parseAppUpdate(release(size = 800_000_000), "1.1.0") }
    }
    @Test
    fun companionUpdatesUseTheirOwnTagAssetAndVersion() {
        val companion = release(
            "remote-buttons-v1.0.10", prerelease = true, assetName = "Couchy-Remote-Buttons.apk", size = 32_000,
        )
        val older = release(
            "remote-buttons-v1.0.9", prerelease = true, assetName = "Couchy-Remote-Buttons.apk", size = 32_000,
        )
        val draft = release(
            "remote-buttons-v9.0.0", prerelease = true, draft = true, assetName = "Couchy-Remote-Buttons.apk", size = 32_000,
        )
        val launcher = release("v2.0.0", prerelease = true, target = "Development")
        val updates = "[$older,$launcher,$draft,$companion]"
        assertEquals(UpdateTarget.Companion, parseCompanionUpdate(updates, "1.0.0")?.target)
        assertEquals("1.0.10", parseCompanionUpdate(updates, "1.0.0")?.version)
        assertNull(parseCompanionUpdate(updates, "1.0.10"))
        assertNull(parseAppUpdate(null, "1.0.0", "[$companion]"))
    }

    @Test
    fun companionUpdateRequiresAVerifiedReleaseAsset() {
        val tag = "remote-buttons-v1.0.1"
        val unverified = release(tag, prerelease = true, assetName = "Couchy-Remote-Buttons.apk", digest = "", size = 32_000)
        val wrongKind = release(tag, prerelease = true, size = 32_000)
        assertThrows(IOException::class.java) { parseCompanionUpdate("[$unverified]", "1.0.0") }
        assertThrows(IOException::class.java) { parseCompanionUpdate("[$wrongKind]", "1.0.0") }
    }

}
