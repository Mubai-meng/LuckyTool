package com.luckyzyx.luckytool.hook.scopes.systemui

import android.content.Context
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.core.view.isVisible
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.classOf
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.utils.PackageUtils
import java.util.concurrent.ConcurrentHashMap

object ForceShowToastIcon : YukiBaseHooker() {

    /** 包名 → 应用图标：每条 Toast 都查一次 PackageManager 是 IPC + 资源加载 */
    private val iconCache = ConcurrentHashMap<String, Drawable>()

    override fun onHook() {
        //Source OplusSystemUIToast
        "com.oplus.systemui.toast.OplusSystemUIToast".toClass().resolve().apply {
            //构造器 17.0.1 及以下是 7 参，17.0.2 起末尾追加 OplusToastBlurHelper 变成 8 参
            val constructor = firstConstructor { parameterCount { it in 7..8 } }
            //包名是构造器里唯一的 String 参数，按类型取下标，参数再变也不会错位
            val packNameIndex = constructor.self.parameterTypes.indexOf(classOf<String>())
            constructor.hook {
                after {
                    val context = firstFieldOrNull { type = Context::class }?.of(instance)
                        ?.get<Context>() ?: return@after
                    val packName = arg(packNameIndex).get<String>() ?: ""
                    if (packName.isEmpty()) return@after
                    val mIconView = firstFieldOrNull { type = ImageView::class }?.of(instance)
                        ?.get<ImageView>() ?: return@after
                    val icon = iconCache[packName] ?: run {
                        val loaded = runCatching {
                            PackageUtils(context.packageManager).getApplicationIcon(packName)
                        }.getOrNull() ?: return@after
                        iconCache[packName] = loaded
                        loaded
                    }
                    mIconView.setImageDrawable(icon)
                    mIconView.isVisible = true
                }
            }
        }
    }
}
