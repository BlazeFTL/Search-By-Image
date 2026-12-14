@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.blazeftl.searchbyimage

import android.content.SharedPreferences
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Accent(
    val label: String, val mixed: Boolean,
    val primary: Long, val container: Long, val onContainer: Long,
    val second: Long, val onSecond: Long,
    val third: Long, val thirdContainer: Long, val onThird: Long,
    val bg: Long, val deep: Long
) {
    Purple("Purple", false, 0xFF6750A4, 0xFFE9DDFF, 0xFF4F378A, 0xFFE8DFF5, 0xFF494456, 0xFF7D5260, 0xFFFFD9E3, 0xFF633B48, 0xFFFDF7FF, 0xFFE2D9EF),
    Indigo("Indigo", false, 0xFF4355B9, 0xFFDEE0FF, 0xFF293CA0, 0xFFE0E1F9, 0xFF434659, 0xFF7A5170, 0xFFFFD7F1, 0xFF603A57, 0xFFFBF8FF, 0xFFDBDBF0),
    Blue("Blue", false, 0xFF0856CF, 0xFFDAE2FF, 0xFF0040A1, 0xFFDCE2F9, 0xFF404659, 0xFF7A5079, 0xFFFFD6FA, 0xFF603960, 0xFFFAF8FF, 0xFFD8DCF0),
    Sky("Sky", false, 0xFF01629D, 0xFFCFE5FF, 0xFF004A78, 0xFFD8E3F3, 0xFF3D4854, 0xFF685878, 0xFFF0DBFF, 0xFF50405F, 0xFFF7F9FF, 0xFFD2DEEE),
    Teal("Teal", false, 0xFF006A6A, 0xFFA0F0F0, 0xFF004F4F, 0xFFD6E6E5, 0xFF3B4949, 0xFF525F72, 0xFFD6E3FA, 0xFF3B485A, 0xFFF1FBFA, 0xFFCAE1E0),
    Green("Green", false, 0xFF386A20, 0xFFB8F398, 0xFF205107, 0xFFDAE7CD, 0xFF3F4A37, 0xFF386666, 0xFFBCEBEC, 0xFF1F4E4E, 0xFFF7FBED, 0xFFD5E1C8),
    Lime("Lime", false, 0xFF596400, 0xFFDDEB80, 0xFF434B00, 0xFFE3E5C7, 0xFF464833, 0xFF3E665B, 0xFFC1ECDE, 0xFF264E44, 0xFFFBFAE9, 0xFFDDDFC0),
    Amber("Amber", false, 0xFF7B5800, 0xFFFFDEA6, 0xFF5D4200, 0xFFF2E0C6, 0xFF504532, 0xFF51644A, 0xFFD3E9C8, 0xFF394C34, 0xFFFFF8F3, 0xFFEEDABB),
    Orange("Orange", false, 0xFF8B5000, 0xFFFFDCBE, 0xFF6A3C00, 0xFFFADDC6, 0xFF564332, 0xFF59623E, 0xFFDDE7B9, 0xFF424A28, 0xFFFFF8F5, 0xFFF6D7BE),
    Red("Red", false, 0xFFB4271F, 0xFFFFDAD5, 0xFF910809, 0xFFFFDAD5, 0xFF5D3F3B, 0xFF755A1A, 0xFFFFDF9E, 0xFF5B4301, 0xFFFFF8F7, 0xFFFBD4CF),
    Pink("Pink", false, 0xFFA53169, 0xFFFFD9E4, 0xFF861551, 0xFFFFD9E4, 0xFF5A3F49, 0xFF855329, 0xFFFFDCC4, 0xFF693C14, 0xFFFFF8F8, 0xFFF6D4DE),
    Slate("Slate", false, 0xFF555F6D, 0xFFD9E3F4, 0xFF3E4855, 0xFFE2E2E6, 0xFF45474A, 0xFF635C65, 0xFFEADFEA, 0xFF4B454D, 0xFFFAF9FB, 0xFFDDDCE0),
    Sunset("Sunset", true, 0xFF9A4600, 0xFFFFDBC9, 0xFF753400, 0xFFFFDBC9, 0xFF5C4131, 0xFFA33465, 0xFFFFD9E3, 0xFF841A4D, 0xFFFFF8F5, 0xFFF9D6C3),
    Ocean("Ocean", true, 0xFF0856CF, 0xFFDAE2FF, 0xFF0040A1, 0xFFDCE2F9, 0xFF404659, 0xFF006A6A, 0xFFA0F0F0, 0xFF004F4F, 0xFFFAF8FF, 0xFFD8DCF0),
    Forest("Forest", true, 0xFF386A20, 0xFFB8F398, 0xFF205107, 0xFFDAE7CD, 0xFF3F4A37, 0xFF7B5800, 0xFFFFDEA6, 0xFF5D4200, 0xFFF7FBED, 0xFFD5E1C8),
    Berry("Berry", true, 0xFF6750A4, 0xFFE9DDFF, 0xFF4F378A, 0xFFE8DFF5, 0xFF494456, 0xFFA33468, 0xFFFFD9E4, 0xFF841A50, 0xFFFDF7FF, 0xFFE2D9EF),
    Aurora("Aurora", true, 0xFF006A6A, 0xFFA0F0F0, 0xFF004F4F, 0xFFD6E6E5, 0xFF3B4949, 0xFF6750A4, 0xFFE9DDFF, 0xFF4F378A, 0xFFF1FBFA, 0xFFCAE1E0),
    Ember("Ember", true, 0xFFB4271F, 0xFFFFDAD5, 0xFF910809, 0xFFFFDAD5, 0xFF5D3F3B, 0xFF7B5800, 0xFFFFDEA6, 0xFF5D4200, 0xFFFFF8F7, 0xFFFBD4CF),
    Lagoon("Lagoon", true, 0xFF01629D, 0xFFCFE5FF, 0xFF004A78, 0xFFD8E3F3, 0xFF3D4854, 0xFF386A20, 0xFFB8F398, 0xFF205107, 0xFFF7F9FF, 0xFFD2DEEE),
    Dusk("Dusk", true, 0xFF4355B9, 0xFFDEE0FF, 0xFF293CA0, 0xFFE0E1F9, 0xFF434659, 0xFFA33468, 0xFFFFD9E4, 0xFF841A50, 0xFFFBF8FF, 0xFFDBDBF0);
}

