package com.luckyzyx.luckytool.hook.scopes.android

import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.hookAll
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.ModulePrefs

object LTPODynamicRefreshRate : YukiBaseHooker() {

    private const val BackLightBean = "com.oplus.vrr.bean.BackLightBean"

    override fun onHook() {
        val ltpoMode = preferences(ModulePrefs).getString("set_ltpo_refresh_rate_mode", "0")
        val ltpoMinOne =
            preferences(ModulePrefs).getBoolean("enable_full_brightness_refresh_rate_minimum_one", false)

        if (ltpoMode != "1") return

        //Source BackLightBean
        "com.oplus.vrr.OPlusFeatureManager".toClass().resolve().apply {
            method {
                name { it.startsWith("on") }
                parameters(BackLightBean)
            }.hookAll {
                before {
                    if (!ltpoMinOne) return@before
                    val bean = firstArg().get() ?: return@before
                    val mNitsToMinFPS = bean.asResolver().firstFieldOrNull {
                        name = "mNitsToMinFPS"
                    }?.get<HashMap<Int, ArrayList<HashMap<Float, Float>>>>()
                    mNitsToMinFPS?.onEach { (fps, list) ->
                        list.forEach { map ->
                            map.keys.forEach {
                                map[it] = 1F
                            }
                        }
                        mNitsToMinFPS[fps] = list
                    }
                }
            }
        }

        //Source OPlusOnlineConfigManager
        "com.oplus.vrr.OPlusOnlineConfigManager".toClass().resolve().apply {
            firstMethodOrNull { name = "createGameEvent" }?.hook {
                after {
                    val bean = result<Any>() ?: return@after

//                    val mPkgNames = bean.current().method { name = "getPkgNames" }.call()
//                    YLog.info("GameEventBean ${mPkgNames.toString()}")

                    val mBackLightBean = bean.asResolver().firstFieldOrNull { name = "mBackLightBean" }?.get()
                    if (mBackLightBean != null) {
                        mBackLightBean.asResolver().firstFieldOrNull { name = "mEnable" }?.set(false)
                        mBackLightBean.asResolver().firstFieldOrNull { name = "mNitsToMinFPS" }
                            ?.get<HashMap<Int, ArrayList<HashMap<Float, Float>>>>()?.clear()
                    }

                    val mPwmBackLightBean =
                        bean.asResolver().firstFieldOrNull { name = "mPwmBackLightBean" }?.get()
                    if (mPwmBackLightBean != null) {
                        mPwmBackLightBean.asResolver().firstFieldOrNull { name = "mEnable" }?.set(false)
                        mPwmBackLightBean.asResolver().firstFieldOrNull { name = "mNitsToMinFPS" }
                            ?.get<HashMap<Int, ArrayList<HashMap<Float, Float>>>>()?.clear()
                    }

                    val mSinglePulseBackLightBean =
                        bean.asResolver().firstFieldOrNull { name = "mBackLightBean" }?.get()
                    if (mSinglePulseBackLightBean != null) {
                        mSinglePulseBackLightBean.asResolver().firstFieldOrNull { name = "mEnable" }
                            ?.set(false)
                        mSinglePulseBackLightBean.asResolver().firstFieldOrNull { name = "mNitsToMinFPS" }
                            ?.get<HashMap<Int, ArrayList<HashMap<Float, Float>>>>()?.clear()
                    }
                }
            }
        }

//        //Source AVTBean
//        "com.oplus.vrr.bean.AVTBean".toClass().apply {
//            method { name = "isEnable" }.hook {
//                replaceToFalse()
//            }
//            method { name = "getAvtMinFps" }.hook {
//                replaceTo(1)
//            }
//        }
//
//        //Source TouchIdleBean
//        "com.oplus.vrr.bean.TouchIdleBean".toClass().apply {
//            method { name = "isEnable" }.hook {
//                replaceToTrue()
//            }
//            method { name = "isHwEnable" }.hook {
//                replaceToTrue()
//            }
//            method { name = "isSwEnable" }.hook {
//                replaceToTrue()
//            }
//            method { name = "isAdfrEnable" }.hook {
//                replaceToTrue()
//            }
//        }
//
//        //Source OPlusExternalRefreshRateManager normalized_minfps
//        "com.oplus.vrr.OPlusExternalRefreshRateManager".toClass().apply {
//            method { name = "setAdfrMinFpsConfig" }.hook {
//                before {
//                    firstArg().set(true)
//                }
//            }
//        }

    }
}