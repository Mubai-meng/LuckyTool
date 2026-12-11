package com.luckyzyx.luckytool.hook.scopes.systemui

import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.core.view.allViews
import com.highcapable.betterandroid.ui.extension.view.textToString
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs

/**
 * ColorOS 17 状态栏电池样式的设备适配实现.
 *
 * C17 把 BatteryViewBinder 的 bind$initView / updateText 拆成 bind$updateBatteryIconStyle、
 * bind$updateBatteryContentView 等独立方法, 原有 hook 按旧方法名找不到目标.
 * 这里改为在这些实际存在的方法之后, 统一处理电池文案视图.
 */
object StatusBarBatteryC17Adapter : YukiBaseHooker() {

    private const val BATTERY_VIEW_BINDER =
        "com.oplus.systemui.statusbar.pipeline.battery.ui.binder.BatteryViewBinder"
    private const val STAT_BATTERY_METER_VIEW =
        "com.oplus.systemui.statusbar.pipeline.battery.ui.view.StatBatteryMeterView"

    //C17 实际存在的电池文案刷新入口
    private val C17_BIND_METHODS = setOf(
        "bind\$updateBatteryIconStyle",
        "bind\$updateBatteryContentView",
        "bind\$updatePercentOutView",
        "bind\$updateOldHorizontalViewContent"
    )

    override fun onHook() {
        val removePercent =
            preferences(ModulePrefs).getBoolean("remove_statusbar_battery_percent", false)
        val userTypeface =
            preferences(ModulePrefs).getBoolean("statusbar_power_user_typeface", false)
        val useBoldFont =
            preferences(ModulePrefs).getBoolean("statusbar_power_use_bold_font_style", false)
        val customFontSize = preferences(ModulePrefs).getInt("statusbar_power_font_size", 0)
        val applyToIcon =
            preferences(ModulePrefs).getBoolean("statusbar_power_apply_to_battery_icon", false)

        if (!removePercent && !userTypeface) return

        val binder = BATTERY_VIEW_BINDER.toClass()
        val bindMethods = binder.resolve().method {
            name { it in C17_BIND_METHODS }
        }
        if (bindMethods.isEmpty()) {
            YLog.debug("StatusBarBatteryC17Adapter: 未找到 C17 电池绑定方法, 交给原有 hook")
            return
        }

        bindMethods.forEach { method ->
            method.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    args.filterIsInstance<TextView>().forEach { view ->
                        view.applyBatteryStyle(
                            removePercent, userTypeface, useBoldFont, customFontSize, applyToIcon
                        )
                    }
                    (instance as? View)?.allViews?.filterIsInstance<TextView>()
                        ?.forEach { view ->
                            view.applyBatteryStyle(
                                removePercent, userTypeface, useBoldFont, customFontSize, applyToIcon
                            )
                        }
                }
            }
        }

        //C17 只保留 setFontTypeface
        STAT_BATTERY_METER_VIEW.toClass().resolve().optional()
            .firstMethodOrNull { name = "setFontTypeface" }
            ?.hook(priority = YukiHookPriority.HIGHEST) {
                before { if (userTypeface) result = null }
            }
    }

    private fun TextView.applyBatteryStyle(
        removePercent: Boolean, userTypeface: Boolean, useBoldFont: Boolean,
        customFontSize: Int, applyToIcon: Boolean
    ) {
        //allViews 会把整棵状态栏子视图都送进来，而 getResourceEntryName 是 native 资源查表，
        //绑定回调随电量刷新反复执行，按 id 缓存名称。
        val entryName = entryNames.getOrPut(id) {
            runCatching { resources.getResourceEntryName(id) }.getOrNull() ?: ""
        }
        when (entryName) {
            "battery_text" -> if (!applyToIcon) return
            "battery_percentage_view" -> {}
            else -> return
        }
        if (removePercent) {
            val current = textToString()
            if (current.contains('%')) text = current.replace("%", "")
        }
        if (userTypeface) {
            val targetTypeface = if (useBoldFont) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (typeface !== targetTypeface) typeface = targetTypeface
            val target = if (customFontSize == 0) 12F else customFontSize.toFloat() * 2
            if (textSize != TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, target, resources.displayMetrics
                )
            ) {
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, target)
            }
        }
    }

    /** 视图 id → 资源名：绑定回调反复执行，不能每次都查资源表 */
    private val entryNames = HashMap<Int, String>()
}
