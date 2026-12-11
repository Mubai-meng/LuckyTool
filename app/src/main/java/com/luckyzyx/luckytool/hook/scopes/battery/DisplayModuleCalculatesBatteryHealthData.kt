package com.luckyzyx.luckytool.hook.scopes.battery

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.R
import com.luckyzyx.luckytool.utils.DeviceUtils.calcLocalHealth
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.filterNumber
import com.luckyzyx.luckytool.utils.safeOf

object DisplayModuleCalculatesBatteryHealthData : YukiBaseHooker() {

    /** 电池健康度读取结果的缓存时长 */
    private const val HEALTH_TTL_MS = 60_000L

    private var cachedHealth = -1
    private var healthCachedAt = 0L
    @SuppressLint("SetTextI18n", "DiscouragedApi")
    override fun onHook() {
        val customCalcData =
            preferences(ModulePrefs).getString("customize_battery_health_data_percentage", "None")
        val showCalcData =
            preferences(ModulePrefs).getBoolean("display_module_calculates_battery_health_data", false)

        //Source BatteryHealthDataPreference
        "com.oplus.powermanager.fuelgaue.BatteryHealthDataPreference".toClass().resolve().apply {
            firstMethodOrNull { parameters(View::class) }?.hook {
                after {
                    val view = firstArg().get<View>() ?: return@after
                    val context = view.context
                    val contentView = view.findViewById<TextView>(
                        view.resources.getIdentifier(
                            "max_capacity_content",
                            "id", this@DisplayModuleCalculatesBatteryHealthData.packageName
                        )
                    ) ?: return@after
                    val dataView = firstFieldOrNull { type = TextView::class }?.of(instance)?.get<TextView>()
                        ?: return@after
                    if (customCalcData.filterNumber.isNotEmpty()) {
                        dataView.text = "${customCalcData.filterNumber}%"
                    }
                    if (showCalcData) {
                        //健康度变化极慢，但读 sysfs + 解析 PowerProfile 不便宜，
                        //按时间窗缓存；isDebug 传默认值，避免 release 包也被强制打日志
                        val now = SystemClock.elapsedRealtime()
                        if (now - healthCachedAt > HEALTH_TTL_MS) {
                            cachedHealth = context.calcLocalHealth()
                            healthCachedAt = now
                        }
                        val health = cachedHealth
                        val tips = safeOf(" Calc") {
                            module.resources.getString(R.string.display_module_calculates_battery_health_data_tips)
                        }
                        contentView.apply {
                            layoutParams?.width = ViewGroup.LayoutParams.WRAP_CONTENT
                            gravity = Gravity.START
                            if(text.lines().size == 1) {
                                text = "$text\n\nLuckyTool$tips"
                            }
                        }
                        dataView.apply {
                            layoutParams?.width = ViewGroup.LayoutParams.WRAP_CONTENT
                            gravity = Gravity.END
                            if(text.lines().size == 1) {
                                text = "$text\n\n${health}%"
                            }
                        }
                    }
                }
            }
        }
    }
}