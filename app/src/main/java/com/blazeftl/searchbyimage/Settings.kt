@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.blazeftl.searchbyimage

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class Accent(
    val primary: Long, val container: Long, val onContainer: Long,
    val second: Long, val onSecond: Long, val tint: Long
) {
    Purple(0xFF6750A4, 0xFFEADDFF, 0xFF4F378B, 0xFFFFDAD4, 0xFF4A4458, 0xFFF7F2FF),
    Blue(0xFF0B57D0, 0xFFD3E3FD, 0xFF0842A0, 0xFFC2E7FF, 0xFF004A77, 0xFFF0F4FF),
    Teal(0xFF006A6A, 0xFFB2EDEC, 0xFF004F4F, 0xFFCCE8E7, 0xFF324B4B, 0xFFEEFAF9),
    Green(0xFF386A20, 0xFFC7F0A8, 0xFF205107, 0xFFDCE7C8, 0xFF414B32, 0xFFF3F9EC),
    Orange(0xFF8B5000, 0xFFFFDCBE, 0xFF693C00, 0xFFFFE0B2, 0xFF5B4300, 0xFFFFF4EA),
    Red(0xFFB3261E, 0xFFFFDAD6, 0xFF8C1D18, 0xFFFFE0CC, 0xFF5D4037, 0xFFFFF3F2),
    Pink(0xFFA8336B, 0xFFFFD9E5, 0xFF86215A, 0xFFFFDBC9, 0xFF5F4033, 0xFFFFF1F5)
}

enum class AddOption(val label: String, val icon: ImageVector) {
    Camera("Camera", Icons.Outlined.PhotoCamera),
    Gallery("Gallery", Icons.Outlined.Image),
    Files("Choose photo", Icons.Outlined.FolderOpen),
    Link("Image link", Icons.Outlined.Link)
}

/** Persisted settings, observable by Compose. */
class Config(private val p: SharedPreferences) {
    var accent by stored(Accent.entries.find { it.name == p.getString("accent", null) } ?: Accent.Purple) { putString("accent", it.name) }
    var tint by stored(p.getBoolean("tint", true)) { putBoolean("tint", it) }
    var adult by stored(p.getBoolean("adult", false)) { putBoolean("adult", it) }
    var preferred by stored(p.getString("engine", Engine.Lens.name)!!) { putString("engine", it) }
    var hiddenAdd by strings("hiddenAdd")
    var hiddenEngines by strings("hiddenEngines")
    var preload by strings("preload", "Lens", "Yandex", "Lenso")
    var delaySec by stored(p.getInt("delay", 5)) { putInt("delay", it) }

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
    val container = Color(a.container)
    val background = if (tint) Color(a.tint) else Color.White
    return expressiveLightColorScheme().copy(
        primary = Color(a.primary), surfaceTint = Color(a.primary),
        primaryContainer = container, onPrimaryContainer = Color(a.onContainer),
        secondary = Color(a.onSecond), secondaryContainer = Color(a.second), onSecondaryContainer = Color(a.onSecond),
        tertiaryContainer = container,
        background = background, surface = background, surfaceContainer = background,
        surfaceContainerLow = lerp(Color.White, container, 0.3f),
        surfaceContainerHigh = lerp(Color.White, container, 0.4f),
        surfaceContainerHighest = lerp(Color.White, container, 0.7f)
    )
}

@Composable
fun Settings(config: Config, back: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Settings") },
            navigationIcon = { IconButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            Header("Accent")
            Chips {
                Accent.entries.forEach { a ->
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color(a.primary))
                        .clickable(onClickLabel = a.name) { config.accent = a }, Alignment.Center) {
                        if (config.accent == a) Icon(Icons.Outlined.Check, a.name, tint = Color.White)
                    }
                }
            }
            Toggle("Background accent", config.tint) { config.tint = it }

            Header("+ menu", "At least one stays on.")
            val shownAdd = AddOption.entries.count { it.name !in config.hiddenAdd }
            AddOption.entries.forEach { o ->
                val on = o.name !in config.hiddenAdd
                Toggle(o.label, on, enabled = !on || shownAdd > 1, icon = o.icon) {
                    config.hiddenAdd = if (it) config.hiddenAdd - o.name else config.hiddenAdd + o.name
                }
            }

            Header("Search engines", "Radio: opens first. Switch: shown as a tab.")
            val visible = Engine.entries.filter { it.name !in config.hiddenEngines }
            Engine.entries.forEach { e ->
                val on = e in visible
                ListItem(
                    headlineContent = { Text(e.label) },
                    leadingContent = { RadioButton(config.preferred == e.name, { config.preferred = e.name }, enabled = on) },
                    trailingContent = {
                        Switch(on, { show ->
                            config.hiddenEngines = if (show) config.hiddenEngines - e.name else config.hiddenEngines + e.name
                            if (!show && config.preferred == e.name) config.preferred = visible.first { it != e }.name
                        }, enabled = !on || visible.size > 1)
                    })
            }

            Header("Preload tabs", "The first tab always loads. AI tabs send the image when preloaded.")
            Chips {
                visible.filter { it.name != config.preferred }.forEach { e ->
                    val on = e.name in config.preload
                    FilterChip(selected = on, label = { Text(e.label) },
                        onClick = { config.preload = if (on) config.preload - e.name else config.preload + e.name })
                }
            }
            Header("Preload delay", "None loads all selected tabs at once.")
            Chips {
                listOf(0, 3, 5, 10).forEach { s ->
                    FilterChip(selected = config.delaySec == s, onClick = { config.delaySec = s },
                        label = { Text(if (s == 0) "None" else "$s s") })
                }
            }

            Header("Content")
            Toggle("Allow 18+ results", config.adult, supporting = "Turns off SafeSearch where the site supports it") {
                if (it) { confirm = true } else { config.adult = false }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Are you 18 or older?") },
        text = { Text("Results may include explicit images.") },
        confirmButton = { TextButton({ config.adult = true; confirm = false }) { Text("I am 18 or older") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } })
}

@Composable
private fun Header(title: String, hint: String? = null) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Chips(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun Toggle(
    title: String, checked: Boolean, enabled: Boolean = true,
    supporting: String? = null, icon: ImageVector? = null, change: (Boolean) -> Unit
) {
    val sub: (@Composable () -> Unit)? = if (supporting != null) { { Text(supporting) } } else null
    val lead: (@Composable () -> Unit)? = if (icon != null) { { Icon(icon, null) } } else null
    ListItem(headlineContent = { Text(title) }, supportingContent = sub, leadingContent = lead,
        trailingContent = { Switch(checked, change, enabled = enabled) })
}
