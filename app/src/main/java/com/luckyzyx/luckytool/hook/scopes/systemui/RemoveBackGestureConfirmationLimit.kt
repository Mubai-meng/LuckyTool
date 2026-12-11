package com.luckyzyx.luckytool.hook.scopes.systemui

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object RemoveBackGestureConfirmationLimit : YukiBaseHooker() {
    override fun onHook() {
        //Source SideGestureDetector
        "com.oplus.systemui.navigationbar.gesture.sidegesture.SideGestureDetector".toClass()
            .resolve().apply {
            firstMethodOrNull {
                name = "shouldRespondToGesture"
                emptyParameters()
                returnType = Boolean::class
            }?.hook {
                before {
                    firstFieldOrNull {
                        name = "mIsExitMisTouchPreventionFlag"
                        type = Boolean::class
                    }?.of(instance)?.set(true)
                }
            }
            firstMethodOrNull {
                name = "shouldInjectToGestureMode"
                emptyParameters()
                returnType = Boolean::class
            }?.hook {
                before {
                    firstFieldOrNull {
                        name = "mIsFirstGestureInGameMode"
                        type = Boolean::class
                    }?.of(instance)?.set(false)
                }
            }
        }
    }
}