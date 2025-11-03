package com.farras154.todolist

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.farras154.todolist.ui.theme.TodoListTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/* ===== Data Classes ===== */
data class TodoItem(
    val id: Int,
    var title: String,
    var description: String,
    var deadline: LocalDate? = null,
    var notificationDays: Int = 1 // Berapa hari sebelum deadline
)

/* ===== Main Activity ===== */
class MainActivity : ComponentActivity() {
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        permissions.forEach { (permission, isGranted) ->
            if (isGranted) {
                android.util.Log.d("Permissions", "$permission granted")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        requestNotificationPermission()
        setContent {
            TodoListTheme {
                var showSplashScreen by remember { mutableStateOf(true) }

                if (showSplashScreen) {
                    SplashScreen(onTimeout = { showSplashScreen = false })
                } else {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        TodoApp()
                    }
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val permissions = arrayOf(
                android.Manifest.permission.SCHEDULE_EXACT_ALARM,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            val permissionsToRequest = permissions.filter {
                androidx.core.content.ContextCompat.checkSelfPermission(this, it) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
            }.toTypedArray()

            if (permissionsToRequest.isNotEmpty()) {
                requestPermissionLauncher.launch(permissionsToRequest)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "TODO_REMINDER",
                "Todo Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pengingat untuk tugas yang akan jatuh tempo"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}

/* ===== Notification Receiver ===== */
class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val title = intent?.getStringExtra("title") ?: "Todo Reminder"
        val description = intent?.getStringExtra("description") ?: ""
        val todoId = intent?.getIntExtra("todo_id", 0) ?: 0

        context?.let {
            val notificationManager = it.getSystemService(NotificationManager::class.java)
            val notification = NotificationCompat.Builder(it, "TODO_REMINDER")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("⏰ $title")
                .setContentText(description)
                .setStyle(NotificationCompat.BigTextStyle().bigText(description))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            notificationManager?.notify(todoId, notification)
        }
    }
}

/* ===== Splash Screen ===== */
@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(2000L)
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // penting: beri padding aman agar tidak tertutup status bar
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text("ToDo List", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/* ===== Navigation & State Management ===== */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val navController = rememberNavController()
    var todoList by remember { mutableStateOf(listOf<TodoItem>()) }
    var isInitialized by remember { mutableStateOf(false) } // ← Tambahkan ini

    LaunchedEffect(Unit) {
        todoList = TodoDataStore.loadTodoList(context)
        isInitialized = true // ← setelah load selesai
    }

    // Simpan otomatis hanya jika sudah inisialisasi
    LaunchedEffect(todoList) {
        if (isInitialized) {
            TodoDataStore.saveTodoList(context, todoList)
        }
    }

    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            TodoListScreen(
                todoList = todoList,
                onDelete = { todoList = todoList - it },
                onEdit = { todo -> navController.navigate("form/${todo.id}") },
                onAdd = { navController.navigate("form") }
            )
        }

        composable("form") {
            TodoFormScreen(
                context = context,
                navController = navController,
                onSave = { title, desc, deadline, notifDays ->
                    val newId = if (todoList.isEmpty()) 1 else todoList.maxOf { it.id } + 1
                    val newTodo = TodoItem(newId, title, desc, deadline, notifDays)
                    todoList = todoList + newTodo
                    scheduleNotification(context, newTodo)
                }
            )
        }

        composable("form/{id}") { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id")?.toIntOrNull()
            val todo = todoList.find { it.id == id }
            if (todo != null) {
                TodoFormScreen(
                    context = context,
                    navController = navController,
                    initialTitle = todo.title,
                    initialDesc = todo.description,
                    initialDeadline = todo.deadline,
                    initialNotifDays = todo.notificationDays,
                    onSave = { newTitle, newDesc, deadline, notifDays ->
                        todoList = todoList.map {
                            if (it.id == id) {
                                val updated = it.copy(
                                    title = newTitle,
                                    description = newDesc,
                                    deadline = deadline,
                                    notificationDays = notifDays
                                )
                                scheduleNotification(context, updated)
                                updated
                            } else it
                        }
                    }
                )
            }
        }
    }
}
private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

suspend fun TodoDataStore.saveTodoList(
    context: Context,
    todoList: List<TodoItem>
) = withContext(Dispatchers.IO) {
    try {
        val arr = JSONArray()
        for (t in todoList) {
            val obj = JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("description", t.description)
                put("deadline", t.deadline?.format(DATE_FORMATTER) ?: "")
                put("notificationDays", t.notificationDays)
            }
            arr.put(obj)
        }
        val file = File(context.filesDir, "todos.json")
        file.writeText(arr.toString())
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

suspend fun TodoDataStore.loadTodoList(context: Context): List<TodoItem> = withContext(Dispatchers.IO) {
    try {
        val file = File(context.filesDir, "todos.json")
        if (!file.exists()) return@withContext emptyList<TodoItem>()
        val text = file.readText()
        if (text.isBlank()) return@withContext emptyList<TodoItem>()

        val arr = JSONArray(text)
        val list = mutableListOf<TodoItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optInt("id", i + 1)
            val title = obj.optString("title", "")
            val desc = obj.optString("description", "")
            val deadlineStr = obj.optString("deadline", "")
            val deadline = if (deadlineStr.isNotBlank()) LocalDate.parse(deadlineStr, DATE_FORMATTER) else null
            val notif = obj.optInt("notificationDays", 1)
            list.add(TodoItem(id, title, desc, deadline, notif))
        }
        return@withContext list
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext emptyList<TodoItem>()
    }
}


/* ===== Schedule Notification ===== */
fun scheduleNotification(context: Context, todo: TodoItem) {
    if (todo.deadline == null) return

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val notificationDate = todo.deadline!!.minusDays(todo.notificationDays.toLong())

    val alarmTime = LocalDateTime.of(
        notificationDate.atStartOfDay().toLocalDate(),
        java.time.LocalTime.of(9, 0)
    )
    val zonedDateTime = alarmTime.atZone(ZoneId.systemDefault())
    val triggerTime = zonedDateTime.toInstant().toEpochMilli()

    val intent = Intent(context, NotificationReceiver::class.java).apply {
        putExtra("title", todo.title)
        putExtra("description", todo.description)
        putExtra("todo_id", todo.id)
    }

    val pendingIntent = PendingIntent.getBroadcast(
        context,
        todo.id,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    try {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    } catch (e: SecurityException) {
        e.printStackTrace()
    }
}

/* ======= HALAMAN LIST ======= */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoListScreen(
    todoList: List<TodoItem>,
    onDelete: (TodoItem) -> Unit,
    onEdit: (TodoItem) -> Unit,
    onAdd: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("📝 Daftar Tugas") },
                // biar app bar tidak menimpa konten di bawah status bar
                windowInsets = TopAppBarDefaults.windowInsets
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd() }) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Tugas")
            }
        },
        // kunci edge-to-edge aman
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        if (todoList.isEmpty()) {
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Belum ada tugas, tekan + untuk menambah.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(todoList) { todo ->
                    TodoCard(
                        todo = todo,
                        onEdit = { onEdit(todo) },
                        onDelete = { onDelete(todo) }
                    )
                }
            }
        }
    }
}

