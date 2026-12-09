package com.luckyzyx.luckytool.hook.utils

import android.os.Build
import android.os.SystemProperties
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.highcapable.yukihookapi.hook.param.PackageParam

/**
 * 设备适配层入口: 按机型与 OS 版本双判定, 只在匹配的设备上启用独立的适配实现.
 *
 * 适配实现与原有 hook 走两条独立的 hook 链, 原有 hook 的代码保持原样;
 * 适配实现以更高优先级先写入结果, 原有 hook 未命中或宿主结构变化时仍能兜底.
 */
object DeviceAdapter {

    /**
     * 适配目标机型.
     *
     * Build.MODEL 是营销型号, 同一型号会跨多个 OS 版本, 所以机型与版本必须一起判定.
     */
    enum class Target(val models: Set<String>, val osCode: Int) {
        /** OnePlus PLK110 (OnePlus 15), ColorOS 17 */
        PLK110_C17(setOf("PLK110"), 40),
    }

    /** 当前设备命中的适配目标, 未命中返回 null, 此时不加载任何适配实现. */
    val current: Target? by lazy {
        val model = Build.MODEL.orEmpty()
        val osCode = oplusOsVersionCode
        Target.entries.firstOrNull { model in it.models && osCode >= it.osCode }
    }

    /**
     * ColorOS 版本号.
     *
     * 直接读 ro.build.version.oplus.api, 不依赖 OplusBuild.getOplusOSVERSION().
     * 后者在部分应用进程里取不到值 (safeOf 返回 0), 会让机型判定永远不命中.
     */
    private val oplusOsVersionCode: Int
        get() = runCatching {
            SystemProperties.getInt("ro.build.version.oplus.api", 0)
        }.getOrDefault(0)

    /** 当前设备是否命中 [target]. */
    fun isTarget(target: Target): Boolean = current == target

    /** 命中时打一条日志, 方便从 LSPosed 日志确认适配层是否生效. */
    fun logState() {
        val hit = current
        if (hit != null) {
            YLog.debug(
                "DeviceAdapter: matched ${hit.name} (model=${Build.MODEL}, osCode=$oplusOsVersionCode)"
            )
        }
    }

    /** 当前设备是否命中任一适配目标. */
    val isActive: Boolean get() = current != null

    /**
     * 隔离加载: 单个 hooker 在目标缺失时抛出的异常不能中断同包下后续的加载.
     *
     * 原有 hook 大量使用非 optional 的 firstMethod, 目标被宿主移除时会直接抛 NoSuchMethodException,
     * 而 loadHooker 是顺序执行的, 一次抛出就会让后面所有 hooker 都不再注册.
     *
     * 宿主结构变化导致的失败是预期内的, 降为 debug 日志, 避免在 LSPosed 日志里误报成 E 级错误.
     */
    fun loadHookerSafely(param: PackageParam, hooker: YukiBaseHooker) {
        runCatching { param.loadHooker(hooker) }
            .onFailure { YLog.debug("loadHooker skipped: ${hooker.javaClass.simpleName} -> ${it.message}") }
    }
}
