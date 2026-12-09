package com.luckyzyx.luckytool.hook.scopes.systemui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.core.graphics.drawable.toDrawable
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.intercept
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs

/**
 * ColorOS 17 屏下指纹图标动画的设备适配实现.
 *
 * 原有实现里 removeFadeAnim / setCustomDrawable / removePressAnim 全部使用 firstField,
 * C17 上部分字段缺失时 KavaRef 直接抛异常, 整个 hooker 随之中断.
 * 这里改用 firstFieldOrNull 逐个取, 缺哪个跳哪个, 不中断其余逻辑.
 */
object FingerPrintIconAnimC17Adapter : YukiBaseHooker() {

    private const val UI_MECH =
        "com.oplus.systemui.biometrics.finger.udfps.OnScreenFingerprintUiMech"
    private const val FP_ICON =
        "com.oplus.systemui.biometrics.finger.udfps.OnScreenFingerprintIcon"
    private const val ANIM_DRAWABLE = "com.oplus.systemui.keyguard.view.OplusAnimationDrawable"

    override fun onHook() {
        val removeMode = preferences(ModulePrefs).getString("remove_fingerprint_icon_mode", "0")
        val isReplaceIcon =
            preferences(ModulePrefs).getBoolean("replace_fingerprint_icon_switch", false)
        val iconPath = preferences(ModulePrefs).getString("replace_fingerprint_icon_path", "")

        if (removeMode == "0" && !isReplaceIcon) return

        val mech = UI_MECH.toClass()
        val hasLoadAnimDrawables = mech.resolve().optional()
            .firstMethodOrNull { name = "loadAnimDrawables" } != null
        if (!hasLoadAnimDrawables) {
            YLog.debug("FingerPrintIconAnimC17Adapter: loadAnimDrawables 不存在, 交给原有 hook")
            return
        }

        mech.resolve().apply {
            firstMethod { name = "loadAnimDrawables" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    //移除动画或替换图标时先归零 fade 字段, 让宿主无动画可播
                    if (removeMode == "1" || removeMode == "3" || isReplaceIcon) {
                        instance.clearFadeAnim()
                    }
                    when (removeMode) {
                        "0" -> if (isReplaceIcon) instance.applyCustomDrawable(iconPath)
                        "1" -> instance.applyCustomDrawable(null)
                        "2" -> {
                            instance.clearPressAnim()
                            if (isReplaceIcon) instance.applyCustomDrawable(iconPath)
                        }
                        "3" -> Unit
                    }
                }
            }

            firstMethod { name = "updateFpColor"; parameters(Int::class) }
                .hook(priority = YukiHookPriority.HIGHEST) {
                    after {
                        if (isReplaceIcon) instance.clearFpColorFilter()
                    }
                }
        }
    }

    /** 归零淡入淡出动画字段, 缺字段时跳过而不抛异常. */
    private fun Any.clearFadeAnim() {
        asResolver().apply {
            firstFieldOrNull { name = "fadeInAnimDrawable"; type = ANIM_DRAWABLE.toClass() }
                ?.set(null)
            firstFieldOrNull { name = "fadeOutAnimDrawable"; type = ANIM_DRAWABLE.toClass() }
                ?.set(null)
            firstFieldOrNull { name = "fadeInAlphaAnimation" }?.set(null)
            firstFieldOrNull { name = "fadeOutAlphaAnimation" }?.set(null)
        }
    }

    private fun Any.clearPressAnim() {
        asResolver().apply {
            firstFieldOrNull { name = "pressedAnimDrawable"; type = ANIM_DRAWABLE.toClass() }
                ?.set(null)
            firstFieldOrNull { name = "pressedAnimDrawableTmp"; type = ANIM_DRAWABLE.toClass() }
                ?.set(null)
        }
    }

    private fun Any.applyCustomDrawable(iconPath: String?) {
        asResolver().apply {
            val context = firstFieldOrNull { type = Context::class }?.get<Context>() ?: return
            val drawable = if (iconPath.isNullOrBlank()) null
            else runCatching { BitmapFactory.decodeFile(iconPath).toDrawable(context.resources) }
                .getOrNull()

            if (drawable == null) {
                firstFieldOrNull { name = "fadeInAnimDrawable" }?.set(null)
                firstFieldOrNull { name = "fadeOutAnimDrawable" }?.set(null)
            } else {
                //把自定义图注入宿主自己的恢复链字段, 后续任何 setImageDrawable 写回的都是自定义图
                firstFieldOrNull { name = "imMobileDrawable" }?.set(drawable)
                firstFieldOrNull { name = "imMobileDrawableDark" }?.set(drawable)
                firstFieldOrNull { name = "imMobileDrawableHY" }?.set(drawable)
            }

            firstFieldOrNull { type = FP_ICON.toClass() }?.get<ImageView>()
                ?.setImageDrawable(drawable)
            firstMethodOrNull { name = "updateFpIconColor"; emptyParameters() }?.invoke()
        }
    }

    private fun Any.clearFpColorFilter() {
        asResolver().apply {
            firstFieldOrNull { name = "imMobileDrawable" }?.get<Drawable>()?.clearColorFilter()
            firstFieldOrNull { name = "imMobileDrawableDark" }?.get<Drawable>()?.clearColorFilter()
            firstFieldOrNull { name = "imMobileDrawableHY" }?.get<Drawable>()?.clearColorFilter()
        }
    }
}
