package com.aboni.n2kRouter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.aboni.marine.ui.theme.Marine
import com.aboni.marine.ui.theme.current
import com.aboni.n2kRouter.Calibration
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val DIAL_STEP = 2

/** A point at [radius] from [c], [deg] clockwise from the bow (up). */
private fun polar(c: Offset, radius: Float, deg: Float): Offset {
    val a = Math.toRadians(deg.toDouble())
    return Offset(c.x + radius * sin(a).toFloat(), c.y - radius * cos(a).toFloat())
}

/**
 * The wind dial: starboard and port sectors, a tick every 2°, labels every 30°, then the three needles (raw, smoothed,
 * output). The raw needle's inner line shows the ellipse error; [calibration] marks the angles covered so far.
 * A null angle hides its needle.
 */
@Composable
fun WindDial(
    raw: Double?,
    smooth: Double?,
    output: Double?,
    ellipse: Double?,
    calibration: Calibration?,
    modifier: Modifier = Modifier,
) {
    val dialColor = Marine.colors.label
    val labelStyle = Marine.type.label.copy(color = dialColor)
    val starboard = WindColors.starboard.current()
    val port = WindColors.port.current()
    val needle = WindColors.needle.current()
    val smoothNeedle = WindColors.smoothNeedle.current()
    val outputNeedle = WindColors.outputNeedle.current()
    val calibColor = WindColors.calibrating.current()
    val measurer = rememberTextMeasurer()
    Spacer(
        modifier
            .semantics { contentDescription = "Wind dial" }
            .drawWithCache {
                val c = Offset(size.width / 2f, size.height / 2f)
                // As large as fits: each degree label sits just outside the ticks (which end at 1.1 r) and must stay
                // inside the canvas, per axis.
                val texts = (0 until 360 step 30).map { i ->
                    i to measurer.measure((if (i > 180) 360 - i else i).toString(), labelStyle)
                }
                val edge = 1.dp.toPx()
                val gap = 3.dp.toPx()
                // Distance from the tick ends to the label centre: half the label's extent along its direction, plus a gap.
                fun pad(i: Int, t: TextLayoutResult): Float {
                    val rad = Math.toRadians(i.toDouble())
                    return abs(sin(rad)).toFloat() * t.size.width / 2f + abs(cos(rad)).toFloat() * t.size.height / 2f + gap
                }
                var r = min(size.width, size.height) / 2f
                texts.forEach { (i, t) ->
                    val rad = Math.toRadians(i.toDouble())
                    val s = abs(sin(rad)).toFloat()
                    val co = abs(cos(rad)).toFloat()
                    val p = pad(i, t)
                    if (s > 0.01f) r = min(r, ((size.width / 2f - t.size.width / 2f - edge) / s - p) / 1.1f)
                    if (co > 0.01f) r = min(r, ((size.height / 2f - t.size.height / 2f - edge) / co - p) / 1.1f)
                }
                val thin = 1.5.dp.toPx()
                // Every 30° tick is drawn thicker, so they go in a path of their own.
                fun tickPath(major: Boolean) = Path().apply {
                    for (i in 0 until 360 step DIAL_STEP) {
                        if ((i % 30 == 0) != major) continue
                        val inner = when {
                            i % 30 == 0 -> r * 0.9f
                            i % 10 == 0 -> r * 0.95f
                            else -> r
                        }
                        val a = polar(c, inner, i.toFloat())
                        val b = polar(c, r * 1.1f, i.toFloat())
                        moveTo(a.x, a.y)
                        lineTo(b.x, b.y)
                    }
                }
                val ticks = tickPath(major = false)
                val majorTicks = tickPath(major = true)
                val majorStroke = 3.dp.toPx()
                val labels = texts.map { (i, t) ->
                    val p = polar(c, r * 1.1f + pad(i, t), i.toFloat())
                    t to Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f)
                }
                val sectorR = r * 0.95f
                val sectorTopLeft = Offset(c.x - sectorR, c.y - sectorR)
                val sectorSize = Size(sectorR * 2, sectorR * 2)
                val sectorStroke = Stroke(4.dp.toPx())
                onDrawBehind {
                    // Cross hair, broken around the centre.
                    drawLine(dialColor, Offset(0f, c.y), Offset(c.x - r * 0.5f, c.y), thin)
                    drawLine(dialColor, Offset(c.x + r * 0.5f, c.y), Offset(size.width, c.y), thin)
                    drawLine(dialColor, Offset(c.x, 0f), Offset(c.x, c.y - r * 0.5f), thin)
                    drawLine(dialColor, Offset(c.x, c.y + r * 0.5f), Offset(c.x, size.height), thin)
                    // Arcs start at 3 o'clock and go clockwise: starboard is 30°..150° off the bow on the right.
                    drawArc(starboard, 300f, 120f, false, sectorTopLeft, sectorSize, style = sectorStroke)
                    drawArc(port, 120f, 120f, false, sectorTopLeft, sectorSize, style = sectorStroke)
                    drawPath(ticks, dialColor, style = Stroke(thin))
                    drawPath(majorTicks, dialColor, style = Stroke(majorStroke))
                    drawCircle(dialColor, r * 0.8f, c, style = Stroke(thin))
                    labels.forEach { (t, at) -> drawText(t, topLeft = at) }

                    calibration?.let { cal ->
                        for (i in 0 until 360 step DIAL_STEP) {
                            if (!cal.isAngleOk(i.toDouble())) continue
                            drawLine(calibColor, polar(c, r * 1.05f, i.toFloat()), polar(c, r * 1.08f, i.toFloat()), 4.dp.toPx())
                        }
                    }
                    raw?.let { drawNeedle(needle, it, r, ellipse, dialColor, thin) }
                    smooth?.let { drawNeedle(smoothNeedle, it, r, null, dialColor, thin) }
                    output?.let { drawNeedle(outputNeedle, it, r, null, dialColor, thin) }
                }
            }
    )
}

