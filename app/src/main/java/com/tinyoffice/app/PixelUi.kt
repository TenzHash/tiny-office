package com.tinyoffice.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

object GameColors {
    val Bg = Color(0xFF0B0E17)
    val Panel = Color(0xFF161B2B)
    val Orange = Color(0xFFFFB000)
    val OrangeDark = Color(0xFFB36B00)
    val Text = Color(0xFFE8ECF6)
    val Muted = Color(0xFF8A94A6)
    val Green = Color(0xFF6EE06E)
    val Yellow = Color(0xFFF6C945)
    val Red = Color(0xFFE5554F)
    val Steel = Color(0xFF8A94A6)
    val EmptyBlock = Color(0xFF2A3140)
}

/** Rectangle with the four corner pixels cut off, for that chunky retro look. */
private fun DrawScope.cutRect(c: Color, x: Float, y: Float, w: Float, h: Float, u: Float) {
    drawRect(c, Offset(x + u, y), Size(w - 2 * u, h))
    drawRect(c, Offset(x, y + u), Size(w, h - 2 * u))
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    border: Color = GameColors.Orange,
    fill: Color = GameColors.Panel,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .drawBehind {
                val u = 3.dp.toPx()
                cutRect(border, 0f, 0f, size.width, size.height, u)
                cutRect(fill, u, u, size.width - 2 * u, size.height - 2 * u, u)
            }
            .padding(14.dp),
        content = content,
    )
}

@Composable
fun PixelButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = GameColors.Orange,
    shadow: Color = GameColors.OrangeDark,
    textColor: Color = Color(0xFF1B1200),
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .drawBehind {
                val u = 3.dp.toPx()
                cutRect(shadow, 0f, u, size.width, size.height - u, u)
                cutRect(color, 0f, if (pressed) u else 0f, size.width, size.height - u, u)
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.offset(y = if (pressed) 2.dp else (-1).dp),
        )
    }
}

@Composable
fun GameText(
    text: String,
    color: Color = GameColors.Text,
    size: Int = 12,
    modifier: Modifier = Modifier,
    bold: Boolean = true,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
}

/** Segmented "health bar" style meter showing how full the phone's RAM is. */
@Composable
private fun RamBar(usedFraction: Float, modifier: Modifier = Modifier) {
    val color = when {
        usedFraction < 0.6f -> GameColors.Green
        usedFraction < 0.8f -> GameColors.Yellow
        else -> GameColors.Red
    }
    Canvas(modifier.height(16.dp)) {
        val blocks = 24
        val gap = 2.dp.toPx()
        val bw = (size.width - gap * (blocks - 1)) / blocks
        val filled = (usedFraction.coerceIn(0f, 1f) * blocks).roundToInt()
        for (i in 0 until blocks) {
            drawRect(
                if (i < filled) color else GameColors.EmptyBlock,
                Offset(i * (bw + gap), 0f),
                Size(bw, size.height),
            )
        }
    }
}

@Composable
fun Hud(ram: RamInfo, staff: Int, modifier: Modifier = Modifier) {
    PixelPanel(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "TINY OFFICE",
                    color = GameColors.Orange,
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(shadow = Shadow(Color(0xFF7A3F00), Offset(4f, 4f), 0f)),
                    modifier = Modifier.weight(1f),
                )
                GameText("STAFF $staff", GameColors.Green, 12)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                GameText("RAM", GameColors.Text, 12)
                Spacer(Modifier.size(8.dp))
                RamBar(ram.usedFraction, Modifier.weight(1f))
            }
            GameText(
                "FREE ${gb(ram.availBytes)} / ${gb(ram.totalBytes)}",
                GameColors.Muted, 11,
            )
        }
    }
}

fun gb(bytes: Long) = "%.1f GB".format(bytes / 1_073_741_824.0)
