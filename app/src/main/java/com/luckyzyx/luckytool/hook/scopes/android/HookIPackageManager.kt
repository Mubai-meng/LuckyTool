package com.luckyzyx.luckytool.hook.scopes.android

import android.content.Intent
import android.content.pm.ParceledListSlice
import android.content.pm.ResolveInfo
import android.util.ArraySet
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.YukiHookCreator
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.data.AppIntentInfo
import com.luckyzyx.luckytool.utils.IntentPrefs
import com.luckyzyx.luckytool.utils.getOSVersionCode
import com.luckyzyx.luckytool.utils.safeOfNull
import kotlinx.serialization.json.Json

class HookIPackageManager : YukiBaseHooker() {

    val allIntent = ArraySet<AppIntentInfo>()
    private val allEnabledApps = ArraySet<String>()

    var isEnable = preferences(IntentPrefs).getBoolean("custom_config_app_intent_list", false)

    /** 模块可隐藏的 action：与 IntentUtils.getIntentFilter 覆盖的类型一一对应 */
    private val SUPPORTED_ACTIONS = setOf(
        Intent.ACTION_SEND,
        Intent.ACTION_SEND_MULTIPLE,
        Intent.ACTION_PROCESS_TEXT,
        Intent.ACTION_VIEW,
    )

    override fun onHook() {
        val osCode = getOSVersionCode

        initData()
        initDataChannel()

        if (osCode >= 26) loadHooker(HookQueryIntentActivitie())
        else loadHooker(HookQueryIntentActivitieV12())
    }

    private fun initData() {
        allIntent.clear()
        allEnabledApps.clear()

        allEnabledApps.addAll(preferences(IntentPrefs).getStringSet("enable_app_hide_list", ArraySet()))
        allEnabledApps.forEachIndexed { _, packName ->
            preferences(IntentPrefs).getStringSet(packName, ArraySet()).forEachIndexed { _, js ->
                val info = safeOfNull { Json.decodeFromString<AppIntentInfo>(js) }
                    ?: return@forEachIndexed
                allIntent.add(info)
            }
        }
        rebuildIndex()
        YLog.debug("init app intent configs success -> ${allEnabledApps.size}")
    }

    /**
     * `action` → 被隐藏的 `包名/Activity` 集合。
     *
     * `queryIntentActivities` 是全系统分享/打开链路的必经点，每次调用都跑 7 种类型的全量 filter
     * 再加双重遍历，代价随配置条数线性增长；改成按 action 预建索引后查询退化为一次哈希查找。
     * 只收录模块支持的四个 action，自定义 action 不参与隐藏（与按类型 filter 的口径一致）。
     */
    private val hiddenByAction = HashMap<String, MutableSet<String>>()

    private fun rebuildIndex() {
        hiddenByAction.clear()
        allIntent.forEach { info ->
            if (info.action !in SUPPORTED_ACTIONS) return@forEach
            hiddenByAction.getOrPut(info.action) { HashSet() }
                .add(info.packName + "/" + info.activity)
        }
    }

    private fun initDataChannel() {
        dataChannel.wait<Boolean>("custom_config_app_intent_list") {
            isEnable = it
            YLog.debug("update custom app intent configs status -> $it")
        }
        dataChannel.wait<String>("custom_config_app_intent_list_update_app_config") { its ->
            val old = allIntent.filter { it.packName == its }
            val new = preferences(IntentPrefs).getStringSet(its, ArraySet())

            allIntent.removeIf { it.packName == its }
            new.forEachIndexed { _, js ->
                val info = safeOfNull { Json.decodeFromString<AppIntentInfo>(js) }
                    ?: return@forEachIndexed
                allIntent.add(info)
            }
            rebuildIndex()
            YLog.debug("update $its configs -> ${old.size} | ${new.size}")
        }
        dataChannel.wait<Pair<String, Boolean>>("custom_config_app_intent_list_update_apps") {
            if (it.second) allEnabledApps.add(it.first) else allEnabledApps.remove(it.first)
            YLog.debug("update app intent enabled list -> ${it.first} | ${it.second}")
        }
    }

    fun YukiHookCreator.ClassicMemberHooker.hookAfter() {
        after {
            if (!isEnable) return@after
            val intent = firstArg().get<Intent>() ?: return@after
            val action = intent.action ?: return@after
//            val data = if (action == Intent.ACTION_VIEW)

            val isOrigin = intent.getBooleanExtra("result_origin_data", false)
            if (isOrigin) return@after

            val res = result<ParceledListSlice<ResolveInfo>>() ?: return@after
            val list = res.list ?: return@after
            val hidden = hiddenByAction[action] ?: return@after
            list.removeIf { info ->
                val activityInfo = info.activityInfo
                (activityInfo.packageName + "/" + activityInfo.name) in hidden
            }
        }
    }

    inner class HookQueryIntentActivitieV12 : YukiBaseHooker() {
        override fun onHook() {
            //Source PackageManagerService
            "com.android.server.pm.PackageManagerService".toClass().resolve().apply {
                firstMethodOrNull {
                    name = "queryIntentActivities"
                    parameters(Intent::class, String::class, Int::class, Int::class)
                }?.hook {
                    hookAfter()
                }
            }
        }
    }

    inner class HookQueryIntentActivitie : YukiBaseHooker() {
        override fun onHook() {
            //Source IPackageManagerBase
            "com.android.server.pm.IPackageManagerBase".toClass().resolve().apply {
                firstMethodOrNull {
                    name = "queryIntentActivities"
                    parameters(Intent::class, String::class, Long::class, Int::class)
                }?.hook {
                    hookAfter()
                }
            }
        }
    }
}