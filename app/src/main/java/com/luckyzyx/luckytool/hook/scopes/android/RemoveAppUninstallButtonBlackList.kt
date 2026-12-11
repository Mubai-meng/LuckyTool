package com.luckyzyx.luckytool.hook.scopes.android

import android.util.ArraySet
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.ModulePrefs

object RemoveAppUninstallButtonBlackList : YukiBaseHooker() {
    override fun onHook() {
        val isEnable = preferences(ModulePrefs).getBoolean("remove_app_uninstall_button_blacklist", false)

        //Source OplusUninstallableConfigManager
        "com.android.server.pm.OplusUninstallableConfigManager".toClass().resolve().apply {
            firstMethodOrNull { name = "loadUninstallableConfig" }?.hook {
                after {
                    if (!isEnable) return@after
                    val icon = firstFieldOrNull { name = "mHideUninstallIcon" }?.of(instance)?.get()
                    icon?.asResolver()?.firstFieldOrNull { name = "mList" }?.get<ArraySet<String>>()?.clear()
                    val iconSoft = firstFieldOrNull { name = "mHideUninstallIconSoft" }?.of(instance)?.get()
                    iconSoft?.asResolver()?.firstFieldOrNull { name = "mList" }?.get<ArraySet<String>>()
                        ?.clear()
                }
            }
        }
    }
}