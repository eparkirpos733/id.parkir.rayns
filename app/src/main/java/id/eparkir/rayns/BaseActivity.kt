package id.eparkir.rayns

import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout

open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
    }

    override fun setContentView(view: View?) {
        super.setContentView(view)
        view?.let { attachEdgeToEdgeInsets(it) }
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        findViewById<View>(android.R.id.content)?.let { attachEdgeToEdgeInsets(it) }
    }

    protected open fun applySystemBarInsetsToContent(): Boolean = true

    /**
     * Default true supaya layar tanpa AppBarLayout (seperti Login Operator)
     * tidak nempel ke status bar. Layar yang sudah pakai AppBarLayout + fitsSystemWindows
     * otomatis dideteksi atau bisa override jadi false.
     */
    protected open fun applyTopInsetToContent(): Boolean = true

    private fun hasAppBarHandlingTopInset(view: View): Boolean {
        if (view is AppBarLayout && view.fitsSystemWindows) return true
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (hasAppBarHandlingTopInset(view.getChildAt(i))) return true
            }
        }
        return false
    }

    private fun attachEdgeToEdgeInsets(targetView: View) {
        if (!applySystemBarInsetsToContent()) return

        val baseRect = Rect(
            targetView.paddingLeft,
            targetView.paddingTop,
            targetView.paddingRight,
            targetView.paddingBottom
        )

        val skipTopBecauseAppBar = hasAppBarHandlingTopInset(targetView)

        ViewCompat.setOnApplyWindowInsetsListener(targetView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)
            val topInset = if (applyTopInsetToContent() && !skipTopBecauseAppBar) {
                systemBars.top
            } else {
                0
            }

            view.updatePadding(
                left = baseRect.left + systemBars.left,
                top = baseRect.top + topInset,
                right = baseRect.right + systemBars.right,
                bottom = baseRect.bottom + bottomInset
            )
            insets
        }
    }
}
