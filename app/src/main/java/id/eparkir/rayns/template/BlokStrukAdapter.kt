package id.eparkir.rayns.template

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import id.eparkir.rayns.R

class BlokStrukAdapter(
    private val items: MutableList<BlokStrukItem>,
    private val onChanged: (List<BlokStrukItem>) -> Unit
) : RecyclerView.Adapter<BlokStrukAdapter.BlockViewHolder>() {

    inner class BlockViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivDragHandle: ImageView = itemView.findViewById(R.id.ivDragHandle)
        val tvBlockBadge: TextView = itemView.findViewById(R.id.tvBlockBadge)
        val etBlockLabel: EditText = itemView.findViewById(R.id.etBlockLabel)
        val tvLockedBadge: TextView = itemView.findViewById(R.id.tvLockedBadge)
        val swBlockEnabled: SwitchMaterial = itemView.findViewById(R.id.swBlockEnabled)
        var watcher: TextWatcher? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BlockViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_blok_struk_row, parent, false)
        return BlockViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: BlockViewHolder, position: Int) {
        val item = items[position]
        val isLocked = item.type.locked

        holder.tvBlockBadge.text = item.type.badge
        holder.tvLockedBadge.visibility = if (isLocked) View.VISIBLE else View.GONE

        holder.watcher?.let { holder.etBlockLabel.removeTextChangedListener(it) }
        holder.etBlockLabel.setText(item.switchConfig.label)

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val idx = holder.bindingAdapterPosition
                if (idx == RecyclerView.NO_POSITION) return
                val current = items[idx]
                val updated = current.copy(
                    switchConfig = current.switchConfig.copy(label = s?.toString().orEmpty())
                )
                items[idx] = updated
                onChanged(items.toList())
            }
        }
        holder.watcher = watcher
        holder.etBlockLabel.addTextChangedListener(watcher)

        holder.swBlockEnabled.setOnCheckedChangeListener(null)
        holder.swBlockEnabled.isChecked = if (isLocked) true else item.switchConfig.enabled
        holder.swBlockEnabled.isEnabled = !isLocked
        holder.swBlockEnabled.setOnCheckedChangeListener { _, isChecked ->
            val idx = holder.bindingAdapterPosition
            if (idx == RecyclerView.NO_POSITION) return@setOnCheckedChangeListener
            val current = items[idx]
            val updated = current.copy(
                switchConfig = current.switchConfig.copy(enabled = if (isLocked) true else isChecked)
            )
            items[idx] = updated
            onChanged(items.toList())
        }

        holder.ivDragHandle.alpha = 0.9f
    }

    fun moveItem(fromPosition: Int, toPosition: Int) {
        if (fromPosition == toPosition) return
        if (fromPosition !in items.indices || toPosition !in items.indices) return
        val moved = items.removeAt(fromPosition)
        items.add(toPosition, moved)
        notifyItemMoved(fromPosition, toPosition)
        onChanged(items.toList())
    }

    fun replaceAll(newItems: List<BlokStrukItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun currentItems(): List<BlokStrukItem> = items.toList()
}
