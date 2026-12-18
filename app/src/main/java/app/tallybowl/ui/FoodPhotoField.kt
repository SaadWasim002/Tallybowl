package app.tallybowl.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.tallybowl.TallybowlApp
import app.tallybowl.data.Crop
import app.tallybowl.data.FoodPhotos
import java.util.UUID
import kotlinx.coroutines.*

@Composable
internal fun FoodThumbnail(key: String?, size: Dp = 48.dp) {
    val photos = (LocalContext.current.applicationContext as TallybowlApp).foodPhotos
    val image by produceState<Bitmap?>(null, key) {
        value = null
        if (key != null) value = withContext(Dispatchers.IO) { photos.thumbnail(key) }
    }
    Box(Modifier.size(size).clip(CircleShape).background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
        val bitmap = image
        if (bitmap == null) Symbol(Glyph.BOWL, 24, colors.primary)
        else Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize())
    }
}

@Composable
internal fun FoodPhotoField(photo: String?, change: (String?) -> Unit) {
    val photos = (LocalContext.current.applicationContext as TallybowlApp).foodPhotos
    var options by rememberSaveable { mutableStateOf(false) }
    var cameraKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> pending = uri }
    val camera = rememberLauncherForActivityResult(TakePicture()) { ok ->
        cameraKey?.let {
            if (ok) pending = photos.captureUri(it)
            else {
                photos.clearCapture(it)
                cameraKey = null
            }
        }
    }
    LaunchedEffect(pending) {
        val uri = pending ?: return@LaunchedEffect
        try {
            source = withContext(Dispatchers.IO) { photos.importPhoto(uri) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "Couldn’t open this photo. Check space or choose another image."
        }
        cameraKey?.let(photos::clearCapture)
        cameraKey = null
        pending = null
    }
    Row(Modifier.fillMaxWidth().clickable(enabled = pending == null) { error = null; options = true },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FoodThumbnail(photo, 78.dp)
        Column {
            Text(if (photo == null) "Add photo" else "Edit photo", color = colors.primary)
            Detail("Optional · Stored on this device")
        }
    }
    if (error != null) Detail(error!!, color = colors.error)
    if (pending != null) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (options) AlertDialog(onDismissRequest = { options = false },
        title = { Heading(if (photo == null) "Add photo" else "Edit photo", 23) },
        text = {
            Column {
                if (photo != null) {
                    TextButton({ options = false; source = photo }) { Text("Adjust photo") }
                    TextButton({ options = false; change(null) }) { Text("Remove photo", color = colors.error) }
                    Eyebrow("Replace photo")
                }
                TextButton({
                    options = false
                    try { gallery.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
                    catch (_: Exception) { error = "Gallery unavailable. Try taking a photo." }
                }) { Text("Choose from gallery") }
                TextButton({
                    options = false
                    val key = UUID.randomUUID().toString()
                    cameraKey = key
                    try { camera.launch(photos.captureUri(key)) }
                    catch (_: Exception) {
                        photos.clearCapture(key)
                        cameraKey = null
                        error = "Camera unavailable. Choose a photo from your gallery."
                    }
                }) { Text("Take photo") }
            }
        }, confirmButton = { TextButton({ options = false }) { Text("Cancel") } })
    source?.let { sourceId ->
        key(sourceId) {
            CropEditor(photos, sourceId) { result ->
                if (sourceId != photo) photos.remove(sourceId)
                source = null
                if (result != null) change(result)
            }
        }
    }
}

@Composable
private fun CropEditor(photos: FoodPhotos, key: String, finish: (String?) -> Unit) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var crop by rememberSaveable { mutableStateOf<Crop?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Dialog({ if (!saving) finish(null) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Start loading once the dialog is observing the photo and crop state.
        LaunchedEffect(key) {
            try {
                val (image, initial) = withContext(Dispatchers.IO) { photos.source(key) to photos.crop(key) }
                if (crop == null) crop = initial
                bitmap = image
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "This photo is unavailable. Cancel and select another image."
            }
        }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Heading("Adjust photo", 25, Modifier.weight(1f))
                    TextButton({ finish(null) }, enabled = !saving) { Text("Cancel") }
                }
                error?.let { Detail(it, color = colors.error) }
                val b = bitmap
                if (b == null) {
                    if (error == null) CircularProgressIndicator()
                    return@Column
                }
                val focus = requireNotNull(crop)
                fun move(x: Float = 0f, y: Float = 0f, factor: Float = 1f) {
                    if (!saving) crop = crop!!.move(b, x, y, factor)
                }
                Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(1f).clipToBounds()
                    .pointerInput(b) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            move(pan.x / size.width, pan.y / size.height, zoom)
                        }
                    }) {
                    focus.draw(drawContext.canvas.nativeCanvas, b, size.width)
                    val bounds = Rect(0f, 0f, size.width, size.height)
                    drawPath(Path().apply {
                        fillType = PathFillType.EvenOdd
                        addRect(bounds)
                        addOval(bounds)
                    }, Color.Black.copy(alpha = .64f))
                    drawCircle(Color.White, radius = size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                }
                Detail("Drag to reposition. Pinch to zoom.")
                FlowRow(horizontalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                    RoundAction("Zoom out", Glyph.MINUS) { move(factor = .8f) }
                    TextButton({ crop = focus.rotate() }, enabled = !saving) { Text("Rotate 90°") }
                    TextButton({ crop = Crop() }, enabled = !saving) { Text("Reset") }
                    RoundAction("Zoom in", Glyph.PLUS) { move(factor = 1.25f) }
                }
                FlowRow(horizontalArrangement = Arrangement.Center) {
                    TextButton({ move(x = -.05f) }) { Text("Left") }
                    TextButton({ move(y = -.05f) }) { Text("Up") }
                    TextButton({ move(y = .05f) }) { Text("Down") }
                    TextButton({ move(x = .05f) }) { Text("Right") }
                }
                Primary("Use photo", Modifier.fillMaxWidth(), enabled = !saving) {
                    saving = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) { photos.render(key, b, focus) }
                            finish(result)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            saving = false
                            error = "Couldn’t save this crop. Check storage and try again."
                        }
                    }
                }
            }
        }
    }
}
