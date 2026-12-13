package com.example.expressivelauncher.data

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

import android.app.Notification
import android.app.PendingIntent
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.example.expressivelauncher.LauncherApp
import com.example.expressivelauncher.LockDisplayPreparation
import com.example.expressivelauncher.LockScreenActivity

/** Элемент уведомления для отображения на экране блокировки в стиле Liquid Glass. */
@Immutable
data class LockNotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val contentIntent: PendingIntent?,
)

/** Активные уведомления для экрана блокировки с возможностью удаления свайпом или кнопкой. */
object LockNotifications {
    private val _items = MutableStateFlow<List<LockNotificationItem>>(emptyList())
    val items: StateFlow<List<LockNotificationItem>> = _items.asStateFlow()
    fun set(list: List<LockNotificationItem>) { _items.value = list }

    fun dismiss(key: String) {
        _items.value = _items.value.filterNot { it.key == key }
        BadgeListenerService.cancel(key)
    }

    fun clearAll() {
        val keys = _items.value.map { it.key }
        _items.value = emptyList()
        keys.forEach { BadgeListenerService.cancel(it) }
    }
}

/** Счётчики уведомлений по пакетам для бейджей на иконках. */
object Badges {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts.asStateFlow()
    fun set(map: Map<String, Int>) { _counts.value = map }
}

class BadgeListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        instance = this
        refresh()
    }
    override fun onListenerDisconnected() {
        if (instance !== this) return
        instance = null
        Badges.set(emptyMap())
        LockNotifications.set(emptyList())
        // Оболочки с агрессивным энергосбережением (MIUI, ColorOS, EMUI) отвязывают слушателя — просим вернуть
        runCatching { requestRebind(android.content.ComponentName(this, BadgeListenerService::class.java)) }
    }
    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = runCatching { activeNotifications }.getOrNull() ?: return
        val visible = list.filter {
            it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
        }
        Badges.set(
            visible.asSequence()
                .filter { it.isClearable }
                .groupingBy { it.packageName }
                .eachCount()
        )
        // Показываем только реальные очищаемые уведомления (без системного фонового мусора, VPN и баннеров энергосбережения)
        val groupsWithChildren = visible.mapTo(HashSet()) { it.groupKey }
        val lockItems = list.asSequence()
            .filter {
                it.isClearable &&
                    it.notification.visibility != Notification.VISIBILITY_SECRET &&
                    (it.notification.flags and Notification.FLAG_ONGOING_EVENT == 0) &&
                    (it.notification.flags and Notification.FLAG_NO_CLEAR == 0) &&
                    (it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 || it.groupKey !in groupsWithChildren)
            }
            .sortedByDescending { it.postTime }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras ?: return@mapNotNull null
                var title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                    ?: extras.getCharSequence(Notification.EXTRA_TITLE)
                    ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))?.toString()?.trim().orEmpty()
                var text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
                if (text.isEmpty()) {
                    val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                    if (!lines.isNullOrEmpty()) {
                        text = lines.lastOrNull()?.toString()?.trim().orEmpty()
                    }
                }
                if (text.isEmpty() || title.isEmpty()) {
                    @Suppress("DEPRECATION")
                    val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                    val lastBundle = msgs?.lastOrNull() as? android.os.Bundle
                    if (lastBundle != null) {
                        val sender = lastBundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
                        val msgText = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                        if (title.isEmpty() && sender.isNotEmpty()) title = sender
                        if (text.isEmpty() && msgText.isNotEmpty()) {
                            text = if (sender.isNotEmpty() && sender != title) "$sender: $msgText" else msgText
                        }
                    }
                }
                if (title.isEmpty() && text.isEmpty()) return@mapNotNull null
                LockNotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    title = title,
                    text = text,
                    postTime = sbn.postTime,
                    contentIntent = sbn.notification.contentIntent,
                )
            }
            .take(12)
            .toList()
        LockNotifications.set(lockItems)
    }

    companion object {
        @Volatile
        private var instance: BadgeListenerService? = null

        val isConnected: Boolean get() = instance != null

        fun refreshNow() {
            instance?.refresh()
        }

        /** После переустановки APK или системного сбоя Android иногда не переподключает слушателя сам. */
        fun ensureBound(context: Context) {
            if (instance != null) {
                instance?.refresh()
                return
            }
            if (!Permissions.hasNotificationAccess(context)) return
            runCatching {
                requestRebind(android.content.ComponentName(context, BadgeListenerService::class.java))
            }
        }

        fun cancel(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }
    }
}

/** Нужен для жестов «заблокировать экран» и «открыть шторку» там, где системные вызовы недоступны. */
class GestureAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var observingWake = false
    private val sleepingLock = LockDisplayPreparation(this) { showLockScreenIfLocked(preparing = true) }
    private val wakeRetry = Runnable { showLockScreenIfLocked() }
    private val wakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            cancelPending()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    val options = (application as LauncherApp).settings.state.value.lockScreen
                    if (LockScreenActivity.canShow(this@GestureAccessibilityService, options)) sleepingLock.schedule()
                }
                Intent.ACTION_SCREEN_ON -> if (!showLockScreenIfLocked()) handler.postDelayed(wakeRetry, 180L)
            }
        }
    }

    private fun cancelPending() {
        handler.removeCallbacks(wakeRetry)
        sleepingLock.cancel()
    }

    override fun onServiceConnected() {
        instance = this
        if (observingWake) return
        ContextCompat.registerReceiver(this, wakeReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        observingWake = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopObservingWake()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopObservingWake()
        super.onDestroy()
    }

    private fun stopObservingWake() {
        if (instance === this) instance = null
        cancelPending()
        if (!observingWake) return
        unregisterReceiver(wakeReceiver)
        observingWake = false
    }

    private fun showLockScreenIfLocked(preparing: Boolean = false): Boolean {
        val options = (application as LauncherApp).settings.state.value.lockScreen
        if (!LockScreenActivity.canShow(this, options) || LockScreenActivity.isVisible) return true
        val displayReady = if (preparing) LockScreenActivity.displayHasSettled(this)
            else getSystemService(PowerManager::class.java).isInteractive
        if (!displayReady || !getSystemService(KeyguardManager::class.java).isKeyguardLocked) return false
        val launch = Intent(this, LockScreenActivity::class.java).putExtra(LockScreenActivity.EXTRA_PREPARE, preparing).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
        return runCatching { startActivity(launch) }.isSuccess
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        var instance: GestureAccessibilityService? = null

        fun lockScreen(): Boolean =
            Build.VERSION.SDK_INT >= 28 && instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true

        fun openRecents(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_RECENTS) == true

        fun openNotifications(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true
    }
}
