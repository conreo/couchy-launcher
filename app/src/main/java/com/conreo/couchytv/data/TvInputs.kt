package com.conreo.couchytv.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Handler
import android.os.Looper
import com.conreo.couchytv.Actions
import java.text.Collator
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal data class TvInput(val id: String, val label: String, val type: Int, val passthrough: Boolean)

internal fun tvInputsFlow(context: Context) = callbackFlow {
    val packages = context.packageManager
    val manager = context.getSystemService(TvInputManager::class.java)
    if (manager == null || Actions.isFireTv(context) ||
        !packages.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    ) {
        trySend(emptyList<TvInput>())
        close()
        return@callbackFlow
    }

    fun refresh() {
        val inputs = try {
            manager.tvInputList.orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }.filter { input ->
            !input.isHidden(context) && (input.isPassthroughInput ||
                (input.type == TvInputInfo.TYPE_TUNER && input.tunerCount > 0 &&
                    packages.checkPermission(
                        "android.permission.TV_INPUT_HARDWARE", input.serviceInfo.packageName,
                    ) == PackageManager.PERMISSION_GRANTED))
        }
        val ids = inputs.mapTo(HashSet()) { it.id }
        val collator = Collator.getInstance(context.resources.configuration.locales[0])
        trySend(
            inputs.filter { it.parentId !in ids }.map { input ->
                val label = input.loadCustomLabel(context)?.takeIf { it.isNotBlank() }
                    ?: input.loadLabel(context)
                TvInput(input.id, label.toString(), input.type, input.isPassthroughInput)
            }.sortedWith(compareBy(collator) { it.label }),
        )
    }

    val callback = object : TvInputManager.TvInputCallback() {
        override fun onInputAdded(inputId: String) = refresh()
        override fun onInputRemoved(inputId: String) = refresh()
        override fun onInputUpdated(inputId: String) = refresh()
        override fun onTvInputInfoUpdated(inputInfo: TvInputInfo) = refresh()
    }
    try {
        manager.registerCallback(callback, Handler(Looper.getMainLooper()))
    } catch (_: SecurityException) {
        refresh()
        close()
        return@callbackFlow
    }
    refresh()
    awaitClose { manager.unregisterCallback(callback) }
}

internal fun openTvInput(context: Context, input: TvInput): Boolean {
    val uri = if (input.passthrough) TvContract.buildChannelUriForPassthroughInput(input.id)
        else TvContract.buildChannelsUriForInput(input.id)
    val mimeType = if (input.passthrough) TvContract.Channels.CONTENT_ITEM_TYPE
        else TvContract.Channels.CONTENT_TYPE
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType)
        .putExtra(TvInputInfo.EXTRA_INPUT_ID, input.id)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
    for (handler in context.packageManager.queryIntentActivities(intent, flags)) {
        val activity = handler.activityInfo
        if (!activity.exported) continue
        try {
            context.startActivity(Intent(intent).setClassName(activity.packageName, activity.name))
            return true
        } catch (_: ActivityNotFoundException) {
            // The handler can change between resolution and launch.
        } catch (_: SecurityException) {
            // Some OEM activities require a system permission even when exported.
        }
    }
    return false
}