enum class AddOption(val label: String, val hint: String, val icon: ImageVector) {
    Camera("Camera", "Take a new photo", Icons.Outlined.PhotoCamera),
    Gallery("Gallery", "Pick from your photos", Icons.Outlined.Image),
    Files("Files", "Browse device storage", Icons.Outlined.FolderOpen),
    Link("Image link", "Paste a web address", Icons.Outlined.Link)
}

class Config(private val p: SharedPreferences) {
    var accent by stored(Accent.entries.find { it.name == p.getString("accent", null) } ?: Accent.Purple) { putString("accent", it.name) }
    var tint by stored(p.getBoolean("tint", true)) { putBoolean("tint", it) }
    var adult by stored(p.getBoolean("adult", false)) { putBoolean("adult", it) }
    var preferred by stored(p.getString("engine", Engine.Lens.name)!!) { putString("engine", it) }
    var hiddenAdd by strings("hiddenAdd")
    var hiddenEngines by strings("hiddenEngines")
    var preload by strings("preload", "Lens", "Yandex", "Lenso")
    var delaySec by stored(p.getInt("delay", 5)) { putInt("delay", it) }
    var prompt by stored(p.getString("prompt", "")!!) { putString("prompt", it) }

    private fun strings(key: String, vararg default: String): ReadWriteProperty<Any?, Set<String>> =
        stored(p.getStringSet(key, default.toSet())!!.toSet()) { putStringSet(key, it) }

    private fun <T> stored(initial: T, save: SharedPreferences.Editor.(T) -> Unit): ReadWriteProperty<Any?, T> =
        object : ReadWriteProperty<Any?, T> {
            private val state = mutableStateOf(initial)
            override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
            override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
                state.value = value
                val editor = p.edit()
                editor.save(value)
                editor.apply()
            }
        }
}

fun scheme(a: Accent, tint: Boolean): ColorScheme {
    val base = if (tint) Color(a.bg) else Color.White
    val deep = Color(a.deep)
    return expressiveLightColorScheme().copy(
        primary = Color(a.primary), surfaceTint = Color(a.primary),
        primaryContainer = Color(a.container), onPrimaryContainer = Color(a.onContainer),
        secondary = Color(a.onSecond), secondaryContainer = Color(a.second), onSecondaryContainer = Color(a.onSecond),
        tertiary = Color(a.third), tertiaryContainer = Color(a.thirdContainer), onTertiaryContainer = Color(a.onThird),
        background = base, surface = base,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(base, deep, 0.25f),
        surfaceContainer = lerp(base, deep, 0.5f),
        surfaceContainerHigh = lerp(base, deep, 0.75f),
        surfaceContainerHighest = deep,
        surfaceVariant = deep,
        onSurfaceVariant = lerp(deep, Color.Black, 0.72f),
        outline = lerp(deep, Color.Black, 0.5f),
        outlineVariant = lerp(deep, Color.Black, 0.12f)
    )
}

