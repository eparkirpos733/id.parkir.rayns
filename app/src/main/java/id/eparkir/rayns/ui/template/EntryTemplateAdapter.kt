package id.eparkir.rayns.ui.template

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import id.eparkir.rayns.R
import id.eparkir.rayns.data.template.EntryTemplate
import id.eparkir.rayns.data.template.EntryTemplateFormatter
import id.eparkir.rayns.data.template.EntryTemplatePrintData

class EntryTemplateAdapter(
    private val sampleData: EntryTemplatePrintData,
    private val onActivate: (EntryTemplate) -> Unit,
    private val onEdit: (EntryTemplate) -> Unit,
    private val onReset: (EntryTemplate) -> Unit,
    private val onDelete: (EntryTemplate) -> Unit
) : ListAdapter<EntryTemplate, EntryTemplateAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<EntryTemplate>() {
        override fun areItemsTheSame(oldItem: EntryTemplate, newItem: EntryTemplate) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: EntryTemplate, newItem: EntryTemplate) = oldItem == newItem
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvCodeName: TextView = view.findViewById(R.id.tv_code_name)
        val tvBadge: TextView = view.findViewById(R.id.tv_badge)
        val tvMeta: TextView = view.findViewById(R.id.tv_meta)
        val tvPreview: TextView = view.findViewById(R.id.tv_preview)
        val btnActivate: Button = view.findViewById(R.id.btn_activate)
        val btnEdit: Button = view.findViewById(R.id.btn_edit)
        val btnReset: Button = view.findViewById(R.id.btn_reset)
        val btnDelete: Button = view.findViewById(R.id.btn_delete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_entry_template, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context

        holder.tvCodeName.text = "${item.code} • ${item.name}"
        holder.tvBadge.text = when {
            item.isActive -> ctx.getString(R.string.entry_tpl_active_badge)
            item.isSystem -> ctx.getString(R.string.entry_tpl_system_badge)
            else -> "v${item.version}"
        }
        holder.tvMeta.text = "${item.paperWidthMm}mm • ${item.barcodeFormat.name} • ${item.barcodeSize.name}"
        holder.tvPreview.text = EntryTemplateFormatter.renderPreviewText(item, sampleData)
            .lines()
            .filterNot { it.trim() in setOf("SMALL", "MEDIUM", "LARGE", "TKT-001") }
            .joinToString("\n")

        holder.btnActivate.isEnabled = !item.isActive
        holder.btnActivate.text = ctx.getString(R.string.entry_tpl_activate)
        holder.btnActivate.setOnClickListener { onActivate(item) }

        holder.btnEdit.text = ctx.getString(R.string.entry_tpl_edit)
        holder.btnEdit.setOnClickListener { onEdit(item) }

        holder.btnReset.visibility = if (item.isSystem) View.VISIBLE else View.GONE
        holder.btnReset.text = ctx.getString(R.string.entry_tpl_reset)
        holder.btnReset.setOnClickListener { onReset(item) }

        holder.btnDelete.isEnabled = !item.isActive
        holder.btnDelete.text = ctx.getString(R.string.entry_tpl_delete)
        holder.btnDelete.setOnClickListener { onDelete(item) }
    }
}
