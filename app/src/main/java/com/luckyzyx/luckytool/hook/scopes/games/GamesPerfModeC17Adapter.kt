package com.luckyzyx.luckytool.hook.scopes.games

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClassOrNull
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs

/**
 * ColorOS 17 游戏助手的设备适配实现.
 *
 * C17 把 business.module.perfmode.CoolingBackClipFeature / CoolingBubbleTipsHelper 两个主类混淆成短名,
 * 原有 hook 用 toClass() 硬引用, 类找不到时抛异常中断整个 hooker.
 * 这里改用 toClassOrNull, 类不在时安静跳过, 其余 games hook 照常生效.
 */
object GamesPerfModeC17Adapter : YukiBaseHooker() {

    private const val COOLING_BACK_CLIP = "business.module.perfmode.CoolingBackClipFeature"
    private const val COOLING_BUBBLE_TIPS = "business.module.perfmode.CoolingBubbleTipsHelper"

    override fun onHook() {
        //X 模式: 放行冷却背夹判定
        val enableXMode =
            preferences(ModulePrefs).getBoolean("enable_x_mode_feature", false)
        if (enableXMode) {
            val feature = COOLING_BACK_CLIP.toClassOrNull()
            if (feature != null) {
                feature.resolve().apply {
                    firstMethodOrNull {
                        parameterCount = 1; returnType = Any::class
                    }?.hook(priority = YukiHookPriority.HIGHEST) {
                        after { result = true }
                    }
                }
            } else {
                YLog.debug("GamesPerfModeC17Adapter: $COOLING_BACK_CLIP 已被混淆, 跳过 X 模式适配")
            }
        }

        //移除游戏助手温度检测
        val removeTempCheck = preferences(ModulePrefs)
            .getBoolean("remove_game_assistant_temperature_detection", false)
        if (removeTempCheck) {
            val helper = COOLING_BUBBLE_TIPS.toClassOrNull()
            if (helper != null) {
                helper.resolve().apply {
                    field { type = Int::class }.forEach { f ->
                        val value = f.get<Int>() ?: return@forEach
                        if (value > 0) f.set(100)
                    }
                }
            } else {
                YLog.debug("GamesPerfModeC17Adapter: $COOLING_BUBBLE_TIPS 已被混淆, 跳过温度检测适配")
            }
        }
    }
}
