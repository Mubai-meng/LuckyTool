package com.luckyzyx.luckytool.hook.scopes.systemui

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.view.allViews
import androidx.core.view.updatePaddingRelative
import com.highcapable.kavaref.KavaRef.Companion.asResolver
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
 * ColorOS 17 锁屏时钟的设备适配实现.
 *
 * C17 的两处变化:
 * - SingleClockView 去掉了 mHour 字段, 改为 getMHour() 访问器
 * - RedHorizontalSingleClockView 的 setTextFont 改名为 setTextFont$1
 * 原有 hook 按旧名/旧字段访问会抛异常, 导致整个 LockScreenClock hooker 中断.
 */
object LockScreenClockC17Adapter : YukiBaseHooker() {

    private const val SINGLE_CLOCK_VIEW = "com.oplus.systemui.shared.clocks.SingleClockView"
    private const val RED_HORIZONTAL_SINGLE_CLOCK_VIEW =
        "com.oplus.systemui.shared.clocks.RedHorizontalSingleClockView"

    override fun onHook() {
        var redMode = preferences(ModulePrefs).getString("lock_screen_clock_redone_mode", "0")
        dataChannel.wait<String>("lock_screen_clock_redone_mode") { redMode = it }
        val isCenter = preferences(ModulePrefs).getBoolean("set_lock_screen_centered", false)
        val userTypeface =
            preferences(ModulePrefs).getBoolean("lock_screen_clock_use_user_typeface", false)

        if (redMode == "0" && !isCenter && !userTypeface) return

        hookSingleClock(redMode, isCenter, userTypeface)
        hookRedHorizontalSingleClock(userTypeface)
    }

    private fun hookSingleClock(redMode: String, isCenter: Boolean, userTypeface: Boolean) {
        val clockView = SINGLE_CLOCK_VIEW.toClass()
        val hasUpdateTime = clockView.resolve().optional()
            .firstMethodOrNull { name = "updateTime" } != null
        if (!hasUpdateTime) {
            YLog.debug("LockScreenClockC17Adapter: SingleClockView.updateTime 不存在, 跳过")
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
                    val mech = instance<Any>().asResolver().optional()
                    val mTimeHour = mech.firstFieldOrNull { name = "mTimeHour" }
                        ?.of(instance)?.get<TextView>() ?: return@after
                    //C17 无 mHour 字段, 走 getMHour() 访问器
                    val mHour = mech.firstMethodOrNull { name = "getMHour" }
                        ?.of(instance)?.invoke<String>()
                    if (mHour.isNullOrBlank()) return@after
                    mTimeHour.setClockRed(mHour, redMode)
                }
            }

            //C17 把 updateKeyguardLandClock 改名为 updateKeyguardLandClock$1, 按包含匹配
            if (isCenter) {
                clockView.resolve().optional()
                    .firstMethodOrNull { name { it.contains("updateKeyguardLandClock") } }
                    ?.hook(priority = YukiHookPriority.HIGHEST) {
                        after { instance<android.view.ViewGroup>().updatePaddingRelative(top = 20.dp) }
                    }
            }
        }
    }

    /** 红一横排单时钟: C17 把 setTextFont 改名为 setTextFont$1, 按包含匹配. */
    private fun hookRedHorizontalSingleClock(userTypeface: Boolean) {
        if (!userTypeface) return

        val redClock = RED_HORIZONTAL_SINGLE_CLOCK_VIEW.toClass()
        val method = redClock.resolve().optional()
            .firstMethodOrNull { name { it.contains("setTextFont") } }
        if (method == null) {
            YLog.debug("LockScreenClockC17Adapter: RedHorizontalSingleClockView 无 setTextFont, 跳过")
            return
        }
        method.hook(priority = YukiHookPriority.HIGHEST) {
            before { result = null }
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
