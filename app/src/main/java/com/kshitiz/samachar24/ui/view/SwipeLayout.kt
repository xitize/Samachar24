package com.kshitiz.samachar24.ui.view

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs
import kotlin.math.sign

/**
 * Reports sideways swipes, and leaves taps and vertical scrolling to its content. Without a
 * listener it still takes the swipes, as a list would open the story under the finger.
 */
class SwipeLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    /** Gets 1 for a swipe to the left (next) and -1 for one to the right (previous). */
    var onSwipe: ((Int) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledPagingTouchSlop
    private val minDistance = 72 * resources.displayMetrics.density
    private val minFlingDistance = 24 * resources.displayMetrics.density
    private val minFlingSpeed = 400 * resources.displayMetrics.density
    private var velocity: VelocityTracker? = null
    private var startX = 0f
    private var startY = 0f
    private var isSwiping = false
    private var isIgnored = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return isSwiping
    }

    // The tabs do the same for people who can't swipe
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) track(event)
        return true
    }

    private fun track(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            reset()
            velocity = VelocityTracker.obtain()
            startX = event.x
            startY = event.y
        }
        velocity?.addMovement(event)
        val dx = event.x - startX
        val dy = event.y - startY
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                isIgnored = true
                isSwiping = false
            }

            MotionEvent.ACTION_MOVE -> if (!isSwiping && !isIgnored) {
                if (abs(dx) > touchSlop && abs(dx) > 2 * abs(dy)) {
                    isSwiping = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                } else if (abs(dy) > touchSlop) {
                    isIgnored = true
                }
            }

            MotionEvent.ACTION_UP -> {
                velocity?.computeCurrentVelocity(1000)
                val speed = velocity?.xVelocity ?: 0f
                val isFling = abs(dx) > minFlingDistance && abs(speed) > minFlingSpeed
                // Moving back before letting go means the swipe was not wanted
                val isBackwards = abs(speed) > minFlingSpeed && speed.sign != dx.sign
                val isSwipe = isSwiping && !isBackwards && (abs(dx) > minDistance || isFling)
                reset()
                if (isSwipe) onSwipe?.invoke(if (dx < 0) 1 else -1)
            }

            MotionEvent.ACTION_CANCEL -> reset()
        }
    }

    private fun reset() {
        velocity?.recycle()
        velocity = null
        isSwiping = false
        isIgnored = false
    }
}
