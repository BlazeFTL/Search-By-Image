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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A second hue makes the accent mixed. */
enum class Accent(private val main: Long, private val blend: Long? = null) {
    Violet(0xFF7C3AED), Indigo(0xFF4F46E5), Blue(0xFF2563EB), Sky(0xFF0284C7),
    Teal(0xFF00897B), Emerald(0xFF15803D), Gold(0xFFB7791F), Orange(0xFFE8590C),
    Red(0xFFDC2626), Rose(0xFFE11D63), Fuchsia(0xFFC026D3), Midnight(0xFF334155),
    Sunset(0xFFE8590C, 0xFFE11D63), Ocean(0xFF2563EB, 0xFF06B6D4),
    Aurora(0xFF059669, 0xFF7C3AED), Berry(0xFFC026D3, 0xFF4F46E5),
    Candy(0xFFEC4899, 0xFF8B5CF6), Ember(0xFFDC2626, 0xFFF59E0B),
    Lagoon(0xFF0D9488, 0xFF2563EB), Dusk(0xFF4F46E5, 0xFFF43F5E);

    val mixed get() = blend != null
    val primary get() = Color(main)
    val second get() = Color(blend ?: main)
}

enum class AddOption(val label: String, val hint: String, val icon: ImageVector) {
    Camera("Camera", "Take a new photo", Icons.Outlined.PhotoCamera),
    Gallery("Gallery", "Pick from your photos", Icons.Outlined.Image),
    Files("Choose files", "Browse device storage", Icons.Outlined.FolderOpen),
    Link("Image link", "Paste a web address", Icons.Outlined.Link)
}

class Config(private val p: SharedPreferences) {
    var accent by stored(Accent.entries.find { it.name == p.getString("accent", null) } ?: Accent.Violet) { putString("accent", it.name) }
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
    val p = a.primary
    val s = a.second
    fun pale(color: Color, amount: Float) = lerp(Color.White, color, amount)
    fun ink(color: Color) = lerp(color, Color.Black, 0.35f)
    val base = if (tint) pale(p, 0.05f) else Color.White
    val deep = pale(p, 0.2f)
    return expressiveLightColorScheme().copy(
        primary = p, surfaceTint = p,
        primaryContainer = pale(p, 0.18f), onPrimaryContainer = ink(p),
        secondary = ink(s), secondaryContainer = pale(s, 0.18f), onSecondaryContainer = ink(s),
        tertiary = s, tertiaryContainer = pale(s, 0.18f), onTertiaryContainer = ink(s),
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
                    Text(config.accent.name, style = MaterialTheme.typography.titleMedium)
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
    // Solid accents get a soft sheen; mixed ones blend both hues.
    val start = if (a.mixed) a.primary else lerp(a.primary, Color.White, 0.25f)
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(start, a.second)))
            .selectable(selected, role = Role.RadioButton, onClick = pick),
        Alignment.Center
    ) { if (selected) Icon(Icons.Outlined.Check, a.name, tint = Color.White) }
}
