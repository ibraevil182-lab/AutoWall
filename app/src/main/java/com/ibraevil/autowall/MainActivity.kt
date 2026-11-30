package com.ibraevil.autowall

import android.app.WallpaperManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("autowall", MODE_PRIVATE) }
    private var folderName by mutableStateOf("لم يتم اختيار مجلد")
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.edit().putString("tree_uri", uri.toString()).apply()
            folderName = DocumentFile.fromTreeUri(this, uri)?.name ?: "المجلد المحدد"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs.getString("tree_uri", null)?.let { saved ->
            folderName = DocumentFile.fromTreeUri(this, Uri.parse(saved))?.name ?: "المجلد المحدد"
        }
        setContent {
            MaterialTheme {
                var interval by remember { mutableIntStateOf(prefs.getInt("interval", 6)) }
                var mode by remember { mutableStateOf(prefs.getString("mode", "random") ?: "random") }
                var target by remember { mutableStateOf(prefs.getString("target", "both") ?: "both") }
                var status by remember { mutableStateOf("التغيير التلقائي متوقف") }

                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("AutoWall", style = MaterialTheme.typography.headlineLarge)
                        Text("غيّر خلفية موبايلك تلقائيًا من صورك")
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("مجلد الصور", style = MaterialTheme.typography.titleMedium)
                                Text(folderName)
                                Button(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("اختيار مجلد")
                                }
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("فترة تغيير الخلفية", style = MaterialTheme.typography.titleMedium)
                                listOf(1, 3, 6, 12, 24).forEach { hours ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = interval == hours, onClick = {
                                            interval = hours; prefs.edit().putInt("interval", hours).apply()
                                        })
                                        Text("كل $hours ساعة")
                                    }
                                }
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("طريقة الاختيار", style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = mode == "random", onClick = {
                                        mode = "random"; prefs.edit().putString("mode", mode).apply()
                                    }); Text("عشوائي")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = mode == "ordered", onClick = {
                                        mode = "ordered"; prefs.edit().putString("mode", mode).apply()
                                    }); Text("بالترتيب")
                                }
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("مكان تغيير الخلفية", style = MaterialTheme.typography.titleMedium)
                                listOf("both" to "الشاشة الرئيسية والقفل", "home" to "الشاشة الرئيسية فقط", "lock" to "شاشة القفل فقط").forEach { (value, label) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = target == value, onClick = {
                                            target = value; prefs.edit().putString("target", value).apply()
                                        }); Text(label)
                                    }
                                }
                            }
                        }
                        Button(onClick = {
                            val uri = prefs.getString("tree_uri", null)
                            if (uri == null) status = "اختار مجلد الصور الأول"
                            else {
                                val request = PeriodicWorkRequestBuilder<WallpaperWorker>(interval.toLong(), TimeUnit.HOURS)
                                    .build()
                                WorkManager.getInstance(this@MainActivity).enqueueUniquePeriodicWork(
                                    "autowall_rotation", ExistingPeriodicWorkPolicy.UPDATE, request
                                )
                                status = "تم تشغيل التغيير التلقائي"
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("تشغيل التغيير التلقائي") }

                        OutlinedButton(onClick = {
                            WorkManager.getInstance(this@MainActivity).cancelUniqueWork("autowall_rotation")
                            status = "تم إيقاف التغيير التلقائي"
                        }, modifier = Modifier.fillMaxWidth()) { Text("إيقاف التغيير التلقائي") }

                        OutlinedButton(onClick = {
                            val uri = prefs.getString("tree_uri", null)
                            if (uri == null) status = "اختار مجلد الصور الأول"
                            else {
                                val request = OneTimeWorkRequestBuilder<WallpaperWorker>().build()
                                WorkManager.getInstance(this@MainActivity).enqueue(request)
                                status = "جاري تغيير الخلفية..."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("تغيير الخلفية الآن") }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Text("ملاحظة: أندرويد قد يؤخر التغيير الدوري قليلًا لتوفير البطارية.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
