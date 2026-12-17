package app.tallybowl

import android.content.Context
import android.net.Uri
import org.robolectric.Shadows.shadowOf
import android.graphics.*
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import app.tallybowl.data.*
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// FileProvider checks Android slash-separated paths. Robolectric uses host paths on Windows.
// Bind the content URI to the same private capture file for simulated camera I/O.
fun testFoodPhotos(context: Context) = FoodPhotos(context) { app, file ->
    require(file.parentFile == File(app.cacheDir, "food-camera"))
    val uri = Uri.parse("content://app.tallybowl.camera/captures/${file.name}")
    shadowOf(app.contentResolver).apply {
        registerInputStreamSupplier(uri) { file.inputStream() }
        registerOutputStreamSupplier(uri) { file.outputStream() }
    }
    uri
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoTest {
    @Test fun captureImportCropRecropAndErase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photos = testFoodPhotos(context)
        val cameraKey = UUID.randomUUID().toString()
        val uri = photos.captureUri(cameraKey)
        assertEquals("content", uri.scheme)
        val file = File(context.cacheDir, "food-camera/$cameraKey.jpg")
        val wide = Bitmap.createBitmap(4096, 1024, Bitmap.Config.ARGB_8888)
        wide.eraseColor(Color.BLUE)
        Canvas(wide).drawRect(0f, 0f, 2048f, 1024f, Paint().apply { color = Color.RED })
        file.outputStream().use { wide.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, "6")
            setAttribute(ExifInterface.TAG_ARTIST, "Private")
            saveAttributes()
        }
        val source = photos.importPhoto(uri)
        photos.clearCapture(cameraKey)
        assertFalse(file.exists())
        val input = photos.source(source)
        assertEquals(512, input.width)
        assertEquals(2048, input.height)
        val focus = Crop().move(input, 0f, 50f, 2f)
        val output = photos.render(source, input, focus)
        assertTrue(photos.complete(output))
        assertEquals(focus, photos.crop(output))
        val stored = File(context.filesDir, "food-photos/$output.source")
        assertNull(stored.inputStream().use { ExifInterface(it).getAttribute(ExifInterface.TAG_ARTIST) })
        val preview = requireNotNull(photos.thumbnail(output))
        assertEquals(preview.width, preview.height)
        assertTrue(Color.red(preview.getPixel(30, 30)) > 245)
        val rotated = focus.rotate().move(input, 20f, 0f, .001f)
        val second = photos.render(output, photos.source(output), rotated)
        assertTrue(Color.blue(photos.thumbnail(second)!!.getPixel(30, 30)) > 245)
        assertTrue(photos.complete(output))
        val invalid = UUID.randomUUID().toString()
        val bad = photos.captureUri(invalid)
        File(context.cacheDir, "food-camera/$invalid.jpg").writeText("bad image")
        assertTrue(runCatching { photos.importPhoto(bad) }.isFailure)
        assertTrue(photos.complete(output))
        photos.erase()
        assertFalse(stored.exists())
        assertFalse(photos.complete(second))
        assertEquals(0, File(context.cacheDir, "food-camera").listFiles()!!.size)
    }
}
