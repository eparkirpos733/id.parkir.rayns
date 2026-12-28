package id.eparkir.rayns.navigation

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.TextViewCompat
import androidx.drawerlayout.widget.DrawerLayout
import id.eparkir.rayns.R

class DrawerPosController(
    private val drawerRoot: View,
    private val onMenuSelected: (String) -> Unit,
    private val onDrawerOpened: (() -> Unit)? = null
) {

    init {
        val contentView = drawerRoot.findViewById<View>(R.id.drawer_root_content) ?: drawerRoot
        val density = contentView.resources.displayMetrics.density
        val basePadding = Rect(
            contentView.paddingLeft,
            contentView.paddingTop,
            contentView.paddingRight,
            contentView.paddingBottom
        )

        ViewCompat.setOnApplyWindowInsetsListener(drawerRoot) { _, insets ->
            val sysBars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.navigationBars()
            )
            contentView.updatePadding(
                left = basePadding.left,
                top = basePadding.top + sysBars.top,
                right = basePadding.right,
                bottom = basePadding.bottom + sysBars.bottom + (8 * density).toInt()
            )
            insets
        }
        drawerRoot.post { ViewCompat.requestApplyInsets(drawerRoot) }

        (drawerRoot.parent as? DrawerLayout)?.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                if (drawerView === drawerRoot) {
                    onDrawerOpened?.invoke()
                }
            }
        })
    }

    fun bind(activeMenuKey: String = "nav_dashboard") {
        DrawerMenuRegistry.groups.forEach { group ->
            setupCollapsibleGroup(group)
        }

        DrawerMenuRegistry.items.forEach { item ->
            drawerRoot.findViewById<TextView>(item.viewId)?.setOnClickListener {
                setActiveMenu(item.key)
                onMenuSelected(item.key)
            }
        }

        expandGroupIfContains(activeMenuKey)
        setActiveMenu(activeMenuKey)
    }

    fun setOperatorInfo(nama: String, email: String, shiftLabel: String? = null) {
        val ctx = drawerRoot.context
        val displayNama = nama.ifBlank { ctx.getString(R.string.drawer_default_operator_name) }
        val displayEmail = email.ifBlank { "-" }
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_nama)?.text = displayNama
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_email)?.text = displayEmail
        shiftLabel?.let { label ->
            drawerRoot.findViewById<TextView>(R.id.tv_drawer_badge)?.text = label
        }
    }

    fun avatarView(): ImageView? = drawerRoot.findViewById(R.id.iv_drawer_avatar)

    private fun setupCollapsibleGroup(group: DrawerMenuRegistry.CollapsibleGroup) {
        val header = drawerRoot.findViewById<View>(group.headerId) ?: return
        val container = drawerRoot.findViewById<View>(group.containerId) ?: return
        val arrow = drawerRoot.findViewById<TextView>(group.arrowId)
        val ctx = drawerRoot.context

        header.setOnClickListener {
            val isVisible = container.visibility == View.VISIBLE
            container.visibility = if (isVisible) View.GONE else View.VISIBLE
            arrow?.text = ctx.getString(
                if (isVisible) R.string.drawer_arrow_collapsed else R.string.drawer_arrow_expanded
            )
            header.contentDescription = ctx.getString(
                if (isVisible) R.string.drawer_group_open else R.string.drawer_group_close
            )
        }
    }

    private fun expandGroupIfContains(menuKey: String) {
        val ctx = drawerRoot.context
        DrawerMenuRegistry.groups.firstOrNull { menuKey in it.memberKeys }?.let { group ->
            drawerRoot.findViewById<View>(group.containerId)?.visibility = View.VISIBLE
            drawerRoot.findViewById<TextView>(group.arrowId)?.text = ctx.getString(R.string.drawer_arrow_expanded)
        }
    }

    fun setActiveMenu(activeKey: String) {
        val activeTint = ColorStateList.valueOf(Color.parseColor("#FFFFFF"))
        val idleTint = ColorStateList.valueOf(Color.parseColor("#94A3B8"))
        val destructiveTint = ColorStateList.valueOf(Color.parseColor("#FCA5A5"))

        DrawerMenuRegistry.items.forEach { item ->
            val tv = drawerRoot.findViewById<TextView>(item.viewId) ?: return@forEach
            val isActive = item.key == activeKey
            if (isActive) {
                tv.setBackgroundResource(R.drawable.bg_drawer_item_active)
                tv.setTextColor(Color.parseColor("#FFFFFF"))
                tv.setTypeface(Typeface.create(tv.typeface, Typeface.BOLD), Typeface.BOLD)
                TextViewCompat.setCompoundDrawableTintList(tv, activeTint)
            } else {
                tv.setBackgroundResource(R.drawable.bg_drawer_item_selector)
                tv.setTextColor(
                    if (item.isDestructive) Color.parseColor("#FCA5A5")
                    else Color.parseColor("#E2E8F0")
                )
                tv.setTypeface(Typeface.create(tv.typeface, Typeface.NORMAL), Typeface.NORMAL)
                TextViewCompat.setCompoundDrawableTintList(
                    tv,
                    if (item.isDestructive) destructiveTint else idleTint
                )
            }
        }
    }
}
