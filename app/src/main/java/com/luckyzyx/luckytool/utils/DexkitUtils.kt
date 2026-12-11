package com.luckyzyx.luckytool.utils

import android.annotation.SuppressLint
import android.content.Context
import com.highcapable.yukihookapi.hook.log.YLog
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.DexKitCacheBridge
import org.luckypray.dexkit.result.ClassDataList
import org.luckypray.dexkit.result.FieldDataList
import org.luckypray.dexkit.result.MethodDataList

object DexkitUtils {

    /** 查询结果落盘用的 prefs 名；放在宿主进程本地，不进 remote prefs */
    private const val CACHE_PREFS = "LuckyTool_DexKitCache"

    @Volatile
    private var cacheInitialized = false

    /**
     * 把 DexKit 的查询结果持久化到宿主进程本地 SharedPreferences。
     *
     * DexKit 每次进程启动都要 mmap 并索引整个 dex，命中缓存后可以跳过全量扫描。
     * 键里已经包含 dex 路径与指纹，系统更新后自然失效，不需要额外清理逻辑。
     *
     * 失败（未初始化 / 宿主 Context 不可用）时只记日志，后续查询仍然走全量扫描。
     */
    fun initCache() {
        if (cacheInitialized) return
        val context = currentApplication() ?: return
        synchronized(this) {
            if (cacheInitialized) return
            runCatching {
                val prefs = context.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
                DexKitCacheBridge.init(SharedPrefsCache(prefs))
                cacheInitialized = true
                YLog.debug("DexkitUtils: cache initialized, ${prefs.all.size} entries")
            }.onFailure {
                YLog.warn("DexkitUtils: init cache failed: ${it.message}")
            }
        }
    }

    /**
     * 取当前进程的 Application。
     *
     * 这里不依赖 YukiHook 的作用域扩展：DexKit 在各进程的 hooker 里被调用，
     * 而 ActivityThread.currentApplication() 在任何进程都可用。
     */
    private fun currentApplication(): Context? = runCatching {
        val activityThread = Class.forName("android.app.ActivityThread")
        activityThread.getMethod("currentApplication").invoke(null) as? Context
    }.getOrNull()

    /** SharedPreferences 实现的缓存后端：DexKit 只用到 String / List<String> 两种值 */
    private class SharedPrefsCache(
        private val prefs: android.content.SharedPreferences,
    ) : DexKitCacheBridge.Cache {

        override fun getString(key: String, default: String?): String? =
            prefs.getString(key, default)

        override fun putString(key: String, value: String) {
            prefs.edit().putString(key, value).apply()
        }

        override fun getStringList(key: String, default: List<String>?): List<String>? =
            prefs.getStringSet(key, null)?.toList() ?: default

        override fun putStringList(key: String, value: List<String>) {
            prefs.edit().putStringSet(key, value.toSet()).apply()
        }

        override fun remove(key: String) {
            prefs.edit().remove(key).apply()
        }

        override fun getAllKeys(): Collection<String> = prefs.all.keys

        override fun clearAll() {
            prefs.edit().clear().apply()
        }
    }

    /**
     * 创建Dexkit实例
     * @param appPath String
     * @return DexKitBridge?
     */
    fun create(appPath: String): DexKitBridge {
        initCache()
        System.loadLibrary("dexkit")
        return DexKitBridge.create(appPath)
    }


    /**
     * 创建Dexkit安全实例
     * @param appPath String
     * @param result Function1<DexKitBridge, Unit>
     */
    @SuppressLint("DuplicateCreateDexKit")
    fun create(appPath: String, result: (DexKitBridge) -> Unit) {
        initCache()
        System.loadLibrary("dexkit")
        DexKitBridge.create(appPath).use { result(it) }
    }

    /**
     * 检查搜索到的类列表并打印LOG
     * @receiver ClassDataList
     * @param instance String
     * @param onlyOne Boolean
     * @param isDebug Boolean
     * @return ClassDataList
     */
    fun ClassDataList.checkDataList(
        instance: String, onlyOne: Boolean = true, isDebug: Boolean = false
    ): ClassDataList {
        when {
            isNullOrEmpty() -> YLog.warn("$instance -> findClass isNullOrEmpty")
            size != 1 && (isDebug || onlyOne) -> {
                if (isDebug) {
                    YLog.debug(
                        "$instance -> findClass size ($size) | onlyOne: $onlyOne"
                    )
                } else YLog.warn("$instance -> findClass size ($size)")
                if (isDebug) forEachIndexed { index, it ->
                    YLog.debug("$instance -> findClass ($index) | ${it.name}")
                }
            }

            size == 1 -> if (isDebug) YLog.debug(
                "$instance -> findClass ${single().name}"
            )
        }
        return this
    }

    /**
     * 检查搜索到的方法列表并打印LOG
     * @receiver MethodDataList
     * @param instance String
     * @param onlyOne Boolean
     * @param isDebug Boolean
     * @return MethodDataList
     */
    fun MethodDataList.checkDataList(
        instance: String, onlyOne: Boolean = true, isDebug: Boolean = false
    ): MethodDataList {
        when {
            isNullOrEmpty() -> YLog.warn("$instance -> findMethod isNullOrEmpty")
            size != 1 && (isDebug || onlyOne) -> {
                if (isDebug) {
                    YLog.debug(
                        "$instance -> findMethod size ($size) | onlyOne: $onlyOne"
                    )
                } else YLog.warn("$instance -> findMethod size ($size)")
                if (isDebug) forEachIndexed { index, it ->
                    YLog.debug(
                        "$instance -> findMethod ($index) | ${it.className} | ${it.methodName}"
                    )
                }
            }

            size == 1 -> if (isDebug) {
                YLog.debug(
                    "$instance -> findMethod Method -> ${single().className} | ${single().methodName}"
                )
                YLog.debug(
                    "$instance -> findMethod Type -> ${single().paramTypeNames} | ${single().returnTypeName}"
                )
            }
        }
        return this
    }

    /**
     * 检查搜索到的Field列表并打印LOG
     * @receiver FieldDataList
     * @param instance String
     * @param onlyOne Boolean
     * @param isDebug Boolean
     * @return FieldDataList
     */
    fun FieldDataList.checkDataList(
        instance: String, onlyOne: Boolean = true, isDebug: Boolean = false
    ): FieldDataList {
        when {
            isNullOrEmpty() -> YLog.warn("$instance -> findField isNullOrEmpty")
            size != 1 && (isDebug || onlyOne) -> {
                if (isDebug) {
                    YLog.debug(
                        "$instance -> findField size ($size) | onlyOne: $onlyOne"
                    )
                } else YLog.warn("$instance -> findField size ($size)")
                if (isDebug) forEachIndexed { index, it ->
                    YLog.debug(
                        "$instance -> findField ($index) | ${it.className} | ${it.fieldName} | ${it.typeName}"
                    )
                }
            }

            size == 1 -> if (isDebug) {
                YLog.debug("$instance -> findField Class -> ${single().className}")
                YLog.debug(
                    "$instance -> findField Field -> ${single().fieldName} | ${single().typeName}"
                )
            }
        }
        return this
    }
}