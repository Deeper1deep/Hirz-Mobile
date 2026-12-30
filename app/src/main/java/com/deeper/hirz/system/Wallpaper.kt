package com.deeper.hirz.system

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The photo behind the lock screen: a copy of the one the owner picked, shrunk to what a
 * screen can show, in Hirz's private storage. Nothing else of the gallery is ever read.
 */
object Wallpaper {

    const val MAX_SIDE = 1920

    /** Older phones cannot blur on the glass, so they draw a copy this many times smaller. */
    private const val SOFT_FACTOR = 8

    private val changes = MutableStateFlow(0)

    /** Moves on every change, and on a picture that could not be used. */
    val version: StateFlow<Int> = changes.asStateFlow()

    @Volatile
    var lastFailed = false
        private set

    fun file(context: Context) = File(File(context.filesDir, "wallpaper"), "lock.jpg")

    fun exists(context: Context) = file(context).isFile

    fun remove(context: Context) {
        file(context).delete()
        lastFailed = false
        changes.value++
    }

    /** Copies [source]. A picture that cannot be read leaves the old background as it was. */
    fun save(context: Context, source: Uri): Boolean {
        val saved = runCatching { copy(context, source) }
            .onFailure { CrashGuard.handled(context, "wallpaper", it) }
            .getOrDefault(false)
        lastFailed = !saved
        changes.value++
        return saved
    }

    fun load(context: Context, soft: Boolean): Bitmap? {
        if (!exists(context)) return null
        val options = BitmapFactory.Options().apply { inSampleSize = if (soft) SOFT_FACTOR else 1 }
        return runCatching { BitmapFactory.decodeFile(file(context).path, options) }.getOrNull()
    }

    @SuppressLint("ExifInterface") // the platform one is enough to read which way up a photo is
    private fun copy(context: Context, source: Uri): Boolean {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) return false
        var sample = 1
        while (longest / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false

        val turn = runCatching {
            resolver.openInputStream(source)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrNull() ?: 0f
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height))
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postRotate(turn)
        }
        val shaped = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        val target = file(context)
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        val written = part.outputStream().use { shaped.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return written && part.renameTo(target)
    }
}