/* ======= HALAMAN FORM ======= */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoFormScreen(
    context: Context,
    navController: NavController,
    initialTitle: String = "",
    initialDesc: String = "",
    initialDeadline: LocalDate? = null,
    initialNotifDays: Int = 1,
    onSave: (String, String, LocalDate?, Int) -> Unit
) {
    var titleState by remember { mutableStateOf(TextFieldValue(initialTitle)) }
    var descState by remember { mutableStateOf(TextFieldValue(initialDesc)) }
    var deadline by remember { mutableStateOf(initialDeadline) }
    var notificationDays by remember { mutableStateOf(initialNotifDays) }
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initialTitle.isEmpty()) "Tambah Tugas" else "Edit Tugas") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                    }
                },
                windowInsets = TopAppBarDefaults.windowInsets
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = titleState,
                onValueChange = { titleState = it },
                label = { Text("Judul Tugas") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = descState,
                onValueChange = { descState = it },
                label = { Text("Deskripsi Tugas") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 5
            )

            Button(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.DateRange,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    deadline?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        ?: "Pilih Deadline"
                )
            }

            if (deadline != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notifikasi $notificationDays hari sebelum deadline")
                    Slider(
                        value = notificationDays.toFloat(),
                        onValueChange = { notificationDays = it.toInt() },
                        valueRange = 1f..30f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Button(
                onClick = {
                    if (titleState.text.isNotBlank()) {
                        onSave(titleState.text, descState.text, deadline, notificationDays)
                        navController.popBackStack()
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(if (initialTitle.isEmpty()) "Simpan" else "Perbarui")
            }
        }
    }

    if (showDatePicker) {
        DeadlinePickerDialog(
            initialDate = deadline ?: LocalDate.now(),
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate ->
                deadline = selectedDate
                showDatePicker = false
            }
        )
    }

}

/* ===== Date Picker Dialog ===== */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DeadlinePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initialMillis = initialDate.atStartOfDay(zone).toInstant().toEpochMilli()

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        // atur rentang tahun sesuai kebutuhan
        yearRange = IntRange(LocalDate.now().year - 2, LocalDate.now().year + 5)
    )

    // (Opsional) blokir tanggal sebelum hari ini:
    // val todayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = datePickerState.selectedDateMillis
                if (millis != null) {
                    val picked = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                    onConfirm(picked)
                } else {
                    onDismiss()
                }
            }) {
                Text("Pilih")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    ) {
        DatePicker(
            state = datePickerState,
            showModeToggle = true,
            // Aktifkan ini kalau mau cegah pilih tanggal lalu:
            // dateValidator = { it >= todayStart }
        )
    }
}
/* ======= CARD ITEM ======= */
@Composable
fun TodoCard(todo: TodoItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    todo.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    todo.description,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (todo.deadline != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Deadline: ${todo.deadline!!.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))} (Notif: ${todo.notificationDays}H)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus")
                }
            }
        }
    }
}