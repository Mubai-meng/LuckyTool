package com.luckyzyx.luckytool.hook.hookers

import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.scopes.systemui.FingerPrintIconAnimC17Adapter
import com.luckyzyx.luckytool.hook.scopes.systemui.FullScreenGestureSideSlideBarC17Adapter
import com.luckyzyx.luckytool.hook.scopes.systemui.HookSystemUIFeature
import com.luckyzyx.luckytool.hook.scopes.systemui.RemoveAutoEnterSuperPowerSave
import com.luckyzyx.luckytool.hook.scopes.systemui.StatusBarBatteryC17Adapter
import com.luckyzyx.luckytool.hook.scopes.systemui.VolumeFeatureC17Adapter
import com.luckyzyx.luckytool.hook.utils.DeviceAdapter
import com.luckyzyx.luckytool.utils.DexkitUtils

object HookSystemUI : YukiBaseHooker() {
    override fun onHook() {

        //本机适配: 必须排在最前. 原有 hook 在目标缺失时会抛异常中断后续加载,
        //适配器放在后面就永远不会被执行
        DeviceAdapter.logState()
        if (DeviceAdapter.isTarget(DeviceAdapter.Target.PLK110_C17)) {
            DeviceAdapter.loadHookerSafely(this, VolumeFeatureC17Adapter)
            DeviceAdapter.loadHookerSafely(this, StatusBarBatteryC17Adapter)
            DeviceAdapter.loadHookerSafely(this, FullScreenGestureSideSlideBarC17Adapter)
            DeviceAdapter.loadHookerSafely(this, FingerPrintIconAnimC17Adapter)
        }

        DexkitUtils.create(appInfo.sourceDir) { dexKitBridge ->
            //系统界面Feature
            DeviceAdapter.loadHookerSafely(this, HookSystemUIFeature(dexKitBridge))

            //状态栏功能
            DeviceAdapter.loadHookerSafely(this, HookSystemUIStatusBar(dexKitBridge))

            //移除强制进入超级省电模式
            DeviceAdapter.loadHookerSafely(this, RemoveAutoEnterSuperPowerSave(dexKitBridge))
            
            //全面屏手势相关
            DeviceAdapter.loadHookerSafely(this, HookSystemUIGesture(dexKitBridge))
        }

        //锁屏
        DeviceAdapter.loadHookerSafely(this, HookSystemUILockScreen)

        //对话框相关
        DeviceAdapter.loadHookerSafely(this, HookSystemUIDialog)

        //指纹相关
        DeviceAdapter.loadHookerSafely(this, HookSystemUIFingerPrint)

        //杂项
        DeviceAdapter.loadHookerSafely(this, HookSystemUiMiscellaneous)

        //自启
        DeviceAdapter.loadHookerSafely(this, HookSystemUIAutoStart)

    }
}