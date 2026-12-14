package com.blazeftl.searchbyimage

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Launch hint: a circle grows out of the + button and lists the ways to add an image.
// Must sit below the FAB menu in z-order so the button stays on top and clickable.
@Composable
fun Guide(visible: Boolean, options: List<AddOption>, dismiss: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f,
            if (visible) spring(dampingRatio = 0.72f, stiffness = 350f) else spring(stiffness = 900f))
    }
    if (!visible && !progress.isRunning) return
    BackHandler(visible, dismiss)
    val color = MaterialTheme.colorScheme.primary
    val on = MaterialTheme.colorScheme.onPrimary
    val surface = MaterialTheme.colorScheme.surface
    val pulse by rememberInfiniteTransition(label = "guide").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400)), label = "pulse")
    val touch = if (visible) Modifier.pointerInput(Unit) { detectTapGestures { dismiss() } } else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().then(touch)) {
        val textWidth = minOf(maxWidth * 0.7f, 300.dp)
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value.coerceAtLeast(0f)
            val s = size.minDimension
            // FAB center: 16dp menu padding + half of the 56dp button.
            val fab = Offset(size.width - 44.dp.toPx(), size.height - 44.dp.toPx())
            drawCircle(color, s * 0.62f * p, lerp(fab, fab - Offset(s * 0.18f, s * 0.33f), p))
            drawCircle(on.copy(alpha = 0.5f * (1f - pulse)), (44.dp.toPx() + 16.dp.toPx() * pulse) * p, fab)
            drawCircle(surface, 42.dp.toPx() * p, fab)
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 112.dp).width(textWidth)
                .graphicsLayer { alpha = ((progress.value - 0.5f) * 2f).coerceIn(0f, 1f) },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Start by adding an image from:", color = on,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            (options.map { it.label } + "Or share it from another app").forEach {
                Text("•  $it", color = on.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
