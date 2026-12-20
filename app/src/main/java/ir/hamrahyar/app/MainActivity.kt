package ir.hamrahyar.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import ir.hamrahyar.app.adhan.AdhanScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val tabs = listOf("خانه", "اذان", "قرآن", "تقویم", "تنظیمات")
private val prayerNames = linkedMapOf("Fajr" to "صبح", "Dhuhr" to "ظهر", "Asr" to "عصر", "Maghrib" to "مغرب", "Isha" to "عشا")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { HamrahYarApp() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HamrahYarApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { context.getSharedPreferences("adhan_audio", android.content.Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(0) }
    var audioUri by remember { mutableStateOf(prefs.getString("selected_uri", null)) }
    val defaultTimes = remember { linkedMapOf("Fajr" to "05:00", "Dhuhr" to "12:15", "Asr" to "15:30", "Maghrib" to "17:45", "Isha" to "19:00") }
    val schedulePrefs = remember { context.getSharedPreferences("adhan_schedule", android.content.Context.MODE_PRIVATE) }
    var times by remember {
        mutableStateOf(
            schedulePrefs.getString("times", "").orEmpty().split(";").mapNotNull { item ->
                val pair = item.split("=", limit = 2)
                if (pair.size == 2) pair[0] to pair[1] else null
            }.takeIf { it.isNotEmpty() }?.toMap()?.toMutableMap() ?: defaultTimes.toMutableMap()
        )
    }
    var enabled by remember {
        mutableStateOf(schedulePrefs.getStringSet("selected", setOf("Fajr", "Dhuhr", "Maghrib"))?.toSet() ?: setOf("Fajr", "Dhuhr", "Maghrib"))
    }
    var status by remember { mutableStateOf("برای فعال‌سازی، زمان‌ها و صدای اذان را تنظیم کن.") }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            prefs.edit().putString("selected_uri", uri.toString()).apply()
            audioUri = uri.toString()
            status = "فایل صوتی اذان انتخاب شد."
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) status = "مجوز اعلان داده نشد؛ برای اطلاع‌رسانی وضعیت پخش، اعلان‌ها را فعال کن."
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= 31) {
                val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
                if (alarmManager.canScheduleExactAlarms()) AdhanScheduler.restore(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFB9A5FF), background = androidx.compose.ui.graphics.Color(0xFF0B1020), surface = androidx.compose.ui.graphics.Color(0xFF182238))) {
        Scaffold(
            topBar = { CenterAlignedTopAppBar(title = { Text("همراه‌یار") }, colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface)) },
            bottomBar = { NavigationBar { tabs.forEachIndexed { i, label -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(listOf("⌂","◷","۞","▦","⚙")[i]) }, label = { Text(label) }) } } }
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    when(tab) {
                        0 -> { Text("همراه روزهای روشن", style = MaterialTheme.typography.headlineSmall); Text("ابزارهای روزانه و یادآوری‌های معنوی", color = MaterialTheme.colorScheme.secondary) }
                        1 -> { Text("تنظیم پخش خودکار اذان", style = MaterialTheme.typography.headlineSmall); Text("زمان‌ها را مطابق شهر و تقویم خودت تنظیم کن؛ زمان‌های زیر نمونه‌اند.") }
                        2 -> { Text("قرآن کریم", style = MaterialTheme.typography.headlineSmall); Text("بخش قرآن در حال انتقال به نسخه بومی است. متن کامل و ترجمه باید پیش از انتشار به‌صورت آفلاین بسته‌بندی و بازبینی شود.") }
                        3 -> { Text("تقویم و یادآورها", style = MaterialTheme.typography.headlineSmall); Text("زیرساخت یادآورهای تقویم در نسخه قبلی موجود است؛ انتقال کامل رابط و داده‌ها هنوز انجام نشده است.") }
                        else -> { Text("تنظیمات", style = MaterialTheme.typography.headlineSmall); Text("تنظیمات پخش و اعلان‌ها") }
                    }
                }
                if (tab == 0) {
                    item { Card { Column(Modifier.padding(18.dp)) { Text("امروز"); Text(SimpleDateFormat("EEEE، d MMMM yyyy", Locale("fa")).format(Date())); Text("برای اذان و تنظیمات از نوار پایین استفاده کن.") } } }
                    item { Button(onClick = { tab = 1 }, modifier = Modifier.fillMaxWidth()) { Text("تنظیم اوقات و پخش اذان") } }
                }
                if (tab == 1 || tab == 4) {
                    item { Text("زمان‌های اذان", style = MaterialTheme.typography.titleMedium) }
                    items(prayerNames.toList()) { (key, name) ->
                        Card { Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column { Text("اذان $name"); Text(times[key] ?: "--:--", color = MaterialTheme.colorScheme.secondary) }
                            Row { Checkbox(checked = key in enabled, onCheckedChange = { checked -> enabled = if (checked) enabled + key else enabled - key }); TextButton(onClick = {
                                val current = times[key] ?: "12:00"; val p = current.split(":")
                                TimePickerDialog(context, { _, h, m -> times = times.toMutableMap().also { it[key] = "%02d:%02d".format(h,m) } }, p[0].toInt(), p[1].toInt(), true).show()
                            }) { Text("تغییر زمان") } }
                        } }
                    }
                    item { Button(onClick = {
                        val alarm = context.getSystemService(android.app.AlarmManager::class.java)
                        AdhanScheduler.saveAndSchedule(context, times, enabled)
                        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                            status = "زمان‌ها ذخیره شدند؛ مجوز هشدار دقیق را فعال کن و به برنامه برگرد تا زمان‌بندی انجام شود."
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                        } else {
                            status = "زمان‌بندی اذان‌های انتخاب‌شده ذخیره شد."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("ذخیره و فعال‌سازی زمان‌بندی") } }
                    item { OutlinedButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) { Text(if (audioUri == null) "انتخاب فایل صوتی اذان" else "تغییر فایل صوتی اذان") } }
                    item { Text(if (audioUri == null) "هنوز فایل صوتی انتخاب نشده است." else "فایل صوتی انتخاب شده است.", color = MaterialTheme.colorScheme.secondary) }
                    item { Text(status, color = MaterialTheme.colorScheme.primary) }
                    item { Text("نکته: زمان‌های پیش‌فرض نمونه‌اند و باید با اوقات شرعی محل زندگی جایگزین شوند.", style = MaterialTheme.typography.bodySmall) }
                }
                if (tab == 0) {
                    item { Text("امکانات همراه‌یار", style = MaterialTheme.typography.titleMedium) }
                    items(listOf("اوقات شرعی و پخش اذان", "قرآن و ترجمه", "تقویم و یادآورها", "تنظیمات برنامه")) { label -> Card { Text(label, Modifier.padding(16.dp)) } }
                }
                if (tab == 2 || tab == 3) item { Text("این بخش هنوز در بازنویسی Kotlin تکمیل نشده و در نسخه انتشار نهایی باید جایگزین شود.", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
