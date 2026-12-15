package com.tinyoffice.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ---- layout, in logical pixels (see Pen) ----
private const val COLS = 2
private const val WALL_H = 30
private const val CELL_H = 62
private const val TARGET_LOGICAL_W = 110f
private const val LEAVE_SECONDS = 1.1f
private const val IDLE_AFTER_MS = 10 * 60_000L

// ---- palette ----
private val FLOOR_A = Color(0xFFA9CADB)
private val FLOOR_B = Color(0xFF93B8CC)
private val FLOOR_LINE = Color(0xFF7FA3B8)
private val WALL = Color(0xFFE7E6EE)
private val WALL_LINE = Color(0xFFCFCFDC)
private val WALL_TOP = Color(0xFFB9BAC9)
private val BASE = Color(0xFF56657A)
private val BASE_HI = Color(0xFF7488A0)
private val BASE_DARK = Color(0xFF3A4656)

private val DESK_O = Color(0xFF6E3A27)
private val DESK_TOP = Color(0xFFE9A573)
private val DESK_HI = Color(0xFFF6C297)
private val DESK_FRONT = Color(0xFFC87A4E)
private val DESK_DARK = Color(0xFF9C5A39)
private val DESK_SHADOW = Color(0xFF7F482F)
private val KEYBOARD = Color(0xFFE8E8EE)
private val KEYS = Color(0xFFAEB2C0)
private val GOLD = Color(0xFFF2C230)

private val MON_O = Color(0xFF1E2233)
private val MON_F = Color(0xFF3A4259)
private val SCREEN_ON = Color(0xFF2B6FA8)
private val SCREEN_OFF = Color(0xFF10131E)
private val LED_ON = Color(0xFF5CE05C)
private val LED_IDLE = Color(0xFFF2A93B)

private val PLATE_BORDER = Color(0xFFFFB000)
private val PLATE_FILL = Color(0xFF161B2B)
private val TEXT_WORKING = Color(0xFF6EE06E)
private val TEXT_NAPPING = Color(0xFFF2A93B)

internal fun pixelUnit(widthPx: Float) = max(3, (widthPx / TARGET_LOGICAL_W).roundToInt())

/**
 * The office as a pixel-art scene: wall with props, checkered floor, one desk per app.
 *
 * @param leaveStart pkg -> clock time when that worker started walking out.
 * @param clock seconds since the screen started; read only while drawing so the
 *              animation never recomposes the whole screen.
 * @param minHeight the visible height, so the floor always fills the screen.
 */
@Composable
fun OfficeCanvas(
    workers: List<Worker>,
    leaveStart: Map<String, Float>,
    clock: State<Float>,
    minHeight: Dp,
    onTap: (Worker) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val unit = pixelUnit(constraints.maxWidth.toFloat())
        val rows = max(1, (workers.size + COLS - 1) / COLS)
        val heightPx = max((WALL_H + rows * CELL_H + 8) * unit, with(density) { minHeight.roundToPx() })

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { heightPx.toDp() })
                .pointerInput(workers, unit) {
                    detectTapGestures { o ->
                        val lw = size.width / unit
                        val gx = (size.width - lw * unit) / 2
                        val cellW = lw / COLS
                        val lx = (o.x - gx) / unit
                        val ly = o.y / unit - WALL_H
                        if (lx < 0f || ly < 0f) return@detectTapGestures
                        val col = (lx / cellW).toInt()
                        val row = (ly / CELL_H).toInt()
                        val index = row * COLS + col
                        if (col < COLS && index in workers.indices) onTap(workers[index])
                    }
                }
        ) {
            val t = clock.value
            val lw = (size.width / unit).toInt()
            val gx = ((size.width - lw * unit) / 2).toInt()
            val pen = Pen(this, unit.toFloat(), gx.toFloat())
            val logicalH = (size.height / unit).toInt() + 1

            drawRect(FLOOR_A) // also fills the thin side gutters
            drawFloor(pen, lw, logicalH)
            drawWall(pen, lw)

            val cellW = lw / COLS
            workers.forEachIndexed { i, w ->
                val leave = leaveStart[w.pkg]?.let { ((t - it) / LEAVE_SECONDS).coerceIn(0f, 1f) } ?: 0f
                drawWorker(
                    pen, w, col = i % COLS,
                    cx0 = (i % COLS) * cellW, cy0 = WALL_H + (i / COLS) * CELL_H,
                    cellW = cellW, t = t, leave = leave, tm = measurer,
                )
            }
        }
    }
}

