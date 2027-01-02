package eu.kanade.tachiyomi.data.coil

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Content bounds, right and bottom exclusive. */
data class ContentBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

private const val INK_DELTA = 24
private const val EDGE_INSET = 2
private const val MAX_ANALYSIS_WIDTH = 1200

private class Box(var left: Int, var top: Int, var right: Int, var bottom: Int, var area: Int, var parts: Int = 1) {
    val width get() = right - left + 1
    val height get() = bottom - top + 1

    fun near(other: Box, gap: Int) =
        other.left - right <= gap && left - other.right <= gap &&
            other.top - bottom <= gap && top - other.bottom <= gap

    fun add(other: Box) {
        left = min(left, other.left)
        top = min(top, other.top)
        right = max(right, other.right)
        bottom = max(bottom, other.bottom)
        area += other.area
        parts += other.parts
    }
}

/** Merges marks closer than [gap] to each other. */
private fun join(marks: List<Box>, gap: Int): List<Box> {
    val groups = mutableListOf<Box>()
    for (mark in marks) {
        val group = Box(mark.left, mark.top, mark.right, mark.bottom, mark.area, mark.parts)
        do {
            val near = groups.filter { group.near(it, gap) }
            near.forEach(group::add)
            groups.removeAll(near)
        } while (near.isNotEmpty())
        groups += group
    }
    return groups
}

/**
 * Finds the bounds of a page's artwork on a plain background of any gray level, ignoring a small
 * line of text (a source watermark) in the right margin. Returns null when nothing should be cut.
 *
 * [luma] returns the 0..255 brightness of a source pixel.
 */
