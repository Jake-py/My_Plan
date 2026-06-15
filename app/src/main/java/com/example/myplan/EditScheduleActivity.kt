package com.example.myplan

import android.app.TimePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.myplan.databinding.ActivityEditScheduleBinding
import com.example.myplan.databinding.ItemEditDayFooterBinding
import com.example.myplan.databinding.ItemEditDayHeaderBinding
import com.example.myplan.databinding.ItemEditEventBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Calendar

class EditScheduleActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditScheduleBinding
    private val viewModel: ScheduleViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val app = application as MyPlanApplication
                @Suppress("UNCHECKED_CAST")
                return ScheduleViewModel(app, app.database.scheduleDao()) as T
            }
        }
    }

    private lateinit var editAdapter: EditScheduleAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityEditScheduleBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rvEditSchedule) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val fileName = intent.getStringExtra("FILE_NAME") ?: return finish()
        viewModel.startEditing(fileName)

        setupRecyclerView()
        observeData()

        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnSave.setOnClickListener {
            viewModel.saveChanges()
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupRecyclerView() {
        editAdapter = EditScheduleAdapter()
        binding.rvEditSchedule.apply {
            layoutManager = LinearLayoutManager(this@EditScheduleActivity)
            adapter = editAdapter
        }

        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.RIGHT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder) = false
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val item = editAdapter.getItemAt(position)
                if (item is ScheduleListItem.Event) {
                    viewModel.deleteLocalItem(item.item.id)
                } else {
                    editAdapter.notifyItemChanged(position)
                }
            }
        }).attachToRecyclerView(binding.rvEditSchedule)
    }

    private fun observeData() {
        lifecycleScope.launch {
            viewModel.editList.collectLatest { items ->
                editAdapter.submitList(items)
            }
        }
    }

    private fun showTimeSelectionDialog(item: ScheduleItem) {
        val options = arrayOf("Одно время (общее)", "Интервал (старт - финиш)", "Очистить время")
        AlertDialog.Builder(this)
            .setTitle("Выберите формат времени")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickSingleTime(item)
                    1 -> pickTimeInterval(item)
                    2 -> viewModel.updateLocalEventTime(item.id, null, null)
                }
            }.show()
    }

    private fun pickSingleTime(item: ScheduleItem) {
        val c = Calendar.getInstance()
        TimePickerDialog(this, { _, h, m ->
            val time = String.format("%02d:%02d", h, m)
            viewModel.updateLocalEventTime(item.id, time, null)
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }

    private fun pickTimeInterval(item: ScheduleItem) {
        val c = Calendar.getInstance()
        TimePickerDialog(this, { _, h1, m1 ->
            val start = String.format("%02d:%02d", h1, m1)
            TimePickerDialog(this, { _, h2, m2 ->
                val end = String.format("%02d:%02d", h2, m2)
                viewModel.updateLocalEventTime(item.id, start, end)
            }, h1, m1, true).show()
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }

    private fun showNotificationSettingsDialog(item: ScheduleItem) {
        val context = this
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 10)
        }

        val cbSound = CheckBox(context).apply {
            text = "Включить звук уведомления"
            isChecked = item.isSoundEnabled
        }

        val etMinutes = EditText(context).apply {
            hint = "Минут до начала (по умолчанию 10)"
            setText(item.remindMinutesBefore.toString())
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        layout.addView(cbSound)
        layout.addView(etMinutes)

        AlertDialog.Builder(context)
            .setTitle("Настройки уведомлений")
            .setView(layout)
            .setPositiveButton("ОК") { _, _ ->
                val sound = cbSound.isChecked
                val mins = etMinutes.text.toString().toIntOrNull() ?: 10
                viewModel.updateLocalNotificationSettings(item.id, sound, mins)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    inner class EditScheduleAdapter : ListAdapter<ScheduleListItem, RecyclerView.ViewHolder>(EditDiffCallback()) {

        fun getItemAt(position: Int): ScheduleListItem = getItem(position)

        override fun getItemViewType(position: Int) = when (getItem(position)) {
            is ScheduleListItem.DayHeader -> 0
            is ScheduleListItem.Event -> 1
            is ScheduleListItem.DayFooter -> 2
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return when (viewType) {
                0 -> DayHeaderViewHolder(ItemEditDayHeaderBinding.inflate(inflater, parent, false))
                1 -> EventViewHolder(ItemEditEventBinding.inflate(inflater, parent, false))
                else -> DayFooterViewHolder(ItemEditDayFooterBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = getItem(position)) {
                is ScheduleListItem.DayHeader -> (holder as DayHeaderViewHolder).bind(item)
                is ScheduleListItem.Event -> (holder as EventViewHolder).bind(item)
                is ScheduleListItem.DayFooter -> (holder as DayFooterViewHolder).bind(item)
            }
        }

        inner class DayHeaderViewHolder(val binding: ItemEditDayHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: ScheduleListItem.DayHeader) {
                binding.tvEditDayHeader.text = item.day
            }
        }

        inner class EventViewHolder(val binding: ItemEditEventBinding) : RecyclerView.ViewHolder(binding.root) {
            private var textWatcher: TextWatcher? = null

            fun bind(item: ScheduleListItem.Event) {
                val event = item.item
                binding.etEvent.removeTextChangedListener(textWatcher)
                
                if (binding.etEvent.text.toString() != event.event) {
                    binding.etEvent.setText(event.event)
                }
                
                textWatcher = object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        if (binding.etEvent.hasFocus()) {
                            viewModel.updateLocalEventText(event.id, s.toString())
                        }
                    }
                }
                binding.etEvent.addTextChangedListener(textWatcher)

                val timeText = when {
                    !event.startTime.isNullOrEmpty() && !event.endTime.isNullOrEmpty() -> "${event.startTime} - ${event.endTime}"
                    !event.startTime.isNullOrEmpty() -> event.startTime
                    else -> "Время"
                }
                binding.btnTime.text = timeText
                binding.btnTime.setOnClickListener { showTimeSelectionDialog(event) }
                binding.btnNotificationSettings.setOnClickListener { showNotificationSettingsDialog(event) }
            }
        }

        inner class DayFooterViewHolder(val binding: ItemEditDayFooterBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(item: ScheduleListItem.DayFooter) {
                binding.btnAddPlan.setOnClickListener {
                    viewModel.addLocalNewPlan(item.dayAbbr)
                }
            }
        }
    }

    class EditDiffCallback : DiffUtil.ItemCallback<ScheduleListItem>() {
        override fun areItemsTheSame(oldItem: ScheduleListItem, newItem: ScheduleListItem): Boolean {
            return when {
                oldItem is ScheduleListItem.Event && newItem is ScheduleListItem.Event -> oldItem.item.id == newItem.item.id
                oldItem is ScheduleListItem.DayHeader && newItem is ScheduleListItem.DayHeader -> oldItem.day == newItem.day
                oldItem is ScheduleListItem.DayFooter && newItem is ScheduleListItem.DayFooter -> oldItem.dayAbbr == newItem.dayAbbr
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: ScheduleListItem, newItem: ScheduleListItem): Boolean {
            return oldItem == newItem
        }
    }
}
