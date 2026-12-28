package id.eparkir.rayns.ui.common

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import id.eparkir.rayns.R
import java.lang.ref.WeakReference

object EparkirToast {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePopupRef: WeakReference<PopupWindow>? = null
    private var dismissRunnable: Runnable? = null

    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        val text = message.trim()
        if (text.isEmpty()) return

        val activity = context as? Activity
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && activity != null && !activity.isFinishing && !activity.isDestroyed) {
            showActivityBanner(activity, text, duration)
            return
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

    private fun showActivityBanner(activity: Activity, text: String, duration: Int) {
        val decorView = activity.window?.decorView ?: return
        if (!decorView.isAttachedToWindow) {
            Toast.makeText(activity.applicationContext, text, duration).show()
            return
        }

        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        activePopupRef?.get()?.let { old ->
            runCatching { old.dismiss() }
        }

        val view = LayoutInflater.from(activity).inflate(R.layout.view_eparkir_toast, null)
        view.findViewById<TextView>(R.id.tvEparkirToastMessage).text = text

        val navBottom = ViewCompat.getRootWindowInsets(decorView)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars())
            ?.bottom ?: 0
        val bottomOffset = ((24 * activity.resources.displayMetrics.density).toInt()) + navBottom

        val popup = PopupWindow(
            view,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isTouchable = false
            isFocusable = false
            isOutsideTouchable = true
            elevation = 8f
            try {
                windowLayoutType = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL
            } catch (_: Throwable) {
            }
        }

        activePopupRef = WeakReference(popup)

        runCatching {
            popup.showAtLocation(decorView, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, bottomOffset)
        }.onFailure {
            Toast.makeText(activity.applicationContext, text, duration).show()
            return
        }

        val delayMs = if (duration == Toast.LENGTH_LONG) 3500L else 2000L
        val runnable = Runnable {
            if (!activity.isFinishing && !activity.isDestroyed) {
                runCatching { popup.dismiss() }
            }
        }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }
}
