@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.blazeftl.searchbyimage

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.canhub.cropper.CropImageView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val colors = expressiveLightColorScheme().copy(
            primary = Color(0xFF6750A4), primaryContainer = Color(0xFFEADDFF),
            secondaryContainer = Color(0xFFFFDAD4), tertiaryContainer = Color(0xFFFFDCC2),
            background = Color.White, surface = Color.White, surfaceContainer = Color.White
        )
        setContent { MaterialExpressiveTheme(colorScheme = colors) { Surface(Modifier.fillMaxSize()) { App() } } }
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

@Composable
fun App() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("s", 0) }
    var screen by remember { mutableStateOf("home") }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var adult by remember { mutableStateOf(prefs.getBoolean("adult", false)) }
    var preferred by remember { mutableStateOf(prefs.getString("engine", Engine.Lens.name)!!) }
    BackHandler(screen != "home") { screen = "home" }
    // Home stays composed state-wise because image is hoisted here.
    when (screen) {
        "home" -> Home(image, { image = it }, { screen = "results" }, { screen = "settings" })
        "results" -> Results(image!!, Engine.valueOf(preferred), adult) { screen = "home" }
        else -> Settings(adult, preferred,
            { adult = it; prefs.edit().putBoolean("adult", it).apply() },
            { preferred = it; prefs.edit().putString("engine", it).apply() }) { screen = "home" }
    }
}

@Composable
fun Home(image: Bitmap?, onImage: (Bitmap?) -> Unit, search: () -> Unit, settings: () -> Unit) {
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
            .onSuccess { onImage(it); cropping = false }
            .onFailure { snack.showSnackbar("Could not load image") }
        loading = false
    }
    fun open(uri: Uri) = load { decode(ImageDecoder.createSource(context.contentResolver, uri)) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(::open) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {
        if (it) open(cacheUri(context, "camera.jpg"))
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Search By Image") },
                actions = { IconButton(settings) { Icon(Icons.Outlined.Settings, "Settings") } })
        },
        snackbarHost = { SnackbarHost(snack) }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            if (cropping && image != null) {
                var view by remember { mutableStateOf<CropImageView?>(null) }
                Column {
                    AndroidView({ CropImageView(it).apply { setImageBitmap(image); view = this } },
                        Modifier.weight(1f).fillMaxWidth())
                    Row(Modifier.align(Alignment.CenterHorizontally).padding(12.dp), Arrangement.spacedBy(12.dp)) {
                        OutlinedButton({ cropping = false }) { Text("Cancel") }
                        Button({ view?.getCroppedImage()?.let(onImage); cropping = false }) { Text("Crop") }
                    }
                }
                return@Box
            }
            if (image == null) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.ImageSearch, null, Modifier.size(72.dp), MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text("Add an image to search", style = MaterialTheme.typography.titleMedium)
            } else {
                androidx.compose.foundation.Image(
                    bitmap = image.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 160.dp))
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp), Arrangement.spacedBy(8.dp)) {
                    Tool(Icons.Outlined.Flip, "Flip horizontally") { onImage(image.transform(sx = -1f)) }
                    Tool(Icons.Outlined.SwapVert, "Flip vertically") { onImage(image.transform(sy = -1f)) }
                    Tool(Icons.Outlined.RotateRight, "Rotate") { onImage(image.transform(deg = 90f)) }
                    Tool(Icons.Outlined.Crop, "Crop") { cropping = true }
                }
                ExtendedFloatingActionButton(search, Modifier.align(Alignment.BottomStart).padding(16.dp),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp)); Text("Search")
                }
            }
            if (loading) ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(72.dp))
            FloatingActionButtonMenu(
                expanded = expanded,
                modifier = Modifier.align(Alignment.BottomEnd),
                button = {
                    ToggleFloatingActionButton(expanded, { expanded = it }) {
                        Icon(if (checkedProgress > 0.5f) Icons.Outlined.Close else Icons.Outlined.Add, "Add image",
                            Modifier.animateIcon({ checkedProgress }))
                    }
                }
            ) {
                @Composable
                fun item(icon: ImageVector, label: String, action: () -> Unit) = FloatingActionButtonMenuItem(
                    onClick = { expanded = false; action() }, icon = { Icon(icon, null) }, text = { Text(label) })
                item(Icons.Outlined.PhotoCamera, "Camera") { camera.launch(cacheUri(context, "camera.jpg")) }
                item(Icons.Outlined.Image, "Gallery") {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                item(Icons.Outlined.Link, "Image link") { askUrl = true }
                item(Icons.Outlined.AutoFixHigh, "Auto enhance") {
                    if (image != null) onImage(image.enhance())
                    else scope.launch { snack.showSnackbar("Add an image first") }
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
fun Tool(icon: ImageVector, label: String, onClick: () -> Unit) =
    FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(48.dp)) { Icon(icon, label) }

@Composable
fun Settings(adult: Boolean, preferred: String, setAdult: (Boolean) -> Unit, setEngine: (String) -> Unit, back: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Settings") },
            navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            ListItem(
                headlineContent = { Text("Allow 18+ results") },
                supportingContent = { Text("Turns off SafeSearch where the site supports it") },
                trailingContent = { Switch(adult, { if (it) confirm = true else setAdult(false) }) })
            ListItem(headlineContent = { Text("Preferred search engine") })
            Engine.entries.forEach { e ->
                ListItem(
                    headlineContent = { Text(e.label) },
                    leadingContent = { RadioButton(preferred == e.name, { setEngine(e.name) }) })
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Are you 18 or older?") },
        text = { Text("Results may include explicit images.") },
        confirmButton = { TextButton({ setAdult(true); confirm = false }) { Text("I am 18 or older") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
}