private fun drawFloor(pen: Pen, lw: Int, logicalH: Int) {
    val tilesY = (logicalH - WALL_H) / 8 + 1
    val tilesX = lw / 8 + 1
    for (ty in 0 until tilesY) for (tx in 0 until tilesX) {
        if ((tx + ty) % 2 == 1) pen.rect(tx * 8, WALL_H + ty * 8, 8, 8, FLOOR_B)
    }
    for (ty in 0 until tilesY) pen.rect(-1, WALL_H + ty * 8, lw + 2, 1, FLOOR_LINE)
    for (tx in 0 until tilesX) pen.rect(tx * 8, WALL_H, 1, logicalH - WALL_H, FLOOR_LINE)
}

private class WallItem(val name: String, val rows: List<String>, val mountedY: Int? = null)

private fun drawWall(pen: Pen, lw: Int) {
    pen.rect(-1, 0, lw + 2, WALL_H, WALL)
    pen.rect(-1, 0, lw + 2, 2, WALL_TOP)
    var x = 14
    while (x < lw) {
        pen.rect(x, 2, 1, WALL_H - 6, WALL_LINE)
        x += 14
    }
    pen.rect(-1, WALL_H - 4, lw + 2, 3, BASE)
    pen.rect(-1, WALL_H - 4, lw + 2, 1, BASE_HI)
    pen.rect(-1, WALL_H - 1, lw + 2, 1, BASE_DARK)

    val items = listOf(
        WallItem("plant", Sprites.PLANT),
        WallItem("cabinet", Sprites.CABINET),
        WallItem("poster", Sprites.POSTER, mountedY = 7),
        WallItem("cooler", Sprites.COOLER),
        WallItem("clock", Sprites.CLOCK, mountedY = 6),
        WallItem("printer", Sprites.PRINTER),
    )
    val total = items.sumOf { it.rows[0].length }
    val gap = ((lw - 6 - total) / (items.size - 1)).coerceAtLeast(2)
    var ix = 3
    for (item in items) {
        val y = item.mountedY ?: (WALL_H + 1 - item.rows.size)
        pen.sprite(PixelArt.decor(item.name, item.rows), ix, y)
        ix += item.rows[0].length + gap
    }
}

