package app.tallybowl.data

import android.content.Context
import android.graphics.*
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.content.FileProvider
import java.io.File
import java.io.Serializable
import java.util.UUID
import kotlin.math.min

// Focus is normalized in the rotated source. Preview and output share the same matrix.
data class Crop(val x: Float = .5f, val y: Float = .5f, val zoom: Float = 1f, val turns: Int = 0) : Serializable {
    private fun width(b: Bitmap) = if (turns % 2 == 0) b.width else b.height
    private fun height(b: Bitmap) = if (turns % 2 == 0) b.height else b.width
    private fun span(b: Bitmap) = min(b.width, b.height) / zoom

    fun move(b: Bitmap, dx: Float, dy: Float, factor: Float = 1f): Crop {
        val next = copy(zoom = (zoom * factor).coerceIn(1f, 8f))
        val w = next.span(b) / width(b)
        val h = next.span(b) / height(b)
        return next.copy(x = (x - dx * w).coerceIn(w / 2, 1 - w / 2),
            y = (y - dy * h).coerceIn(h / 2, 1 - h / 2))
    }

    fun rotate() = copy(x = 1 - y, y = x, turns = (turns + 1) % 4)

    fun draw(canvas: Canvas, bitmap: Bitmap, size: Float) {
        val scale = size / span(bitmap)
        val matrix = Matrix().apply {
            setTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
            postRotate(90f * turns)
            postTranslate((.5f - x) * width(bitmap), (.5f - y) * height(bitmap))
            postScale(scale, scale)
            postTranslate(size / 2, size / 2)
        }
        canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}

class FoodPhotos(
    private val context: Context,
    private val cameraUri: (Context, File) -> Uri = { app, file ->
        FileProvider.getUriForFile(app, app.packageName + ".camera", file)
    }
) {
    private val captures = File(context.cacheDir, "food-camera")
    private val photos = File(context.filesDir, "food-photos")
    private fun file(key: String, suffix: String): File {
        require(UUID.fromString(key).toString() == key)
        return File(photos, "$key.$suffix")
    }

    fun captureUri(key: String): Uri {
        captures.mkdirs()
        val target = File(captures, UUID.fromString(key).toString() + ".jpg")
        return cameraUri(context, target)
    }

    fun clearCapture(key: String) {
        File(captures, UUID.fromString(key).toString() + ".jpg").delete()
    }

    fun importPhoto(uri: Uri): String {
        require(uri.scheme == "content")
        fun stream() = requireNotNull(context.contentResolver.openInputStream(uri))
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        stream().use { BitmapFactory.decodeStream(it, null, opts) }
        require(opts.outWidth > 0 && opts.outHeight > 0)
        opts.inJustDecodeBounds = false
        while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 2048) {
            opts.inSampleSize *= 2
        }
        val orientation = stream().use { input ->
            try { ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
            catch (_: java.io.IOException) { 1 }
        }
        val bitmap = requireNotNull(stream().use { BitmapFactory.decodeStream(it, null, opts) })
        val matrix = Matrix().apply {
            when (orientation) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(90f); postScale(1f, -1f) }
                8 -> setRotate(270f)
            }
        }
        val corrected = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        val key = UUID.randomUUID().toString()
        photos.mkdirs()
        write(corrected, file(key, "source"))
        return key
    }

    private fun write(bitmap: Bitmap, file: File) {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 93, it)) }
    }

    fun source(key: String) = file(key, "source").inputStream().use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }

    fun thumbnail(key: String): Bitmap? = try {
        file(key, "jpg").inputStream().use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
        }
    } catch (_: java.io.IOException) {
        null
    }

    fun crop(key: String): Crop {
        val saved = file(key, "crop")
        if (!saved.exists()) return Crop()
        val p = saved.readText().split(',')
        return Crop(p[0].toFloat(), p[1].toFloat(), p[2].toFloat(), p[3].toInt())
    }

    // Write a new set before changing any reference in Room, including when recropping.
    fun render(sourceKey: String, bitmap: Bitmap, crop: Crop): String {
        val key = UUID.randomUUID().toString()
        val size = minOf(768, bitmap.width, bitmap.height)
        val output = createBitmap(size, size)
        crop.draw(Canvas(output), bitmap, size.toFloat())
        file(sourceKey, "source").copyTo(file(key, "source"))
        file(key, "crop").writeText(listOf(crop.x, crop.y, crop.zoom, crop.turns).joinToString(","))
        write(output, file(key, "jpg"))
        return key
    }

    fun complete(key: String) = listOf("source", "jpg", "crop").all { file(key, it).length() > 0 }
    fun remove(key: String) {
        listOf("source", "jpg", "crop").forEach { file(key, it).delete() }
    }

    fun cleanup(inUse: Set<String>) {
        // Leave recently interrupted drafts available for activity state restoration.
        val cutoff = System.currentTimeMillis() - 86_400_000L
        listOf(photos, captures).forEach { dir ->
            dir.listFiles()?.filter { it.nameWithoutExtension !in inUse && it.lastModified() < cutoff }
                ?.forEach { it.delete() }
        }
    }

    fun erase() {
        val files = listOf(photos, captures).flatMap { it.listFiles().orEmpty().toList() }
        val failed = files.filter { !it.delete() && it.exists() }
        check(failed.isEmpty()) { "Could not clear all food photos" }
    }
}
