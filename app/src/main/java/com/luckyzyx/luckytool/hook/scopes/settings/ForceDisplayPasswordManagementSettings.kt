package com.luckyzyx.luckytool.hook.scopes.settings

import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.getOSVersionCode

object ForceDisplayPasswordManagementSettings : YukiBaseHooker() {

    override fun onHook() {
        if (getOSVersionCode >= 30) loadHooker(PasswordManagementSettings)
        else loadHooker(PasswordManagementSettingsV13)
    }

    object PasswordManagementSettings : YukiBaseHooker() {
        override fun onHook() {
            //Source PasswordManagerPreferenceController
            "com.oplus.settings.feature.password.controller.PasswordManagerPreferenceController".toClass()
                .resolve().apply {
                    firstMethodOrNull { name = "isPreferenceNotAvailable" }?.intercept { false }
                }
        }
    }

    object PasswordManagementSettingsV13 : YukiBaseHooker() {
        override fun onHook() {
            //Source PasswordManagerPreferenceController
            "com.oplus.settings.feature.password.controller.PasswordManagerPreferenceController".toClass()
                .resolve().apply {
                    //displayPreference / updateState 都是控制器每次刷新都会走的入口，
                    //setVisible 的成员只解析一次，回调里只做实例绑定
                    val setVisible = firstMethodOrNull {
                        name = "setVisible"
                        parameters(Boolean::class)
                        superclass()
                    }
                    firstMethodOrNull { name = "displayPreference" }?.hook {
                        after {
                            val preferenceScreen = firstArg().get() ?: return@after
                            val preference = preferenceScreen.asResolver().firstMethodOrNull {
                                name = "findPreference"
                                parameters(CharSequence::class)
                                superclass()
                            }?.invoke("key_password_manager") ?: return@after
                            setVisible?.copy()?.of(preference)?.invoke(true)
                        }
                    }
                    firstMethodOrNull { name = "updateState" }?.hook {
                        after {
                            val preference = firstArg().get() ?: return@after
                            setVisible?.copy()?.of(preference)?.invoke(true)
                        }
                    }
                }
        }
    }
}