package com.luckyzyx.luckytool.hook.utils.sysui

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import java.io.File

/**
 * 自定义图标文件的解码缓存。
 *
 * 指纹图标的恢复链（`restoreIconDrawable` 等）在动画期间会被反复调用，每次都 `decodeFile`
 * 同一张磁盘图，是主线程上的读盘 + 解码开销。这里按「路径 + 修改时间 + 文件大小」做键，
 * 文件被替换后自然失效，不需要额外监听。
 */
object CustomIconCache {

    private const val MAX_ENTRIES = 8

    private class Key(val path: String, val lastModified: Long, val length: Long) {
        override fun equals(other: Any?): Boolean {
            if (other !is Key) return false
            return path == other.path && lastModified == other.lastModified && length == other.length
        }

        override fun hashCode(): Int {
            var result = path.hashCode()
            result = 31 * result + lastModified.hashCode()
            result = 31 * result + length.hashCode()
            return result
        }
    }

    private val cache = LruCache<Key, Drawable>(MAX_ENTRIES)

    fun load(path: String?, resources: Resources): Drawable? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile) return null
        val key = Key(path, file.lastModified(), file.length())
        cache.get(key)?.let { return it }
        val bitmap = runCatching { BitmapFactory.decodeFile(path) }.getOrNull() ?: return null
        val drawable = BitmapDrawable(resources, bitmap)
        cache.put(key, drawable)
        return drawable
    }
}
