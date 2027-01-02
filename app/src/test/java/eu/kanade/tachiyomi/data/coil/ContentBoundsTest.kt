package eu.kanade.tachiyomi.data.coil

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val W = 1100
private const val H = 1600
private const val PAPER = 195

class ContentBoundsTest {

    private val pixels = IntArray(W * H) { PAPER }

    private fun fill(x: Int, y: Int, width: Int, height: Int, value: Int = 20) {
        for (j in y until y + height) for (i in x until x + width) pixels[j * W + i] = value
    }

    /** Four faint hollow glyphs, like a source watermark. */
    private fun watermark(x: Int, y: Int) = repeat(4) {
        val left = x + it * 23
        fill(left, y, 20, 3, 150)
        fill(left, y + 19, 20, 3, 150)
        fill(left, y, 3, 22, 150)
    }

    private fun bounds() = findContentBounds(W, H) { x, y -> pixels[y * W + x] }

    @Test
    fun `dark hairline on the page edge does not hide the plain margin`() {
        fill(0, 100, 1010, 1400)
        fill(W - 2, 0, 2, H)
        assertTrue(bounds()!!.right in 1010..1014)
    }

    @Test
    fun `watermark in the margin is cut`() {
        fill(50, 100, 960, 1400)
        watermark(1000, 40)
        assertTrue(bounds()!!.right in 1010..1014)
    }

    @Test
    fun `watermark touching a panel border is still cut`() {
        fill(50, 62, 960, 1400)
        watermark(1000, 40)
        assertTrue(bounds()!!.right in 1010..1014)
    }

    @Test
    fun `no part of a watermark just under the artwork is left`() {
        fill(0, 0, 1010, 1550)
        watermark(1000, 1551)
        assertTrue(bounds()!!.bottom in 1550..1551)
    }

    /** Several short marks in the artwork must not disable detection of the actual edge watermark. */
    private fun watermarkLikeLine(x: Int, y: Int) = repeat(5) {
        fill(x + it * 10, y, 3, 2, 150)
    }

    @Test
    fun `right edge watermark is removed despite other text like artwork marks`() {
        fill(0, 0, 900, 1500)
        watermarkLikeLine(910, 700)
        watermarkLikeLine(950, 800)
        watermark(1000, 1500)
        assertTrue(bounds()!!.right < 1000)
    }

    @Test
    fun `stray mark joined to the watermark does not keep it`() {
        fill(0, 0, 900, 1500)
        fill(984, 1508, 6, 6)
        watermark(1000, 1500)
        assertTrue(bounds()!!.right < 984)
    }

    @Test
    fun `sideways watermark at the left edge is cut`() {
        fill(100, 100, 900, 1400)
        fill(12, 1420, 30, 150, 120)
        assertTrue(bounds()!!.left in 96..100)
    }

    @Test
    fun `hairline on the page edge does not block the crop`() {
        fill(0, 100, 960, 1400)
        fill(W - 1, 600, 1, 120)
        assertTrue(bounds()!!.right in 960..964)
    }

    @Test
    fun `title page with little content is left whole`() {
        fill(80, 1150, 800, 250)
        assertNull(bounds())
    }

    @Test
    fun `slanted logos in the bottom corners are cut`() {
        fill(110, 100, 880, 1500)
        repeat(100) { fill(15 + it, 1490 + it, 12, 3, 120) }
        assertTrue(bounds()!!.left in 106..110)
        fill(0, 0, W, H, PAPER)
        fill(110, 100, 880, 1500)
        repeat(100) { fill(975 + it, 1590 - it, 12, 3, 120) }
        assertTrue(bounds()!!.right in 990..994)
    }

    @Test
    fun `lettering running over the panel border is cut`() {
        fill(0, 100, 1030, 1500)
        repeat(10) { fill(1000 + it * 10, 1550, 5, 26, 120) }
        assertTrue(bounds()!!.right in 1030..1034)
    }

    @Test
    fun `thin artwork reaching into the margin is kept`() {
        fill(50, 100, 960, 1400)
        fill(1000, 700, 80, 2)
        assertTrue(bounds()!!.right >= 1080)
    }

    @Test
    fun `vertical text in the margin is kept`() {
        fill(50, 100, 900, 1400)
        repeat(6) { fill(1040, 500 + it * 30, 22, 22) }
        assertTrue(bounds()!!.right >= 1062)
    }

    @Test
    fun `blank page is left whole`() {
        assertNull(bounds())
    }

    @Test
    fun `full bleed page is left whole`() {
        fill(0, 0, W, H)
        assertEquals(null, bounds())
    }
}
