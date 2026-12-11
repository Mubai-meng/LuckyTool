package com.luckyzyx.luckytool.hook.scopes.settings

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.yukihookapi.extension.kavaref.hook
import com.highcapable.yukihookapi.extension.kavaref.toClass
import com.highcapable.yukihookapi.hook.entity.YukiBaseHooker
import com.luckyzyx.luckytool.hook.utils.appcompat.dialog.COUIAlertDialogBuilder
import com.luckyzyx.luckytool.utils.ModulePrefs
import com.luckyzyx.luckytool.utils.dp
import java.io.File

@SuppressLint("DiscouragedApi")
object CustomProcessorPageIntroductionParameters : YukiBaseHooker() {

    private const val ID_IV_TOP = "iv_top"
    private const val ID_DESC_1 = "tv_processor_description_1"
    private const val ID_DESC_2 = "tv_processor_description_2"
    private const val ID_DESC_3 = "tv_processor_description_3"

    /** 解析过的资源 id：getIdentifier 是 native 资源表查表，不能在每次 bind 时重做 */
    private val idCache = HashMap<String, Int>()

    private fun resolveId(context: Context, name: String): Int =
        idCache.getOrPut(name) {
            context.resources.getIdentifier(name, "id", context.packageName)
        }

    /**
     * 位图按「路径 + 修改时间」缓存。
     *
     * onBindViewHolder 每次绑定都会走到这里，而自定义图通常是一张相机原图；
     * 无缓存时每次滚动/刷新都要读盘并按原尺寸解码，是列表路径上最重的一步。
     */
    private var cachedPath: String = ""
    private var cachedModifiedAt: Long = 0L
    private var cachedBitmap: android.graphics.Bitmap? = null

    private fun loadBitmap(path: String): android.graphics.Bitmap? {
        if (path.isEmpty()) return null
        val modifiedAt = runCatching { File(path).lastModified() }.getOrDefault(0L)
        if (path == cachedPath && modifiedAt == cachedModifiedAt) {
            cachedBitmap?.takeIf { !it.isRecycled }?.let { return it }
        }
        val bitmap = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return null
        cachedBitmap?.takeIf { it !== bitmap }?.let { if (!it.isRecycled) it.recycle() }
        cachedPath = path
        cachedModifiedAt = modifiedAt
        cachedBitmap = bitmap
        return bitmap
    }

    override fun onHook() {
        val replaceImage =
            preferences(ModulePrefs).getBoolean("custom_processor_image_path_switch", false)
        val imagePath = preferences(ModulePrefs).getString("customize_processor_image_path", "")
        val replaceText = preferences(ModulePrefs).getBoolean("custom_processor_introduction_text", false)

        //Source ProcessorDetailPreference
        "com.oplus.settings.feature.deviceinfo.processordetail.ProcessorDetailPreference".toClass()
            .resolve().apply {
                //findViewById 的成员只解析一次，回调里只做实例绑定
                val findViewById = firstMethodOrNull {
                    name = "findViewById"
                    parameters(Int::class)
                }
                val getContext = firstMethodOrNull { name = "getContext"; superclass() }

                firstMethodOrNull { name = "onBindViewHolder" }?.hook {
                    after {
                        val viewHolder = firstArg().get() ?: return@after
                        val context = getContext?.copy()?.of(instance)?.invoke<Context>()
                            ?: return@after

                        if (replaceImage) {
                            val ivTopId = resolveId(context, ID_IV_TOP)
                            if (ivTopId != 0) {
                                findViewById?.copy()?.of(viewHolder)?.invoke<ImageView>(ivTopId)
                                    ?.apply {
                                        val bitmap = loadBitmap(imagePath) ?: return@apply
                                        val drawable = RoundedBitmapDrawableFactory.create(
                                            resources, bitmap
                                        )
                                        drawable.cornerRadius = 12F.dp
                                        setImageDrawable(drawable)
                                    }
                            }
                        }

                        if (replaceText) {
                            for (key in arrayOf(ID_DESC_1, ID_DESC_2, ID_DESC_3)) {
                                val id = resolveId(context, key)
                                if (id == 0) continue
                                findViewById?.copy()?.of(viewHolder)?.invoke<TextView>(id)
                                    ?.setClickInfo(key)
                            }
                        }
                    }
                }
            }
    }

    @SuppressLint("ApplySharedPref")
    private fun TextView.setClickInfo(key: String) {
        val sp = context.getSharedPreferences(
            context.packageName + "_lt_preferences", Context.MODE_PRIVATE
        )
        sp.getString(key, "").takeIf { e -> !e.isNullOrBlank() }?.let { text = it }
        setOnClickListener {
            var editText: EditText? = null
            var dialog: Any? = null
            COUIAlertDialogBuilder(context, "COUIAlertDialog.SingleInput", hostClassLoader).apply {
                setTitle(text)
                setNegativeButton(android.R.string.cancel, null)
                setPositiveButton(android.R.string.ok) { _, _ ->
                    val newText = editText?.text as CharSequence
                    if (newText.isNotBlank()) {
                        text = newText
                        val edit = sp.edit()
                        edit.putString(key, newText.toString())
                        if (edit.commit()) dialog?.dismiss()
                    }
                }
                dialog = builder?.show()
                editText = dialog?.getEditText("edit_text_1")
                editText?.isSingleLine = false
                editText?.maxLines = 5
                editText?.setText(text)
            }
        }
        setOnLongClickListener {
            sp.edit(commit = true) { remove(key) }
            true
        }
    }
}
