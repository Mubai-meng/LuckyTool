package com.luckyzyx.luckytool.hook.scopes.systemui

import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.provider.Settings
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.classOf
import com.highcapable.kavaref.extension.createInstance
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.utils.sysui.DependencyUtils
import com.luckyzyx.luckytool.hook.utils.sysui.FlavorOneFeatureUtils
import com.luckyzyx.luckytool.utils.getOSVersionCode

object ShowManualLockButtonPowerMenu : YukiBaseHooker() {

    val OsBinderCacheUtils = "com.android.systemui.oplusutils.OsBinderCacheUtils"
    val LockPatternUtils = "com.android.internal.widget.LockPatternUtils"

    override fun onHook() {
        val osCode = getOSVersionCode
        if (osCode >= 35) loadHooker(ManualLockButton)
        else loadHooker(ManualLockButtonV14)
    }

    object ManualLockButton : YukiBaseHooker() {
        @SuppressLint("MissingPermission")
        override fun onHook() {
            //Source ShutdownViewControl
            "com.oplus.systemui.shutdown.ShutdownViewControl".toClass().resolve().apply {
                firstConstructor { parameters(Context::class) }.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val context = firstArg().get<Context>() ?: return@after
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@after
                        val getCurrentUserId = OsBinderCacheUtils.toClass().resolve().firstMethodOrNull {
                            name = "getCurrentUserId"
                        }?.invoke<Int>()
                        val strongAuthForUser =
                            LockPatternUtils.toClass().createInstance(context, isPublic = false)
                                .asResolver()
                                .firstMethodOrNull { name = "getStrongAuthForUser" }
                                ?.invoke<Int>(getCurrentUserId)
                        val isChildren = Settings.Global.getInt(
                            context.contentResolver, "children_mode_on", 0
                        ) == 1
                        val isStudy = Settings.Global.getInt(
                            context.contentResolver, "STUDY_CENTER_MODE", 0
                        ) == 1
                        if (manuallyLockCanBeSeen(context) && !isManuallyLockedOn && strongAuthForUser != 1 && (!isChildren || !isStudy)) {
                            firstFieldOrNull { name = "mShouldShowManuallyLock" }?.of(instance)?.set(true)
                            firstFieldOrNull { name = "mOplusShutdownView" }?.of(instance)?.get()
                                ?.asResolver()
                                ?.firstMethodOrNull {
                                    name = "setManuallyLockEnable";parameters(Boolean::class)
                                }?.invoke(true)
                        } else {
                            firstFieldOrNull { name = "mShouldShowManuallyLock" }?.of(instance)?.set(false)
                            firstFieldOrNull { name = "mOplusShutdownView" }?.of(instance)?.get()
                                ?.asResolver()
                                ?.firstMethodOrNull { name = "setManuallyLockEnable" }?.invoke(false)
                        }
                    }
                }
            }

