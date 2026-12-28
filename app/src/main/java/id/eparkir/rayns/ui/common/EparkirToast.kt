package id.eparkir.rayns.ui.common

import android.content.Context
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.TextView
import android.widget.Toast
import id.eparkir.rayns.R

object EparkirToast {

    fun show(context: Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
        val text = message.trim()
        if (text.isEmpty()) return

        val appContext = context.applicationContext

        // Android 11+ (API 30+) membatasi custom Toast view, sehingga fallback ke Toast standar.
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
}
