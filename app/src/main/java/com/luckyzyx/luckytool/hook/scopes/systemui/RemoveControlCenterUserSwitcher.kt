package com.luckyzyx.luckytool.hook.scopes.systemui

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object RemoveControlCenterUserSwitcher : YukiBaseHooker() {
    override fun onHook() {
        //Search Log showUserSwitcher
        "com.oplus.systemui.qs.OplusQSFooterImpl".toClass().resolve().apply {
            firstMethodOrNull {
                name = "showUserSwitcher"
                emptyParameters()
                returnType = Boolean::class
            }?.intercept { false }
        }
    }
}