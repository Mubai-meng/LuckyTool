package com.luckyzyx.luckytool.hook.scopes.systemui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs

/**
 * ColorOS 17 全面屏侧滑返回条的设备适配实现.
 *
 * C17 的 SideGestureNavView 去掉了 initPaint, bezierPaint / position 改为在构造器里直接初始化,
 * 原有 hook 以 initPaint 或构造器作为挂载点时会因找不到方法而中断.
 * 这里统一以构造器为挂载点, 取字段前先确认字段存在.
 */
object FullScreenGestureSideSlideBarC17Adapter : YukiBaseHooker() {

    private const val SIDE_GESTURE_NAV_VIEW =
        "com.oplus.systemui.navigationbar.gesture.sidegesture.view.SideGestureNavView"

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
        val removeView = preferences(ModulePrefs).getBoolean("remove_side_slider", false)
        val removeBackground =
            preferences(ModulePrefs).getBoolean("remove_side_slider_black_background", false)
        val isReplace = preferences(ModulePrefs).getBoolean("replace_side_slider_icon_switch", false)
        val leftPath = preferences(ModulePrefs).getString("replace_side_slider_icon_on_left", "")
        val rightPath = preferences(ModulePrefs).getString("replace_side_slider_icon_on_right", "")

        if (!removeView && !removeBackground && !isReplace) return

        val navView = SIDE_GESTURE_NAV_VIEW.toClass()
        val resolver = navView.resolve()
        val hasOnDraw = resolver.optional().firstMethodOrNull {
            name = "onDraw"; parameterCount = 1
        } != null
        if (!hasOnDraw) {
            YLog.debug("FullScreenGestureSideSlideBarC17Adapter: onDraw 不存在, 交给原有 hook")
            return
        }

        resolver.apply {
            if (removeView) {
                firstMethod { name = "onDraw"; parameterCount = 1 }.intercept { null }
            }

            if (removeBackground) {
                //C17 无 initPaint, 以构造器为挂载点
                firstConstructor().hook(priority = YukiHookPriority.HIGHEST) {
                    after {
                        firstFieldOrNull { name = "bezierPaint"; type = Paint::class }
                            ?.of(instance)?.get<Paint>()?.color = Color.TRANSPARENT
                    }
                }
            }

            if (isReplace) {
                firstMethod { name = "setBackIcon"; parameters(Bitmap::class) }
                    .hook(priority = YukiHookPriority.HIGHEST) {
                        before {
                            val type = firstFieldOrNull { name = "position" }?.of(instance)
                                ?.get<Int>() ?: return@before
                            val bitmap = iconFor(type, if (type == 0) leftPath else rightPath)
                            bitmap?.let { firstArg().set(it) }
                        }
                    }
            }
        }
    }
}
