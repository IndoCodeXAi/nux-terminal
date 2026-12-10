package com.nuxterminal.app

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.concurrent.thread

const val TAG = "NuxTerminal"

class MainActivity : AppCompatActivity() {

    private lateinit var outputView: TextView
    private lateinit var inputView: EditText
    private lateinit var scrollView: ScrollView
    private lateinit var root: LinearLayout
    private lateinit var btnExecute: Button

    private val sessions = mutableListOf<TerminalSession>()
    private var currentSessionIndex = -1
    private val handler = Handler(Looper.getMainLooper())
    private var currentDir: String = System.getProperty("user.dir") ?: "/data/data/com.nuxterminal.app/files"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate started")

        try {
            buildSimpleUI()
            Log.d(TAG, "UI built successfully")
        } catch (e: Exception) {
            Log.e(TAG, "buildUI failed", e)
            showFatalError("Gagal membangun UI:\n${e.message ?: "tidak diketahui"}\n\nLogcat diperlukan untuk debug.")
            return
        }

        try {
            newSession()
            Log.d(TAG, "newSession done")
        } catch (e: Exception) {
            Log.e(TAG, "newSession failed", e)
            appendOutputSafe("Error memulai sesi: ${e.message ?: "tidak diketahui"}\n$ ")
        }
    }

    private fun buildSimpleUI() {
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        // Output
        scrollView = ScrollView(this)
        outputView = TextView(this)
        outputView.text = "Nux Terminal v1.0 (ARM64)\nKetik perintah, lalu tekan JALANKAN atau ENTER.\nContoh: ls, pwd, mkdir, cat\n\n$ "
        outputView.textSize = 16f
        outputView.typeface = android.graphics.Typeface.MONOSPACE
        outputView.movementMethod = ScrollingMovementMethod()
        outputView.setPadding(12, 12, 12, 12)
        outputView.setTextColor(Color.parseColor("#00FF00"))
        outputView.setBackgroundColor(Color.parseColor("#121212"))
        scrollView.addView(outputView)

        val svParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0, 1f
        )
        scrollView.layoutParams = svParams
        root.addView(scrollView)

        // Input row: EditText + Jalankan button
        val inputRow = LinearLayout(this)
        inputRow.orientation = LinearLayout.HORIZONTAL
        inputRow.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            56
        )

        inputView = EditText(this)
        inputView.textSize = 16f
        inputView.typeface = android.graphics.Typeface.MONOSPACE
        inputView.setTextColor(Color.parseColor("#FFFFFF"))
        inputView.setHintTextColor(Color.parseColor("#888888"))
        inputView.hint = "Ketik perintah..."
        inputView.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        inputView.imeOptions = EditorInfo.IME_ACTION_GO or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        inputView.setPadding(12, 10, 8, 10)
        inputView.setBackgroundColor(Color.parseColor("#1E1E1E"))

        // Enter via hardware keyboard
        inputView.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN) {
                val cmd = inputView.text.toString()
                inputView.text.clear()
                executeCommand(cmd)
                true
            } else false
        }

        // Enter via soft keyboard (GO/DONE/UNSPECIFIED)
        inputView.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_SEND ||
                actionId == EditorInfo.IME_ACTION_UNSPECIFIED) {
                val cmd = inputView.text.toString()
                inputView.text.clear()
                executeCommand(cmd)
                true
            } else false
        }

        val inputParams = LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        )
        inputView.layoutParams = inputParams
        inputRow.addView(inputView)

        btnExecute = Button(this)
        btnExecute.text = "JALANKAN"
        btnExecute.textSize = 14f
        btnExecute.setTextColor(Color.parseColor("#FFFFFF"))
        btnExecute.setBackgroundColor(Color.parseColor("#00FF00"))
        btnExecute.setPadding(16, 8, 16, 8)
        btnExecute.setOnClickListener {
            val cmd = inputView.text.toString()
            inputView.text.clear()
            executeCommand(cmd)
        }
        val btnParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.MATCH_PARENT
        )
        btnExecute.layoutParams = btnParams
        inputRow.addView(btnExecute)

        root.addView(inputRow)

        setContentView(root)
        Log.d(TAG, "setContentView done")
    }

    private fun showFatalError(msg: String) {
        try {
            val tv = TextView(this)
            tv.text = msg
            tv.textSize = 14f
            tv.typeface = android.graphics.Typeface.MONOSPACE
            tv.setTextColor(Color.parseColor("#FF0000"))
            tv.setBackgroundColor(Color.parseColor("#121212"))
            tv.setPadding(20, 20, 20, 20)
            tv.movementMethod = ScrollingMovementMethod()
            setContentView(tv)
        } catch (e: Exception) {
            Log.e(TAG, "Even fatal error view failed", e)
        }
    }

    private fun newSession() {
        val session = TerminalSession()
        sessions.add(session)
        currentSessionIndex = sessions.size - 1
        appendOutputSafe("Sesi baru (PID ${session.pid})\n$ ")
        scrollToBottomSafe()
        requestFocusInputSafe()
    }

    private fun executeCommand(cmd: String) {
        if (cmd.isBlank()) {
            appendOutputSafe("$ ")
            return
        }

        if (currentSessionIndex >= 0) {
            sessions[currentSessionIndex].history.add(cmd)
        }

        Log.d(TAG, "Executing: $cmd in dir: $currentDir")

        when {
            cmd.equals("clear", ignoreCase = true) -> {
                outputView.text = ""
                appendOutputSafe("$ ")
                return
            }
            cmd.equals("exit", ignoreCase = true) -> {
                appendOutputSafe("Keluar.\n$ ")
                return
            }
            cmd.startsWith("cd ") -> {
                changeDirectory(cmd.substring(3).trim())
                return
            }
            cmd.equals("cd", ignoreCase = true) -> {
                changeDirectory(System.getProperty("user.home") ?: currentDir)
                return
            }
            cmd.equals("history", ignoreCase = true) -> {
                if (currentSessionIndex >= 0) {
                    val h = sessions[currentSessionIndex].history
                    if (h.isEmpty()) appendOutputSafe("Belum ada riwayat.\n")
                    else h.forEachIndexed { i, c -> appendOutputSafe("${i + 1}  $c\n") }
                }
                appendOutputSafe("$ ")
                return
            }
        }

        appendOutputSafe("$ $cmd\n")

        thread(isDaemon = true) {
            try {
                val process = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .directory(java.io.File(currentDir))
                    .redirectErrorStream(true)
                    .start()

                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val l = line!!
                    handler.post { appendOutputSafe("$l\n") }
                }
                reader.close()

                val exitCode = process.waitFor()
                handler.post {
                    appendOutputSafe("[Keluar: $exitCode]\n$ ")
                    scrollToBottomSafe()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Command execution failed", e)
                handler.post {
                    appendOutputSafe("Error: ${e.message ?: "tidak diketahui"}\n$ ")
                    scrollToBottomSafe()
                }
            }
        }
    }

    private fun changeDirectory(dir: String) {
        val f = java.io.File(dir)
        if (!f.exists()) {
            appendOutputSafe("cd: tidak ada: $dir\n$ ")
            return
        }
        if (!f.isDirectory) {
            appendOutputSafe("cd: bukan direktori: $dir\n$ ")
            return
        }
        currentDir = f.absolutePath
        appendOutputSafe("$ ")
    }

    private fun appendOutputSafe(text: String) {
        try {
            outputView.append(text)
        } catch (e: Exception) {
            Log.e(TAG, "appendOutput failed", e)
        }
    }

    private fun scrollToBottomSafe() {
        try {
            handler.post { scrollView.fullScroll(View.FOCUS_DOWN) }
        } catch (e: Exception) {
            Log.e(TAG, "scroll failed", e)
        }
    }

    private fun requestFocusInputSafe() {
        try {
            handler.post {
                inputView.requestFocus()
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(inputView, InputMethodManager.SHOW_IMPLICIT)
            }
        } catch (e: Exception) {
            Log.e(TAG, "keyboard failed", e)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            inputView.requestFocus()
        } catch (e: Exception) {
            Log.e(TAG, "onResume focus failed", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "onDestroy")
    }
}

class TerminalSession {
    val pid: Int = (Math.random() * 100000).toInt()
    val history: MutableList<String> = mutableListOf()
    var startedAt: Long = System.currentTimeMillis()
}
