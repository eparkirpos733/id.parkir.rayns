package id.eparkir.rayns

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.content.ContextCompat

class PosHeaderController(
    private val rootView: View
) {
    private val btnNav: ImageButton? = rootView.findViewById(R.id.btnHeaderNav)
    private val tvTitle: TextView? = rootView.findViewById(R.id.tvHeaderTitle)
    private val tvSubtitle: TextView? = rootView.findViewById(R.id.tvHeaderSubtitle)
    private val tvBadge: TextView? = rootView.findViewById(R.id.tvHeaderBadge)

    init {
        val density = rootView.resources.displayMetrics.density
        tvBadge?.background = GradientDrawable().apply {
            cornerRadius = 99 * density
            setColor(Color.parseColor("#800C4A6E"))
            setStroke((1 * density).toInt(), Color.parseColor("#8038BDF8"))
        }
    }

    fun bind(
        title: String,
        subtitle: String,
        badgeText: String? = null,
        isBackNavigation: Boolean = false,
        onNavClick: () -> Unit
    ) {
        val ctx = rootView.context
        tvTitle?.text = title
        tvSubtitle?.text = subtitle

        applyBadge(badgeText)

        if (isBackNavigation) {
            btnNav?.setImageResource(android.R.drawable.ic_menu_revert)
            btnNav?.contentDescription = ctx.getString(R.string.header_nav_back)
        } else {
            btnNav?.setImageResource(android.R.drawable.ic_menu_sort_by_size)
            btnNav?.contentDescription = ctx.getString(R.string.header_nav_open_menu)
        }

        btnNav?.setOnClickListener { onNavClick() }
    }

    fun updateSubtitle(subtitle: String) {
        tvSubtitle?.text = subtitle
    }

    fun updateBadge(badgeText: String?) {
        applyBadge(badgeText)
    }

    private fun applyBadge(badgeText: String?) {
        if (badgeText.isNullOrBlank()) {
            tvBadge?.visibility = View.GONE
        } else {
            tvBadge?.visibility = View.VISIBLE
            tvBadge?.text = badgeText
            val dot = ContextCompat.getDrawable(rootView.context, R.drawable.bg_status_dot_cyan)
            tvBadge?.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, dot, null)
            tvBadge?.compoundDrawablePadding = (6 * rootView.resources.displayMetrics.density).toInt()
        }
    }
}
