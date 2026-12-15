@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.blazeftl.searchbyimage

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val shared = intent.takeIf { it.action == Intent.ACTION_SEND }
            ?.let { IntentCompat.getParcelableExtra(it, Intent.EXTRA_STREAM, Uri::class.java) }
        setContent {
            val config = remember { Config(getSharedPreferences("s", 0)) }
            MaterialExpressiveTheme(colorScheme = scheme(config.accent, config.tint)) {
                Surface(Modifier.fillMaxSize()) { App(config, shared) }
            }
        }
    }
}

fun cacheUri(c: Context, name: String): Uri =
    FileProvider.getUriForFile(c, "${c.packageName}.files", File(c.cacheDir, name))

fun decode(source: ImageDecoder.Source): Bitmap = ImageDecoder.decodeBitmap(source) { d, info, _ ->
    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    val max = maxOf(info.size.width, info.size.height)
    if (max > 1600) d.setTargetSize(info.size.width * 1600 / max, info.size.height * 1600 / max)
}

fun Bitmap.transform(sx: Float = 1f, sy: Float = 1f, deg: Float = 0f): Bitmap =
    Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postScale(sx, sy); postRotate(deg) }, true)

fun Bitmap.enhance(): Bitmap {
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val m = ColorMatrix().apply { setSaturation(1.15f) }
    m.postConcat(ColorMatrix(floatArrayOf(
        1.12f, 0f, 0f, 0f, -12f, 0f, 1.12f, 0f, 0f, -12f, 0f, 0f, 1.12f, 0f, -12f, 0f, 0f, 0f, 1f, 0f)))
    Canvas(out).drawBitmap(this, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
    return out
}

// GET_CONTENT lists gallery and file manager apps. "*/*" plus a MIME filter keeps the
// Photo Picker from taking over, as it does for a plain "image/*" request.
class ImageFile : ActivityResultContracts.GetContent() {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, "*/*").putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(input))
}

