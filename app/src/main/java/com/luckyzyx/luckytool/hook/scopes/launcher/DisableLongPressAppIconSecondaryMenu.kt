package com.luckyzyx.luckytool.hook.scopes.launcher

import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker

object DisableLongPressAppIconSecondaryMenu : YukiBaseHooker() {
    override fun onHook() {
        //Source OplusPopupContainerWithArrow -> PopupDataProvider
        "com.android.launcher3.popup.PopupDataProvider".toClass().resolve().apply {
            firstMethodOrNull {
                name = "getNotificationKeysForItem"
                returnType = List::class
            }?.hook {
                before {
                    val itemInfo = firstArg().get() ?: return@before
                    itemInfo.asResolver().firstFieldOrNull {
                        name = "mAddShortcutCount"; superclass()
                    }?.set(0)
                }
            }
        }
    }
}