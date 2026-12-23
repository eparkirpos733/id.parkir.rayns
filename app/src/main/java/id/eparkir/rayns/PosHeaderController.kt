package id.eparkir.rayns

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

class PosHeaderController(
    private val rootView: View
) {
    private val btnNav: ImageButton? = rootView.findViewById(R.id.btnHeaderNav)
    private val tvTitle: TextView? = rootView.findViewById(R.id.tvHeaderTitle)
    private val tvSubtitle: TextView? = rootView.findViewById(R.id.tvHeaderSubtitle)
    private val tvBadge: TextView? = rootView.findViewById(R.id.tvHeaderBadge)

    init {
        val density = rootView.resources.displayMetrics.density
        val baseTopPadding = rootView.paddingTop

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.updatePadding(top = baseTopPadding + topInset)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        tvBadge?.background = GradientDrawable().apply {
            cornerRadius = 99 * density
            setColor(Color.parseColor("#0C4A6E"))
            setStroke((1 * density).toInt(), Color.parseColor("#0284C7"))
        }
    }

    fun bind(
        title: String,
        subtitle: String,
        badgeText: String? = null,
        isBackNavigation: Boolean = false,
        onNavClick: () -> Unit
    ) {
        tvTitle?.text = title
        tvSubtitle?.text = subtitle

        if (badgeText.isNullOrBlank()) {
            tvBadge?.visibility = View.GONE
        } else {
            tvBadge?.visibility = View.VISIBLE
            tvBadge?.text = badgeText
        }

        if (isBackNavigation) {
            btnNav?.setImageResource(android.R.drawable.ic_menu_revert)
            btnNav?.contentDescription = "Kembali"
        } else {
            btnNav?.setImageResource(android.R.drawable.ic_menu_sort_by_size)
            btnNav?.contentDescription = "Buka Menu"
        }

        btnNav?.setOnClickListener { onNavClick() }
    }

    fun updateSubtitle(subtitle: String) {
        tvSubtitle?.text = subtitle
    }

    fun updateBadge(badgeText: String?) {
        if (badgeText.isNullOrBlank()) {
            tvBadge?.visibility = View.GONE
        } else {
            tvBadge?.visibility = View.VISIBLE
            tvBadge?.text = badgeText
        }
    }
}
