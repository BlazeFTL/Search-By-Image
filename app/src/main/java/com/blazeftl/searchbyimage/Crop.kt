package com.blazeftl.searchbyimage

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private class Fit(w: Float, h: Float, iw: Int, ih: Int, pad: Float) {
    val scale = min((w - 2 * pad) / iw, (h - 2 * pad) / ih)
    val origin = Offset((w - iw * scale) / 2, (h - ih * scale) / 2)
    fun toView(o: Offset) = origin + o * scale
    fun toImage(o: Offset) = (o - origin) / scale
}

/**
 * Free-form crop: drag a corner or side to resize, drag inside to move,
 * drag outside (or anywhere on a full selection) to draw a new box.
 */
@Composable
fun Cropper(image: Bitmap, cancel: () -> Unit, done: (Bitmap, Boolean) -> Unit) {
    val iw = image.width.toFloat()
    val ih = image.height.toFloat()
    val full = Rect(0f, 0f, iw, ih)
    // Start inset so it is obvious that the box can be adjusted.
    val initial = Rect(iw * 0.14f, ih * 0.1f, iw * 0.86f, ih * 0.9f)
    // Selection in image pixels.
    var sel by remember(image) { mutableStateOf(initial) }
    val picture = remember(image) { image.asImageBitmap() }
    val accent = MaterialTheme.colorScheme.primary
    BackHandler(onBack = cancel)

    fun finish(search: Boolean) {
        val x = sel.left.toInt().coerceIn(0, image.width - 1)
        val y = sel.top.toInt().coerceIn(0, image.height - 1)
        val w = sel.width.roundToInt().coerceIn(1, image.width - x)
        val h = sel.height.roundToInt().coerceIn(1, image.height - y)
        done(Bitmap.createBitmap(image, x, y, w, h), search)
    }

    Column(Modifier.fillMaxSize()) {
        Canvas(Modifier.weight(1f).fillMaxWidth().pointerInput(image) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val fit = Fit(size.width.toFloat(), size.height.toFloat(), image.width, image.height, 24.dp.toPx())
                val touch = 28.dp.toPx()
                val least = minOf(32f, iw, ih)
                val base = sel
                val r = Rect(fit.toView(base.topLeft), fit.toView(base.bottomRight))
                val p = down.position
                val nearX = p.x in (r.left - touch)..(r.right + touch)
                val nearY = p.y in (r.top - touch)..(r.bottom + touch)
                val dl = abs(p.x - r.left)
                val dr = abs(p.x - r.right)
                val dt = abs(p.y - r.top)
                val db = abs(p.y - r.bottom)
                val left = nearY && dl <= touch && dl <= dr
                val right = nearY && dr <= touch && dr < dl
                val top = nearX && dt <= touch && dt <= db
                val bottom = nearX && db <= touch && db < dt
                val resize = left || right || top || bottom
                val move = !resize && r.contains(p) && base != full
                val start = fit.toImage(p)
                drag(down.id) { change ->
                    change.consume()
                    val now = fit.toImage(change.position)
                    val d = now - start
                    sel = when {
                        resize -> Rect(
                            if (left) (base.left + d.x).coerceAtMost(base.right - least).coerceAtLeast(0f) else base.left,
                            if (top) (base.top + d.y).coerceAtMost(base.bottom - least).coerceAtLeast(0f) else base.top,
                            if (right) (base.right + d.x).coerceAtLeast(base.left + least).coerceAtMost(iw) else base.right,
                            if (bottom) (base.bottom + d.y).coerceAtLeast(base.top + least).coerceAtMost(ih) else base.bottom)
                        move -> base.translate(
                            d.x.coerceIn(-base.left, iw - base.right), d.y.coerceIn(-base.top, ih - base.bottom))
                        else -> {
                            val startX = start.x.coerceIn(0f, iw)
                            val startY = start.y.coerceIn(0f, ih)
                            val endX = now.x.coerceIn(0f, iw)
                            val endY = now.y.coerceIn(0f, ih)
                            Rect(min(startX, endX), min(startY, endY), max(startX, endX), max(startY, endY))
                                .takeIf { it.width >= least && it.height >= least } ?: sel
                        }
                    }
                }
            }
        }) {
            val fit = Fit(size.width, size.height, image.width, image.height, 24.dp.toPx())
            val all = Rect(fit.origin, Size(iw * fit.scale, ih * fit.scale))
            drawImage(picture,
                dstOffset = IntOffset(all.left.roundToInt(), all.top.roundToInt()),
                dstSize = IntSize(all.width.roundToInt(), all.height.roundToInt()))
            val r = Rect(fit.toView(sel.topLeft), fit.toView(sel.bottomRight))
            val shade = Color.Black.copy(alpha = 0.55f)
            drawRect(shade, all.topLeft, Size(all.width, r.top - all.top))
            drawRect(shade, Offset(all.left, r.bottom), Size(all.width, all.bottom - r.bottom))
            drawRect(shade, Offset(all.left, r.top), Size(r.left - all.left, r.height))
            drawRect(shade, Offset(r.right, r.top), Size(all.right - r.right, r.height))
            drawRect(Color.White, r.topLeft, r.size, style = Stroke(2.dp.toPx()))
            val grid = Color.White.copy(alpha = 0.5f)
            for (i in 1..2) {
                val x = r.left + r.width * i / 3
                val y = r.top + r.height * i / 3
                drawLine(grid, Offset(x, r.top), Offset(x, r.bottom))
                drawLine(grid, Offset(r.left, y), Offset(r.right, y))
            }
            listOf(r.topLeft, r.topCenter, r.topRight, r.centerLeft, r.centerRight,
                r.bottomLeft, r.bottomCenter, r.bottomRight).forEach {
                drawCircle(Color.White, 9.dp.toPx(), it)
                drawCircle(accent, 6.dp.toPx(), it)
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(8.dp)) {
            val wide = Modifier.weight(1f)
            val tight = PaddingValues(horizontal = 4.dp)
            FilledTonalButton(cancel, wide, contentPadding = tight) { Text("Cancel", maxLines = 1) }
            FilledTonalButton({ sel = initial }, wide, contentPadding = tight) { Text("Reset", maxLines = 1) }
            FilledTonalButton({ finish(false) }, wide, contentPadding = tight) { Text("Done", maxLines = 1) }
            Button({ finish(true) }, wide, contentPadding = tight) { Text("Search", maxLines = 1) }
        }
    }
}
