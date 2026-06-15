package com.example.myplan

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.myplan.databinding.ItemDayHeaderBinding
import com.example.myplan.databinding.ItemEventBinding

sealed class ScheduleListItem {
    data class DayHeader(val day: String) : ScheduleListItem()
    data class Event(val item: ScheduleItem) : ScheduleListItem()
    data class DayFooter(val dayAbbr: String) : ScheduleListItem()
}

class ScheduleAdapter : ListAdapter<ScheduleListItem, RecyclerView.ViewHolder>(DiffCallback()) {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_EVENT = 1
    }

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is ScheduleListItem.DayHeader -> TYPE_HEADER
            is ScheduleListItem.Event -> TYPE_EVENT
            is ScheduleListItem.DayFooter -> -1 // Not used in main view
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderViewHolder(ItemDayHeaderBinding.inflate(inflater, parent, false))
            else -> EventViewHolder(ItemEventBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        if (item is ScheduleListItem.DayFooter) return

        holder.itemView.startAnimation(AnimationUtils.loadAnimation(holder.itemView.context, android.R.anim.fade_in))
        
        when (holder) {
            is HeaderViewHolder -> holder.bind((item as ScheduleListItem.DayHeader).day)
            is EventViewHolder -> holder.bind((item as ScheduleListItem.Event).item)
        }
    }

    class HeaderViewHolder(private val binding: ItemDayHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(day: String) {
            binding.tvDayHeader.text = day
        }
    }

    class EventViewHolder(private val binding: ItemEventBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ScheduleItem) {
            binding.tvStartTime.text = item.startTime ?: ""
            binding.tvStartTime.visibility = if (item.startTime.isNullOrEmpty()) View.GONE else View.VISIBLE
            
            binding.tvEndTime.text = item.endTime ?: ""
            binding.tvEndTime.visibility = if (item.endTime.isNullOrEmpty()) View.GONE else View.VISIBLE
            
            binding.timeDivider.visibility = if (item.startTime.isNullOrEmpty() || item.endTime.isNullOrEmpty()) View.GONE else View.VISIBLE
            
            binding.tvEvent.text = item.event
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ScheduleListItem>() {
        override fun areItemsTheSame(oldItem: ScheduleListItem, newItem: ScheduleListItem): Boolean {
            return oldItem == newItem
        }
        override fun areContentsTheSame(oldItem: ScheduleListItem, newItem: ScheduleListItem): Boolean {
            return oldItem == newItem
        }
    }
}
