package app.kelimekarti

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/** Sağa/sola kaydırılabilen, dokunulabilen kart. */
class SwipeCard(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

    /** Kart ekrandan çıktıktan sonra çağrılır; sağa kaydırıldıysa true. */
    var onSwiped: ((right: Boolean) -> Unit)? = null

    /** -1 (sol eşik) ile 1 (sağ eşik) arası sürükleme miktarı. */
    var onDrag: ((amount: Float) -> Unit)? = null

    private val config = ViewConfiguration.get(context)
    private var velocity: VelocityTracker? = null
    private var downX = 0f
    private var dragging = false
    private var leaving = false

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (leaving) return true
        // Kart hareket ettiği için ekran koordinatı kullanılır.
        val screenEvent = MotionEvent.obtain(event).apply { setLocation(event.rawX, event.rawY) }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animate().cancel()
                velocity = VelocityTracker.obtain().apply { addMovement(screenEvent) }
                downX = event.rawX - translationX
                dragging = false
                isPressed = true
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(screenEvent)
                val dx = event.rawX - downX
                if (!dragging && abs(dx) > config.scaledTouchSlop) {
                    dragging = true
                    isPressed = false
                }
                if (dragging) moveTo(dx)
            }
            MotionEvent.ACTION_UP -> {
                isPressed = false
                velocity?.addMovement(screenEvent)
                if (dragging) release() else performClick()
                endGesture()
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                settle()
                endGesture()
            }
        }
        screenEvent.recycle()
        return true
    }

    /** Düğmelerle cevaplanınca da aynı hareketi yapar. */
    fun swipe(right: Boolean) {
        if (leaving) return
        leaving = true
        val direction = if (right) 1 else -1
        onDrag?.invoke(direction.toFloat())
        animate()
            .translationX(direction * width * 1.4f)
            .rotation(direction * MAX_ROTATION)
            .setDuration(EXIT_MS)
            .withEndAction {
                onSwiped?.invoke(right)
                enter()
            }
    }

    private fun enter() {
        translationX = 0f
        rotation = 0f
        onDrag?.invoke(0f)
        alpha = 0f
        scaleX = 0.95f
        scaleY = 0.95f
        leaving = false
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(ENTER_MS)
    }

    private fun release() {
        val tracker = velocity ?: return settle()
        tracker.computeCurrentVelocity(1000)
        val speed = tracker.xVelocity
        val flung = abs(speed) > config.scaledMinimumFlingVelocity * 8 && speed * translationX > 0
        if (flung || abs(translationX) > threshold()) swipe(translationX > 0) else settle()
    }

    private fun settle() {
        onDrag?.invoke(0f)
        animate().translationX(0f).rotation(0f).alpha(1f).scaleX(1f).scaleY(1f).setDuration(ENTER_MS)
    }

    private fun moveTo(dx: Float) {
        translationX = dx
        rotation = dx / width * MAX_ROTATION
        onDrag?.invoke((dx / threshold()).coerceIn(-1f, 1f))
    }

    private fun endGesture() {
        velocity?.recycle()
        velocity = null
        dragging = false
    }

    private fun threshold() = width * 0.3f

    private companion object {
        const val MAX_ROTATION = 10f
        const val EXIT_MS = 180L
        const val ENTER_MS = 200L
    }
}
