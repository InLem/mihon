package eu.kanade.tachiyomi.ui.reader.viewer

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import androidx.annotation.IntRange
import androidx.core.view.isVisible
import com.google.android.material.progressindicator.CircularProgressIndicator

/**
 * A native progress indicator for reader pages.
 *
 * A reader can keep several page holders alive at once. Using a ComposeView for every holder
 * creates a separate Compose composition and an infinite animation for each loading page.
 * Keeping this as a native view avoids that per-page Compose animation overhead.
 */
class ReaderProgressIndicator @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val indicator = CircularProgressIndicator(context, attrs, defStyleAttr)

    private val rotationAnimator = ObjectAnimator.ofFloat(indicator, View.ROTATION, 0f, 360f).apply {
        duration = ROTATION_DURATION
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
    }

    init {
        layoutParams = FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
        addView(indicator, LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        indicator.isIndeterminate = true
    }

    fun show() {
        isVisible = true
        startRotationIfNeeded()
    }

    fun hide() {
        isVisible = false
        rotationAnimator.cancel()
        indicator.rotation = 0f
    }

    fun setProgress(@IntRange(from = 0, to = 100) progress: Int) {
        if (progress <= 0) {
            rotationAnimator.cancel()
            indicator.rotation = 0f
            indicator.isIndeterminate = true
            return
        }

        if (indicator.isIndeterminate) {
            indicator.isIndeterminate = false
            indicator.progress = progress.coerceIn(0, 100)
        } else {
            indicator.setProgressCompat(progress.coerceIn(0, 100), true)
        }
        startRotationIfNeeded()
    }

    private fun startRotationIfNeeded() {
        if (isVisible && !indicator.isIndeterminate && !rotationAnimator.isStarted) {
            rotationAnimator.start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startRotationIfNeeded()
    }

    override fun onDetachedFromWindow() {
        rotationAnimator.cancel()
        indicator.rotation = 0f
        super.onDetachedFromWindow()
    }
}

private const val ROTATION_DURATION = 2000L
