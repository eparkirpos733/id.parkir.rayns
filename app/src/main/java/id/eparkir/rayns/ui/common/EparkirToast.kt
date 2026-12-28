package id.eparkir.rayns.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import id.eparkir.rayns.R
import java.lang.ref.WeakReference

object EparkirToast {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePopupRef: WeakReference<PopupWindow>? = null
    private var dismissRunnable: Runnable? = null

    fun dismiss(activity: Activity?) {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        activePopupRef?.get()?.let { runCatching { it.dismiss() } }
        activePopupRef = null
    }

    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        val text = message.trim()
        if (text.isEmpty()) return

        val activity = context as? Activity
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            val decor = activity.window?.decorView
            if (decor != null) {
                if (decor.isAttachedToWindow) {
                    showPopupPill(activity, decor, text, duration)
                } else {
                    decor.post {
                        if (!activity.isFinishing && !activity.isDestroyed && decor.isAttachedToWindow) {
                            showPopupPill(activity, decor, text, duration)
                        } else {
                            showFallbackToast(context.applicationContext, text, duration)
                        }
                    }
                }
                return
            }
        }

        showFallbackToast(context.applicationContext, text, duration)
    }

    private fun showFallbackToast(appContext: Context, text: String, duration: Int) {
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

    private fun showPopupPill(
        activity: Activity,
        decorView: View,
        text: String,
        duration: Int
    ) {
        dismiss(activity)

        val density = activity.resources.displayMetrics.density
        val screenW = activity.resources.displayMetrics.widthPixels
        val horizontalMarginPx = (24f * density).toInt()
        val maxW = (screenW - (horizontalMarginPx * 2)).coerceAtLeast((180f * density).toInt())
        val maxH = (76f * density).toInt()

        val pill = LayoutInflater.from(activity).inflate(R.layout.view_eparkir_toast, null).apply {
            background = ContextCompat.getDrawable(activity, R.drawable.bg_eparkir_toast_pill)?.mutate()
            elevation = 12f * density
        }

        val textView = pill.findViewById<TextView>(R.id.tvEparkirToastMessage).apply {
            this.text = text
            this.maxWidth = (maxW - (46f * density).toInt()).coerceAtLeast((100f * density).toInt())
            this.ellipsize = TextUtils.TruncateAt.END
        }

        pill.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
        )
        val w = pill.measuredWidth.coerceIn(1, maxW)
        val h = pill.measuredHeight.coerceIn(1, maxH)

        val navBottom = ViewCompat.getRootWindowInsets(decorView)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0
        val yOffset = ((36f * density).toInt()) + navBottom

        val popup = PopupWindow(pill, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, false).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isTouchable = false
            isFocusable = false
            isOutsideTouchable = true
            elevation = 12f * density
            width = w
            height = h
            isClippingEnabled = false
        }

        activePopupRef = WeakReference(popup)

        runCatching {
            popup.showAtLocation(decorView, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, yOffset)
        }.onFailure {
            showFallbackToast(activity.applicationContext, text, duration)
            return
        }

        val delayMs = if (duration == Toast.LENGTH_LONG) 3200L else 2000L
        val runnable = Runnable {
            if (!activity.isFinishing && !activity.isDestroyed) {
                runCatching { popup.dismiss() }
            }
        }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }
}
