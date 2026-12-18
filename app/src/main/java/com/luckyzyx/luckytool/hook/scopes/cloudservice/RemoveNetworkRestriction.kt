package com.luckyzyx.luckytool.hook.scopes.cloudservice

import android.content.Context
import android.net.ConnectivityManager
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.classOf
import com.highcapable.yukihookapi.extension.kavaref.hookAll
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import org.luckypray.dexkit.DexKitBridge

/**
 * 解除云服务的网络类型限制。
 *
 * 云备份/恢复流程只允许在特定网络类型下执行；这里定位 NetworkUtil 中返回网络类型的类，
 * 把所有无参返回 Int 的方法结果从 1（移动网络）映射为 2，使移动网络也被视为可用。
 *
 * @property dexKitBridge 仅在 [onHook] 执行期间有效的 DexKit 桥，用于定位网络类型工具类
 */
class RemoveNetworkRestriction(val dexKitBridge: DexKitBridge) : YukiBaseHooker() {

    /** 定位 NetworkUtil 并把返回 1 的网络类型统一改写为 2 */
    override fun onHook() {
        if (hookNetworkStatusDelegate()) return
        if (hookLegacyNetworkUtil()) return
        YLog.error("RemoveNetworkRestriction -> no network type method matched")
    }

    /**
     * 11.x 起（11.5.9 实测）：网络类型收敛到 NetworkStatusDelegate，
     * 特征为 NetworkStatusDelegate 日志 TAG + (Context):Int + (Int):Boolean，全包唯一。
     */
    private fun hookNetworkStatusDelegate(): Boolean {
        val byTag = runCatching {
            dexKitBridge.findClass {
                matcher {
                    usingStrings("NetworkStatusDelegate")
                    methods {
                        add {
                            paramTypes(classOf<Context>())
                            returnType(classOf<Int>())
                        }
                        add {
                            paramTypes(classOf<Int>())
                            returnType(classOf<Boolean>())
                        }
                    }
                }
            }.firstOrNull { it.name.toClass().hasNetworkTypeGetter() }
        }.getOrNull()

        // TAG 被改写时退回结构锚：类内持有 ConnectivityManager 且提供网络类型
        val byStructure = if (byTag == null) runCatching {
            dexKitBridge.findClass {
                matcher {
                    usingStrings("connectivity")
                    methods {
                        add {
                            paramTypes(classOf<Context>())
                            returnType(classOf<ConnectivityManager>())
                        }
                        add {
                            paramTypes(classOf<Context>())
                            returnType(classOf<Int>())
                        }
                        add {
                            paramTypes(classOf<Int>())
                            returnType(classOf<Boolean>())
                        }
                    }
                }
            }.firstOrNull { it.name.toClass().hasNetworkTypeGetter() }
        }.getOrNull() else null

        val holder = byTag ?: byStructure ?: return false

        holder.name.toClass().resolve().apply {
            method {
                parameterCount { it == 1 }
                parameters { it[0] == classOf<Context>() }
                returnType = Int::class
            }.hookAll {
                after { if (result<Int>() == 1) result = 2 }
            }
        }
        YLog.debug("RemoveNetworkRestriction -> ${holder.name}")
        return true
    }

    /**
     * 6.x / 7.x 旧实现：NetworkUtil 提供无参网络类型方法，以及 isMobileDataNetwork /
     * isNetworkConnected 判定。
     */
    private fun hookLegacyNetworkUtil(): Boolean {
        val holder = runCatching {
            dexKitBridge.findClass {
                matcher {
                    methods {
                        add {
                            paramCount(0)
                            returnType(classOf<Int>())
                            usingStrings("connectivity")
                            usingNumbers(0, 1, 2)
                        }
                        add {
                            paramTypes(classOf<Int>())
                            returnType(classOf<Boolean>())
                        }
                        add {
                            paramTypes(classOf<Context>())
                            returnType(classOf<Boolean>())
                            usingStrings("NetworkUtil", "connectivity", "isMobileDataNetwork")
                        }
                        add {
                            paramTypes(classOf<Context>())
                            returnType(classOf<Boolean>())
                            usingStrings("NetworkUtil", "connectivity", "isNetworkConnected")
                        }
                    }
                }
            }.firstOrNull()
        }.getOrNull() ?: return false

        holder.name.toClass().resolve().apply {
            method {
                emptyParameters()
                returnType = Int::class
            }.hookAll {
                after { if (result<Int>() == 1) result = 2 }
            }
        }
        YLog.debug("RemoveNetworkRestriction -> ${holder.name} (legacy)")
        return true
    }

    private fun Class<*>.hasNetworkTypeGetter() = runCatching {
        declaredMethods.any { method ->
            method.returnType == Int::class.javaPrimitiveType &&
                method.parameterTypes.size == 1 &&
                method.parameterTypes[0] == Context::class.java
        }
    }.getOrDefault(false)
}
