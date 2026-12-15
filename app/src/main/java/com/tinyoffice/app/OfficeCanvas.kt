package com.tinyoffice.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val COLS = 2
private val CELL_H = 190.dp
private const val LEAVE_SECONDS = 0.9f
private const val IDLE_AFTER_MS = 10 * 60_000L

private val SKINS = listOf(
    Color(0xFFF6D2B0), Color(0xFFE0AC84), Color(0xFFC68642), Color(0xFF8D5524),
)
private val HAIRS = listOf(
    Color(0xFF2B1B10), Color(0xFF5A3825), Color(0xFFB5651D), Color(0xFF1C1C1C),
)

/**
 * The office floor. Each worker sits at a desk; tapping a desk calls [onTap].
 *
 * @param leaveStart pkg -> clock time at which that worker started walking out.
 * @param clock seconds since the screen started; read only while drawing so
 *              the animation does not recompose the whole screen every frame.
 */
@Composable
fun OfficeCanvas(
    workers: List<Worker>,
    leaveStart: Map<String, Float>,
    clock: State<Float>,
    onTap: (Worker) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val rows = max(1, (workers.size + COLS - 1) / COLS)
    val cellHpx = with(LocalDensity.current) { CELL_H.toPx() }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(CELL_H * rows)
            .pointerInput(workers) {
                detectTapGestures { o ->
                    val col = (o.x / (size.width / COLS)).toInt().coerceIn(0, COLS - 1)
                    val row = (o.y / cellHpx).toInt()
                    val index = row * COLS + col
                    if (index in workers.indices) onTap(workers[index])
                }
            }
    ) {
        val cellW = size.width / COLS
        val t = clock.value

        for (r in 0 until rows) for (c in 0 until COLS) {
            drawRect(
                color = if ((r + c) % 2 == 0) Color(0xFFEAE3D2) else Color(0xFFE3DBC6),
                topLeft = Offset(c * cellW, r * cellHpx),
                size = Size(cellW, cellHpx),
            )
        }

        workers.forEachIndexed { i, w ->
            val leave = leaveStart[w.pkg]?.let { ((t - it) / LEAVE_SECONDS).coerceIn(0f, 1f) } ?: 0f
            drawWorker(w, (i % COLS) * cellW, (i / COLS) * cellHpx, cellW, cellHpx, t, leave, measurer)
        }
    }
}

