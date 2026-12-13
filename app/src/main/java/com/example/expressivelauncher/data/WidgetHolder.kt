package com.example.expressivelauncher.data

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Хост-вью виджета с обходом проблемы Jetpack Compose AndroidView:
 * асинхронные обновления RemoteViews (например, подгрузка фото в виджетах галереи и AdapterViewFlipper)
 * вызывают requestLayout(), который AndroidViewHolder иногда не переразмеряет до следующего касания.
 */
class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    private var relayoutPosted = false
    private val relayoutRunnable = Runnable {
        relayoutPosted = false
        val w = width
        val h = height
        if (w > 0 && h > 0 && isAttachedToWindow) {
            measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
            )
            layout(left, top, right, bottom)
        }
    }

    init {
        // Убираем системный defaultPadding, иначе виджеты галереи получают лишние рамки или обрезаются
        setPadding(0, 0, 0, 0)
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        runCatching { super.updateAppWidget(remoteViews) }
        setPadding(0, 0, 0, 0)
        scheduleRelayout()
    }

    override fun requestLayout() {
        super.requestLayout()
        scheduleRelayout()
    }

    private fun scheduleRelayout() {
        if (!relayoutPosted && width > 0 && height > 0 && isAttachedToWindow) {
            relayoutPosted = true
            post(relayoutRunnable)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(relayoutRunnable)
        relayoutPosted = false
        super.onDetachedFromWindow()
    }
}

private class LauncherAppWidgetHost(context: Context, hostId: Int) : AppWidgetHost(context, hostId) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        LauncherAppWidgetHostView(context)
}

/** Один AppWidgetHost на процесс. Слушает обновления, пока Activity на экране. */
class WidgetHolder(context: Context) {
    private val appContext = context.applicationContext
    private val userManager = appContext.getSystemService(Context.USER_SERVICE) as UserManager
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host: AppWidgetHost = LauncherAppWidgetHost(appContext, HOST_ID)
    private var listening = false
    /** Заметки о сбоях пишутся в файл: только не в главном потоке, иначе кадр с виджетом может подвиснуть. */
    private val logScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun startListening() {
        if (listening) return
        listening = true
        runCatching { host.startListening() }.onFailure { e ->
            listening = false
            logScope.launch { CrashLog.note(appContext, "AppWidgetHost.startListening не сработал: виджеты не будут обновляться", e) }
        }
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        runCatching { host.stopListening() }
    }

    fun allocateId(): Int = host.allocateAppWidgetId()
    fun delete(id: Int) {
        views.remove(id)
        sentSizes.remove(id)
        runCatching { host.deleteAppWidgetId(id) }
    }
    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    fun canReconfigure(id: Int): Boolean {
        val info = info(id) ?: return false
        if (info.configure == null) return false
        return if (Build.VERSION.SDK_INT >= 28) {
            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
        } else true
    }

    fun providers(): List<AppWidgetProviderInfo> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<AppWidgetProviderInfo>()
        for (profile in userManager.userProfiles) {
            val list = runCatching { manager.getInstalledProvidersForProfile(profile) }.getOrNull().orEmpty()
            for (p in list) {
                val key = "${p.provider.flattenToString()}#${userManager.getSerialNumberForUser(p.profile)}"
                if (seen.add(key)) out += p
            }
        }
        return if (out.isNotEmpty()) out else manager.installedProviders
    }

    /**
     * View виджета создаётся один раз и переиспользуется. Раньше она создавалась заново при каждом входе
     * в композицию, а страница стола выходит из композиции при перелистывании: каждое возвращение на страницу
     * заново раздувало RemoteViews (кадры по 25–35 мс в трассе) и будило провайдера новым размером.
     */
    private val views = HashMap<Int, AppWidgetHostView>()
    private val sentSizes = HashMap<Int, Long>()

    fun createView(context: Context, id: Int): AppWidgetHostView? {
        // View другой (уже уходящей) активности не переиспользуем: её контекст скоро умрёт вместе с ней
        views[id]?.takeIf { it.context === context }?.let { v ->
            // Прошлый контейнер Compose уже отпустил view; если нет — забираем
            (v.parent as? android.view.ViewGroup)?.removeView(v)
            v.setPadding(0, 0, 0, 0)
            return v
        }
        val info = info(id) ?: return null
        sentSizes.remove(id)
        return runCatching { host.createView(context, id, info) }
            .onFailure { e -> logScope.launch { CrashLog.note(appContext, "Не удалось создать виджет ${info.provider.flattenToShortString()}", e) } }
            .getOrNull()?.also {
                it.setPadding(0, 0, 0, 0)
                views[id] = it
            }
    }

    /** Сообщает провайдеру размер, только если он изменился: каждое сообщение — это новый RemoteViews от провайдера. */
    fun shouldSendSize(id: Int, widthDp: Int, heightDp: Int): Boolean {
        val packed = (widthDp.toLong() shl 32) or (heightDp.toLong() and 0xFFFFFFFFL)
        if (sentSizes[id] == packed) return false
        sentSizes[id] = packed
        return true
    }

    /**
     * Активность [owner] уничтожается: её view держат её контекст, их убираем из кэша. Только её: новая активность
     * создаётся раньше, чем старая получает onDestroy, и уже успевает взять свои view — их трогать нельзя,
     * иначе виджеты на столе пропадают.
     */
    fun releaseViews(owner: Context) {
        val it = views.entries.iterator()
        while (it.hasNext()) {
            val (id, v) = it.next()
            if (v.context === owner) {
                (v.parent as? android.view.ViewGroup)?.removeView(v)
                it.remove()
                sentSizes.remove(id)
            }
        }
    }

    companion object {
        const val HOST_ID = 1024
    }
}
