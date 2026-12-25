package com.app.spacesaver.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.log10
import kotlin.random.Random

/**
 * The "space being cleaned" animation: a box packed with tiles, one tile per removed file (grouped
 * above 24 files). The removed files' tiles sit at random cells and vanish in a random order, sized by
 * file size; the rest then slide together. Used on the Result screen and in the Animation lab.
 *
 * [sizes] are the file sizes in the order the files vanish. [t] runs 0..1: the tiles vanish over the
 * first 80 % and the rest slide together over the last 20 %.
 */
@Composable
fun PackedGrid(sizes: List<Long>, t: Float, seed: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { if (sizes.isNotEmpty()) drawPackedGrid(sizes, t, seed, color) }
}

/** Files removed so far and their bytes at time [t]; adds up exactly to the total at the end. */
class GridProgress(val files: Int, val bytes: Long)

fun gridProgressAt(sizes: List<Long>, t: Float): GridProgress {
    val x = (t / 0.8f).coerceIn(0f, 1f) * sizes.size
    val whole = x.toInt().coerceAtMost(sizes.size)
    var bytes = 0L
    for (i in 0 until whole) bytes += sizes[i]
    if (whole < sizes.size) bytes += (sizes[whole] * (x - whole)).toLong()
    return GridProgress(whole, bytes)
}

/** Longer for more files or bigger totals, between about 1.2 s and 2.5 s. */
fun gridDurationMs(count: Int, bytes: Long): Int {
    val bySize = (log10(bytes / 1_000_000.0 + 1) / 3.0).coerceIn(0.0, 1.0)
    val byCount = (count / 60.0).coerceIn(0.0, 1.0)
    return (1200 + 1300 * maxOf(bySize, byCount)).toInt()
}

private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

private fun easeOut(f: Float): Float {
    val x = 1f - f.coerceIn(0f, 1f)
    return 1f - x * x * x
}

private fun DrawScope.drawPackedGrid(sizes: List<Long>, t: Float, seed: Int, fg: Color) {
    val cols = 8
    val rows = 5
    val cells = cols * rows
    val n = sizes.size
    val tiles = minOf(n, 24)
    val group = n.toFloat() / tiles
    val x = (t / 0.8f).coerceIn(0f, 1f) * n
    val pad = 20.dp.toPx()
    val cw = (size.width - 2 * pad) / cols
    val ch = (size.height - 2 * pad) / rows
    val slide = easeOut((t - 0.8f) / 0.2f)
    val maxSize = sizes.max().coerceAtLeast(1L).toFloat()

    fun center(cell: Float): Offset {
        // cell may be fractional while sliding; interpolate between whole cells.
        val c = cell.toInt()
        val f = cell - c
        val a = Offset(pad + (c % cols + 0.5f) * cw, pad + (c / cols + 0.5f) * ch)
        val nc = c + 1
        val b = Offset(pad + (nc % cols + 0.5f) * cw, pad + (nc / cols + 0.5f) * ch)
        return Offset(lerp(a.x, b.x, f), lerp(a.y, b.y, f))
    }

    // Random cells in a random order: the first `tiles` of a shuffled list of all cells.
    val removedCells = (0 until cells).shuffled(Random(seed)).take(tiles)
    val removedSet = removedCells.toSet()
    var kept = 0
    for (c in 0 until cells) {
        if (c in removedSet) continue
        val from = Offset(pad + (c % cols + 0.5f) * cw, pad + (c / cols + 0.5f) * ch)
        val to = center(kept.toFloat())
        val p = Offset(lerp(from.x, to.x, slide), lerp(from.y, to.y, slide))
        val s = minOf(cw, ch) * 0.74f
        drawRoundRect(fg, Offset(p.x - s / 2, p.y - s / 2), Size(s, s), CornerRadius(6.dp.toPx()), alpha = 0.45f)
        kept++
    }
    removedCells.forEachIndexed { j, cell ->
        val p = ((x - j * group) / group).coerceIn(0f, 1f)
        if (p >= 1f) return@forEachIndexed
        val sizeIdx = (j * group).toInt().coerceAtMost(n - 1)
        val factor = 0.55f + 0.45f * (sizes[sizeIdx] / maxSize)
        val s = minOf(cw, ch) * 0.9f * factor * (1f - p)
        val c = center(cell.toFloat())
        drawRoundRect(fg, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(6.dp.toPx()), alpha = 1f - p)
    }
}
