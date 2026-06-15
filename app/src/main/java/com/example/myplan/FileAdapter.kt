package com.example.myplan

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.myplan.databinding.ItemDrawerFileBinding

class FileAdapter(
    private val onFileClick: (ScheduleFile) -> Unit,
    private val onDeleteClick: (ScheduleFile) -> Unit,
    private val onMainClick: (ScheduleFile) -> Unit,
    private val onEditClick: (ScheduleFile) -> Unit
) : ListAdapter<ScheduleFile, FileAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDrawerFileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemDrawerFileBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(file: ScheduleFile) {
            binding.tvFileName.text = file.displayName
            
            binding.btnMain.visibility = if (file.isMain) View.GONE else View.VISIBLE
            
            binding.root.setOnClickListener { onFileClick(file) }
            binding.btnDelete.setOnClickListener { onDeleteClick(file) }
            binding.btnMain.setOnClickListener { onMainClick(file) }
            binding.btnEdit.setOnClickListener { onEditClick(file) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ScheduleFile>() {
        override fun areItemsTheSame(oldItem: ScheduleFile, newItem: ScheduleFile) = oldItem.fileName == newItem.fileName
        override fun areContentsTheSame(oldItem: ScheduleFile, newItem: ScheduleFile) = oldItem == newItem
    }
}
