package com.luckyzyx.luckytool.hook.scopes.packageinstaller

import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import java.security.SecureRandom

object FixInstallButtonDisplayException : YukiBaseHooker() {

    /** SecureRandom 构造要读熵源做 seeding，每次 new 在热路径上是毫秒级开销 */
    private val random = SecureRandom()

    override fun onHook() {
        //Source ConfusedButton
        "com.android.packageinstaller.oplus.view.ConfusedButton".toClass().resolve().apply {
            //getText / getAccessibilityViewId 会被无障碍、布局、文本测量反复触发，
            //成员在这里解析一次，回调里只做实例绑定
            val setCts = firstMethodOrNull { name = "setCts" }
            val randomField = firstFieldOrNull { type = SecureRandom::class }
            if (setCts == null || randomField == null) return@apply
            fun reset(instance: Any) {
                setCts.of(instance).invoke(true)
                randomField.of(instance).set(random)
            }
            firstMethodOrNull { name = "getAccessibilityViewId" }?.hook {
                before { reset(instance) }
            }
            firstMethodOrNull { name = "getText" }?.hook {
                before { reset(instance) }
            }
        }
        //Source ConfusedTextView
        "com.android.packageinstaller.oplus.view.ConfusedTextView".toClass().resolve().apply {
            val setCts = firstMethodOrNull { name = "setCts" }
            val randomField = firstFieldOrNull { type = SecureRandom::class }
            if (setCts == null || randomField == null) return@apply
            fun reset(instance: Any) {
                setCts.of(instance).invoke(true)
                randomField.of(instance).set(random)
            }
            firstMethodOrNull { name = "getAccessibilityViewId" }?.hook {
                before { reset(instance) }
            }
            firstMethodOrNull { name = "getText" }?.hook {
                before { reset(instance) }
            }
        }
    }
}