@Composable
fun App(config: Config, shared: Uri?) {
    var screen by remember { mutableStateOf("home") }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var guide by rememberSaveable { mutableStateOf(shared == null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // Image shared from another app.
    LaunchedEffect(shared) {
        val uri = shared ?: return@LaunchedEffect
        runCatching { withContext(Dispatchers.IO) { decode(ImageDecoder.createSource(context.contentResolver, uri)) } }
            .onSuccess { image = it; original = it }
            .onFailure { Toast.makeText(context, "Could not load image", Toast.LENGTH_SHORT).show() }
    }
    BackHandler(screen != "home") { screen = "home" }
    // Home stays composed state-wise because image is hoisted here.
    when (screen) {
        "home" -> Home(image, original, { image = it }, { image = it; original = it }, config, guide, { guide = false }, { screen = "results" }, { screen = "settings" })
        "results" -> Results(image!!, config) { screen = "home" }
        else -> Settings(config) { screen = "home" }
    }
}

@Composable
fun Home(image: Bitmap?, original: Bitmap?, onImage: (Bitmap?) -> Unit, onNew: (Bitmap) -> Unit, config: Config, guide: Boolean, dismissGuide: () -> Unit, search: () -> Unit, settings: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var expanded by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var cropping by remember { mutableStateOf(false) }
    var askUrl by remember { mutableStateOf(false) }

    fun load(block: () -> Bitmap) = scope.launch {
        loading = true
        runCatching { withContext(Dispatchers.IO) { block() } }
            .onSuccess { onNew(it); cropping = false }
            .onFailure { snack.showSnackbar("Could not load image") }
        loading = false
    }
    fun open(uri: Uri) = load { decode(ImageDecoder.createSource(context.contentResolver, uri)) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::open) }
    val files = rememberLauncherForActivityResult(remember { ImageFile() }) { it?.let(::open) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {
        if (it) open(cacheUri(context, "camera.jpg"))
    }

    fun add(option: AddOption) {
        when (option) {
            AddOption.Camera -> camera.launch(cacheUri(context, "camera.jpg"))
            AddOption.Gallery -> gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            AddOption.Files -> files.launch("image/*")
            AddOption.Link -> askUrl = true
        }
    }

    val showGuide = guide && image == null
    if (image != null) LaunchedEffect(Unit) { dismissGuide() }
    val itemWidth = 136.dp * LocalDensity.current.fontScale

    Scaffold(
        topBar = {
            val crop = cropping && image != null
            TopAppBar(title = { Text(if (crop) "Crop image" else "Search By Image") },
                actions = { if (!crop) IconButton(settings) { Icon(Icons.Outlined.Settings, "Settings") } })
        },
        snackbarHost = { SnackbarHost(snack) }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            if (cropping && image != null) {
                Cropper(image, { cropping = false }) { cropped, go ->
                    onImage(cropped)
                    cropping = false
                    if (go) search()
                }
            } else {
                if (image == null) { if (!showGuide) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.ImageSearch, null, Modifier.size(72.dp), MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text("Add an image to search", style = MaterialTheme.typography.titleMedium)
                } } else {
                    androidx.compose.foundation.Image(
                        bitmap = image.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 160.dp))
                    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp), Arrangement.spacedBy(8.dp)) {
                        Tool(Icons.Outlined.Flip, "Flip horizontally") { onImage(image.transform(sx = -1f)) }
                        Tool(Icons.Outlined.SwapVert, "Flip vertically") { onImage(image.transform(sy = -1f)) }
                        Tool(Icons.Outlined.RotateRight, "Rotate") { onImage(image.transform(deg = 90f)) }
                        Tool(Icons.Outlined.Crop, "Crop") { cropping = true }
                        Tool(Icons.Outlined.AutoFixHigh, "Auto enhance") { onImage(image.enhance()) }
                        Tool(Icons.Outlined.Restore, "Reset to original", image !== original) { onImage(original) }
                    }
                    ExtendedFloatingActionButton(search, Modifier.align(Alignment.BottomStart).padding(16.dp),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                        Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp)); Text("Search")
                    }
                }
                if (loading) ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(72.dp))
                Guide(showGuide, AddOption.entries.filter { it.name !in config.hiddenAdd }, dismissGuide)
                FloatingActionButtonMenu(
                    expanded = expanded,
                    modifier = Modifier.align(Alignment.BottomEnd),
                    button = {
                        ToggleFloatingActionButton(expanded, { expanded = it; dismissGuide() }) {
                            Icon(if (checkedProgress > 0.5f) Icons.Outlined.Close else Icons.Outlined.Add, "Add image",
                                Modifier.animateIcon({ checkedProgress }))
                        }
                    }
                ) {
                    AddOption.entries.filter { it.name !in config.hiddenAdd }.forEach { o ->
                        FloatingActionButtonMenuItem(
                            onClick = { expanded = false; add(o) },
                            // Icon lives in the text slot so every item has one width with centered content.
                            icon = {},
                            text = {
                                Row(Modifier.width(itemWidth), Arrangement.Center, Alignment.CenterVertically) {
                                    Icon(o.icon, null); Spacer(Modifier.width(8.dp)); Text(o.label, maxLines = 1)
                                }
                            })
                    }
                }
            }
        }
    }
    if (askUrl) {
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askUrl = false },
            title = { Text("Image link") },
            text = { OutlinedTextField(url, { url = it }, singleLine = true, placeholder = { Text("https://") }) },
            confirmButton = {
                TextButton({
                    askUrl = false
                    load { decode(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(URL(url.trim()).readBytes()))) }
                }) { Text("Load") }
            },
            dismissButton = { TextButton({ askUrl = false }) { Text("Cancel") } })
    }
}

@Composable
fun Tool(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) =
    FilledTonalIconButton(onClick = onClick, enabled = enabled, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) { Icon(icon, label) }
