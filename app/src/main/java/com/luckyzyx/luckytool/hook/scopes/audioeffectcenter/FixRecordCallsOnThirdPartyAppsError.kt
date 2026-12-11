package com.luckyzyx.luckytool.hook.scopes.audioeffectcenter

import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.extension.kavaref.toClassOrNull
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object FixRecordCallsOnThirdPartyAppsError : YukiBaseHooker() {
    private const val SpatializerDefine = "com.oplus.audio.effectcenter.manager.SpatializerDefine"
    override fun onHook() {
        //Source com.oplus.audio.effectcenter.manager.SpatializerManager
        "com.oplus.audio.effectcenter.manager.SpatializerManager".toClassOrNull()?.resolve()
            ?.apply {
                firstMethodOrNull { name = "setSpkVolParam" }?.hook {
                    before {
                        val level = firstArg().get<Int>() ?: 0
                        val mSpatializerMode = firstFieldOrNull {
                            name = "mSpatializerMode"
                        }?.of(instance)?.get<AtomicBoolean>() ?: return@before
                        val mSpatializerSpkVol = firstFieldOrNull {
                            name = "mSpatializerSpkVol"
                        }?.of(instance)?.get<AtomicInteger>() ?: return@before
                        val mSpatDeviceManager = firstFieldOrNull {
                            name = "mSpatDeviceManager"
                        }?.of(instance)?.get() ?: return@before
                        val getDeviceForMusicStream = mSpatDeviceManager.asResolver().firstMethodOrNull {
                            name = "getDeviceForMusicStream"
                        }?.invoke<Int>() ?: return@before
                        if (level == mSpatializerSpkVol.get()) return@before
                        if (getDeviceForMusicStream != 2 && mSpatializerMode.get()) return@before
                        val index = SpatializerDefine.toClass().resolve().firstFieldOrNull {
                            name = "PARAM_SET_SPAT_VOLUME_INDEX"
                        }?.get<Int>()
                        firstMethodOrNull { name = "setParameterImp";parameterCount = 3 }?.of(instance)
                            ?.invoke(index, level, mSpatializerSpkVol.get())
                        result = null
                    }
                }
            }
    }
}