package com.luckyzyx.luckytool.hook.utils

import com.highcapable.kavaref.KavaRef
import com.highcapable.kavaref.runtime.KavaRefRuntime
import com.highcapable.yukihookapi.hook.log.YLog

/**
 * 过滤 KavaRef 可选成员探测落空时打出的 WARN。
 *
 * `optional()` 的默认参数是 false，对应 `Optional.NOTICE`，成员找不到就打一条 WARN；
 * 项目里 55 处 optional() 全是无参调用，SystemUI 每次启动都会刷二十多条
 * "No method found matching the condition for the current class."，
 * 把真正需要关注的 WARN 淹掉。这些探测落空是设计内的正常分支，降成 DEBUG 保留可查。
 *
 * 不能只调 `KavaRef.setLogLevel`：YLog 每次输出都会把 KavaRef 级别重算回 INFO，
 * 设一次会被立刻覆盖，所以必须换掉 logger 本身。
 */
object KavaRefLogFilter : KavaRefRuntime.Logger {

    private const val PROBE_MISS = "matching the condition for the current class"

    override val tag: String get() = "KavaRef"

    override fun debug(msg: Any?, throwable: Throwable?) =
        YLog.debug(msg?.toString().orEmpty(), throwable)

    override fun info(msg: Any?, throwable: Throwable?) =
        YLog.info(msg?.toString().orEmpty(), throwable)

    override fun warn(msg: Any?, throwable: Throwable?) {
        val text = msg?.toString().orEmpty()
        if (text.contains(PROBE_MISS)) {
            YLog.debug(text, throwable)
            return
        }
        YLog.warn(text, throwable)
    }

    override fun error(msg: Any?, throwable: Throwable?) =
        YLog.error(msg?.toString().orEmpty(), throwable)

    /**
     * 装到 KavaRef 上。
     *
     * YLog 第一次输出时会把自己的 logger 装进 KavaRef 并置位 `isKavaRefLoggerInit`，
     * 之后不再重复装。先触发一次 YLog 输出把那一步走完，再换成这个过滤器，
     * 否则这里装的会被 YLog 随后的首次初始化覆盖掉。
     */
    fun install() {
        YLog.debug("KavaRefLogFilter: installing")
        KavaRef.setLogger(this)
    }
}
