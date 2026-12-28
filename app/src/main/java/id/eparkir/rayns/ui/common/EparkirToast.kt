package id.eparkir.rayns.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import id.eparkir.rayns.R

object EparkirToast {

    private const val TAG_TOAST_PILL = "eparkir_toast_pill_tag"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null

    fun dismiss(activity: Activity?) {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        val root = activity?.findViewById<ViewGroup>(android.R.id.content) ?: return
        root.findViewWithTag<View>(TAG_TOAST_PILL)?.let { root.removeView(it) }
    }

    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        val text = message.trim()
        if (text.isEmpty()) return

        val activity = context as? Activity
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            val root = activity.findViewById<ViewGroup>(android.R.id.content)
            if (root != null && root.isAttachedToWindow) {
                showPillInActivity(activity, root, text, duration)
                return
            }
        }

        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Toast.makeText(appContext, text, duration).show()
            return
        }

        val view = LayoutInflater.from(appContext).inflate(R.layout.view_eparkir_toast, null)
        view.findViewById<TextView>(R.id.tvEparkirToastMessage).text = text

        @Suppress("DEPRECATION")
        Toast(appContext).apply {
            this.duration = duration
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, 88)
            setView(view)
            show()
        }
    }

    private fun showPillInActivity(
        activity: Activity,
        root: ViewGroup,
        text: String,
        duration: Int
    ) {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        root.findViewWithTag<View>(TAG_TOAST_PILL)?.let { root.removeView(it) }

        val density = activity.resources.displayMetrics.density
        val radiusPx = 16f * density
        val maxHeightPx = (64f * density).toInt()
        val maxWidthPx = (root.width - (40f * density).toInt()).coerceAtLeast((200f * density).toInt())

        val pill = LayoutInflater.from(activity).inflate(R.layout.view_eparkir_toast, root, false).apply {
            tag = TAG_TOAST_PILL
            minimumHeight = 0
            background = ContextCompat.getDrawable(activity, R.drawable.bg_eparkir_toast_wave)?.mutate()
            elevation = 12f * density
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                }
            }
        }

        pill.findViewById<TextView>(R.id.tvEparkirToastMessage).text = text

        val navBottom = ViewCompat.getRootWindowInsets(root)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = ((24f * density).toInt()) + navBottom
            leftMargin = (20f * density).toInt()
            rightMargin = (20f * density).toInt()
        }

        pill.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidthPx, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxHeightPx, View.MeasureSpec.AT_MOST)
        )
        lp.width = pill.measuredWidth.coerceAtLeast(1)
        lp.height = pill.measuredHeight.coerceIn(1, maxHeightPx)

        root.addView(pill, lp)
        pill.alpha = 0f
        pill.animate().alpha(1f).setDuration(140L).start()

        val delayMs = if (duration == Toast.LENGTH_LONG) 3200L else 1800L
        val runnable = Runnable {
            if (!activity.isFinishing && !activity.isDestroyed) {
                pill.animate()
                    .alpha(0f)
                    .setDuration(160L)
                    .withEndAction {
                        if (pill.tag == TAG_TOAST_PILL) {
                            root.removeView(pill)
                        }
                    }
                    .start()
            }
        }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }
}
