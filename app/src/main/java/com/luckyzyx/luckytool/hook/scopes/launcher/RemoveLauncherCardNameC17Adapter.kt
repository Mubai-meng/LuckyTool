package com.luckyzyx.luckytool.hook.scopes.launcher

import android.view.View
import androidx.core.view.isVisible
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog

/**
 * ColorOS 17 桌面卡片名称隐藏的设备适配实现.
 *
 * C17 把卡片视图体系整体重构, com.android.launcher3.card.uscard 包已移除,
 * USCardContainerView 不复存在; 原有 hook 对该类用 toClass() 硬引用, 找不到类会抛出异常中断整个 hooker.
 * 这里只挂 C17 仍然存在的 CardNameHelper / TitleCardView, 并跳过已移除的容器类.
 */
object RemoveLauncherCardNameC17Adapter : YukiBaseHooker() {

    private const val CARD_NAME_HELPER = "com.android.launcher3.card.utils.CardNameHelper"
    private const val TITLE_CARD_VIEW = "com.android.launcher3.card.TitleCardView"

    override fun onHook() {
        val helper = CARD_NAME_HELPER.toClass()
        val hasInitCardName = helper.resolve().optional()
            .firstMethodOrNull { name = "initCardName" } != null

        if (!hasInitCardName) {
            YLog.warn("RemoveLauncherCardNameC17Adapter: CardNameHelper.initCardName 不存在, 交给原有 hook")
            return
        }

        helper.resolve().apply {
            firstMethod { name = "initCardName" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    hideCardName(firstArg().get<View>())
                    hideCardName(
                        firstFieldOrNull { name = "card" }?.of(instance)?.get<View>()
                    )
                }
            }
        }

        TITLE_CARD_VIEW.toClass().resolve().apply {
            firstMethodOrNull { name = "initCardName" }?.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    hideCardName(
                        firstFieldOrNull { name = "cardName" }?.of(instance)?.get<View>()
                    )
                }
            }
        }
    }

    private fun hideCardName(view: View?) {
        if (view == null) return
        view.isVisible = false
        view.asResolver().firstMethodOrNull {
            name = "setTextVisibility"; parameters(Boolean::class)
        }?.invoke(false)
    }
}
