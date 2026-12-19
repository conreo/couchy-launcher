package com.conreo.couchytv.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.conreo.couchytv.ui.tileColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File

/**
 * @Immutable lets Compose SKIP recomposing cards whose entry didn't change —
 * without it every focus move re-rendered (and re-uploaded) every visible
 * bitmap, which was the main source of jank on weak TV GPUs.
 */
@Immutable
data class AppEntry(
    val pkg: String,
    val label: String,
    /** 16:9 leanback banner if the app ships one, pre-rasterized (drawable released) */
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val autoCategory: String,
    /** Tile color precomputed at scan time — never hashed during composition. */
    val tile: Color,
    /** lastUpdateTime of the package — used to reuse entries across rescans. */
    val stamp: Long,
    /** firstInstallTime — tiebreak so a newly installed app sorts last in its section. */
    val firstInstall: Long,
)

object AppRepository {
    // Custom artwork is reused across config changes, with an 8 MiB process-wide cap.
    private val overrideBitmaps = object : android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }


    /** Reserved id for the auto-filled "All apps" section (every launchable app). */
    const val ALL_APPS_ID = "__all__"

    /** Well-known packages -> category id */
    private val KNOWN = mapOf(
        "com.netflix.ninja" to "streaming",
        "com.google.android.youtube.tv" to "streaming",
        "com.amazon.amazonvideo.livingroom" to "streaming",
        "com.disney.disneyplus" to "streaming",
        "com.wbd.stream" to "streaming",
        "com.hbo.hbonow" to "streaming",
        "com.plexapp.android" to "streaming",
        "tv.twitch.android.viewer" to "streaming",
        "org.jellyfin.androidtv" to "streaming",
        "com.teamsmart.videomanager.tv" to "streaming",
        "org.xbmc.kodi" to "streaming",
        "com.spotify.tv.android" to "music",
        "com.google.android.youtube.tvmusic" to "music",
        "com.aspiro.tidal" to "music",
        "com.valvesoftware.steamlink" to "games",
        "com.limelight" to "games",
        "com.nvidia.geforcenow" to "games",
        "com.retroarch" to "games",
    )

    /** Last successful scan — lets a relaunched activity render instantly. */
    @Volatile
    var memoryCache: List<AppEntry>? = null
        private set

    // Scanning decodes + lossless-WebP-compresses every banner; on the plain
    // 64-thread Dispatchers.IO that pins every core on a weak TV and starves the
    // render thread, so the breathing loading logo drops frames. Cap it to leave
    // a core free — still concurrent, just not scorched-earth.
    // ponytail: cores-1 (min 2); revisit only if scan wall-time regresses.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val scanDispatcher = Dispatchers.IO.limitedParallelism(
        (Runtime.getRuntime().availableProcessors() - 1).coerceAtLeast(2)
    )

    suspend fun scan(context: Context, reloadArtwork: Boolean = false): List<AppEntry> = coroutineScope {
        val pm = context.packageManager
        val cacheDir = File(context.filesDir, "iconcache").apply { mkdirs() }

        // Raster banners to the pixel size they actually paint at in big-icon
        // mode, so a 720p box stays lean and a 4K/hi-density UI stays crisp —
        // no fixed size that's wrong on some tier. 270dp = the largest card
        // (ICON_SIZES last). The banner's graphicsLayer caps sampling at the
        // layout size, so focus-zoom needs no extra headroom. Clamp: never
        // below the 320px spec, capped so an extreme density can't blow up RAM.
        val density = context.resources.displayMetrics.density
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        // Some Android TV firmwares do not set ro.config.low_ram even though
        // the per-app heap is small. Treat a <=256 MiB heap as constrained too.
        // The 320px Leanback minimum stays intact; only the upper bound changes.
        val constrainedHeap = activityManager.isLowRamDevice || activityManager.memoryClass <= 256
        val maxBannerWidth = if (constrainedHeap) 512 else 720
        val bannerW = (270 * density).toInt().coerceIn(320, maxBannerWidth)
        val bannerH = bannerW * 9 / 16
        val validCacheNames = java.util.Collections.synchronizedSet(HashSet<String>())

        // 1) Fast pass: collect unique launchable activities.
        val candidates = LinkedHashMap<String, android.content.pm.ResolveInfo>()
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        )
        for (intent in intents) {
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg != context.packageName && pkg != RemoteCompanion.PACKAGE && pkg !in candidates) {
                    candidates[pkg] = ri
                }
            }
        }

        // 2) Heavy pass IN PARALLEL: labels + artwork, one coroutine per app.
        //    Entries whose package is unchanged since the previous scan are
        //    REUSED as-is — no disk read, no decode, no new bitmaps, and the
        //    same object identity so Compose skips their cards entirely.
        val previous = memoryCache?.takeUnless { reloadArtwork }?.associateBy { it.pkg }
        val entries = candidates.map { (pkg, ri) ->
            async(scanDispatcher) {
                val ai = ri.activityInfo
                val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
                val stamp = pkgInfo?.lastUpdateTime ?: 0L
                val firstInstall = pkgInfo?.firstInstallTime ?: 0L
                // Size is baked into the name: a density change (or the earlier
                // fixed-size caches) regenerates instead of loading a stale size.
                val bannerName = "$pkg-$stamp-b$bannerW-v2.webp"
                val iconName = "$pkg-$stamp-i128.webp"

                previous?.get(pkg)?.takeIf { it.stamp == stamp }?.let { cached ->
                    if (cached.banner != null) validCacheNames.add(bannerName)
                    if (cached.icon != null) validCacheNames.add(iconName)
                    return@async cached
                }

                // Show the banner whenever the app ships one (matches the
                // original behaviour — a size threshold wrongly demoted good
                // banners whose loaded bitmap is below 320px on this density).
                val bannerDrawable = runCatching { ai.loadBanner(pm) }.getOrNull()
                // Use a consistent 32-bit raster for cached TV banners. Leave
                // texture upload to the first draw on the current render surface.
                val banner = if (bannerDrawable == null) null else
                    cachedBitmap(cacheDir, bannerName, Bitmap.Config.ARGB_8888) {
                        runCatching {
                            bannerDrawable.toBitmap(bannerW, bannerH, Bitmap.Config.ARGB_8888)
                        }.getOrNull()
                    }
                val icon = if (banner == null) {
                    // 128px: sharp on the fallback tile even on 4K panels.
                    cachedBitmap(cacheDir, iconName, Bitmap.Config.ARGB_8888) {
                        runCatching { ri.loadIcon(pm)?.toBitmap(128, 128) }.getOrNull()
                    }
                } else null
                if (banner != null) validCacheNames.add(bannerName)
                if (icon != null) validCacheNames.add(iconName)
                AppEntry(
                    pkg = pkg,
                    label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull() ?: pkg,
                    banner = banner?.asImageBitmap(),
                    icon = icon?.asImageBitmap(),
                    autoCategory = autoCategory(ai.applicationInfo),
                    tile = tileColor(pkg),
                    stamp = stamp,
                    firstInstall = firstInstall,
                )
            }
        }.awaitAll()

        // Drop cache entries for uninstalled or updated apps (this also
        // sweeps away the old .png files after the WebP migration).
        cacheDir.listFiles()?.forEach { f ->
            if (f.name !in validCacheNames) runCatching { f.delete() }
        }
        val result = entries.sortedBy { it.label.lowercase() }
        // Same content as before → return the SAME instance, so downstream
        // remember{}/State comparisons skip and nothing recomposes.
        if (result == memoryCache) return@coroutineScope memoryCache!!
        memoryCache = result
        result
    }

    /**
     * Reads a bitmap from [dir]/[name]; on miss, runs [create] and persists it
     * as LOSSLESS WebP — smaller than PNG on disk, faster to decode, and (unlike
     * the old lossy q90) never adds gradient banding to icons/banners.
     * RAM/GPU cost is unchanged either way: it's set by the decoded size.
     */
    internal fun cachedBitmap(
        dir: File,
        name: String,
        config: Bitmap.Config,
        create: () -> Bitmap?,
    ): Bitmap? {
        val f = File(dir, name)
        if (f.exists()) {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = config }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.let { return it }
        }
        val bmp = create() ?: return null
        runCatching {
            f.outputStream().use { out ->
                if (Build.VERSION.SDK_INT >= 30) {
                    bmp.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
                } else {
                    @Suppress("DEPRECATION")
                    bmp.compress(Bitmap.CompressFormat.WEBP, 100, out)
                }
            }
        }
        return bmp
    }

    private fun autoCategory(ai: ApplicationInfo?): String {
        ai ?: return "apps"
        KNOWN[ai.packageName]?.let { return it }
        when (ai.category) {
            ApplicationInfo.CATEGORY_VIDEO -> return "streaming"
            ApplicationInfo.CATEGORY_GAME -> return "games"
            ApplicationInfo.CATEGORY_AUDIO -> return "music"
        }
        @Suppress("DEPRECATION")
        if (ai.flags and ApplicationInfo.FLAG_IS_GAME != 0) return "games"
        return "apps"
    }

    /**
     * The sections an app effectively belongs to. A stored EMPTY set is
     * respected (user removed the app from every section — it appears
     * nowhere); only apps with no stored entry fall back to auto-category.
     */
    fun sectionsOf(app: AppEntry, config: LauncherConfig): Set<String> {
        // The auto-filled All-apps section is never a manual/fallback target.
        val validIds = config.categories.map { it.id }.filter { it != ALL_APPS_ID }.toSet()
        val fallback = config.categories.lastOrNull { it.id != ALL_APPS_ID }?.id ?: "apps"
        val user = config.sections[app.pkg]
        if (user != null) return user.filter { it in validIds }.toSet()
        return setOf(if (app.autoCategory in validIds) app.autoCategory else fallback)
    }

    /**
     * Groups scanned apps into the configured categories. An app may appear
     * in several sections; explicit ordering and the hidden flag are applied.
     */
    fun categorize(
        apps: List<AppEntry>,
        config: LauncherConfig,
    ): List<Pair<CategoryCfg, List<AppEntry>>> {
        val byCat = HashMap<String, MutableList<AppEntry>>()
        for (app in apps) {
            for (catId in sectionsOf(app, config)) {
                byCat.getOrPut(catId) { mutableListOf() }.add(app)
            }
        }
        return config.categories.map { cat ->
            // The All-apps section is auto-filled with every app, alphabetically,
            // ignoring per-section assignment (the hidden flag still applies).
            if (cat.id == ALL_APPS_ID) {
                val all = if (config.showHidden) apps
                else apps.filter { it.pkg !in config.hidden }
                val position = config.order[cat.id].orEmpty().withIndex().associate { it.value to it.index }
                return@map cat to all.sortedWith(compareBy<AppEntry> { position[it.pkg] ?: Int.MAX_VALUE }
                    .thenBy { it.label.lowercase() })
            }
            val list = byCat[cat.id].orEmpty()
            val explicit = config.order[cat.id].orEmpty()
            // Pinned apps keep their explicit order; the rest follow install time
            // (stable sort → same-time preloaded apps stay put, a new install lands last).
            val ordered = list.sortedWith(
                compareBy<AppEntry> {
                    val i = explicit.indexOf(it.pkg)
                    if (i >= 0) i else Int.MAX_VALUE
                }.thenBy { it.firstInstall }
            )
            val visible =
                if (config.showHidden) ordered
                else ordered.filter { it.pkg !in config.hidden }
            cat to visible
        }
    }

    /** Where per-app custom icon/banner images are cached (see [overlay]). */
    fun overridesDir(context: Context): File =
        File(context.filesDir, "overrides").apply { mkdirs() }

    private fun overrideFile(context: Context, pkg: String, kind: String) =
        File(overridesDir(context), "$pkg-$kind.webp")

    /**
     * Layers rename/reskin state on top of a scan result: manual label,
     * then manual icon/banner image (if the user picked one), then an
     * active icon pack's icon (if no manual icon was set). Unmodified
     * entries are returned as the SAME instance so Compose still skips
     * their cards.
     */
    suspend fun overlay(
        context: Context,
        apps: List<AppEntry>,
        config: LauncherConfig,
    ): List<AppEntry> = withContext(Dispatchers.Default) {
        if (config.labelOverrides.isEmpty() && config.iconPackPkg.isEmpty() &&
            overridesDir(context).listFiles().isNullOrEmpty()
        ) return@withContext apps

        val packMap = if (config.iconPackPkg.isNotEmpty()) {
            runCatching { IconPack.appFilterMap(context, config.iconPackPkg) }.getOrNull().orEmpty()
        } else emptyMap()

        apps.map { app ->
            val label = config.labelOverrides[app.pkg]
            val iconFile = overrideFile(context, app.pkg, "icon").takeIf { it.exists() }
            val bannerFile = overrideFile(context, app.pkg, "banner").takeIf { it.exists() }
            // A manual banner override always wins over the pack.
            val packDrawableName = if (bannerFile == null && app.banner == null) packMap[app.pkg] else null

            if (label == null && iconFile == null && bannerFile == null && packDrawableName == null) {
                return@map app
            }

            val overrideIcon = iconFile?.let { decodeFile(it)?.asImageBitmap() }
            val overrideBanner = when {
                bannerFile != null -> decodeFile(bannerFile)?.asImageBitmap()
                packDrawableName != null -> runCatching {
                    IconPack.loadPackBanner(context, config.iconPackPkg, packDrawableName)
                }.getOrNull()?.asImageBitmap()
                else -> null
            }

            app.copy(
                label = label ?: app.label,
                icon = overrideIcon ?: app.icon,
                // A resolved manual/pack icon replaces the app's own banner
                // too — even one it already ships — so the fallback tile
                // actually shows the new artwork instead of staying hidden
                // behind the original banner.
                banner = overrideBanner ?: if (overrideIcon != null) null else app.banner,
            )
        }
    }

    private fun decodeFile(f: File): Bitmap? {
        val key = "${f.absolutePath}|${f.lastModified()}|${f.length()}"
        overrideBitmaps.get(key)?.let { return it }
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
            ?.also { overrideBitmaps.put(key, it) }
    }

    /** Reopen the provider for the decode pass rather than retaining an unbounded byte array. */
    private suspend fun saveOverrideImage(
        context: Context, pkg: String, kind: String, source: Uri, maxDim: Int,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val input = context.contentResolver.openInputStream(source) ?: error("Image provider returned no stream")
            input.use { BitmapFactory.decodeStream(it, null, bounds) }
            val sample = ImageSizing.sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: error("Image could not be decoded")
            try { writeOverrideBitmap(context, pkg, kind, bitmap, maxDim) }
            finally { bitmap.recycle() }
        }.getOrDefault(false)
    }

    /** Writes an already-decoded bitmap (app icon, icon-pack icon) as an override, downscaled to [maxDim]. */
    private fun writeOverrideBitmap(context: Context, pkg: String, kind: String, bitmap: Bitmap, maxDim: Int): Boolean {
        val (width, height) = ImageSizing.fit(bitmap.width, bitmap.height, maxDim)
        val bmp = if (width != bitmap.width || height != bitmap.height)
            Bitmap.createScaledBitmap(bitmap, width, height, true) else bitmap
        val file = android.util.AtomicFile(overrideFile(context, pkg, kind))
        return try {
            runCatching {
                val output = file.startWrite()
                try {
                    val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSLESS
                        else { @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP }
                    check(bmp.compress(format, 100, output))
                    file.finishWrite(output)
                } catch (error: Exception) { file.failWrite(output); throw error }
                val saved = file.openRead().use { BitmapFactory.decodeStream(it) } ?: error("Image write failed")
                saved.recycle()
                overrideBitmaps.evictAll()
            }.isSuccess
        } finally { if (bmp !== bitmap) bmp.recycle() }
    }

    suspend fun saveOverrideBanner(context: Context, pkg: String, source: Uri): Boolean =
        saveOverrideImage(context, pkg, "banner", source, maxDim = 720)

    suspend fun saveOverrideBannerBitmap(context: Context, pkg: String, bitmap: Bitmap): Boolean =
        withContext(Dispatchers.IO) { writeOverrideBitmap(context, pkg, "banner", bitmap, maxDim = 720) }

    fun clearOverrideImages(context: Context, pkg: String) {
        overrideBitmaps.evictAll()
        overrideFile(context, pkg, "icon").delete()
        overrideFile(context, pkg, "banner").delete()
    }
}