private fun DrawScope.drawWorker(
    w: Worker,
    x0: Float, y0: Float, cw: Float, ch: Float,
    t: Float, leave: Float,
    tm: TextMeasurer,
) {
    val now = System.currentTimeMillis()
    val idle = now - w.lastUsed > IDLE_AFTER_MS
    val seed = abs(w.pkg.hashCode())
    val shirt = Color.hsv((seed % 360).toFloat(), 0.55f, 0.85f)
    val skin = SKINS[seed % SKINS.size]
    val hair = HAIRS[(seed / 7) % HAIRS.size]
    val phase = (seed % 100) / 10f

    val cx = x0 + cw / 2
    val deskTop = y0 + ch * 0.56f
    val deskH = ch * 0.09f
    val deskW = cw * 0.78f
    val r = min(cw * 0.085f, ch * 0.075f)
    val bob = if (idle) sin(t * 1.5f + phase) * 2f else sin(t * 4f + phase) * 1.5f
    val headY = y0 + ch * 0.27f + bob + if (idle) r * 0.4f else 0f

    // ---- the person (walks out and shrinks when leaving) ----
    withTransform({
        translate(left = -leave * cw * 0.9f)
        scale(1f - leave * 0.4f, 1f - leave * 0.4f, Offset(cx, y0 + ch * 0.6f))
    }) {
        // chair back
        drawRoundRect(
            Color(0xFF6B7280),
            Offset(cx - r * 1.6f, headY + r * 0.5f),
            Size(r * 3.2f, deskTop - headY - r * 0.5f),
            CornerRadius(r * 0.6f),
        )
        // body
        drawRoundRect(
            shirt,
            Offset(cx - r * 1.25f, headY + r * 0.8f),
            Size(r * 2.5f, deskTop - headY - r * 0.8f + 2f),
            CornerRadius(r * 0.7f),
        )
        // arms typing on the keyboard
        val typing = if (idle) 0f else sin(t * 14f + phase) * 3f
        val shoulderY = headY + r * 1.4f
        drawLine(
            shirt, Offset(cx - r * 1.15f, shoulderY), Offset(cx - r * 0.6f, deskTop - 6f + typing),
            strokeWidth = r * 0.55f, cap = StrokeCap.Round,
        )
        drawLine(
            shirt, Offset(cx + r * 1.15f, shoulderY), Offset(cx + r * 0.6f, deskTop - 6f - typing),
            strokeWidth = r * 0.55f, cap = StrokeCap.Round,
        )
        drawCircle(skin, r * 0.3f, Offset(cx - r * 0.6f, deskTop - 6f + typing))
        drawCircle(skin, r * 0.3f, Offset(cx + r * 0.6f, deskTop - 6f - typing))
        // head + hair
        drawCircle(skin, r, Offset(cx, headY))
        drawArc(
            hair, startAngle = 180f, sweepAngle = 180f, useCenter = true,
            topLeft = Offset(cx - r, headY - r), size = Size(r * 2, r * 2),
        )
        // face
        val eyeY = headY + r * 0.1f
        if (idle) {
            drawLine(Color(0xFF222222), Offset(cx - r * 0.5f, eyeY), Offset(cx - r * 0.15f, eyeY), strokeWidth = 2f)
            drawLine(Color(0xFF222222), Offset(cx + r * 0.15f, eyeY), Offset(cx + r * 0.5f, eyeY), strokeWidth = 2f)
        } else {
            drawCircle(Color(0xFF222222), r * 0.1f, Offset(cx - r * 0.35f, eyeY))
            drawCircle(Color(0xFF222222), r * 0.1f, Offset(cx + r * 0.35f, eyeY))
        }
    }

    // ---- desk, keyboard, monitor ----
    val legBottom = y0 + ch * 0.74f
    drawRect(Color(0xFF6B4A2F), Offset(cx - deskW / 2 + 6f, deskTop + deskH), Size(6f, legBottom - deskTop - deskH))
    drawRect(Color(0xFF6B4A2F), Offset(cx + deskW / 2 - 12f, deskTop + deskH), Size(6f, legBottom - deskTop - deskH))
    drawRoundRect(Color(0xFF8B5E3C), Offset(cx - deskW / 2, deskTop), Size(deskW, deskH), CornerRadius(6f))

    val mw = cw * 0.32f
    val mh = ch * 0.17f
    val mx = cx - mw / 2
    val my = deskTop - mh - 4f
    drawRect(Color(0xFF4B5563), Offset(cx - 6f, deskTop - 6f), Size(12f, 6f)) // stand
    drawRoundRect(Color(0xFF111827), Offset(mx, my), Size(mw, mh), CornerRadius(5f))
    val glow = if (idle) 0.12f else 0.3f + 0.1f * sin(t * 3f + phase)
    drawRoundRect(
        Color(0xFF38BDF8).copy(alpha = glow),
        Offset(mx + 3f, my + 3f), Size(mw - 6f, mh - 6f), CornerRadius(3f),
    )
    w.icon?.let { icon ->
        val s = (min(mw, mh) * 0.75f).roundToInt()
        drawImage(
            image = icon,
            dstOffset = IntOffset((cx - s / 2f).roundToInt(), (my + (mh - s) / 2f).roundToInt()),
            dstSize = IntSize(s, s),
            alpha = if (idle) 0.45f else 1f,
        )
    }

    // ---- sleeping Zzz ----
    if (idle && leave == 0f) {
        val z = tm.measure("z", TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold))
        for (k in 0..2) {
            val f = (t * 0.6f + k / 3f) % 1f
            drawText(
                z,
                color = Color(0xFF6B7280),
                topLeft = Offset(cx + r * 1.6f + k * 7f, headY - r - f * 26f),
                alpha = 1f - f,
            )
        }
    }

    // ---- name tag ----
    val name = tm.measure(
        w.label,
        TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B2B2B)),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = (cw * 0.9f).toInt()),
    )
    val nameY = deskTop + deskH + ch * 0.17f
    drawText(name, topLeft = Offset(cx - name.size.width / 2f, nameY))

    val mins = ((now - w.lastUsed) / 60_000L).coerceAtLeast(0)
    val ago = if (mins < 60) "${mins}m ago" else "${mins / 60}h ago"
    val status = tm.measure(
        (if (idle) "napping · " else "working · ") + ago,
        TextStyle(fontSize = 11.sp, color = Color(0xFF6B7280)),
        maxLines = 1,
    )
    drawText(status, topLeft = Offset(cx - status.size.width / 2f, nameY + name.size.height))
}
