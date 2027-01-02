package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import eu.kanade.tachiyomi.data.coil.ImageDecoder
import kotlin.math.roundToInt

/**
 * Draws a webtoon page as a stack of strips, so a very tall page never becomes one huge GPU texture.
 *
 * Ignores all touch events, because the webtoon viewer handles all the gestures.
 */
class WebtoonStripImageView(context: Context) : View(context) {

    private var strips: List<Bitmap> = emptyList()
    private var imageWidth = 0
    private var imageHeight = 0

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** Applied to the strips as they draw. */
    var colorFilter: ColorFilter?
        get() = paint.colorFilter
        set(value) {
            paint.colorFilter = value
            invalidate()
        }
    private val clipRect = Rect()
    private val dstRect = Rect()

    /** Decodes the page again after its strips were freed off screen. */
    var onReload: (() -> Unit)? = null

    private var isReleasedOffScreen = false

    fun setImage(image: ImageDecoder.StripsImage) {
        releaseStrips()
        isReleasedOffScreen = false
        strips = image.strips
        imageWidth = image.width
        imageHeight = image.height
        requestLayout()
        invalidate()
        if (!isAttachedToWindow) keepOffScreen()
    }

    fun recycle() {
        releaseStrips()
        isReleasedOffScreen = false
        onReload = null
        imageWidth = 0
        imageHeight = 0
        requestLayout()
    }

    // The viewer keeps a few pages off screen without recycling them, which adds up for huge pages.
    // The size stays, so the layout doesn't move while the page decodes again.
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        keepOffScreen()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        offScreen.remove(this)
        if (isReleasedOffScreen) {
            isReleasedOffScreen = false
            onReload?.invoke()
        }
    }

    private fun keepOffScreen() {
        if (strips.isEmpty()) return
        offScreen.add(this)
        var offScreenBytes = offScreen.sumOf { view ->
            view.strips.sumOf { it.allocationByteCount.toLong() }
        }
        val budget = offScreenMemoryBudget(context)
        while (offScreenBytes > budget && offScreen.isNotEmpty()) {
            val oldest = offScreen.first()
            val releasedBytes = oldest.strips.sumOf { it.allocationByteCount.toLong() }
            oldest.releaseStrips()
            oldest.isReleasedOffScreen = true
            offScreenBytes -= releasedBytes
        }
    }

    // A page's strips can be hundreds of MB, which would otherwise wait for a garbage collection to be freed
    private fun releaseStrips() {
        offScreen.remove(this)
        val released = strips
        strips = emptyList()
        released.forEach(Bitmap::recycle)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = if (imageWidth > 0) (width.toLong() * imageHeight / imageWidth).toInt() else 0
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        if (imageWidth <= 0) return
        canvas.getClipBounds(clipRect)

        val scale = width.toFloat() / imageWidth
        var srcTop = 0
        for (strip in strips) {
            val top = (srcTop * scale).roundToInt()
            srcTop += strip.height
            val bottom = (srcTop * scale).roundToInt()
            if (bottom <= clipRect.top) continue
            if (top >= clipRect.bottom) break
            dstRect.set(0, top, width, bottom)
            canvas.drawBitmap(strip, null, dstRect, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = false
}

// Bitmaps live in native memory, so the budget follows the device's RAM rather than the Java heap.
private fun offScreenMemoryBudget(context: Context): Long {
    val info = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
    // The system is running short, so give everything off screen back.
    return if (info.lowMemory) 0 else info.totalMem / OFF_SCREEN_MEMORY_DIVISOR
}

private const val OFF_SCREEN_MEMORY_DIVISOR = 4L

// Main-thread only: view lifecycle callbacks and Coil targets are dispatched on the main thread.
private val offScreen = LinkedHashSet<WebtoonStripImageView>()
