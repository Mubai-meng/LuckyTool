package com.luckyzyx.luckytool.hook.scopes.android

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog

object HookAlertSlider : YukiBaseHooker() {
    override fun onHook() {
        //Source AlertSliderAudioPolicy
        "com.android.server.audio.AlertSliderAudioPolicy".toClass().resolve().apply {
            firstMethodOrNull { name = "setUp" }?.hook {
                before {
                    YLog.debug("${method.name} is call")
                    result = null
                }
            }
            firstMethodOrNull { name = "setMiddle" }?.hook {
                before {
                    YLog.debug("${method.name} is call")
                    result = null
                }
            }
            firstMethodOrNull { name = "setDown" }?.hook {
                before {
                    YLog.debug("${method.name} is call")
                    result = null
                }
            }
        }
    }
}