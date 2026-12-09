package com.luckyzyx.luckytool.hook.scopes.systemui

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.core.api.priority.YukiHookPriority
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.hook.utils.IChargerUtils
import com.luckyzyx.luckytool.hook.utils.sysui.BatteryControllerUtils
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.createTextDrawable
import com.luckyzyx.luckytool.utils.getIntProperty
import java.io.StringReader
import java.lang.ref.WeakReference
import java.util.Properties
import java.util.WeakHashMap

/**
 * ColorOS 17 锁屏充电组件的设备适配实现.
 *
 * 与 [LockScreenChargingComponent] 完全独立: 不继承、不复用其内部状态, 只依赖宿主类与字段.
 * 原有 hook 以 DEFAULT 优先级照常加载, 本实现以 HIGHEST 优先级先写入结果,
 * 宿主结构变化导致本实现找不到目标时, 原有 hook 仍按自己的路径生效.
 */
object LockScreenChargingC17Adapter : YukiBaseHooker() {

    private const val CHARGE_LEVEL_AND_LOGO_VIEW = "com.oplus.charge.view.ChargeLevelAndLogoView"
    private const val FRAME_CHARGE_LEVEL_AND_LOGO_VIEW =
        "com.oplus.charge.view.FrameChargeLevelAndLogoView"

    //最近一次有效瓦数: 宿主与广播在没数据时会给出 0 / -1, 只有有效值才允许覆盖
    private var lastCpaWattage = 0
    private var lastWattage: Int? = null

    //当前动画的瓦数视图, 广播更新时直接推送到它上面
    private var currentWattageView = WeakReference<TextView?>(null)

    //同一技术视图只挂一次布局监听
    private val techWidthSyncTargets = WeakHashMap<View, WeakReference<TextView>>()

    //技术视图上已绘制的 (drawable, 名称): 宿主每帧重设官方图标后对不上才重画
    private val drawnTech = WeakHashMap<ImageView, Pair<Drawable, String>>()

    override fun onHook() {
        val chargeLevelAndLogoView = CHARGE_LEVEL_AND_LOGO_VIEW.toClass()
        val hasUpdateAllIconAndBg = chargeLevelAndLogoView.resolve().optional()
            .firstMethodOrNull { name = "updateAllIconAndBg" } != null

        var showWattage = preferences(ModulePrefs).getBoolean(
            "force_lock_screen_charging_show_wattage", false
        )
        dataChannel.wait<Boolean>("force_lock_screen_charging_show_wattage") { showWattage = it }

        var drawTechnology = preferences(ModulePrefs).getBoolean(
            "replace_charging_technology_drawing_style", false
        )
        dataChannel.wait<Boolean>("replace_charging_technology_drawing_style") {
            drawTechnology = it
        }

        //宿主没有 updateAllIconAndBg 时无处挂载, 交给原有 hook 处理
        if (!hasUpdateAllIconAndBg) {
            YLog.debug("LockScreenChargingC17Adapter: updateAllIconAndBg 不存在, 跳过适配")
            return
        }

        registerAppLifecycle {
            registerReceiver("android.intent.action.ADDITIONAL_BATTERY_CHANGED") { _: Context, intent: Intent ->
                onWattageBroadcast(intent)
            }
        }

        chargeLevelAndLogoView.resolve().apply {
            firstMethod { name = "updateAllIconAndBg" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    val chargeTechLogo = firstField { name = "chargeTechLogo" }.of(instance)
                        .get<ImageView>() ?: return@after

                    if (drawTechnology) {
                        chargeTechLogo.setTechnologyText(
                            instance<ViewGroup>().context, technologyTextOf(instance)
                        )
                        firstField { name = "chargeWattage" }.of(instance).get<TextView>()
                            ?.matchTechWidth(chargeTechLogo)
                    }

                    if (showWattage) {
                        firstField { name = "chargeWattage" }.of(instance).get<TextView>()
                            ?.apply {
                                isVisible = true
                                gravity = Gravity.CENTER
                            }
                    }
                }
            }

            firstMethod { name = "updateChargeAnim" }.hook(priority = YukiHookPriority.HIGHEST) {
                after {
                    val oplusChargeInfo = args.firstOrNull {
                        it?.javaClass?.simpleName == "OplusChargeInfo"
                    } ?: return@after

                    if (!showWattage) return@after

                    val chargeWattageView = firstField { name = "chargeWattage" }.of(instance)
                        .get<TextView>()?.apply {
                            isVisible = true
                            gravity = Gravity.CENTER
                        }

                    val cpaWattage = oplusChargeInfo.asResolver().firstMethod {
                        name = "getChargeWattageOrigin"
                    }.invoke<Int>() ?: 0
                    val wattage = oplusChargeInfo.asResolver().firstMethod {
                        name = "getChargeWattage"
                    }.invoke<String>()?.toIntOrNull()

                    currentWattageView = WeakReference(chargeWattageView)
                    chargeWattageView?.text = resolveWattageText(cpaWattage, wattage)
                }
            }
        }

