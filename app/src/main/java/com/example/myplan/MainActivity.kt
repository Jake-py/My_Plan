package com.example.myplan

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.myplan.databinding.ActivityMainBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val scheduleAdapter = ScheduleAdapter()
    private lateinit var fileAdapter: FileAdapter

    private val viewModel: ScheduleViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val app = application as MyPlanApplication
                @Suppress("UNCHECKED_CAST")
                return ScheduleViewModel(app, app.database.scheduleDao()) as T
            }
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "Уведомления отключены", Toast.LENGTH_SHORT).show()
        }
    }

    private val openFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                val fileName = getFileName(uri) ?: "Unknown.txt"
                try {
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        viewModel.parseAndSaveSchedule(inputStream, fileName)
                        Toast.makeText(this, "Файл $fileName добавлен", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(this, "Ошибка при чтении файла", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setSupportActionBar(binding.toolbar)
        setupNavigationDrawer()
        setupRecyclerView()
        observeViewModel()

        binding.fabAddFile.setOnClickListener {
            showAddFileDialog()
        }

        checkNotificationPermission()
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun showAddFileDialog() {
        val options = arrayOf("Загрузить файл.txt", "Создать тут")
        AlertDialog.Builder(this)
            .setTitle("Добавить план")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "text/plain"
                        }
                        openFileLauncher.launch(intent)
                    }
                    1 -> showCreateFileNameDialog()
                }
            }
            .show()
    }

    private fun showCreateFileNameDialog() {
        val editText = EditText(this)
        editText.hint = "Название плана"
        AlertDialog.Builder(this)
            .setTitle("Новый план")
            .setView(editText)
            .setPositiveButton("Создать") { _, _ ->
                val name = editText.text.toString()
                if (name.isNotBlank()) {
                    viewModel.createNewFile(name)
                } else {
                    Toast.makeText(this, "Введите название", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        viewModel.setEditorMode(false)
    }

    private fun setupNavigationDrawer() {
        val toggle = ActionBarDrawerToggle(
            this, binding.drawerLayout, binding.toolbar,
            android.R.string.ok, android.R.string.cancel
        )
        binding.drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        val navView = binding.navigationView
        
        // Setup Logo with RED ICE colors
        val tvLogo = navView.findViewById<TextView>(R.id.tvLogo)
        tvLogo?.let {
            val text = "RED ICE"
            val spannable = SpannableString(text)
            // RED (0..3) -> Color.RED
            spannable.setSpan(ForegroundColorSpan(Color.RED), 0, 3, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            // ICE (4..7) -> Sky Blue
            spannable.setSpan(ForegroundColorSpan(Color.parseColor("#87CEEB")), 4, 7, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            it.text = spannable
        }

        // Setup Icon Change Buttons
        navView.findViewById<View>(R.id.btnIcon1)?.setOnClickListener { changeIcon("com.example.myplan.MainActivityAlias1") }
        navView.findViewById<View>(R.id.btnIcon2)?.setOnClickListener { changeIcon("com.example.myplan.MainActivityAlias2") }
        navView.findViewById<View>(R.id.btnIcon3)?.setOnClickListener { changeIcon("com.example.myplan.MainActivityAlias3") }

        fileAdapter = FileAdapter(
            onFileClick = { file ->
                viewModel.selectFile(file.fileName)
                binding.drawerLayout.closeDrawer(GravityCompat.START)
            },
            onDeleteClick = { file ->
                viewModel.deleteFile(file.fileName)
            },
            onMainClick = { file ->
                viewModel.setAsMain(file.fileName)
            },
            onEditClick = { file ->
                val intent = Intent(this, EditScheduleActivity::class.java).apply {
                    putExtra("FILE_NAME", file.fileName)
                }
                startActivity(intent)
                binding.drawerLayout.closeDrawer(GravityCompat.START)
            }
        )

        navView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvFiles)?.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = fileAdapter
        }
    }

    private fun changeIcon(aliasName: String) {
        val pm = packageManager
        val aliases = listOf(
            "com.example.myplan.MainActivityAlias1",
            "com.example.myplan.MainActivityAlias2",
            "com.example.myplan.MainActivityAlias3"
        )

        aliases.forEach { alias ->
            pm.setComponentEnabledSetting(
                ComponentName(this, alias),
                if (alias == aliasName) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
        
        // Disable the main one if we use aliases
        pm.setComponentEnabledSetting(
            ComponentName(this, "com.example.myplan.MainActivity"),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )

        Toast.makeText(this, "Иконка изменена. Перезагрузка...", Toast.LENGTH_SHORT).show()
        
        binding.root.postDelayed({
            val intent = pm.getLaunchIntentForPackage(packageName)
            intent?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(intent)
            exitProcess(0)
        }, 1000)
    }

    private fun setupRecyclerView() {
        binding.daysRecyclerView.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = scheduleAdapter
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.smartScheduleListItems.collectLatest { items ->
                scheduleAdapter.submitList(items)
            }
        }

        lifecycleScope.launch {
            viewModel.allFiles.collectLatest { files ->
                fileAdapter.submitList(files)
            }
        }

        lifecycleScope.launch {
            viewModel.currentFileName.collectLatest { name ->
                supportActionBar?.title = name?.removeSuffix(".txt") ?: getString(R.string.app_name)
            }
        }

        lifecycleScope.launch {
            viewModel.navigateToEditor.collect { fileName ->
                val intent = Intent(this@MainActivity, EditScheduleActivity::class.java).apply {
                    putExtra("FILE_NAME", fileName)
                }
                startActivity(intent)
            }
        }
    }

    private fun getFileName(uri: android.net.Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) result = cursor.getString(index)
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) result = result?.substring(cut + 1)
        }
        return result
    }

    override fun onBackPressed() {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }
}
