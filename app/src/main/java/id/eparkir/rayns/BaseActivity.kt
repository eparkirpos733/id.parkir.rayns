package id.eparkir.rayns

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.AutoCompleteTextView
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.textfield.TextInputLayout

open class BaseActivity : AppCompatActivity() {

    protected open val autoHideKeyboardOnOutsideTouch: Boolean = true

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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (autoHideKeyboardOnOutsideTouch && ev.action == MotionEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused is EditText && !isTouchInsideFocusedField(ev, focused)) {
                focused.clearFocus()
                hideSoftKeyboard(focused)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun isTouchInsideFocusedField(ev: MotionEvent, focused: EditText): Boolean {
        val x = ev.rawX.toInt()
        val y = ev.rawY.toInt()

        val fieldRect = Rect()
        if (focused.getGlobalVisibleRect(fieldRect) && fieldRect.contains(x, y)) {
            return true
        }

        val til = findParentTextInputLayout(focused)
        if (til != null) {
            val tilRect = Rect()
            if (til.getGlobalVisibleRect(tilRect) && tilRect.contains(x, y)) {
                return true
            }
        }

        if (focused is AutoCompleteTextView && focused.isPopupShowing) {
            return true
        }

        return false
    }

    private fun findParentTextInputLayout(view: View): TextInputLayout? {
        var current = view.parent
        var depth = 0
        while (current is View && depth < 4) {
            if (current is TextInputLayout) return current
            current = current.parent
            depth++
        }
        return null
    }

    protected fun hideSoftKeyboard(anchor: View? = currentFocus) {
        val target = anchor ?: window?.decorView ?: return
        val controller = ViewCompat.getWindowInsetsController(target)
        if (controller != null) {
            controller.hide(WindowInsetsCompat.Type.ime())
        } else {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(target.windowToken, 0)
        }
    }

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
