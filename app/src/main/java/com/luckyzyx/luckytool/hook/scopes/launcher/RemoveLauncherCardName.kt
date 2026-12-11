package com.luckyzyx.luckytool.hook.scopes.launcher

import android.view.View
import androidx.core.view.isVisible
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.getOSVersionCode

object RemoveLauncherCardName : YukiBaseHooker() {
    override fun onHook() {
        val osCode = getOSVersionCode
        if (osCode >= 30) loadHooker(LauncherCardName)
        else loadHooker(LauncherCardNameV13)
    }

    object LauncherCardName : YukiBaseHooker() {
        override fun onHook() {
            //Source CardNameHelper
            "com.android.launcher3.card.utils.CardNameHelper".toClass().resolve().apply {
                firstMethodOrNull { name = "initCardName" }?.hook {
                    after {
                        val cardName = firstArg().get<View>() ?: return@after
                        cardName.isVisible = false
                        cardName.asResolver().firstMethodOrNull {
                            name = "setTextVisibility"; parameters(Boolean::class)
                        }?.invoke(false)

                        val card = firstFieldOrNull { name = "card" }?.of(instance)?.get<View>()
                            ?: return@after
                        card.asResolver().firstMethodOrNull {
                            name = "setTextVisible"; superclass()
                        }?.invoke(false)
                    }
                }
            }
        }
    }

    object LauncherCardNameV13 : YukiBaseHooker() {
        override fun onHook() {
            //Source TitleCardView
            "com.android.launcher3.card.TitleCardView".toClass().resolve().apply {
                firstMethodOrNull { name = "initCardName" }?.hook {
                    after {
                        val cardName = firstFieldOrNull { name = "cardName" }?.of(instance)?.get<View>()
                            ?: return@after
                        cardName.isVisible = false
                        cardName.asResolver().firstMethodOrNull {
                            name = "setTextVisibility"; parameters(Boolean::class)
                        }?.invoke(false)
                    }
                }
            }

            //Source USCardContainerView
            "com.android.launcher3.card.uscard.USCardContainerView".toClass().resolve().apply {
                firstMethodOrNull { name = "initCardName" }?.hook {
                    after {
                        val cardName = firstFieldOrNull { name = "cardName" }?.of(instance)?.get<View>()
                            ?: return@after
                        cardName.isVisible = false
                        cardName.asResolver().firstMethodOrNull {
                            name = "setTextVisibility"; parameters(Boolean::class)
                        }?.invoke(false)
                    }
                }
            }
        }
    }
}