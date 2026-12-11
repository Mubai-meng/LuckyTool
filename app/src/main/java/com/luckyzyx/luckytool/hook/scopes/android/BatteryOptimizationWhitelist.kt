package com.luckyzyx.luckytool.hook.scopes.android

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.ModulePrefs

object BatteryOptimizationWhitelist : YukiBaseHooker() {
    override fun onHook() {
        val isEnable =
            preferences(ModulePrefs).getBoolean("restore_default_battery_optimization_whitelist", false)
        val disableCustom = false
//            preferences(ModulePrefs).getBoolean("disable_customize_battery_optimization_whiteList", false)
        if (!isEnable) return

        //Source oplus-service-jobscheduler -> OplusDeviceIdleHelper
        //Search sys_deviceidle_whitelist
        "com.android.server.OplusDeviceIdleHelper".toClass().resolve().apply {
            (firstMethodOrNull { name = "getNewWhiteList" }
                ?: firstMethodOrNull { name = "getNewWhiteListLocked" })?.hook {
                before {
                    val whiteListAll = firstArg().get<ArrayList<String>>()
                    whiteListAll?.clear()
                    val mDefaultWhitelist = firstFieldOrNull { name = "mDefaultWhitelist" }
                        ?.get<List<String>>() ?: listOf()
                    whiteListAll?.addAll(mDefaultWhitelist)

                    if (!disableCustom) firstMethodOrNull { name = "getCustomizeWhiteList" }?.of(instance)
                        ?.invoke(whiteListAll)
                    firstMethodOrNull { name = "addNfcJapanFelica" }?.of(instance)?.invoke(whiteListAll)
        //                    whiteListAll?.add("com.oplus.upgradeguide")
                    result = null
                }
            }
        }
    }
}