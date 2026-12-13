package com.example.expressivelauncher.ai

import android.content.Context
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.data.AppStyle
import com.example.expressivelauncher.data.AppStyles
import com.example.expressivelauncher.data.DesktopPlugin
import com.example.expressivelauncher.data.DesktopPlugins
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.data.Settings
import java.util.UUID

/**
 * Снимок состояния лаунчера до выполнения команды ассистента.
 * Позволяет мгновенно откатить любое изменение кнопкой «Отменить» или фразой «Верни всё как было».
 */
internal data class AiSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val summary: String,
    val settings: Settings,
    val items: List<HomeItem>,
    val appStyles: Map<String, AppStyle?> = emptyMap(),
    val plugins: List<DesktopPlugin>? = null,
    val addedWidgetIds: List<Int> = emptyList(),
)

internal class AiUndoManager {
    private val stack = ArrayDeque<AiSnapshot>()

    val canUndo: Boolean get() = stack.isNotEmpty()
    val size: Int get() = stack.size

    fun push(snapshot: AiSnapshot) {
        stack.addLast(snapshot)
        while (stack.size > MAX_HISTORY) stack.removeFirst()
    }

    fun has(id: String): Boolean = stack.any { it.id == id }

    fun undoLatest(context: Context, vm: LauncherViewModel, steps: Int = 1): List<String> {
        val count = steps.coerceIn(1, stack.size.coerceAtLeast(1))
        val reverted = ArrayList<String>(count)
        repeat(count) {
            val snap = stack.removeLastOrNull() ?: return reverted
            applySnapshot(context, vm, snap)
            reverted += snap.summary
        }
        return reverted
    }

    fun undoById(context: Context, vm: LauncherViewModel, id: String): String? {
        val idx = stack.indexOfLast { it.id == id }
        if (idx < 0) return null
        val snap = stack.removeAt(idx)
        applySnapshot(context, vm, snap)
        return snap.summary
    }

    fun clear() = stack.clear()

    private fun applySnapshot(context: Context, vm: LauncherViewModel, snap: AiSnapshot) {
        vm.restoreSnapshot(snap.settings, snap.items, snap.addedWidgetIds)
        for ((appKey, style) in snap.appStyles) {
            AppStyles.set(context, appKey, style ?: AppStyle())
        }
        if (snap.plugins != null) {
            val store = DesktopPlugins(context)
            for (p in snap.plugins) {
                store.setEnabled(p.id, p.enabled)
                store.setInteractive(p.id, p.interactive)
            }
        }
    }

    companion object {
        private const val MAX_HISTORY = 24
    }
}
