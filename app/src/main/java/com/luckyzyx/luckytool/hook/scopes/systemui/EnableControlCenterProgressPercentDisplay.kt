package com.luckyzyx.luckytool.hook.scopes.systemui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.view.View
import androidx.core.graphics.toColorInt
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.highcapable.yukihookapi.hook.log.YLog
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.dp

/**
 * 控制中心进度百分比显示：在 OplusQsVerticalSeekBar.onDraw 之后，
 * 按当前进度与最大值计算百分比并绘制在滑块上部，颜色取设置项并在 dataChannel 更新时刷新。
 */
object EnableControlCenterProgressPercentDisplay : YukiBaseHooker() {

    /** 颜色串解析结果：toColorInt 是字符串解析，不能放进每帧执行的 onDraw */
    @Volatile
    private var colorInt = 0xFFFFFFFF.toInt()

    /** 读取百分比文字颜色并 hook 垂直滑块绘制方法，在宿主绘制完成后叠加百分比文字 */
    override fun onHook() {
        //百分比文字颜色（#AARRGGBB），dataChannel 回调实时更新
        var color = preferences(ModulePrefs).getString(
            "custom_control_center_progress_percent_color", "#FFFFFFFF"
        )
        //颜色配置非法时记日志并保留默认颜色，避免初始化时抛异常
        colorInt = runCatching { color.toColorInt() }
            .onFailure { YLog.error("EnableControlCenterProgressPercentDisplay invalid color: $color", it) }
            .getOrDefault(0xFFFFFFFF.toInt())
        dataChannel.wait<String>("custom_control_center_progress_percent_color") {
            color = it
            colorInt = runCatching { it.toColorInt() }
                .onFailure { YLog.error("EnableControlCenterProgressPercentDisplay invalid color: $it", it) }
                .getOrDefault(colorInt)
        }

        //Source OplusQsVerticalSeekBar
        "com.oplus.systemui.qs.base.seek.OplusQsVerticalSeekBar".toClass().resolve().apply {
            //onDraw 每次重绘都会走，成员解析与画笔都提到这里只做一次
            val getProgress = firstMethodOrNull { name = "getProgress"; superclass() }
            val getMax = firstMethodOrNull { name = "getMax"; superclass() }
            val getWidth = firstMethodOrNull { name = "getWidth"; superclass() }
            val getHeight = firstMethodOrNull { name = "getHeight"; superclass() }
            if (getProgress == null || getMax == null || getWidth == null || getHeight == null) {
                YLog.error(
                    "EnableControlCenterProgressPercentDisplay getProgress/getMax/getWidth/getHeight not found"
                )
                return@apply
            }

            val textPaint by lazy {
                TextPaint().apply {
                    isAntiAlias = true
                    setColor(colorInt)
                    textSize = 12F.dp
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                }
            }

            firstMethodOrNull {
                name = "onDraw"
                parameters(Canvas::class)
            }?.hook {
                after {
                    val view = instance<View>()
                    val canvas = firstArg().get<Canvas>() ?: return@after
                    val progress = getProgress.copy().of(instance).invoke<Int>() ?: return@after
                    val max = getMax.copy().of(instance).invoke<Int>() ?: return@after
                    if (max <= 0) return@after
                    val width = getWidth.copy().of(instance).invoke<Int>() ?: return@after
                    val height = getHeight.copy().of(instance).invoke<Int>() ?: return@after
                    if (width <= 0 || height <= 0) return@after
                    val percentage = (progress * 100) / max
                    val paint = textPaint
                    if (paint.color != colorInt) paint.setColor(colorInt)
                    val x = width / 2.0F
                    val y = (height * 0.25F) - (view.resources.displayMetrics.density * 10)
                    //文字基线不能高于字号，否则会被绘制到视图上方看不见
                    val safeY = if (y < paint.textSize) paint.textSize else y
                    canvas.drawText("$percentage%", x, safeY, paint)
                }
            }
        }
    }
}