fun findContentBounds(width: Int, height: Int, luma: (x: Int, y: Int) -> Int): ContentBounds? {
    if (width < 16 || height < 16) return null
    val step = (width + MAX_ANALYSIS_WIDTH - 1) / MAX_ANALYSIS_WIDTH
    val w = width / step
    val h = height / step

    // Background: the most common brightness on a ring just inside the page. The outermost
    // pixels are skipped, as a dark hairline there would outvote a plain margin
    val histogram = IntArray(256)
    for (x in EDGE_INSET until width - EDGE_INSET) {
        histogram[luma(x, EDGE_INSET)]++
        histogram[luma(x, height - 1 - EDGE_INSET)]++
    }
    for (y in EDGE_INSET until height - EDGE_INSET) {
        histogram[luma(EDGE_INSET, y)]++
        histogram[luma(width - 1 - EDGE_INSET, y)]++
    }
    val background = histogram.indices.maxBy { histogram[it] }

    // A cell is ink if any of its pixels is, so thin lines survive the shrinking
    val ink = BooleanArray(w * h) { i ->
        val x0 = i % w * step
        val y0 = i / w * step
        (0 until step).any { dy -> (0 until step).any { dx -> abs(luma(x0 + dx, y0 + dy) - background) > INK_DELTA } }
    }
    val marked = ink.copyOf()

    // Dense rows are kept connected to other dense rows, but not to sparse marks immediately
    // above or below them. This prevents a small margin watermark touching a panel edge from
    // becoming part of the panel's large connected component.
    val denseRows = BooleanArray(h) { y ->
        (0 until w).count { x -> ink[y * w + x] } > w / 2
    }

    // 8-connected components, with a boundary between sparse and page-wide rows
    val boxes = mutableListOf<Box>()
    val stack = IntArray(w * h)
    for (start in ink.indices) {
        if (!ink[start]) continue
        ink[start] = false
        var size = 0
        stack[size++] = start
        val box = Box(start % w, start / w, start % w, start / w, 0)
        while (size > 0) {
            val i = stack[--size]
            val x = i % w
            val y = i / w
            box.add(Box(x, y, x, y, 1, 0))
            for (ny in max(0, y - 1)..min(h - 1, y + 1)) {
                if (ny != y && denseRows[ny] != denseRows[y]) continue
                for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                    val n = ny * w + nx
                    if (ink[n]) {
                        ink[n] = false
                        stack[size++] = n
                    }
                }
            }
        }
        // Drop dust and compression noise
        // Also drop hairlines along the very edge, left over from scanning or resizing
        val edgeLine = (box.width <= 2 && (box.left == 0 || box.right == w - 1)) ||
            (box.height <= 2 && (box.top == 0 || box.bottom == h - 1))
        if (box.area >= 4 && !edgeLine) boxes += box
    }

    // Join small marks into text lines. Large shapes stay apart.
    val glyph = w * 4 / 100
    val (small, large) = boxes.partition { it.width <= glyph && it.height <= glyph }
    val groups = join(small, w / 100)

    // A source watermark ends at the very edge of the page. Test where it ends, not only where
    // it starts: a stray mark joined to its left must not disqualify it
    // Some sources print theirs sideways, hugging the left or right edge of the page
    // A logo breaks into several shapes, so join what is in each edge strip before judging it
    val inStrips = (large + groups).filter {
        it.width <= w * 5 / 100 && (it.right <= w * 7 / 100 || it.left >= w * 93 / 100)
    }
    val sideways = join(inStrips, w / 100).filter {
        (it.left <= w * 3 / 100 || it.right >= w * 97 / 100) && it.height in it.width * 2..w * 18 / 100
    }
    val horizontal = groups.filter {
        it.left >= w * 80 / 100 &&
            it.right >= w * 95 / 100 &&
            it.height <= glyph &&
            it.width in it.height * 2..w * 15 / 100 &&
            it.parts >= 2
    }
    val ignored = horizontal + sideways

    // Ignore only the detected text line, including a little space to its left.
    for (line in ignored) {
        for (y in line.top..line.bottom) {
            for (x in max(0, line.left - glyph * 2)..line.right) marked[y * w + x] = false
        }
    }

    var minX = w
    var minY = h
    var maxX = -1
    var maxY = -1
    // The side edges of everything above the bottom corners, where slanted logos are stamped
    val logoSize = w * 13 / 100
    var upperMinX = w
    var upperMaxX = -1
    for (box in large + groups - ignored.toSet()) {
        for (y in box.top..box.bottom) {
            for (x in box.left..box.right) {
                if (!marked[y * w + x]) continue
                minX = min(minX, x)
                minY = min(minY, y)
                maxX = max(maxX, x)
                maxY = max(maxY, y)
                if (y < h - logoSize) {
                    upperMinX = min(upperMinX, x)
                    upperMaxX = max(upperMaxX, x)
                }
            }
        }
    }
    if (maxX < 0) return null

    // A slanted logo may overlap the panel border, so it cannot be told apart by its shape alone.
    // Look at what sticks out past the artwork in a bottom corner: a diagonal band leaves two
    // opposite corners of its box empty, which panels and most drawings do not
    fun isLogo(columns: IntRange, rising: Boolean): Boolean {
        var x0 = w
        var x1 = -1
        var y0 = h
        var y1 = -1
        for (y in max(0, h - logoSize) until h) {
            for (x in columns) {
                if (!marked[y * w + x]) continue
                x0 = min(x0, x)
                x1 = max(x1, x)
                y0 = min(y0, y)
                y1 = max(y1, y)
            }
        }
        val width = x1 - x0 + 1
        val height = y1 - y0 + 1
        if (x1 < 0) return false
        // A straight line of lettering: short, neither empty nor solid, broken into several strokes
        if (height in w * 2 / 100..w * 5 / 100 && width >= height * 2) {
            val inked = (y0..y1).sumOf { y -> (x0..x1).count { x -> marked[y * w + x] } }
            val strokes = (y0..y1).maxOf { y ->
                (x0..x1).count { x -> marked[y * w + x] && (x == x0 || !marked[y * w + x - 1]) }
            }
            return inked * 100 / (width * height) in 15..80 && strokes >= 4
        }
        if (height < w * 4 / 100 || height > logoSize || height > width * 2 || width > height * 2) {
            return false
        }
        val cw = width * 3 / 10
        val ch = height * 3 / 10
        fun filled(left: Boolean, top: Boolean): Int {
            var count = 0
            for (y in 0 until ch) {
                for (x in 0 until cw) {
                    val column = if (left) x0 + x else x1 - x
                    val row = if (top) y0 + y else y1 - y
                    if (marked[row * w + column]) count++
                }
            }
            return count * 100 / max(1, cw * ch)
        }
        return filled(left = true, top = rising) <= 5 && filled(left = false, top = !rising) <= 5
    }
    val protrusion = w * 3 / 100..logoSize
    val logoRight = upperMaxX >= 0 && maxX >= w * 97 / 100 && maxX - upperMaxX in protrusion &&
        isLogo(upperMaxX + 3..maxX, rising = true)
    val logoLeft = upperMaxX >= 0 && minX <= w * 3 / 100 && upperMinX - minX in protrusion &&
        isLogo(minX..upperMinX - 3, rising = false)
    if (logoRight) maxX = upperMaxX
    if (logoLeft) minX = upperMinX

    // Keep breathing room around the artwork, except on sides where an ignored watermark
    // lies beyond it. Otherwise the padding can bring the top of a watermark glyph back in.
    val pad = 2
    val minCol = if (logoLeft || ignored.any { it.left < minX }) minX else minX - pad
    val minRow = if (ignored.any { it.top < minY }) minY else minY - pad
    val endCol = maxX + 1 + if (logoRight || ignored.any { it.right > maxX }) 0 else pad
    val endRow = maxY + 1 + if (ignored.any { it.bottom > maxY }) 0 else pad
    val left = max(0, minCol) * step
    val top = max(0, minRow) * step
    val bounds = ContentBounds(
        left,
        top,
        if (endCol >= w) width else endCol * step,
        if (endRow >= h) height else endRow * step,
    )
    if (bounds.right - bounds.left < width / 2 || bounds.bottom - bounds.top < height * 3 / 10) return null
    return bounds.takeUnless { it == ContentBounds(0, 0, width, height) }
}
