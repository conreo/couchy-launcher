package com.conreo.couchytv.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import com.conreo.couchytv.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val UPDATE_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
private const val UPDATE_JOB_ID = 553411

private fun updateDevicePrefs(context: Context) =
    context.applicationContext.getSharedPreferences("app_update_device", Context.MODE_PRIVATE)

internal object AppUpdateChecks {
    private val checkLock = Mutex()

    @Serializable
    private data class CachedResult(val installedCode: Int, val companionCode: Long?, val candidates: List<AppUpdate>)

    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.getPendingJob(UPDATE_JOB_ID) != null) return
        val job = JobInfo.Builder(UPDATE_JOB_ID, ComponentName(context, AppUpdateCheckJob::class.java))
            .setPeriodic(UPDATE_CHECK_INTERVAL_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(job) }
            .onFailure { BetaDiagnostics.failure("Update check scheduling", it) }
    }

    suspend fun check(context: Context, repository: AppUpdates, channel: UpdateChannel): List<AppUpdate> =
        checkLock.withLock {
            BetaDiagnostics.event("Update check channel=$channel")
            val companionCode = repository.companionVersionCode()
            val candidates = repository.check(channel)
            updateDevicePrefs(context).edit().putString(
                cacheKey(channel),
                Json.encodeToString(CachedResult.serializer(), CachedResult(BuildConfig.VERSION_CODE, companionCode, candidates)),
            ).apply()
            BetaDiagnostics.event("Update check completed channel=$channel candidates=${candidates.map { it.version }}")
            candidates
        }

    suspend fun checkAutomatically(context: Context, schedulePeriodic: Boolean = false) {
        if (!BuildConfig.GITHUB_UPDATES) return
        val repository = AppUpdates(context)
        if (!withContext(Dispatchers.IO) { repository.isSupported() }) return
        if (schedulePeriodic) schedule(context)
        val channel = ConfigStore(context).flow.first().updateChannel
        check(context, repository, channel)
    }

    fun results(context: Context, channel: UpdateChannel) = callbackFlow {
        val prefs = updateDevicePrefs(context)
        val key = cacheKey(channel)
        fun publish() {
            val cached = prefs.getString(key, null)?.let { encoded ->
                runCatching { Json.decodeFromString(CachedResult.serializer(), encoded) }.getOrNull()
            }
            val installedCompanion = RemoteCompanion.installedPackage(context)?.longVersionCode
            trySend(cached?.candidates.orEmpty().filter { update ->
                when (update.target) {
                    UpdateTarget.Launcher -> cached?.installedCode == BuildConfig.VERSION_CODE
                    UpdateTarget.Companion -> installedCompanion != null && cached?.companionCode == installedCompanion
                }
            })
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == key) publish()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        publish()
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private fun cacheKey(channel: UpdateChannel) = "update_candidates_${channel.name}"
}

/** The periodic check is independent of the Home activity's lifetime. */
class AppUpdateCheckJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        work = scope.launch {
            try {
                AppUpdateChecks.checkAutomatically(applicationContext)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BetaDiagnostics.failure("Scheduled update check", error)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

internal object UpdateWizardRequest {
    private const val VERSION = "wizard_target_version"
    private const val PRIOR_CODE = "wizard_previous_code"

    fun save(context: Context, target: String, checked: Boolean): Boolean =
        with(updateDevicePrefs(context).edit()) {
            if (checked) putString(VERSION, target).putInt(PRIOR_CODE, BuildConfig.VERSION_CODE)
            else remove(VERSION).remove(PRIOR_CODE)
            // Android can replace the process after the installer accepts the update.
            commit()
        }

    fun isReady(context: Context): Boolean = with(updateDevicePrefs(context)) {
        shouldRunUpdateWizard(
            getString(VERSION, null), getInt(PRIOR_CODE, -1),
            BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE,
        )
    }

    fun cancel(context: Context, target: String) {
        val prefs = updateDevicePrefs(context)
        if (prefs.getString(VERSION, null) == target) prefs.edit().remove(VERSION).remove(PRIOR_CODE).apply()
    }

    fun complete(context: Context) = cancel(context, BuildConfig.VERSION_NAME)
}

internal fun shouldRunUpdateWizard(target: String?, priorCode: Int, installedVersion: String, installedCode: Int) =
    !target.isNullOrBlank() && target == installedVersion && priorCode >= 0 && installedCode > priorCode
