package com.luckyzyx.luckytool.hook.scopes.android

import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object DisableAccessibilityWarningDialog : YukiBaseHooker() {
    override fun onHook() {
        //Source FraudBehaviorDetectManager
        //三个入口随 ROM 版本取舍不同，缺一个只跳过对应入口
        "com.android.server.am.FraudBehaviorDetectManager".toClass().resolve().optional().apply {
            firstMethodOrNull {
                name = "updateGlobalCloseConfigToXmlFile"
                parameters(Boolean::class, Int::class)
            }?.hook {
                after {
                    val mConfig = firstFieldOrNull { name = "mConfig" }?.of(instance)?.get() ?: return@after
                    mConfig.asResolver().firstFieldOrNull { name = "enabled" }?.set(false)
                }
            }
            firstMethodOrNull {
                name = "handleChangedApps"
                parameterCount = 3
            }?.hook {
                before {
                    val mConfig =
                        firstFieldOrNull { name = "mConfig" }?.of(instance)?.get() ?: return@before
                    mConfig.asResolver().firstFieldOrNull { name = "enabled" }?.set(false)
                }
            }
            firstMethodOrNull {
                name = "jsonToConfig"
                parameters("java.io.InputStream")
            }?.hook {
                after {
                    val mConfig = firstFieldOrNull { name = "mConfig" }?.of(instance)?.get() ?: return@after
                    mConfig.asResolver().firstFieldOrNull { name = "enabled" }?.set(false)
                }
            }
        }
    }
}