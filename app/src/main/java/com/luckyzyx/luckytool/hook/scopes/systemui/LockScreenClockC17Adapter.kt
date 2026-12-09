package com.luckyzyx.luckytool.hook.scopes.systemui

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.view.allViews
import androidx.core.view.children
import androidx.core.view.updatePaddingRelative
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.dp
import com.luckyzyx.luckytool.utils.safeOf

/**
 * ColorOS 17 锁屏单时钟的设备适配实现.
 *
 * C17 的 SingleClockView 去掉了 mHour 字段, 改为 getMHour() 访问器; 原有 hook 按字段名读取
 * 会在找不到字段时抛异常, 整个 hooker 随之中断.
 * 这里改走访问器读取小时文本, 并只依赖 C17 实际存在的方法.
 */
object LockScreenClockC17Adapter : YukiBaseHooker() {

    private const val SINGLE_CLOCK_VIEW = "com.oplus.systemui.shared.clocks.SingleClockView"

    override fun onHook() {
        var redMode = preferences(ModulePrefs).getString("lock_screen_clock_redone_mode", "0")
        dataChannel.wait<String>("lock_screen_clock_redone_mode") { redMode = it }
        val isCenter = preferences(ModulePrefs).getBoolean("set_lock_screen_centered", false)
        val userTypeface =
            preferences(ModulePrefs).getBoolean("lock_screen_clock_use_user_typeface", false)

        if (redMode == "0" && !isCenter && !userTypeface) return

        val clockView = SINGLE_CLOCK_VIEW.toClass()
        val hasUpdateTime = clockView.resolve().optional()
            .firstMethodOrNull { name = "updateTime" } != null
        if (!hasUpdateTime) {
            YLog.warn("LockScreenClockC17Adapter: updateTime 不存在, 交给原有 hook")
            return
        }

        clockView.resolve().apply {
            firstMethod { name = "onFinishInflate" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    if (!isCenter && !userTypeface) return@after
                    val group = instance<android.view.ViewGroup>()
                    if (isCenter) group.updatePaddingRelative(top = 20.dp)
                    if (userTypeface) group.allViews.filterIsInstance<TextView>()
                        .forEach { it.typeface = Typeface.DEFAULT }
                }
            }

            firstMethod { name = "updateTime" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    if (redMode == "0") return@after
                    val mTimeHour = firstFieldOrNull { name = "mTimeHour" }?.of(instance)
                        ?.get<TextView>() ?: return@after
                    //C17 无 mHour 字段, 走 getMHour() 访问器
                    val mHour = firstMethodOrNull { name = "getMHour" }?.of(instance)
                        ?.invoke<String>()
                    if (mHour.isNullOrBlank()) return@after
                    mTimeHour.setClockRed(mHour, redMode)
                }
            }
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun TextView.setClockRed(format: String, redMode: String) {
        val sp = SpannableStringBuilder(format)
        if (redMode == "1") {
            for (i in format.indices) {
                if (format[i].toString() == "1") {
                    val color = safeOf("#E62F2F".toColorInt()) {
                        context.getColor(
                            resources.getIdentifier(
                                "red_clock_hour_color", "color", packageName
                            )
                        )
                    }
                    sp.setSpan(ForegroundColorSpan(color), i, i + 1, 34)
                }
            }
        }
        text = sp
    }
}
