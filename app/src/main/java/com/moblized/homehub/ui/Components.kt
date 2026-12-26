package com.moblized.homehub.ui

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moblized.homehub.supplements.Form
import com.moblized.homehub.supplements.Schedule
import com.moblized.homehub.supplements.Slot
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun AppIcon(@DrawableRes id: Int, description: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    Icon(painterResource(id), description, modifier, tint)

/** A drawing of the supplement itself, in its color, on a soft tile. */
@Composable
fun PillTile(form: Form, color: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier.size(size).background(color.copy(alpha = if (isDark()) 0.22f else 0.2f), RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        // Paler parts need to stand out from the tile, which is light in one theme and dark in the other.
        val pale = lerp(color, Color.White, if (isDark()) 0.72f else 0.5f)
        Canvas(Modifier.size(size * 0.62f)) { drawForm(form, color, pale) }
    }
}

private fun DrawScope.drawForm(form: Form, color: Color, pale: Color) {
    val w = size.width
    val deep = lerp(color, Color.Black, 0.22f)
    val shine = Color.White.copy(alpha = 0.6f)
    when (form) {
        Form.CAPSULE -> rotate(-45f) {
            val h = w * 0.4f
            val top = (w - h) / 2
            val r = CornerRadius(h / 2)
            clipRect(right = w / 2) { drawRoundRect(color, Offset(0f, top), Size(w, h), r) }
            clipRect(left = w / 2) { drawRoundRect(pale, Offset(0f, top), Size(w, h), r) }
            drawLine(shine, Offset(h * 0.55f, top + h * 0.28f), Offset(w * 0.42f, top + h * 0.28f), h * 0.13f, StrokeCap.Round)
        }
        Form.TABLET -> {
            drawCircle(color, w * 0.42f)
            drawCircle(pale.copy(alpha = 0.45f), w * 0.33f)
            drawLine(deep, Offset(w * 0.27f, w * 0.5f), Offset(w * 0.73f, w * 0.5f), w * 0.06f, StrokeCap.Round)
        }
        Form.SOFTGEL -> rotate(-35f) {
            drawOval(color, Offset(0f, w * 0.22f), Size(w, w * 0.56f))
            drawOval(shine, Offset(w * 0.2f, w * 0.31f), Size(w * 0.36f, w * 0.13f))
        }
        Form.GUMMY -> {
            drawRoundRect(color, Offset(w * 0.1f, w * 0.14f), Size(w * 0.8f, w * 0.72f), CornerRadius(w * 0.26f))
            drawRoundRect(shine, Offset(w * 0.24f, w * 0.25f), Size(w * 0.3f, w * 0.11f), CornerRadius(w * 0.06f))
        }
        Form.SCOOP -> {
            drawArc(pale, 180f, 180f, true, Offset(w * 0.08f, w * 0.16f), Size(w * 0.56f, w * 0.6f))
            drawPath(
                Path().apply {
                    moveTo(0f, w * 0.46f); lineTo(w * 0.72f, w * 0.46f)
                    lineTo(w * 0.62f, w * 0.86f); lineTo(w * 0.1f, w * 0.86f); close()
                },
                color,
            )
            drawLine(deep, Offset(w * 0.7f, w * 0.52f), Offset(w * 0.96f, w * 0.52f), w * 0.1f, StrokeCap.Round)
        }
        Form.DROPS -> {
            drawPath(
                Path().apply {
                    moveTo(w * 0.5f, w * 0.02f)
                    cubicTo(w * 0.62f, w * 0.26f, w * 0.82f, w * 0.42f, w * 0.82f, w * 0.64f)
                    cubicTo(w * 0.82f, w * 0.84f, w * 0.68f, w * 0.97f, w * 0.5f, w * 0.97f)
                    cubicTo(w * 0.32f, w * 0.97f, w * 0.18f, w * 0.84f, w * 0.18f, w * 0.64f)
                    cubicTo(w * 0.18f, w * 0.42f, w * 0.38f, w * 0.26f, w * 0.5f, w * 0.02f)
                    close()
                },
                color,
            )
            drawOval(shine, Offset(w * 0.3f, w * 0.52f), Size(w * 0.13f, w * 0.24f))
        }
    }
}

/** 8:00 AM or 08:00, following the phone's 24-hour setting. */
@Composable
fun clock(minutes: Int): String {
    val pattern = if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm a"
    return LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern(pattern))
}

fun DayOfWeek.short(): String = getDisplayName(TextStyle.SHORT, Locale.getDefault())

/** "Morning and bedtime", "Midday on Mon, Wed, Fri" or "Paused". */
fun Schedule?.summary(): String {
    if (this == null || paused) return "Paused"
    val names = Slot.entries.filter { it in slots }.mapIndexed { i, s -> if (i == 0) s.label else s.label.lowercase() }
    val times = if (names.size == 1) names[0] else names.dropLast(1).joinToString(", ") + " and " + names.last()
    return if (days.size == 7) times else times + " on " + days.sorted().joinToString(", ") { it.short() }
}

fun daysLeftText(days: Int): String = when (days) {
    0 -> "Not enough for today"
    1 -> "1 day left"
    else -> "$days days left"
}
