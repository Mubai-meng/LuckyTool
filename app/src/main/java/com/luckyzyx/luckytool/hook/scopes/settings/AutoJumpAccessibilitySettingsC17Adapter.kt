package com.luckyzyx.luckytool.hook.scopes.settings

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.createInstance
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog

/**
 * ColorOS 17 无障碍服务自动跳转的设备适配实现.
 *
 * C17 的变化:
 * - 目标 Fragment 由 OplusToggleAccessibilityServicePreferenceFragment 改为
 *   a11yservice.OplusA11yServicePreferenceFragment
 * - AccessibilityDataHelper 的 loadAccessibilityInfos 变为私有, 公开入口是 getAccessibilityInfos
 * - 构造器只接受 Context
 */
object AutoJumpAccessibilitySettingsC17Adapter : YukiBaseHooker() {

    private const val SETTINGS_ACTIVITY = "com.android.settings.SettingsActivity"
    private const val DATA_HELPER =
        "com.oplus.settings.feature.accessibility.controller.AccessibilityDataHelper"
    private const val A11Y_FRAGMENT =
        "com.oplus.settings.feature.accessibility.a11yservice.OplusA11yServicePreferenceFragment"

    override fun onHook() {
        val helperClass = DATA_HELPER.toClass()
        val hasGetInfos = helperClass.resolve().optional()
            .firstMethodOrNull { name = "getAccessibilityInfos" } != null
        if (!hasGetInfos) {
            YLog.debug("AutoJumpAccessibilitySettingsC17Adapter: getAccessibilityInfos 不存在, 交给原有 hook")
            return
        }

        SETTINGS_ACTIVITY.toClass().resolve().apply {
            firstMethod { name = "onCreate" }.hook(priority = YukiHookPriority.HIGHEST) {
                before {
                    val activity = instance<Activity>()
                    val packName = activity.referrer?.host ?: return@before

                    val intent = firstMethod { name = "getIntent" }.of(instance)
                        .invoke<Intent>() ?: return@before
                    if (intent.action != Settings.ACTION_ACCESSIBILITY_SETTINGS) return@before

                    val helper = helperClass.createInstance(activity)
                    val allInfos = helper.asResolver()
                        .firstMethod { name = "getAccessibilityInfos" }
                        .invoke<HashMap<String, Bundle>>() ?: return@before

                    val key = allInfos.keys.firstOrNull { it.startsWith(packName) }
                        ?: return@before
                    val bundle = allInfos[key] ?: return@before

                    activity.startActivity(Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(
                            "com.android.settings", "com.android.settings.SubSettings"
                        )
                        putExtra(":settings:show_fragment", A11Y_FRAGMENT)
                        putExtra(":settings:show_fragment_args", bundle)
                    })
                }
            }
        }
    }
}
