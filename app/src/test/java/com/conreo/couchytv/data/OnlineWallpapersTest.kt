package com.conreo.couchytv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineWallpapersTest {
    @Test
    fun photosMustSupportAnExactLandscapeTvCropWithoutUpscaling() {
        assertEquals(2160, OnlineWallpapers.targetHeight(4200, 2800))
        assertEquals(2160, OnlineWallpapers.targetHeight(3840, 2160))
        assertEquals(1080, OnlineWallpapers.targetHeight(3840, 2159))
        assertEquals(1080, OnlineWallpapers.targetHeight(1920, 1080))
        assertNull(OnlineWallpapers.targetHeight(1919, 1080))
        assertNull(OnlineWallpapers.targetHeight(2040, 1079))
        assertNull(OnlineWallpapers.targetHeight(2160, 3840))
        assertNull(OnlineWallpapers.targetHeight(12000, 8000))
    }

    @Test
    fun portablePhotoSelectionAllowsOnlyCommonsOriginals() {
        val source = "https://upload.wikimedia.org/wikipedia/commons/f/f4/2909_vallon_moy_res.jpg"
        assertTrue(OnlineWallpapers.isSource(source))
        assertFalse(OnlineWallpapers.isSource(source.replace("https:", "http:")))
        assertFalse(OnlineWallpapers.isSource(source.replace("upload.wikimedia.org", "upload.wikimedia.org.example.org")))
        assertFalse(OnlineWallpapers.isSource(source.replace("upload.wikimedia.org", "upload.wikimedia.org:8443")))
        assertFalse(OnlineWallpapers.isSource(source.replace("commons/f/", "commons/thumb/f/")))
        assertFalse(OnlineWallpapers.isSource(source.replace(".jpg", ".svg")))
        assertFalse(OnlineWallpapers.isSource("$source?tracking=1"))

        val existing = ConfigBackup.decode("""{"categories":[{"id":"apps","name":"Apps"}]}""")
        val config = existing.copy(useCustomWallpaper = true, photoFiles = listOf(source), moodSelection = "night-views")
        val restored = ConfigBackup.decode(ConfigBackup.encode(config))
        assertEquals(listOf(source), restored.photoFiles)
        assertEquals("night-views", restored.moodSelection)
    }
}
