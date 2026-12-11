package com.luckyzyx.luckytool.hook.scopes.systemui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.VariousClass
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.ModulePrefs

object FullScreenGestureSideSlideBar : YukiBaseHooker() {

    /** 左右侧滑图标：路径是常量，每次 setBackIcon 都重新读盘解码是白费 */
    private var leftIcon: Bitmap? = null
    private var rightIcon: Bitmap? = null
    private var loadedLeftPath: String? = null
    private var loadedRightPath: String? = null

    private fun iconFor(type: Int, path: String): Bitmap? {
        if (path.isBlank()) return null
        return when (type) {
            0 -> {
                if (loadedLeftPath != path) {
                    leftIcon = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                    loadedLeftPath = path
                }
                leftIcon
            }

            1 -> {
                if (loadedRightPath != path) {
                    rightIcon = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                    loadedRightPath = path
                }
                rightIcon
            }

            else -> null
        }
    }

    override fun onHook() {
        //Source SideGestureViewManager
        //Source SideGestureNavView navbar_gesture_background
        val removeView = preferences(ModulePrefs).getBoolean("remove_side_slider", false)
        val removeBackground =
            preferences(ModulePrefs).getBoolean("remove_side_slider_black_background", false)
        val isReplace = preferences(ModulePrefs).getBoolean("replace_side_slider_icon_switch", false)
        val leftPath = preferences(ModulePrefs).getString("replace_side_slider_icon_on_left", "")
        val rightPath = preferences(ModulePrefs).getString("replace_side_slider_icon_on_right", "")
        VariousClass(
            "com.oplus.systemui.navigationbar.gesture.sidegesture.view.SideGestureNavView", //A11
            "com.oplus.systemui.navigationbar.gesture.sidegesture.view.SideGestureNavView",
            "com.oplus.systemui.navigationbar.gesture.sidegesture.view.SideGestureNavView", //C14 C15
            "com.oplus.systemui.navigationbar.gesture.sidegesture.view.SideGestureNavView" //C16
        ).toClass().resolve().apply {
            firstMethodOrNull { name = "onDraw";parameterCount = 1 }?.intercept { if (removeView) null else proceed() }
            (optional().firstMethodOrNull { name = "initPaint" }
                ?: firstConstructor()).hook {
                after {
                    if (!removeBackground) return@after
                    firstFieldOrNull {
                        name { it.contains("bezierPaint", true) }
                        type = Paint::class
                    }?.of(instance)?.get<Paint>()?.color = Color.TRANSPARENT
                }
            }
            firstMethodOrNull { name = "setBackIcon";parameters(Bitmap::class) }?.hook {
                before {
                    if (!isReplace) return@before
                    val type = firstFieldOrNull {
                        name { it.contains("position", true) }
                    }?.of(instance)?.get<Int>() ?: return@before
                    val bitmap = iconFor(type, if (type == 0) leftPath else rightPath)
                    bitmap?.let { firstArg().set(it) }
                }
            }
        }
    }
}