private fun DrawScope.drawWorker(
    pen: Pen, w: Worker, col: Int,
    cx0: Int, cy0: Int, cellW: Int,
    t: Float, leave: Float, tm: TextMeasurer,
) {
    val now = System.currentTimeMillis()
    val idle = now - w.lastUsed > IDLE_AFTER_MS
    val leaving = leave > 0f
    val seed = abs(w.pkg.hashCode())
    val look = PixelArt.look(w.pkg)

    val deskX = cx0 + (cellW - 40) / 2
    val deskY = cy0 + 20
    val bustX = deskX + 4

    // props next to the desk (drawn first so the desk covers them)
    when (seed % 3) {
        0 -> pen.sprite(PixelArt.decor("plant", Sprites.PLANT), if (col == 0) cx0 - 2 else cx0 + cellW - 8, cy0 + 27)
        1 -> pen.sprite(PixelArt.decor("bin", Sprites.BIN), if (col == 0) cx0 + 1 else cx0 + cellW - 7, cy0 + 33)
    }

    // chair + worker
    pen.sprite(PixelArt.decor("chair", Sprites.CHAIR), bustX, cy0 + 9)
    if (!leaving) {
        val bob = if (idle) (if ((t * 1.2f).toInt() % 2 == 0) 2 else 3)
        else (if ((t * 3f + seed % 7).toInt() % 2 == 0) 0 else 1)
        pen.sprite(if (idle) look.bustAsleep else look.bust, bustX, cy0 + 8 + bob)
    }

    // desk
    pen.rect(deskX, deskY, 40, 1, DESK_O)
    pen.rect(deskX, deskY + 1, 40, 6, DESK_TOP)
    pen.rect(deskX + 1, deskY + 1, 38, 1, DESK_HI)
    pen.rect(deskX, deskY + 7, 40, 1, DESK_O)
    pen.rect(deskX + 1, deskY + 8, 38, 11, DESK_FRONT)
    pen.rect(deskX, deskY + 8, 1, 11, DESK_O)
    pen.rect(deskX + 39, deskY + 8, 1, 11, DESK_O)
    pen.rect(deskX, deskY + 19, 40, 1, DESK_O)
    pen.rect(deskX + 3, deskY + 9, 16, 10, DESK_SHADOW)
    pen.rect(deskX + 22, deskY + 10, 14, 7, DESK_DARK)
    pen.rect(deskX + 23, deskY + 11, 12, 5, DESK_FRONT)
    pen.rect(deskX + 28, deskY + 13, 2, 1, GOLD)

    // keyboard + typing hands
    pen.rect(deskX + 6, deskY + 3, 10, 3, KEYBOARD)
    pen.rect(deskX + 7, deskY + 4, 8, 1, KEYS)
    if (!leaving) {
        val h = if (idle) 0 else (t * 8f).toInt() % 2
        pen.rect(deskX + 7, deskY + 2 + h, 2, 2, look.skin)
        pen.rect(deskX + 11, deskY + 3 - h, 2, 2, look.skin)
    }

    // monitor showing the app's icon, pixelated
    val mx = deskX + 22
    val my = deskY - 12
    pen.rect(mx, my, 16, 13, MON_O)
    pen.rect(mx + 1, my + 1, 14, 11, MON_F)
    pen.rect(mx + 2, my + 2, 12, 9, if (idle) SCREEN_OFF else SCREEN_ON)
    val icon = w.icon
    if (icon != null) {
        pen.sprite(icon, mx + 4, my + 2, alpha = if (idle) 0.35f else 1f)
    } else {
        pen.rect(mx + 4, my + 2, 8, 8, Color.hsv((seed % 360).toFloat(), 0.5f, 0.9f))
    }
    if (!idle) {
        val line = (t * 8f).toInt() % 9
        pen.rect(mx + 2, my + 2 + line, 12, 1, Color.White.copy(alpha = 0.16f))
    }
    pen.rect(mx + 12, my + 11, 2, 1, if (idle) LED_IDLE else LED_ON)
    pen.rect(mx + 6, my + 13, 4, 2, MON_O)
    pen.rect(mx + 4, my + 15, 8, 1, MON_O)

    // sleeping Zzz
    if (idle && !leaving) {
        val z = PixelArt.decor("z", Sprites.Z)
        for (k in 0..2) {
            val f = (t * 0.5f + k / 3f) % 1f
            pen.sprite(z, bustX + 13 + k * 3, cy0 + 6 - (f * 14).toInt(), alpha = 1f - f)
        }
    }

    // walking out the door
    if (leaving) {
        val p = ((leave - 0.15f) / 0.85f).coerceIn(0f, 1f)
        val img = if ((t * 9f).toInt() % 2 == 0) look.walkA else look.walkB
        val x = bustX - (p * (bustX + 24)).toInt()
        pen.sprite(img, x, cy0 + 20)
    }

    // name plate
    val px = cx0 + (cellW - 46) / 2
    val py = deskY + 21
    pen.rect(px + 1, py, 44, 12, PLATE_BORDER)
    pen.rect(px, py + 1, 46, 10, PLATE_BORDER)
    pen.rect(px + 2, py + 1, 42, 10, PLATE_FILL)
    pen.rect(px + 1, py + 2, 44, 8, PLATE_FILL)

    val unit = pen.unit
    val maxW = (42 * unit).toInt()
    val name = tm.measure(
        w.label.uppercase(),
        TextStyle(
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = 11.sp, color = Color.White,
        ),
        overflow = TextOverflow.Ellipsis, maxLines = 1,
        constraints = Constraints(maxWidth = maxW),
    )
    val mins = ((now - w.lastUsed) / 60_000L).coerceAtLeast(0)
    val ago = if (mins < 60) "${mins}M" else "${mins / 60}H"
    val statusText = when {
        leaving -> "BYE!"
        idle -> "ZZZ · $ago"
        else -> "WORKING · $ago"
    }
    val status = tm.measure(
        statusText,
        TextStyle(
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = 9.sp, color = if (idle && !leaving) TEXT_NAPPING else TEXT_WORKING,
        ),
        overflow = TextOverflow.Clip, maxLines = 1,
        constraints = Constraints(maxWidth = maxW),
    )
    val centerX = pen.px(px + 23)
    val top = py * unit + (12 * unit - name.size.height - status.size.height) / 2f
    drawText(name, topLeft = Offset(centerX - name.size.width / 2f, top))
    drawText(status, topLeft = Offset(centerX - status.size.width / 2f, top + name.size.height))
}
