package id.eparkir.rayns

import android.graphics.Rect
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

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

    protected open fun applyTopInsetToContent(): Boolean = false

    private fun attachEdgeToEdgeInsets(targetView: View) {
        if (!applySystemBarInsetsToContent()) return

        val baseRect = (targetView.getTag(R.id.tag_base_padding) as? Rect) ?: Rect(
            targetView.paddingLeft,
            targetView.paddingTop,
            targetView.paddingRight,
            targetView.paddingBottom
        ).also { targetView.setTag(R.id.tag_base_padding, it) }

        ViewCompat.setOnApplyWindowInsetsListener(targetView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)
            val topInset = if (applyTopInsetToContent()) systemBars.top else 0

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
