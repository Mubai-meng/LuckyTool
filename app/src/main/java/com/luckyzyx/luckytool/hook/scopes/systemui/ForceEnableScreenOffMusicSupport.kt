package com.luckyzyx.luckytool.hook.scopes.systemui

import android.content.Context
import android.provider.Settings
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.VariousClass
import com.highcapable.kavaref.extension.classOf
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.utils.SettingsUtils

object ForceEnableScreenOffMusicSupport : YukiBaseHooker() {
    override fun onHook() {
        val statisticUtil = VariousClass(
            "com.oplusos.systemui.notification.util.NotificationStatisticUtil",  //C13
            "com.oplus.systemui.notification.mediapanel.util.AodMediaStatisticUtil"  //C14
        )

        //Source OplusBlackScreenGestureControllExImpl
        VariousClass(
            "com.oplus.systemui.keyguard.gesture.OplusBlackScreenGestureControllExImpl", //C13
            "com.oplus.systemui.keyguard.gesture.OplusBlackScreenGestureControllExImpl" //C14
        ).toClass().resolve().apply {
            (firstMethodOrNull { name = "resetAodMediaSupportConfig" }
                ?: firstMethodOrNull { name = "init" })?.hook {
                after {
                    val context = firstFieldOrNull { name = "mContext" }?.of(instance)?.get<Context>()
                        ?: return@after
                    SettingsUtils.putIntForUser(
                        classOf<Settings.Secure>(), context.contentResolver,
                        "aod_media_support", 1, 0
                    )
                    statisticUtil.toClass().resolve().firstMethodOrNull {
                        name = "setAodMediaSupport"
                        parameterCount = 1
                    }?.invoke(true)
                }
            }
        }
    }
}