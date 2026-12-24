package io.github.waadarsh.expressivecharts.internal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun polar(center: Offset, radius: Float, degrees: Float): Offset {
    val r = degrees * PI.toFloat() / 180f
    return Offset(center.x + radius * cos(r), center.y + radius * sin(r))
}

private fun Path.arc(center: Offset, radius: Float, start: Float, sweep: Float) =
    arcTo(Rect(center, radius), start, sweep, false)

private fun Path.curve(control: Offset, end: Offset) = quadraticTo(control.x, control.y, end.x, end.y)

/** An annular sector with rounded corners, inset by [gap] pixels from its neighbours. */
internal fun sectorPath(
    center: Offset,
    outer: Float,
    inner: Float,
    start: Float,
    sweep: Float,
    gap: Float,
    corner: Float,
): Path {
    val path = Path()
    if (sweep >= 359.9f) {
        path.fillType = PathFillType.EvenOdd
        path.addOval(Rect(center, outer))
        if (inner > 0f) path.addOval(Rect(center, inner))
        return path
    }
    val toDeg = 180f / PI.toFloat()
    fun angle(length: Float, radius: Float) = length / radius * toDeg

    // Pad and corners are capped so that thin slices stay well formed.
    val padOuter = minOf(angle(gap / 2f, outer), sweep / 4f)
    val outerStart = start + padOuter
    val outerSweep = sweep - padOuter * 2
    val c = minOf(corner, (outer - inner) / 2f, outer * (outerSweep / toDeg) / 2.5f).coerceAtLeast(0f)
    val co = angle(c, outer)
    val outerEnd = outerStart + outerSweep

    path.moveTo(polar(center, outer, outerStart + co).x, polar(center, outer, outerStart + co).y)
    path.arc(center, outer, outerStart + co, outerSweep - co * 2)
    path.curve(polar(center, outer, outerEnd), polar(center, outer - c, outerEnd))

    if (inner <= 0f) {
        // Where the two inset edges meet, so the gap keeps one width all the way in.
        val half = sin(sweep / 2f / toDeg).coerceAtLeast(0.05f)
        val tip = polar(center, minOf(gap / 2f / half, outer / 2f), start + sweep / 2f)
        path.lineTo(tip.x, tip.y)
    } else {
        val padInner = minOf(angle(gap / 2f, inner), sweep / 3f)
        val innerStart = start + padInner
        val innerSweep = sweep - padInner * 2
        val ic = minOf(c, inner * (innerSweep / toDeg) / 2.5f)
        val ci = angle(ic, inner)
        val innerEnd = innerStart + innerSweep
        val a = polar(center, inner + ic, innerEnd)
        path.lineTo(a.x, a.y)
        path.curve(polar(center, inner, innerEnd), polar(center, inner, innerEnd - ci))
        path.arc(center, inner, innerEnd - ci, -(innerSweep - ci * 2))
        path.curve(polar(center, inner, innerStart), polar(center, inner + ic, innerStart))
    }
    val b = polar(center, outer - c, outerStart)
    path.lineTo(b.x, b.y)
    path.curve(polar(center, outer, outerStart), polar(center, outer, outerStart + co))
    path.close()
    return path
}

/** An arc whose radius ripples by [amplitude], with [waves] ripples per full turn. */
internal fun wavyArc(
    center: Offset,
    radius: Float,
    start: Float,
    sweep: Float,
    amplitude: Float,
    waves: Int,
    phase: Float,
): Path {
    val path = Path()
    if (sweep <= 0f) return path
    var d = 0f
    while (true) {
        val at = minOf(d, sweep)
        // Taper over half a wavelength at each end so caps sit on the true radius.
        val ramp = 180f / waves
        val taper = if (sweep >= 359.9f) 1f else (minOf(at, sweep - at) / ramp).coerceIn(0f, 1f)
        val wobble = amplitude * taper * sin((at / 360f * waves) * 2f * PI.toFloat() + phase)
        val p = polar(center, radius + wobble, start + at)
        if (d == 0f) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        if (d >= sweep) return path
        d += 2f
    }
}
