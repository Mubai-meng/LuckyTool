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
 * USCardContainerView 不复存在; 原有 hook 对该类用 toClass() 硬引用会抛异常中断整个 hooker.
 *
 * C17 的 TitleCardView 没有 initCardName, 只有 setTextVisible 与 getCardName(),
 * 所以以 setTextVisible 为挂载点, 在宿主设完可见性后统一压成不可见.
 */
object RemoveLauncherCardNameC17Adapter : YukiBaseHooker() {

    private const val CARD_NAME_HELPER = "com.android.launcher3.card.utils.CardNameHelper"
    private const val TITLE_CARD_VIEW = "com.android.launcher3.card.TitleCardView"

    override fun onHook() {
        hookCardNameHelper()
        hookTitleCardView()
    }

    /** CardNameHelper 在 C17 仍然存在, 以 initCardName 为挂载点. */
    private fun hookCardNameHelper() {
        val initCardName = CARD_NAME_HELPER.toClass().resolve().optional()
            .firstMethodOrNull { name = "initCardName" }
        if (initCardName == null) {
            YLog.debug("RemoveLauncherCardNameC17Adapter: CardNameHelper.initCardName 不存在, 跳过")
            return
        }
        initCardName.hook(priority = YukiHookPriority.HIGHEST) {
            after {
                hideCardName(firstArg().get<View>())
                val card = instance<Any>().asResolver().optional()
                    .firstFieldOrNull { name = "card" }
                hideCardName(card?.of(instance)?.get<View>())
            }
        }
    }

    /** TitleCardView 没有 initCardName, 改挂 setTextVisible. */
    private fun hookTitleCardView() {
        val setTextVisible = TITLE_CARD_VIEW.toClass().resolve().optional()
            .firstMethodOrNull { name = "setTextVisible"; parameterCount = 1 }
        if (setTextVisible == null) {
            YLog.debug("RemoveLauncherCardNameC17Adapter: TitleCardView.setTextVisible 不存在, 跳过")
            return
        }
        setTextVisible.hook(priority = YukiHookPriority.HIGHEST) {
            after {
                firstArg().set(false)
                val getCardName = instance<Any>().asResolver().optional()
                    .firstMethodOrNull { name = "getCardName" }
                hideCardName(getCardName?.of(instance)?.invoke<View>())
            }
        }
    }

    private fun hideCardName(view: View?) {
        if (view == null) return
        view.isVisible = false
        view.asResolver().optional().firstMethodOrNull {
            name = "setTextVisibility"; parameters(Boolean::class)
        }?.invoke(false)
    }
}
