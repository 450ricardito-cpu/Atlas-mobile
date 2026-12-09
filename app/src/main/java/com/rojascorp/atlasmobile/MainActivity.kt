package com.rojascorp.atlasmobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var db: AtlasDbHelper
    private lateinit var voice: AtlasVoiceAssistant
    private lateinit var statusTv: TextView
    private lateinit var resultsTv: TextView
    private lateinit var cloudUrlEt: EditText
    private lateinit var queryEt: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = AtlasDbHelper(this)

        val root = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#08090D")) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 60, 44, 60)
        }

        val titleTv = TextView(this).apply {
            text = "🤖 ATLAS Mobile · Rojas Corporation"
            textSize = 21f
            setTextColor(Color.WHITE)
        }
        statusTv = TextView(this).apply {
            text = "Listo para escuchar ('ATLAS' -> 'Sí, dígame') y organizar tu celular."
            textSize = 14f
            setTextColor(Color.parseColor("#22D3EE"))
            setPadding(0, 12, 0, 24)
        }

        cloudUrlEt = EditText(this).apply {
            hint = "URL Centro de Datos Rojas Corp (ej. https://tu-web.streamlit.app)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#9CA3AF"))
        }

        queryEt = EditText(this).apply {
            hint = "Buscar archivo, reporte, grupo o fecha..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#9CA3AF"))
        }

        val btnPerms = Button(this).apply {
            text = "1. Activar Permisos (Voz, Archivos, WhatsApp)"
            setOnClickListener { requestAllPermissions() }
        }
        val btnVoice = Button(this).apply {
            text = "🎙️ Hablar con ATLAS ('ATLAS' -> 'Sí, dígame')"
            setOnClickListener { voice.startListening() }
        }
        val btnScan = Button(this).apply {
            text = "📂 Organizar Imágenes, Videos y WhatsApp"
            setOnClickListener { runScan() }
        }
        val btnSearch = Button(this).apply {
            text = "🔎 Buscar Archivo / Reporte"
            setOnClickListener { handleCommand(queryEt.text.toString()) }
        }
        val btnBackup = Button(this).apply {
            text = "☁️ Respaldar en Rojas Corp y Limpiar (>6 meses)"
            setOnClickListener { runBackupAndClean() }
        }

        resultsTv = TextView(this).apply {
            text = ""
            textSize = 13.5f
            setTextColor(Color.parseColor("#E5E7EB"))
            setPadding(0, 24, 0, 0)
        }

        listOf(titleTv, statusTv, cloudUrlEt, btnPerms, btnVoice, btnScan, queryEt, btnSearch, btnBackup, resultsTv).forEach {
            box.addView(it)
        }
        root.addView(box)
        setContentView(root)

        voice = AtlasVoiceAssistant(
            context = this,
            onStatus = { msg -> runOnUiThread { statusTv.text = msg } },
            onCommandReady = { cmd -> runOnUiThread { handleCommand(cmd) } }
        )
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
            perms.add(Manifest.permission.READ_MEDIA_VIDEO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
        }
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        }
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun runScan() {
        statusTv.text = "Indexando archivos, imágenes y videos..."
        CoroutineScope(Dispatchers.IO).launch {
            val count = AtlasMediaManager.scanAndOrganize(this@MainActivity)
            val stats = db.countStats()
            withContext(Dispatchers.Main) {
                val msg = "Organizados $count archivos. Índice actual: ${stats.second} archivos y ${stats.first} mensajes de WhatsApp."
                statusTv.text = msg
                voice.speak(msg)
            }
        }
    }

    private fun handleCommand(rawCmd: String) {
        val cmd = rawCmd.lowercase().trim()
        if (cmd.contains("limpia") || cmd.contains("respald") || cmd.contains("6 meses")) {
            runBackupAndClean()
            return
        }
        val keyword = cmd
            .replace("buscame", "")
            .replace("búscame", "")
            .replace("buscar", "")
            .replace("archivo", "")
            .replace("el ", "")
            .replace("de ", " ")
            .trim()

        val found = db.searchFiles(keyword = keyword)
        if (found.isEmpty()) {
            val msg = "No encontré archivos que coincidan con $keyword. Pulsa Organizar primero para indexar tu teléfono."
            resultsTv.text = msg
            voice.speak(msg)
        } else {
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val sb = StringBuilder("Encontré ${found.size} archivos:\n\n")
            found.take(8).forEachIndexed { idx, f ->
                sb.append("${idx + 1}. ${f.fileName} (${f.mediaType}) · ${sdf.format(Date(f.modifiedMs))}\n   Ruta: ${f.filePath}\n\n")
            }
            resultsTv.text = sb.toString()
            voice.speak("Encontré ${found.size} archivos. El más reciente es ${found.first().fileName}.")
        }
    }

    private fun runBackupAndClean() {
        val url = cloudUrlEt.text.toString().trim()
        statusTv.text = "Respaldando datos >6 meses en la nube de Rojas Corporation..."
        CoroutineScope(Dispatchers.IO).launch {
            val res = AtlasMediaManager.backupAndCleanOldData(this@MainActivity, url)
            withContext(Dispatchers.Main) {
                resultsTv.text = res
                statusTv.text = "Proceso completado."
                voice.speak(res)
            }
        }
    }

    override fun onDestroy() {
        voice.shutdown()
        super.onDestroy()
    }
}
