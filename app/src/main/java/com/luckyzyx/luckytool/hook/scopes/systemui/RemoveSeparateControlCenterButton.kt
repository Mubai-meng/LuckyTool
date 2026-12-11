package com.luckyzyx.luckytool.hook.scopes.systemui

import android.view.View
import androidx.core.view.isVisible
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.utils.FlowUtils
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.getOSVersionCode

object RemoveSeparateControlCenterButton : YukiBaseHooker() {
    override fun onHook() {
        val osCode = getOSVersionCode
        if (osCode >= 37) loadHooker(SeparateControlCenterButton)
        else loadHooker(SeparateControlCenterButtonV15)

        if (preferences(ModulePrefs).getBoolean("remove_control_center_settings_button", false)) {
            loadHooker(RemoveSeparateControlCenterSettingsButton)
        }
    }

    object RemoveSeparateControlCenterSettingsButton : YukiBaseHooker() {
        override fun onHook() {
            //Source OplusSeparateSettingsEntranceInteractor
            "com.oplus.systemui.plugins.qs.quickentrance.domain.interactor.OplusSeparateSettingsEntranceInteractor".toClass()
                .resolve().apply {
                    firstMethodOrNull {
                        name = "isHideSettingsEntrance"
                        emptyParameters()
                        returnType = "kotlinx.coroutines.flow.StateFlow"
                    }?.hook {
                        before {
                            result = FlowUtils(hostClassLoader!!).let {
                                it.asStateFlow(it.MutableStateFlow(true))
                            }
                        }
                    }
                }
        }
    }

    object SeparateControlCenterButton : YukiBaseHooker() {
        override fun onHook() {
            val osCode = getOSVersionCode

            val hideEdit =
                preferences(ModulePrefs).getBoolean("remove_control_center_edit_button", false)
            val hideMore =
                preferences(ModulePrefs).getBoolean("remove_control_center_more_button", false)

            //Source OplusQSQuickEntranceComponent
            "com.oplus.systemui.plugins.qs.quickentrance.OplusQSQuickEntranceComponent".toClass()
                .resolve().apply {
                    firstMethodOrNull { name = "onInit" }?.hook {
                        after {
                            if (hideEdit) {
                                firstFieldOrNull { name = "editBtn" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                                firstFieldOrNull { name = "editBtnRedDot" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                            }
                            if (osCode in 34..39 && hideMore) {
                                firstFieldOrNull { name = "moreBtn" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                                firstFieldOrNull { name = "moreBtnRedDot" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                            }
                        }
                    }
                    firstMethodOrNull { name = "updateResource" }?.hook {
                        after {
                            if (hideEdit) {
                                firstFieldOrNull { name = "editBtn" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                                firstFieldOrNull { name = "editBtnRedDot" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                            }
                            if (osCode in 34..39 && hideMore) {
                                firstFieldOrNull { name = "moreBtn" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                                firstFieldOrNull { name = "moreBtnRedDot" }?.of(instance)?.get<View>()
                                    ?.isVisible = false
                            }
                        }
                    }
                }
        }
    }

    object SeparateControlCenterButtonV15 : YukiBaseHooker() {
        override fun onHook() {
            val hideEdit =
                preferences(ModulePrefs).getBoolean("remove_control_center_edit_button", false)
            val hideMore =
                preferences(ModulePrefs).getBoolean("remove_control_center_more_button", false)

            //Source OplusQSBottomViewController
            "com.oplus.systemui.qs.OplusQSBottomViewController".toClass().resolve()
                .apply {
                    firstMethodOrNull { name = "init" }?.hook {
                        after {
                            if (hideEdit) firstFieldOrNull { name = "editBtn" }?.of(instance)?.get<View>()
                                ?.isVisible = false
                            if (hideMore) firstFieldOrNull { name = "moreBtn" }?.of(instance)?.get<View>()
                                ?.isVisible = false
                        }
                    }
                }
        }
    }
}