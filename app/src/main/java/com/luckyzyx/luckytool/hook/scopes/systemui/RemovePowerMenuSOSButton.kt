package com.luckyzyx.luckytool.hook.scopes.systemui

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.VariousClass
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object RemovePowerMenuSOSButton : YukiBaseHooker() {
    override fun onHook() {
        //Source GlobalActionsUtils
        VariousClass(
            "com.oplusos.systemui.common.util.GlobalActionsUtils", //C13
            "com.oplusos.systemui.common.util.GlobalActionsUtils" //C14 C15
        ).toClass().resolve().apply {
            firstMethodOrNull { name = "isShowSosButton" }?.intercept { false }
        }

        //Source OplusShutdownView
        VariousClass(
            "com.oplus.systemui.shutdown.OplusShutdownView", //C13
            "com.oplus.systemui.shutdown.OplusShutdownView"
        ).toClass().resolve().apply {
            firstMethodOrNull { name = "isShowEmergency" }?.intercept { false }
        }
    }
}