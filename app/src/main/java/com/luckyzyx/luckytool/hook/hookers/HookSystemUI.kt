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

        DexkitUtils.create(appInfo.sourceDir) { dexKitBridge ->
            //系统界面Feature
            loadHooker(HookSystemUIFeature(dexKitBridge))

            //状态栏功能
            loadHooker(HookSystemUIStatusBar(dexKitBridge))

            //移除强制进入超级省电模式
            loadHooker(RemoveAutoEnterSuperPowerSave(dexKitBridge))
            
            //全面屏手势相关
            loadHooker(HookSystemUIGesture(dexKitBridge))
        }

        //锁屏
        loadHooker(HookSystemUILockScreen)

        //对话框相关
        loadHooker(HookSystemUIDialog)

        //指纹相关
        loadHooker(HookSystemUIFingerPrint)

        //杂项
        loadHooker(HookSystemUiMiscellaneous)

        //自启
        loadHooker(HookSystemUIAutoStart)

        //本机适配: 独立实现, 均以 HIGHEST 优先级先写入, 原有 hook 保持原样作为兜底
        if (DeviceAdapter.isTarget(DeviceAdapter.Target.PLK110_C17)) {
            loadHooker(VolumeFeatureC17Adapter)
            loadHooker(StatusBarBatteryC17Adapter)
            loadHooker(FullScreenGestureSideSlideBarC17Adapter)
            loadHooker(FingerPrintIconAnimC17Adapter)
        }

    }
}