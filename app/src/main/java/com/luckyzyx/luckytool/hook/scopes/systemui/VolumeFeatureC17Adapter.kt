package com.luckyzyx.luckytool.hook.scopes.systemui

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs

/**
 * ColorOS 17 音量对话框背景透明度的设备适配实现.
 *
 * C17 起 VolumeFeatureOption.isVolumeBlurDisabled 被移除, 模糊开关改为
 * isVolumeDynamicBlurEnable() 读取 Lazy 委托背后的静态字段 sIsVolumeDynamicBlurEnable,
 * 该字段在 loadAppFeature() 里由 AppFeatureProvider 的结果赋值.
 * 原有 hook 拦 isVolumeDynamicBlurEnable 在 C17 上抛异常, 这里改为在赋值完成后直接改字段.
 */
object VolumeFeatureC17Adapter : YukiBaseHooker() {

    private const val VOLUME_FEATURE_OPTION =
        "com.oplusos.systemui.common.feature.VolumeFeatureOption"

    override fun onHook() {
        var volumeBlur =
            preferences(ModulePrefs).getInt("custom_volume_dialog_background_transparency", -1)
        dataChannel.wait<Int>("custom_volume_dialog_background_transparency") {
            volumeBlur = it
        }
        if (volumeBlur <= -1) return

        val featureOption = VOLUME_FEATURE_OPTION.toClass()

        //C17 保留 isVolumeDynamicBlurEnable, 以 optional 方式探测后拦截, 避免缺方法时抛异常
        featureOption.resolve().optional()
            .firstMethodOrNull { name = "isVolumeDynamicBlurEnable" }
            ?.hook(priority = YukiHookPriority.HIGHEST) {
                before { result = true }
            }

        val hasLoadAppFeature = featureOption.resolve().optional()
            .firstMethodOrNull { name = "loadAppFeature" } != null
        val hasBlurField = featureOption.resolve().optional()
            .firstFieldOrNull { name = "sIsVolumeDynamicBlurEnable" } != null

        if (!hasLoadAppFeature || !hasBlurField) {
            YLog.debug("VolumeFeatureC17Adapter: 宿主结构不匹配, 交给原有 hook")
            return
        }

        featureOption.resolve().apply {
            firstMethod { name = "loadAppFeature" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    //透明度被改动时强制开启动态模糊, 与原有 hook 的语义保持一致
                    firstField { name = "sIsVolumeDynamicBlurEnable" }.of(instance).set(true)
                }
            }
        }
    }
}
