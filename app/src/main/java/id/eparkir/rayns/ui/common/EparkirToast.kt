package id.eparkir.rayns.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
        activePopupRef?.get()?.let { popup ->
            runCatching { popup.dismiss() }
        }
        activePopupRef = null
        val root = activity?.findViewById<ViewGroup>(android.R.id.content)
        root?.findViewWithTag<View>("eparkir_toast_pill_tag")?.let { root.removeView(it) }
    }

    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        val text = message.trim()
        if (text.isEmpty()) return

        val activity = context as? Activity
        if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
            val decor = activity.window?.decorView
            if (decor != null && decor.isAttachedToWindow) {
                showPopupPill(activity, decor, text, duration)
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
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        activePopupRef?.get()?.let { old ->
            runCatching { old.dismiss() }
        }

        val density = activity.resources.displayMetrics.density
        val radiusPx = 16f * density
        val maxWidthPx = (activity.resources.displayMetrics.widthPixels - (40f * density).toInt())
            .coerceAtLeast((180f * density).toInt())
        val maxHeightPx = (64f * density).toInt()

        val pill = LayoutInflater.from(activity).inflate(R.layout.view_eparkir_toast, null).apply {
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

        pill.findViewById<TextView>(R.id.tvEparkirToastMessage).apply {
            this.text = text
            this.maxWidth = (maxWidthPx - (36f * density).toInt()).coerceAtLeast(120)
            maxLines = 2
        }

        pill.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidthPx, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxHeightPx, View.MeasureSpec.AT_MOST)
        )
        val measuredW = pill.measuredWidth.coerceIn(1, maxWidthPx)
        val measuredH = pill.measuredHeight.coerceIn(1, maxHeightPx)

        val navBottom = ViewCompat.getRootWindowInsets(decorView)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0
        val bottomOffset = ((28f * density).toInt()) + navBottom

        val popup = PopupWindow(pill, measuredW, measuredH, false).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isTouchable = false
            isFocusable = false
            isOutsideTouchable = true
            elevation = 12f * density
            width = measuredW
            height = measuredH
        }

        activePopupRef = WeakReference(popup)

        runCatching {
            popup.showAtLocation(decorView, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, bottomOffset)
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
