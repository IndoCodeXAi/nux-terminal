package com.nuxterminal.app

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.ScrollingMovementMethod
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var outputView: TextView
    private lateinit var inputView: EditText
    private lateinit var scrollView: ScrollView
    private lateinit var toolbar: LinearLayout
    private lateinit var btnNewSession: Button
    private lateinit var btnKeyboard: Button
    private lateinit var btnSettings: Button

    private val sessions = mutableListOf<TerminalSession>()
    private var currentSessionIndex = -1
    private val handler = Handler(Looper.getMainLooper())
    private var currentDir: String = System.getProperty("user.dir") ?: "/data/data/com.nuxterminal.app/files"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            buildUI()
        } catch (e: Exception) {
            // Jika gagal membangun UI, tampilkan error agar tidak force close sepi
            val tv = TextView(this)
            tv.text = "Nux Terminal gagal dimulai:\n${e.message}\n\nCoba pasang ulang APK atau beri izin penyimpanan."
            tv.textSize = 14f
            tv.typeface = android.graphics.Typeface.MONOSPACE
            tv.setTextColor(Color.parseColor("#FF0000"))
            tv.setBackgroundColor(Color.parseColor("#121212"))
            tv.setPadding(20, 20, 20, 20)
            setContentView(tv)
            return
        }

        // Toolbar actions
        btnNewSession.setOnClickListener { newSession() }
        btnKeyboard.setOnClickListener { toggleKeyboard() }
        btnSettings.setOnClickListener { showSettings() }

        // Initialize default session
        newSession()
    }

    private fun buildUI() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        // Toolbar
        toolbar = LinearLayout(this)
        toolbar.orientation = LinearLayout.HORIZONTAL
        toolbar.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dpToPx(48)
        )
        toolbar.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))

        btnNewSession = makeToolbarBtn("+ Sesi")
        btnKeyboard = makeToolbarBtn("Papanketik")
        btnSettings = makeToolbarBtn("Pengaturan")

        toolbar.addView(btnNewSession)
        toolbar.addView(btnKeyboard)
        toolbar.addView(btnSettings)
        root.addView(toolbar)

        // Terminal output
        scrollView = ScrollView(this)
        outputView = TextView(this)
        outputView.text = "Nux Terminal v1.0\nARM64 (arm64-v8a)\nKetik perintah Linux dan tekan ENTER.\nContoh: ls, pwd, mkdir, cat\n\n$ "
        outputView.textSize = 14f
        outputView.typeface = android.graphics.Typeface.MONOSPACE
        outputView.movementMethod = ScrollingMovementMethod()
        outputView.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10))
        outputView.setTextColor(Color.parseColor("#00FF00"))
        outputView.setBackgroundColor(Color.parseColor("#121212"))
        scrollView.addView(outputView)
        val svParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0, 1f
        )
        scrollView.layoutParams = svParams
        root.addView(scrollView)

        // Input line
        inputView = EditText(this)
        inputView.textSize = 14f
        inputView.typeface = android.graphics.Typeface.MONOSPACE
        inputView.setTextColor(Color.parseColor("#FFFFFF"))
        inputView.setHintTextColor(Color.parseColor("#888888"))
        inputView.hint = "Ketik perintah..."
        inputView.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        inputView.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_DONE
        inputView.setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(8))
        inputView.setBackgroundColor(Color.parseColor("#1E1E1E"))

        // Detect Enter via key listener (hardware keyboard)
        inputView.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                val cmd = inputView.text.toString()
                inputView.text.clear()
                executeCommand(cmd)
                true
            } else {
                false
            }
        }

        // Detect Enter via IME action (soft keyboard)
        inputView.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_UNSPECIFIED) {
                val cmd = inputView.text.toString()
                inputView.text.clear()
                executeCommand(cmd)
                true
            } else {
                false
            }
        }

        val ivParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dpToPx(48)
        )
        inputView.layoutParams = ivParams
        root.addView(inputView)

        setContentView(root)
    }

    private fun makeToolbarBtn(text: String): Button {
        val b = Button(this)
        b.text = text
        b.textSize = 12f
        b.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
        b.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.MATCH_PARENT
        )
        b.setBackgroundColor(Color.parseColor("#1E1E1E"))
        b.setTextColor(Color.parseColor("#00FF00"))
        return b
    }

    private fun newSession() {
        val session = TerminalSession()
        sessions.add(session)
        currentSessionIndex = sessions.size - 1
        appendOutput("Sesi baru dimulai. PID sesi: ${session.pid}\n$ ")
        scrollToBottom()
        requestFocusInput()
    }

    private fun executeCommand(cmd: String) {
        if (cmd.isBlank()) {
            appendOutput("$ ")
            return
        }

        // Add to history
        if (currentSessionIndex >= 0) {
            sessions[currentSessionIndex].history.add(cmd)
        }

        // Handle built-in commands
        when {
            cmd.equals("clear", ignoreCase = true) -> {
                outputView.text = ""
                appendOutput("$ ")
                return
            }
            cmd.equals("exit", ignoreCase = true) -> {
                appendOutput("Keluar dari sesi.\n$ ")
                return
            }
            cmd.startsWith("cd ") -> {
                val dir = cmd.substring(3).trim()
                changeDirectory(dir)
                return
            }
            cmd.equals("cd", ignoreCase = true) -> {
                changeDirectory(System.getProperty("user.home") ?: currentDir)
                return
            }
            cmd.equals("history", ignoreCase = true) -> {
                if (currentSessionIndex >= 0) {
                    val h = sessions[currentSessionIndex].history
                    if (h.isEmpty()) appendOutput("Belum ada riwayat.\n")
                    else {
                        h.forEachIndexed { i, c -> appendOutput("${i + 1}  $c\n") }
                    }
                }
                appendOutput("$ ")
                return
            }
        }

        appendOutput("$ $cmd\n")

        // Run command in background thread
        thread(isDaemon = true) {
            try {
                val dir = java.io.File(currentDir)
                val process = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .directory(dir)
                    .redirectErrorStream(true)
                    .start()

                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val l = line!!
                    handler.post { appendOutput("$l\n") }
                }
                reader.close()

                val exitCode = process.waitFor()
                handler.post {
                    appendOutput("[Kode keluar: $exitCode]\n$ ")
                    scrollToBottom()
                }
            } catch (e: Exception) {
                handler.post {
                    appendOutput("Error: ${e.message ?: "tidak diketahui"}\n$ ")
                    scrollToBottom()
                }
            }
        }
    }

    private fun changeDirectory(dir: String) {
        val f = java.io.File(dir)
        if (!f.exists()) {
            appendOutput("cd: tidak ada file atau direktori: $dir\n$ ")
            return
        }
        if (!f.isDirectory) {
            appendOutput("cd: bukan direktori: $dir\n$ ")
            return
        }
        currentDir = f.absolutePath
        appendOutput("$ ")
    }

    private fun appendOutput(text: String) {
        outputView.append(text)
    }

    private fun scrollToBottom() {
        handler.post {
            scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun requestFocusInput() {
        handler.post {
            inputView.requestFocus()
            try {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(inputView, InputMethodManager.SHOW_IMPLICIT)
            } catch (e: Exception) {
                // Abaikan jika keyboard tidak bisa ditampilkan
            }
        }
    }

    private fun toggleKeyboard() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.toggleSoftInput(InputMethodManager.SHOW_IMPLICIT, 0)
        } catch (e: Exception) {
            // Abaikan
        }
    }

    private fun showSettings() {
        try {
            AlertDialog.Builder(this)
                .setTitle("Pengaturan Nux Terminal")
                .setMessage("Lingkungan: proot userspace (rootfs belum diintegrasikan)\nTema: Gelap\nFont: Monospace\nDirektori kerja: $currentDir\n\nFitur lanjutan (proot + Alpine/Debian rootfs) akan tersedia dalam update mendatang.")
                .setPositiveButton("OK") { _, _ -> }
                .show()
        } catch (e: Exception) {
            Toast.makeText(this, "Pengaturan error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun dpToPx(dp: Int): Int {
        val scale = resources.displayMetrics.density
        return (dp * scale + 0.5f).toInt()
    }

    override fun onResume() {
        super.onResume()
        // Jangan memaksa showSoftInput di onResume untuk menghindari crash pada beberapa perangkat
        requestFocusInput()
    }
}

/**
 * Representasi satu sesi terminal.
 * Setiap sesi memiliki riwayat perintah dan PID sendiri.
 */
class TerminalSession {
    val pid: Int = (Math.random() * 100000).toInt()
    val history: MutableList<String> = mutableListOf()
    var startedAt: Long = System.currentTimeMillis()
}

/**
 * Abstraksi lingkungan Linux userspace (proot).
 * Di masa depan akan diintegrasikan dengan proot binary + rootfs Alpine/Debian
 * untuk menjalankan apk, apt, bash, nano, vi, dll. secara asli.
 */
object LinuxEnvironment {
    fun isAvailable(): Boolean = false

    fun startProot(rootfsPath: String): Boolean {
        return false
    }
}
