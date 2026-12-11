package com.luckyzyx.luckytool.hook.scopes.engineermode

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object UnlockSomeHiddenOptions : YukiBaseHooker() {
    override fun onHook() {
        //Source SecrecyServiceHelper
        "com.oplus.engineermode.impl.SecrecyServiceHelper".toClass().resolve().apply {
            firstMethodOrNull { name = "isSecrecySupported" }?.intercept { true }
            firstMethodOrNull { name = "getSecrecyState" }?.intercept { false }
        }
    }
}