package com.tinyoffice.app

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt

/** How one worker looks: a few colors picked from the app's package name. */
class Look(
    val bust: ImageBitmap,
    val bustAsleep: ImageBitmap,
    val walkA: ImageBitmap,
    val walkB: ImageBitmap,
    val skin: Color,
)

object PixelArt {
    private val bitmaps = HashMap<String, ImageBitmap>()
    private val looks = HashMap<String, Look>()

    private fun c(v: Long) = v.toInt()

    // hair, skin + skin shade, shirt + shirt shade, pants
    private val HAIR = listOf(0xFF2B1B10, 0xFF5A3825, 0xFFB5651D, 0xFF1C1C1C, 0xFFD9A441, 0xFF8B2E2E)
    private val SKIN = listOf(
        0xFFF6D2B0 to 0xFFE0A98A, 0xFFE0AC84 to 0xFFC58A62,
        0xFFC68642 to 0xFFA66A2F, 0xFF8D5524 to 0xFF6B3C16,
    )
    private val SHIRT = listOf(
        0xFFE5554F to 0xFFB53A36, 0xFF4FA3E0 to 0xFF2E78B5, 0xFF5CCB5F to 0xFF3A9A3D,
        0xFFF6C945 to 0xFFC9A02A, 0xFFB26AD9 to 0xFF8C47B0, 0xFFF28C38 to 0xFFC46A1F,
        0xFF3B4C7A to 0xFF28365A,
    )
    private val PANTS = listOf(0xFF3A4660, 0xFF4B4B55, 0xFF5A3D2B)

    /** Turns a sprite map into a bitmap (cached). '.' and unknown characters stay transparent. */
    fun bitmap(key: String, rows: List<String>, palette: Map<Char, Int>): ImageBitmap =
        bitmaps.getOrPut(key) {
            val h = rows.size
            val w = rows[0].length
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            for (y in 0 until h) for (x in 0 until w) {
                palette[rows[y][x]]?.let { bmp.setPixel(x, y, it) }
            }
            bmp.asImageBitmap()
        }

    fun decor(name: String, rows: List<String>): ImageBitmap =
        bitmap("decor:$name", rows, Sprites.DECOR_PALETTE)

    fun look(pkg: String): Look = looks.getOrPut(pkg) {
        val seed = abs(pkg.hashCode())
        val style = (seed / 3) % Sprites.BUSTS.size
        val skin = SKIN[(seed / 11) % SKIN.size]
        val shirt = SHIRT[(seed / 13) % SHIRT.size]
        val palette = Sprites.WORKER_FIXED + mapOf(
            'h' to c(HAIR[(seed / 5) % HAIR.size]),
            's' to c(skin.first), 'S' to c(skin.second),
            't' to c(shirt.first), 'T' to c(shirt.second),
            'p' to c(PANTS[(seed / 17) % PANTS.size]),
        )
        val asleep = palette + ('e' to c(skin.second)) // closed eyes
        Look(
            bust = bitmap("bust:$pkg", Sprites.BUSTS[style], palette),
            bustAsleep = bitmap("sleep:$pkg", Sprites.BUSTS[style], asleep),
            walkA = bitmap("walkA:$pkg", Sprites.WALK_A[style], palette),
            walkB = bitmap("walkB:$pkg", Sprites.WALK_B[style], palette),
            skin = Color(skin.first),
        )
    }
}

/**
 * Draws in "logical pixels": one logical pixel = [unit] real pixels (a whole number),
 * so every sprite and rectangle stays crisp.
 */
class Pen(private val scope: DrawScope, val unit: Float, private val gx: Float) {
    fun rect(x: Int, y: Int, w: Int, h: Int, color: Color) {
        scope.drawRect(color, Offset(gx + x * unit, y * unit), Size(w * unit, h * unit))
    }

    fun sprite(img: ImageBitmap, x: Int, y: Int, alpha: Float = 1f) {
        scope.drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset((gx + x * unit).roundToInt(), (y * unit).roundToInt()),
            dstSize = IntSize((img.width * unit).roundToInt(), (img.height * unit).roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.None, // no smoothing: keep the pixels sharp
        )
    }

    /** Real-pixel position of a logical coordinate (for text). */
    fun px(x: Int) = gx + x * unit
}
