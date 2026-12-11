package com.luckyzyx.luckytool.hook.scopes.systemui

import android.graphics.drawable.Drawable
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.ModulePrefs

object CustomFluidCloudIconBackgroundTransparency : YukiBaseHooker() {
    override fun onHook() {
        var customAlpha =
            preferences(ModulePrefs).getInt("custom_fluid_cloud_icon_background_transparency", -1)
        dataChannel.wait<Int>("custom_fluid_cloud_icon_background_transparency") {
            customAlpha = it
        }

        //Source CapsuleViewBg
        "com.oplus.systemui.plugins.seedling.capsule.CapsuleViewBg".toClass().resolve().apply {
            //onDraw 每帧执行：字段只解析一次，alpha 值没变就不重复写（写 alpha 会 invalidate 自己）
            val customDrawableField = firstFieldOrNull { name = "customDrawable" }
            if (customDrawableField == null) return@apply
            firstMethodOrNull { name = "onDraw" }?.hook {
                before {
                    if (customAlpha < 0) return@before
                    val targetAlpha = 255 / 10 * customAlpha
                    val drawable = customDrawableField.copy().of(instance).get<Drawable>()
                        ?: return@before
                    if (drawable.alpha != targetAlpha) drawable.alpha = targetAlpha
                }
            }
        }
    }
}