@Composable
fun Settings(config: Config, back: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    var editPrompt by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val c = MaterialTheme.colorScheme
    val visible = Engine.entries.filter { it.name !in config.hiddenEngines }
    val shownAdd = AddOption.entries.count { it.name !in config.hiddenAdd }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    FilledTonalIconButton(back, Modifier.padding(horizontal = 8.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                    }
                },
                actions = {
                    Text("By BlazeFTL", Modifier.padding(end = 16.dp),
                        style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, scrolledContainerColor = c.surfaceContainer),
                scrollBehavior = scroll)
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section(Icons.Outlined.Shield, "Content") {
                Item(0, 1, "18+ results",
                    tile = { Tile(null, c.tertiaryContainer, c.onTertiaryContainer, "18+") },
                    supporting = if (config.adult) "SafeSearch is off where supported. Results may be explicit."
                        else "SafeSearch is on. Explicit results are filtered.",
                    onClick = { if (config.adult) { config.adult = false } else { confirm = true } },
                    trailing = { Toggle(config.adult) { if (it) { confirm = true } else { config.adult = false } } })
            }

            Section(Icons.Outlined.Palette, "Appearance", "Pick a color. Mixed accents blend two hues.") {
                AccentCard(config, segment(0, 2))
                Item(1, 2, "Tinted background",
                    tile = { Tile(Icons.Outlined.FormatColorFill, c.secondaryContainer, c.onSecondaryContainer) },
                    supporting = "Color the app background with your accent",
                    onClick = { config.tint = !config.tint },
                    trailing = { Toggle(config.tint) { config.tint = it } })
            }

            Section(Icons.Outlined.AddCircleOutline, "Add menu", "Choose what the + button offers. At least one stays on.") {
                AddOption.entries.forEachIndexed { i, o ->
                    val on = o.name !in config.hiddenAdd
                    val can = !on || shownAdd > 1
                    val set = { show: Boolean ->
                        config.hiddenAdd = if (show) config.hiddenAdd - o.name else config.hiddenAdd + o.name
                    }
                    Item(i, AddOption.entries.size, o.label,
                        tile = { Tile(o.icon, c.secondaryContainer, c.onSecondaryContainer) },
                        supporting = o.hint,
                        onClick = if (can) { { set(!on) } } else null,
                        trailing = { Toggle(on, can) { set(it) } })
                }
            }

            Section(Icons.Outlined.TravelExplore, "Search engines",
                "Tap an engine to open it first. Use the switch to show or hide its tab.") {
                Engine.entries.forEachIndexed { i, e ->
                    val on = e in visible
                    val first = config.preferred == e.name
                    Item(i, Engine.entries.size, e.label,
                        tile = { Tile(e.icon, if (first) c.primary else c.secondaryContainer, if (first) c.onPrimary else c.onSecondaryContainer) },
                        supporting = if (first) "Opens first" else null,
                        selected = first, dim = !on,
                        onClick = if (on) { { config.preferred = e.name } } else null,
                        trailing = {
                            Toggle(on, !on || visible.size > 1) { show ->
                                config.hiddenEngines = if (show) config.hiddenEngines - e.name else config.hiddenEngines + e.name
                                if (!show && config.preferred == e.name) config.preferred = visible.first { it != e }.name
                            }
                        })
                }
            }

            Section(Icons.Outlined.AutoAwesome, "AI prompt", "Sent with your image to Duck.ai and Brave AI.") {
                val text = config.prompt.ifBlank { DEFAULT_PROMPT }.replace('\n', ' ')
                Item(0, 1, "Custom prompt",
                    tile = { Tile(Icons.Outlined.EditNote, c.secondaryContainer, c.onSecondaryContainer) },
                    supporting = if (text.length > 100) text.take(100) + "…" else text,
                    onClick = { editPrompt = true })
            }

            Section(Icons.Outlined.Bolt, "Preload tabs",
                "Load these in the background so results are ready when you switch. Your first engine always loads. AI chats send the image as soon as they load.") {
                Surface(Modifier.fillMaxWidth(), shape = segment(0, 1), color = c.surfaceContainer) {
                    val others = visible.filter { it.name != config.preferred }
                    if (others.isEmpty()) Text("Turn on another engine to preload it.", Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    else FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        others.forEach { e ->
                            val on = e.name in config.preload
                            FilterChip(selected = on, label = { Text(e.label) },
                                leadingIcon = { Icon(if (on) Icons.Outlined.Check else e.icon, null, Modifier.size(FilterChipDefaults.IconSize)) },
                                onClick = { config.preload = if (on) config.preload - e.name else config.preload + e.name })
                        }
                    }
                }
            }

            Section(Icons.Outlined.Timer, "Preload delay",
                "How long to wait after a tab finishes before loading the next one. Instant loads them all together.") {
                Surface(Modifier.fillMaxWidth(), shape = segment(0, 1), color = c.surfaceContainer) {
                    val options = listOf(0, 3, 5, 10)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(12.dp)) {
                        options.forEachIndexed { i, s ->
                            SegmentedButton(
                                selected = config.delaySec == s, onClick = { config.delaySec = s },
                                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = c.primaryContainer, activeContentColor = c.onPrimaryContainer,
                                    inactiveContainerColor = Color.Transparent),
                                label = { Text(if (s == 0) "Instant" else "$s s") })
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        icon = { Icon(Icons.Outlined.Warning, null) },
        title = { Text("Confirm your age") },
        text = { Text("Turning this on may show explicit images in results. Only continue if you're 18 or older.") },
        confirmButton = { TextButton({ config.adult = true; confirm = false }) { Text("I'm 18 or older") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
    if (editPrompt) {
        var text by remember { mutableStateOf(config.prompt.ifBlank { DEFAULT_PROMPT }) }
        AlertDialog(
            onDismissRequest = { editPrompt = false },
            title = { Text("Custom prompt") },
            text = {
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text(DEFAULT_PROMPT) }, minLines = 3, maxLines = 6)
            },
            confirmButton = {
                TextButton({
                    val new = text.replace("\r", "").trim()
                    config.prompt = if (new == DEFAULT_PROMPT) "" else new
                    editPrompt = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton({ config.prompt = ""; editPrompt = false }) { Text("Reset") }
                TextButton({ editPrompt = false }) { Text("Cancel") }
            })
    }
}

private fun segment(i: Int, n: Int): Shape {
    val big = 24.dp
    val small = 6.dp
    val top = if (i == 0) big else small
    val bottom = if (i == n - 1) big else small
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun Section(icon: ImageVector, title: String, hint: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), c.primary)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.primary)
        }
        if (hint != null) Text(hint, Modifier.padding(start = 8.dp, end = 8.dp, top = 2.dp),
            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
    }
}

@Composable
private fun Tile(icon: ImageVector?, container: Color, content: Color, label: String? = null) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(animateColorAsState(container).value), Alignment.Center) {
        if (icon != null) Icon(icon, null, tint = content)
        else Text(label.orEmpty(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = content)
    }
}

