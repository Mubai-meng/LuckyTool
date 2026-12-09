package com.luckyzyx.luckytool.hook.hookers

import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.utils.DeviceAdapter
import com.luckyzyx.luckytool.hook.scopes.systemui.AutoWakeUpFaceUnlockNotification
import com.luckyzyx.luckytool.hook.scopes.systemui.ForceEnableScreenOffMusicSupport
import com.luckyzyx.luckytool.hook.scopes.systemui.HideLockScreenStatusBarDisplay
import com.luckyzyx.luckytool.hook.scopes.systemui.HidePanoramicAodStatusBar
import com.luckyzyx.luckytool.hook.scopes.systemui.KeepSeenLockScreenNotifications
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenBottomButton
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenCarriers
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenChargingComponent
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenChargingC17Adapter
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenClock
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenClockC17Adapter
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenComponentStyle
import com.luckyzyx.luckytool.hook.scopes.systemui.LockScreenThirdPartyWidgets
import com.luckyzyx.luckytool.hook.scopes.systemui.RemoveAodMusicWhitelist
import com.luckyzyx.luckytool.hook.scopes.systemui.RemoveLockScreenBottomSOSButton
import com.luckyzyx.luckytool.hook.scopes.systemui.RemoveLockScreenCloseNotificationButton
import com.luckyzyx.luckytool.hook.scopes.systemui.RemoveTopLockScreenIcon
import com.luckyzyx.luckytool.utils.A13
import com.luckyzyx.luckytool.utils.A16
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.SDK
import com.luckyzyx.luckytool.utils.getOSVersionCode

object HookSystemUILockScreen : YukiBaseHooker() {
    override fun onHook() {
        val osCode = getOSVersionCode

        //本机适配: 必须排在最前. 原有 hook 在目标缺失时会抛异常中断后续加载,
        //适配器放在后面就永远不会被执行
        DeviceAdapter.logState()
        if (DeviceAdapter.isTarget(DeviceAdapter.Target.PLK110_C17)) {
            DeviceAdapter.loadHookerSafely(this, LockScreenChargingC17Adapter)
            DeviceAdapter.loadHookerSafely(this, LockScreenClockC17Adapter)
        }

        //锁屏时钟
        DeviceAdapter.loadHookerSafely(this, LockScreenClock)

        //锁屏时钟组件样式
        DeviceAdapter.loadHookerSafely(this, LockScreenComponentStyle)

        //锁屏充电组件
        DeviceAdapter.loadHookerSafely(this, LockScreenChargingComponent)

        //锁屏底部按钮
        DeviceAdapter.loadHookerSafely(this, LockScreenBottomButton)

        //锁屏状态栏运营商
        DeviceAdapter.loadHookerSafely(this, LockScreenCarriers)

        //隐藏锁屏状态栏显示
        if (preferences(ModulePrefs).getBoolean("hide_lock_screen_status_bar_display", false)) {
            DeviceAdapter.loadHookerSafely(this, HideLockScreenStatusBarDisplay)
        }
        //隐藏全景息屏状态栏
        if (preferences(ModulePrefs).getBoolean("hide_panoramic_aod_status_bar", false)) {
            if (osCode >= 37) DeviceAdapter.loadHookerSafely(this, HidePanoramicAodStatusBar)
        }
        //移除SOS紧急联络按钮
        if (preferences(ModulePrefs).getBoolean("remove_lock_screen_bottom_sos_button", false)) {
            if (SDK >= A13) DeviceAdapter.loadHookerSafely(this, RemoveLockScreenBottomSOSButton)
        }
        //移除锁屏顶部图标
        if (preferences(ModulePrefs).getBoolean("remove_top_lock_screen_icon", false)) {
            DeviceAdapter.loadHookerSafely(this, RemoveTopLockScreenIcon)
        }
        //移除锁屏关闭通知按钮
        if (preferences(ModulePrefs).getBoolean("remove_lock_screen_close_notification_button", false)) {
            if (osCode < 33) DeviceAdapter.loadHookerSafely(this, RemoveLockScreenCloseNotificationButton)
        }
        //移除息屏音乐白名单
        if (preferences(ModulePrefs).getBoolean("remove_aod_music_whitelist", false)) {
            if (SDK >= A13) DeviceAdapter.loadHookerSafely(this, RemoveAodMusicWhitelist)
        }
        //强制启用息屏音乐支持
        if (preferences(ModulePrefs).getBoolean("force_enable_screen_off_music_support", false)) {
            if (osCode in 26..33) DeviceAdapter.loadHookerSafely(this, ForceEnableScreenOffMusicSupport)
        }
        //锁屏保留已查看的通知
        if (preferences(ModulePrefs).getBoolean("keep_seen_lock_screen_notifications", false)) {
            if (SDK >= A16) DeviceAdapter.loadHookerSafely(this, KeepSeenLockScreenNotifications)
        }
        //通知自动唤醒面部解锁
        if (preferences(ModulePrefs).getBoolean("auto_wake_up_face_unlock_notification", false)) {
            DeviceAdapter.loadHookerSafely(this, AutoWakeUpFaceUnlockNotification)
        }
        //锁屏第三方小组件
        if (preferences(ModulePrefs).getBoolean("lock_screen_third_party_widgets", false)) {
            if (osCode >= 35) DeviceAdapter.loadHookerSafely(this, LockScreenThirdPartyWidgets)
        }
    }
}