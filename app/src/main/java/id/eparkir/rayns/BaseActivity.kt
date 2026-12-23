package id.eparkir.rayns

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
        attachEdgeToEdgeInsets(findViewById(android.R.id.content))
    }

    protected open fun applySystemBarInsetsToContent(): Boolean = true

    private fun attachEdgeToEdgeInsets(targetView: View) {
        if (!applySystemBarInsetsToContent()) return

        val baseLeft = targetView.paddingLeft
        val baseTop = targetView.paddingTop
        val baseRight = targetView.paddingRight
        val baseBottom = targetView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(targetView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)

            view.updatePadding(
                left = baseLeft + systemBars.left,
                top = baseTop + systemBars.top,
                right = baseRight + systemBars.right,
                bottom = baseBottom + bottomInset
            )
            insets
        }
    }
}
