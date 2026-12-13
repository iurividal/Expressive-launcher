package com.example.expressivelauncher.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.GestureAccessibilityService
import com.example.expressivelauncher.data.LockClockFace
import com.example.expressivelauncher.data.LockCollectionsStore
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.data.LockShortcut
import com.example.expressivelauncher.data.LockUnlockStyle
import com.example.expressivelauncher.data.Permissions
import com.example.expressivelauncher.ui.components.CustomWallpaper
import com.example.expressivelauncher.ui.components.LauncherToast
import com.example.expressivelauncher.ui.components.LockWallpaper
import com.example.expressivelauncher.ui.home.BuiltinWallpaperStrip
import com.example.expressivelauncher.ui.home.HomeActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun LockScreenPage(vm: LauncherViewModel, actions: HomeActions) {
    val settings by vm.settings.collectAsState()
    val lock = settings.lockScreen
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appliedMsg = stringResource(R.string.wallpaper_applied)
    val failedMsg = stringResource(R.string.custom_wallpaper_failed)
    fun update(transform: (LockScreenOptions) -> LockScreenOptions) =
        vm.updateSettings { it.copy(lockScreen = transform(it.lockScreen)) }

    val handleLockPhoto: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) scope.launch {
            if (LockWallpaper.save(context, uri)) {
                withContext(Dispatchers.IO) {
                    LockCollectionsStore.clearActivePreset(context, LockWallpaper.file(context))
                }
                LockWallpaper.applyToSystemLock(context)
                LauncherToast.show(appliedMsg)
            } else {
                LauncherToast.show(failedMsg)
            }
        }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), handleLockPhoto)
    val fallbackPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), handleLockPhoto)
    val openPhotoPicker = {
        runCatching {
            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            runCatching { fallbackPick.launch(arrayOf("image/*")) }
        }
        Unit
    }

    SettingsSection(null) {
        ToggleItem(Icons.Rounded.Lock, stringResource(R.string.lock_enable), stringResource(R.string.lock_enable_hint), lock.enabled) {
            update { current -> current.copy(enabled = it) }
        }
        ActionItem(
            Icons.Rounded.Visibility,
            stringResource(R.string.lock_preview_test),
            stringResource(R.string.lock_preview_test_hint),
            onClick = actions::previewLockScreen,
        )
        ActionItem(Icons.Rounded.Fingerprint, stringResource(R.string.lock_system_security), stringResource(R.string.lock_system_security_hint), onClick = {
            runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
        })
        val styles = listOf(
            LockUnlockStyle.FINGERPRINT to stringResource(R.string.lock_style_fingerprint),
            LockUnlockStyle.LOCK to stringResource(R.string.lock_style_lock),
            LockUnlockStyle.PILL to stringResource(R.string.lock_style_pill),
            LockUnlockStyle.SWIPE_ONLY to stringResource(R.string.lock_style_swipe_only),
            LockUnlockStyle.SYSTEM to stringResource(R.string.lock_style_system),
        )
        ChoiceItem(
            Icons.Rounded.Fingerprint,
            stringResource(R.string.lock_unlock_style),
            stringResource(R.string.lock_unlock_style_description),
            styles,
            lock.unlockStyle,
        ) {
            update { current -> current.copy(unlockStyle = it) }
        }
        if (lock.enabled && lock.unlockStyle != LockUnlockStyle.SYSTEM) {
            val a11yLive = GestureAccessibilityService.instance != null
            val a11yEnabledInSettings = Permissions.hasAccessibility(context)
            val overAppsHint = when {
                a11yLive -> stringResource(R.string.lock_over_apps_active)
                a11yEnabledInSettings -> stringResource(R.string.lock_over_apps_reconnect)
                else -> stringResource(R.string.lock_over_apps_hint)
            }
            ActionItem(
                Icons.Rounded.Lock,
                stringResource(R.string.lock_over_apps),
                overAppsHint,
                onClick = actions::openAccessibilitySettings,
            )
        }
        if (lock.unlockStyle.hasButton) {
            ToggleItem(
                Icons.Rounded.Fingerprint,
                stringResource(R.string.lock_unlock_shape),
                stringResource(R.string.lock_unlock_shape_hint),
                lock.unlockShape,
            ) {
                update { current -> current.copy(unlockShape = it) }
            }
            val fpPct: (Float) -> String = { context.getString(R.string.lock_percent, (it * 100).roundToInt()) }
            SliderItem(Icons.Rounded.Fingerprint, stringResource(R.string.lock_fp_size), lock.fingerprintSize, 0.6f..1.6f, fpPct) {
                update { current -> current.copy(fingerprintSize = it) }
            }
            SliderItem(Icons.Rounded.Fingerprint, stringResource(R.string.lock_fp_position), lock.fingerprintOffsetY, -36f..240f, { "${it.roundToInt()} dp" }) {
                update { current -> current.copy(fingerprintOffsetY = it) }
            }
        }
        if (!Permissions.hasNotificationAccess(context)) {
            ActionItem(
                Icons.Rounded.Notifications,
                stringResource(R.string.lock_notif_access),
                stringResource(R.string.lock_notif_access_hint),
                onClick = actions::requestBadgeAccess,
            )
        }
        val notifPct: (Float) -> String = { context.getString(R.string.lock_percent, (it * 100).roundToInt()) }
        SliderItem(Icons.Rounded.Notifications, stringResource(R.string.lock_notif_position), lock.notificationsPosition, 0f..1f, notifPct) {
            update { current -> current.copy(notificationsPosition = it) }
        }
    }
    SettingsSection(stringResource(R.string.lock_wallpaper)) {
        GroupItem {
            Column(Modifier.padding(12.dp)) {
                BuiltinWallpaperStrip { preset ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val src = LockWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                                ?: CustomWallpaper.file(context).takeIf { it.exists() && it.length() > 0L }
                            val (items, activeId) = LockCollectionsStore.load(context, lock, null)
                            LockCollectionsStore.ensurePhotoSnapshotted(context, items, activeId, src)
                        }
                        val bmp = withContext(Dispatchers.Default) { preset.render(1080, 2400) }
                        if (LockWallpaper.saveBitmap(context, bmp)) {
                            LockWallpaper.applyToSystemLock(context)
                            LauncherToast.show(appliedMsg)
                        }
                    }
                }
            }
        }
        ActionItem(
            Icons.Rounded.PhotoLibrary,
            stringResource(R.string.lock_wallpaper_pick),
            stringResource(R.string.lock_wallpaper_pick_hint),
            onClick = openPhotoPicker,
        )
        ActionItem(
            Icons.Rounded.Home,
            stringResource(R.string.lock_wallpaper_same),
            stringResource(R.string.lock_wallpaper_same_hint),
            onClick = {
                LockWallpaper.clear(context)
                LauncherToast.show(appliedMsg)
            },
        )
    }
    SettingsSection(stringResource(R.string.clock)) {
        val faces = listOf(
            LockClockFace.LIQUID to stringResource(R.string.lock_face_liquid),
            LockClockFace.EXPRESSIVE to stringResource(R.string.lock_face_expressive),
            LockClockFace.SOFT to stringResource(R.string.lock_face_soft),
            LockClockFace.BOLD to stringResource(R.string.lock_face_bold),
            LockClockFace.SERIF to stringResource(R.string.lock_face_serif),
            LockClockFace.MONO to stringResource(R.string.lock_face_mono),
            LockClockFace.STACKED to stringResource(R.string.lock_face_stacked),
            LockClockFace.OUTLINE to stringResource(R.string.lock_face_outline),
        )
        ChoiceItem(Icons.Rounded.Schedule, stringResource(R.string.lock_clock_face), null, faces, lock.face) {
            update { current -> current.copy(face = it) }
        }
        val format: (Float) -> String = { context.getString(R.string.lock_percent, (it * 100).roundToInt()) }
        SliderItem(Icons.Rounded.SwapHoriz, stringResource(R.string.lock_clock_width), lock.width, 0.6f..1.2f, format) {
            update { current -> current.copy(width = it) }
        }
        val maximumHeight = if (lock.face == LockClockFace.LIQUID)
            com.example.expressivelauncher.data.LOCK_CLOCK_GLASS_MAX_HEIGHT
        else com.example.expressivelauncher.data.LOCK_CLOCK_DEFAULT_MAX_HEIGHT
        SliderItem(Icons.Rounded.Height, stringResource(R.string.lock_clock_height), lock.height, 0.7f..maximumHeight, format) {
            update { current -> current.copy(height = it) }
        }
        SliderItem(Icons.Rounded.FormatBold, stringResource(R.string.lock_clock_depth), lock.depth, 0.5f..1.9f, format) {
            update { current -> current.copy(depth = it) }
        }
        SliderItem(Icons.Rounded.RoundedCorner, stringResource(R.string.lock_clock_roundness), lock.roundness, 0f..1f, format) {
            update { current -> current.copy(roundness = it) }
        }
        GroupItem {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) {
                ClockColorControls(lock) { next -> update { next } }
            }
        }
    }
    SettingsSection(stringResource(R.string.lock_widgets)) {
        ToggleItem(Icons.Rounded.CalendarToday, stringResource(R.string.lock_date), null, lock.date) {
            update { current -> current.copy(date = it) }
        }
        ToggleItem(Icons.Rounded.BatteryFull, stringResource(R.string.lock_battery), null, lock.battery) {
            update { current -> current.copy(battery = it) }
        }
        ToggleItem(Icons.Rounded.Alarm, stringResource(R.string.lock_alarm), null, lock.alarm) {
            update { current -> current.copy(alarm = it) }
        }
        ToggleItem(Icons.Rounded.CalendarToday, stringResource(R.string.lock_widget_calendar), null, lock.calendar) {
            update { current -> current.copy(calendar = it) }
        }
        ToggleItem(Icons.Rounded.Wifi, stringResource(R.string.lock_widget_network), null, lock.network) {
            update { current -> current.copy(network = it) }
        }
        ToggleItem(Icons.Rounded.CalendarMonth, stringResource(R.string.lock_widget_week), null, lock.weekInfo) {
            update { current -> current.copy(weekInfo = it) }
        }
        val shortcutChoices = listOf(
            LockShortcut.FLASHLIGHT to stringResource(R.string.lock_flashlight),
            LockShortcut.CAMERA to stringResource(R.string.lock_camera),
            LockShortcut.CALCULATOR to stringResource(R.string.lock_shortcut_calculator),
            LockShortcut.CLOCK to stringResource(R.string.lock_shortcut_clock),
            LockShortcut.SETTINGS to stringResource(R.string.lock_shortcut_settings),
            LockShortcut.NONE to stringResource(R.string.lock_shortcut_none),
        )
        ChoiceItem(Icons.Rounded.FlashlightOn, stringResource(R.string.lock_shortcut_left), null, shortcutChoices, lock.leftShortcut) {
            update { current -> current.copy(leftShortcut = it) }
        }
        ChoiceItem(Icons.Rounded.CameraAlt, stringResource(R.string.lock_shortcut_right), null, shortcutChoices, lock.rightShortcut) {
            update { current -> current.copy(rightShortcut = it) }
        }
    }
}
