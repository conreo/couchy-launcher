package com.conreo.couchytv.ui

import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

internal data class AppFocusPosition(val packageName: String, val sectionId: String = "")

internal data class PendingUninstall(
    val removed: AppFocusPosition,
    val order: List<AppFocusPosition>,
    val fromSettings: Boolean,
) {
    fun nextPosition(available: List<AppFocusPosition>): AppFocusPosition? {
        val index = order.indexOf(removed)
        val surviving = available.toSet()
        return order.drop(index + 1).firstOrNull { it in surviving }
            ?: order.take(index.coerceAtLeast(0)).lastOrNull { it in surviving }
            ?: available.firstOrNull()
    }
}

internal val pendingUninstallSaver = listSaver<PendingUninstall?, String>(
    save = { pending ->
        pending?.let {
            listOf(it.removed.packageName, it.removed.sectionId, it.fromSettings.toString()) +
                it.order.flatMap { position -> listOf(position.packageName, position.sectionId) }
        }.orEmpty()
    },
    restore = { values ->
        if (values.size < 3) null else PendingUninstall(
            AppFocusPosition(values[0], values[1]),
            values.drop(3).chunked(2).map { AppFocusPosition(it[0], it[1]) },
            values[2].toBoolean(),
        )
    },
)

internal class UninstallFocus(val position: AppFocusPosition, private val onFinished: () -> Unit) {
    private val requester = FocusRequester()
    private var focused = false

    fun modifierFor(packageName: String): Modifier =
        if (packageName == position.packageName) {
            Modifier.focusRequester(requester).onFocusChanged { focused = it.isFocused }
        } else Modifier

    suspend fun request() {
        // Lazy rows and animated docks may attach their focus nodes after scrolling.
        repeat(20) {
            withFrameNanos {}
            if (!focused) runCatching { requester.requestFocus() }
            if (focused) {
                onFinished()
                return
            }
        }
        onFinished()
    }
}