@Composable
private fun Item(
    i: Int, n: Int, title: String, tile: @Composable () -> Unit,
    supporting: String? = null, selected: Boolean = false, dim: Boolean = false,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}
) {
    val c = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) c.primaryContainer else c.surfaceContainer)
    val shape = segment(i, n)
    val sub: (@Composable () -> Unit)? = if (supporting != null) { { Text(supporting) } } else null
    val body: @Composable () -> Unit = {
        ListItem(
            headlineContent = { Text(title) }, supportingContent = sub,
            leadingContent = tile, trailingContent = trailing,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.alpha(if (dim) 0.6f else 1f))
    }
    if (onClick != null) Surface(onClick, Modifier.fillMaxWidth(), true, shape, container) { body() }
    else Surface(Modifier.fillMaxWidth(), shape = shape, color = container) { body() }
}

@Composable
private fun Toggle(checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Switch(checked, change, enabled = enabled,
        thumbContent = if (checked) { { Icon(Icons.Outlined.Check, null, Modifier.size(SwitchDefaults.IconSize)) } } else null)
}

@Composable
private fun AccentCard(config: Config, shape: Shape) {
    val c = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = shape, color = c.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tile(Icons.Outlined.ColorLens, c.primaryContainer, c.onPrimaryContainer)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(config.accent.label, style = MaterialTheme.typography.titleMedium)
                    Text(if (config.accent.mixed) "Mixed accent" else "Solid accent",
                        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }
            Swatches("Solid", false, config)
            Swatches("Mixed", true, config)
        }
    }
}

@Composable
private fun Swatches(title: String, mixed: Boolean, config: Config) {
    Text(title, Modifier.padding(top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Accent.entries.filter { it.mixed == mixed }.forEach { a -> Swatch(a, config.accent == a) { config.accent = a } }
    }
}

@Composable
private fun Swatch(a: Accent, selected: Boolean, pick: () -> Unit) {
    val radius by animateDpAsState(if (selected) 14.dp else 24.dp)
    val second = Color(a.third)
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(radius)).background(Color(a.primary))
            .drawBehind {
                if (a.mixed) drawPath(Path().apply {
                    moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }, second)
            }
            .selectable(selected, role = Role.RadioButton, onClick = pick),
        Alignment.Center
    ) { if (selected) Icon(Icons.Outlined.Check, a.label, tint = Color.White) }
}
