package id.eparkir.rayns.template

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import id.eparkir.rayns.R

class BlokStrukAdapter(
    private val items: MutableList<BlokStrukItem>,
    private val onChanged: (List<BlokStrukItem>) -> Unit,
    private val onStartDrag: ((RecyclerView.ViewHolder) -> Unit)? = null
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
        if (holder.etBlockLabel.text?.toString() != item.switchConfig.label) {
            holder.etBlockLabel.setText(item.switchConfig.label)
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val idx = holder.bindingAdapterPosition
                if (idx == RecyclerView.NO_POSITION || idx !in items.indices) return
                val current = items[idx]
                val nextLabel = s?.toString().orEmpty()
                if (current.switchConfig.label == nextLabel) return
                val updated = current.copy(
                    switchConfig = current.switchConfig.copy(label = nextLabel)
                )
                items[idx] = updated
                onChanged(items.toList())
            }
        }
        holder.watcher = watcher
        holder.etBlockLabel.addTextChangedListener(watcher)

        holder.swBlockEnabled.setOnCheckedChangeListener(null)
        val effectiveEnabled = if (isLocked) true else item.switchConfig.enabled
        holder.swBlockEnabled.isChecked = effectiveEnabled
        holder.swBlockEnabled.isEnabled = !isLocked
        holder.itemView.alpha = if (effectiveEnabled) 1f else 0.65f

        holder.swBlockEnabled.setOnCheckedChangeListener { _, isChecked ->
            val idx = holder.bindingAdapterPosition
            if (idx == RecyclerView.NO_POSITION || idx !in items.indices) return@setOnCheckedChangeListener
            val current = items[idx]
            val finalEnabled = if (isLocked) true else isChecked
            val updated = current.copy(
                switchConfig = current.switchConfig.copy(enabled = finalEnabled)
            )
            items[idx] = updated
            holder.itemView.alpha = if (finalEnabled) 1f else 0.65f
            onChanged(items.toList())
        }

        holder.ivDragHandle.alpha = if (isLocked) 0.4f else 0.95f
        holder.ivDragHandle.setOnLongClickListener {
            onStartDrag?.invoke(holder)
            true
        }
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
        val oldSnapshot = items.toList()
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldSnapshot.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldSnapshot[oldItemPosition].type == newItems[newItemPosition].type

            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldSnapshot[oldItemPosition] == newItems[newItemPosition]
        })
        items.clear()
        items.addAll(newItems)
        diff.dispatchUpdatesTo(this)
    }

    fun currentItems(): List<BlokStrukItem> = items.toList()
}