            //Source OplusGlobalActionsDialog
            "com.oplus.systemui.shutdown.OplusGlobalActionsDialog".toClass().resolve().apply {
                firstMethodOrNull { name = "showOrHideDialog" }?.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val mExt = firstFieldOrNull { name = "mExt" }?.of(instance)?.get() ?: return@after
                        val listener = mExt.asResolver().firstFieldOrNull { name = "mOnManuallyLock" }?.get()

                        val mLockPatternUtils =
                            firstFieldOrNull { name = "mLockPatternUtils" }?.of(instance)?.get()
                        mExt.asResolver().firstFieldOrNull { name = "mLockPatternUtils" }
                            ?.set(mLockPatternUtils)
                        val mDialog = firstFieldOrNull { name = "mDialog" }?.of(instance)?.get()
                        mExt.asResolver().firstFieldOrNull { name = "mDialog" }?.set(mDialog)

                        val mShutdownViewControl =
                            firstFieldOrNull { name = "mShutdownViewControl" }?.of(instance)?.get()
                        mShutdownViewControl?.asResolver()?.firstMethodOrNull {
                            name = "setOnManuallyLockListener"
                        }?.invoke(listener)
                    }
                }
            }

            //Source KeyguardUpdateMonitor
            "com.android.keyguard.KeyguardUpdateMonitor".toClass().resolve().apply {
                firstConstructor().hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val mContext = firstFieldOrNull { name = "mContext" }?.of(instance)?.get<Context>()
                            ?: return@after
                        val mHandler = firstFieldOrNull { name = "mHandler" }?.of(instance)?.get<Handler>()
                            ?: return@after
                        getOplusManuallyLock()?.asResolver()?.firstMethodOrNull { name = "onCreate" }
                            ?.invoke(mContext, mHandler)
                    }
                }
                firstMethodOrNull { name = "setKeyguardGoingAway" }?.hook {
                    before {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@before
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@before
                        val bool = firstArg().get<Boolean>() ?: false
                        if (bool && isManuallyLockedOn) setManuallyLockedStatus(false)
                    }
                }
            }

            //Source KeyguardViewMediator
            "com.android.systemui.keyguard.KeyguardViewMediator".toClass().resolve().apply {
                firstMethodOrNull { name = "handleStartKeyguardExitAnimation" }?.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@after
                        if (isManuallyLockedOn) setManuallyLockedStatus(false)
                    }
                }
            }
        }
    }

    object ManualLockButtonV14 : YukiBaseHooker() {
        override fun onHook() {
            //Source ShutdownViewControl
            "com.oplus.systemui.shutdown.ShutdownViewControl".toClass().resolve().apply {
                firstMethodOrNull { name = "initManuallyLock" }?.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val context = firstArg().get<Context>() ?: return@after
                        val manuallyLockCanBeSeen =
                            firstMethodOrNull { name = "manuallyLockCanBeSeen" }?.of(instance)
                                ?.invoke<Boolean>(context) ?: return@after
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@after
                        val getCurrentUserId = OsBinderCacheUtils.toClass().resolve().firstMethodOrNull {
                            name = "getCurrentUserId"
                        }?.invoke<Int>()
                        val strongAuthForUser =
                            LockPatternUtils.toClass().createInstance(context, isPublic = false)
                                .asResolver()
                                .firstMethodOrNull { name = "getStrongAuthForUser" }
                                ?.invoke<Int>(getCurrentUserId)
                        val isChildren = Settings.Global.getInt(
                            context.contentResolver, "children_mode_on", 0
                        ) == 1
                        val isStudy = Settings.Global.getInt(
                            context.contentResolver, "STUDY_CENTER_MODE", 0
                        ) == 1
                        if (manuallyLockCanBeSeen && !isManuallyLockedOn && strongAuthForUser != 1 && (!isChildren || !isStudy)) {
                            firstFieldOrNull { name = "mShouldShowManuallyLock" }?.of(instance)?.set(true)
                            firstFieldOrNull { name = "mOplusShutdownView" }?.of(instance)?.get()
                                ?.asResolver()
                                ?.firstMethodOrNull {
                                    name = "setManuallyLockEnable";parameters(Boolean::class)
                                }?.invoke(true)
                        } else {
                            firstFieldOrNull { name = "mShouldShowManuallyLock" }?.of(instance)?.set(false)
                            firstFieldOrNull { name = "mOplusShutdownView" }?.of(instance)?.get()
                                ?.asResolver()
                                ?.firstMethodOrNull { name = "setManuallyLockEnable" }?.invoke(false)
                        }
                    }
                }
            }

            //Source OplusGlobalActionsDialog
            "com.oplus.systemui.shutdown.OplusGlobalActionsDialog".toClass().resolve().apply {
                firstMethodOrNull { name = "showOrHideDialog" }?.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val mExt = firstFieldOrNull { name = "mExt" }?.of(instance)?.get() ?: return@after
                        val mLockPatternUtils =
                            firstFieldOrNull { name = "mLockPatternUtils" }?.of(instance)?.get()
                        val mDialog = firstFieldOrNull { name = "mDialog" }?.of(instance)?.get()
                        val mShutdownViewControl =
                            firstFieldOrNull { name = "mShutdownViewControl" }?.of(instance)?.get()
                        mExt.asResolver().firstMethodOrNull { name = "setForManuallyLock" }
                            ?.invoke(mLockPatternUtils, mDialog, mShutdownViewControl)
                        mExt.asResolver().firstMethodOrNull { name = "registerForManuallyLock" }?.invoke()
                    }
                }
            }

            //Source KeyguardUpdateMonitor
            "com.android.keyguard.KeyguardUpdateMonitor".toClass().resolve().apply {
                firstConstructor().hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val mContext =
                            firstFieldOrNull { name = "mContext" }?.of(instance)?.get<Context>()
                                ?: return@after
                        val mHandler =
                            firstFieldOrNull { name = "mHandler" }?.of(instance)?.get<Handler>()
                                ?: return@after
                        getOplusManuallyLock()?.asResolver()?.firstMethodOrNull { name = "onCreate" }
                            ?.invoke(mContext, mHandler)
                    }
                }
                firstMethodOrNull { name = "setKeyguardGoingAway" }?.hook {
                    before {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@before
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@before
                        val bool = firstArg().get<Boolean>() ?: false
                        if (bool && isManuallyLockedOn) setManuallyLockedStatus(false)
                    }
                }
            }

            //Source KeyguardViewMediator
            "com.android.systemui.keyguard.KeyguardViewMediator".toClass().resolve().apply {
                firstMethodOrNull { name = "handleStartKeyguardExitAnimation" }?.hook {
                    after {
                        if (FlavorOneFeatureUtils(hostClassLoader!!).isFlavorOneDevice() == true) return@after
                        val isManuallyLockedOn = getManuallyLockedStatus() ?: return@after
                        if (isManuallyLockedOn) setManuallyLockedStatus(false)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun manuallyLockCanBeSeen(context: Context): Boolean {
        val currentUserId = OsBinderCacheUtils.toClass().resolve().firstMethodOrNull {
            name = "getCurrentUserId"
        }?.invoke<Int>() ?: 0
        val faceManager = context.getSystemService("face")
        val hasEnrolledTemplates = faceManager.asResolver().firstMethodOrNull {
            name = "hasEnrolledTemplates";parameters(Int::class)
        }?.invoke<Boolean>(currentUserId) ?: false

        val z = faceManager != null && hasEnrolledTemplates && Settings.Secure.getInt(
            context.contentResolver, "oplus_customize_face_unlock_switch", -1
        ) == 1
        val i2 = Settings.Secure.getInt(
            context.contentResolver, "oplus_customize_fingerprint_unlock_switch", -1
        )
        val fingerprintManager = context.getSystemService("fingerprint")
        val isHardwareDetected = fingerprintManager.asResolver().firstMethodOrNull {
            name = "isHardwareDetected";emptyParameters()
        }?.invoke<Boolean>() ?: false
        val hasEnrolledFingerprints = fingerprintManager.asResolver().firstMethodOrNull {
            name = "hasEnrolledFingerprints";parameters(Int::class)
        }?.invoke<Boolean>(currentUserId) ?: false
        return z || (isHardwareDetected && hasEnrolledFingerprints && i2 == 1 && !isFpDisabledByDPM(
            context,
            currentUserId
        ))
    }

    private fun isFpDisabledByDPM(context: Context, userId: Int): Boolean {
        val service = context.getSystemService(classOf<DevicePolicyManager>())
        val getKeyguardDisabledFeatures = service.asResolver().firstMethodOrNull {
            name = "getKeyguardDisabledFeatures";parameters(ComponentName::class, Int::class)
        }?.invoke<Int>(null, userId) ?: 0
        return (getKeyguardDisabledFeatures and 32) != 0
    }

    private fun getOplusManuallyLock(): Any? {
        val shutDownDependency = "com.android.systemui.shutdown.ShutDownDependencyEx".toClass()
        val dependency = DependencyUtils(hostClassLoader!!, true).getDependency(shutDownDependency)
        return dependency?.asResolver()?.firstMethodOrNull { name = "getOplusManuallyLockEx" }?.invoke()
    }

    private fun getManuallyLockedStatus(): Boolean? {
        return getOplusManuallyLock()?.asResolver()?.firstMethodOrNull {
            name = "isManuallyLockedOn"
        }?.invoke<Boolean>()
    }

    @Suppress("SameParameterValue")
    private fun setManuallyLockedStatus(status: Boolean) {
        getOplusManuallyLock()?.asResolver()?.firstMethodOrNull {
            name = "setManuallyLockedOn"
        }?.invoke(status)
    }
}