private fun DrawScope.drawNeedle(color: Color, angle: Double, r: Float, err: Double?, errColor: Color, thin: Float) {
    val c = center
    rotate(angle.toFloat(), c) {
        val p = Path().apply {
            moveTo(c.x, c.y - r)
            lineTo(c.x - r * 0.03f, c.y - r * 1.08f)
            lineTo(c.x + r * 0.03f, c.y - r * 1.08f)
            close()
        }
        drawPath(p, color, style = Stroke(6.dp.toPx()))
        if (err != null && err > 0.0) {
            drawLine(errColor, Offset(c.x, c.y - r * 0.8f * err.toFloat()), Offset(c.x, c.y - r * 0.8f), thin)
        }
    }
}

/** Draws [content] clipped to a pill filling the canvas, then frames it like an OutlinedButton: 1dp in [frame]. */
private fun DrawScope.inPill(frame: Color, content: DrawScope.() -> Unit) {
    val stroke = 1.dp.toPx()
    val radius = size.height / 2
    clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(radius))) }, block = content)
    drawRoundRect(
        frame, Offset(stroke / 2, stroke / 2), Size(size.width - stroke, size.height - stroke),
        CornerRadius(radius - stroke / 2), Stroke(stroke),
    )
}

/**
 * An ADC reading on 0..[max] with its calibrated [low]..[high] range shaded, and a line at each end of the [candidate]
 * range being recorded.
 */
@Composable
fun RangeBar(value: Int?, low: Int?, high: Int?, max: Int, modifier: Modifier = Modifier, candidate: IntRange? = null) {
    val frame = Marine.colors.divider
    val range = Marine.colors.primary.copy(alpha = 0.45f)
    val marker = WindColors.needle.current()
    val candidateColor = WindColors.calibrating.current()
    Canvas(modifier) {
        val w = size.width
        inPill(frame) {
            if (low != null && high != null) {
                drawRect(range, Offset(w * low / max, 0f), Size(w * (high - low).coerceAtLeast(0) / max, size.height))
            }
            candidate?.let {
                for (bound in listOf(it.first, it.last)) {
                    val x = w * bound / max
                    drawLine(candidateColor, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
                }
            }
            value?.let {
                val x = w * it / max
                drawLine(marker, Offset(x, 0f), Offset(x, size.height), 4.dp.toPx())
            }
        }
    }
}

/**
 * Calibration coverage over 0..360° from left to right, and the current [angle]. Covered angles turn to the
 * "calibrated" colour once the score is reached ([inScore]).
 */
@Composable
fun CalibrationStrip(calibration: Calibration?, angle: Double?, inScore: Boolean, modifier: Modifier = Modifier) {
    val frame = Marine.colors.divider
    val covered = if (inScore) WindColors.calibrated.current() else WindColors.calibrating.current()
    val marker = WindColors.needle.current()
    Canvas(modifier) {
        // Keep 0° and 360° on the straight part, clear of the rounded ends.
        val x0 = size.height / 2
        val w = size.width - 2 * x0
        val inset = size.height * 0.2f
        inPill(frame) {
            calibration?.let { cal ->
                for (i in 0 until 360 step DIAL_STEP) {
                    if (!cal.isAngleOk(i.toDouble())) continue
                    val x = x0 + w * i / 360f
                    drawLine(covered, Offset(x, inset), Offset(x, size.height - inset), 3.dp.toPx())
                }
            }
            angle?.let {
                val x = x0 + w * (it.toFloat() / 360f)
                drawLine(marker, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
            }
        }
    }
}