        //FrameChargeLevelAndLogoView 在 C17 上只有 updateTextLogo
        FRAME_CHARGE_LEVEL_AND_LOGO_VIEW.toClass().resolve().apply {
            firstMethodOrNull { name = "updateTextLogo" }?.hook(priority = YukiHookPriority.HIGHEST) {
                before {
                    val textLogo = preferences(ModulePrefs).getString(
                        "set_lock_screen_charging_text_logo_style", "0"
                    )
                    when (textLogo) {
                        "1" -> firstField { name = "currentLocale" }.of(instance).set("zh-CN")
                        "2" -> firstField { name = "currentLocale" }.of(instance).set("")
                    }
                }
            }
        }
    }

    /** 技术名称比官方图标窄时按瓦数文案兜底, 避免文字顶到白色背景边缘. */
    private fun TextView.matchTechWidth(techView: View?) {
        if (techView == null || techView === this) return
        gravity = Gravity.CENTER
        syncToTechWidth(techView)
        if (techWidthSyncTargets[techView]?.get() === this) return
        techWidthSyncTargets[techView] = WeakReference(this)
        techView.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            techWidthSyncTargets[view]?.get()?.syncToTechWidth(view)
        }
    }

    private fun TextView.syncToTechWidth(techView: View) {
        val techWidth = techView.width
        if (techWidth <= 0) return
        val textWidth = paint.measureText(text?.toString() ?: "").toInt() +
                paddingLeft + paddingRight
        val target = maxOf(techWidth, textWidth)
        if (width != target) width = target
    }

    /** 按官方技术图标的尺寸换成名称, 尺寸与官方一致, 瓦数胶囊的位置才不会跟着跳. */
    private fun ImageView.setTechnologyText(context: Context, text: String) {
        val drawn = drawnTech[this]
        if (drawn != null && drawn.first === drawable && drawn.second == text) return
        val official = drawable
        val textDrawable = createTextDrawable(
            context, text,
            official?.intrinsicWidth ?: 0,
            official?.intrinsicHeight ?: 0
        )
        setImageDrawable(textDrawable)
        drawnTech[this] = textDrawable to text
    }

    /** 模块识别到的充电技术名称: 无线充电状态与充电协议都参与决定名称. */
    private fun technologyTextOf(view: Any): String {
        val resolver = view.asResolver()
        val isWirelessCharge = resolver.firstFieldOrNull { name = "isWirelessCharge" }
            ?.get<Boolean>() ?: false
        val chargerTechnology = resolver.firstFieldOrNull { name = "chargerTechnology" }
            ?.get<Int>() ?: -1
        val chargeInfo = getChargeInfo()
        return BatteryControllerUtils(hostClassLoader!!).getTechnologyName(
            chargerTechnology,
            chargeInfo.getIntProperty("usb_fast_chg_type", 0),
            chargeInfo.getIntProperty("battery_ppschg_ing", 0),
            isWirelessCharge
        )
    }

    /** 广播瓦数更新: 刷新最近有效瓦数并推送到当前动画视图. */
    private fun onWattageBroadcast(intent: Intent) {
        if (intent.hasExtra("chargeplugged") && intent.getIntExtra("chargeplugged", -1) == 0) {
            lastCpaWattage = 0
            lastWattage = null
        }
        val text = resolveWattageText(
            intent.getIntExtra("cpa_charge_wattage", -1),
            intent.getIntExtra("chargewattage", -1)
        )
        currentWattageView.get()?.takeIf { it.isAttachedToWindow }?.apply {
            if (text.isNotEmpty()) isVisible = true
            setText(text)
        }
    }

    /**
     * 瓦数文案: 优先取实时值, 没有时沿用最近一次有效值.
     * 只有拿到有效值才更新记录, 否则已知瓦数会被 0 / -1 冲成空.
     */
    private fun resolveWattageText(cpaWattage: Int, wattage: Int?): String {
        if (cpaWattage > 0) lastCpaWattage = cpaWattage
        if (wattage != null && wattage > 0) lastWattage = wattage
        lastWattage?.takeIf { it > 0 }?.let { return "${it}W" }
        return if (lastCpaWattage > 0) "${lastCpaWattage}W" else ""
    }

    private var oplusCharger: Any? = null

    private fun getChargeInfo(): Properties {
        return try {
            val queryChargeInfo = IChargerUtils(hostClassLoader!!).let {
                if (oplusCharger == null) oplusCharger = it.getInstance()
                it.queryChargeInfo(oplusCharger)
            }
            Properties().apply {
                if (queryChargeInfo.isNullOrBlank().not()) load(StringReader(queryChargeInfo))
            }
        } catch (e: Exception) {
            YLog.error("LockScreenChargingC17Adapter -> getChargeInfo", e)
            Properties()
        }
    }
}
