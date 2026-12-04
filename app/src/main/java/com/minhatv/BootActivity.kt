package com.minhatv

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class BootActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    private var selectedIndex = 0 // 0 = MinhaTV, 1 = Samsung DeX
    private var defaultIndex = 0
    private var secondsLeft = 5
    private var timerRunning = true
    private var en = false

    private lateinit var optionTvBox: LinearLayout
    private lateinit var optionDexBox: LinearLayout
    private lateinit var optionTvTitle: TextView
    private lateinit var optionDexTitle: TextView
    private lateinit var statusLine: TextView
    private lateinit var defaultBtn: TextView

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!timerRunning) return
            if (secondsLeft <= 0) {
                bootSelection(selectedIndex)
            } else {
                updateStatusText()
                secondsLeft--
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Se uma TV/monitor externo estiver conectado e esta tela abriu no celular,
        // redireciona a própria tela de BIOS para o monitor externo.
        val extDisplay = getExternalDisplay()
        if (extDisplay != null &&
            currentDisplayId() == Display.DEFAULT_DISPLAY &&
            !intent.getBooleanExtra("redirected", false) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        ) {
            val redirect = Intent(this, BootActivity::class.java).apply {
                putExtra("redirected", true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opts = ActivityOptions.makeBasic().setLaunchDisplayId(extDisplay.displayId)
            startActivity(redirect, opts.toBundle())
            finish()
            return
        }

        prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        en = prefs.getString("lang", "pt") == "en"
        defaultIndex = prefs.getInt("default_boot", 0).coerceIn(0, 1)
        selectedIndex = defaultIndex

        buildBiosUi()
        refreshSelectionVisuals()
        handler.post(tickRunnable)
    }

    override fun onDestroy() {
        timerRunning = false
        handler.removeCallbacks(tickRunnable)
        super.onDestroy()
    }

    private fun getExternalDisplay(): Display? {
        val dm = getSystemService(DISPLAY_SERVICE) as DisplayManager
        return dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
    }

    private fun currentDisplayId(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.displayId
        }
    }

    private fun cancelTimer() {
        if (timerRunning) {
            timerRunning = false
            handler.removeCallbacks(tickRunnable)
            updateStatusText()
        }
    }

    private fun updateStatusText() {
        statusLine.text = if (timerRunning) {
            if (en) {
                "Auto-booting option ${selectedIndex + 1} in ${secondsLeft}s...  (Press ↑/↓ to cancel)"
            } else {
                "Iniciando opção ${selectedIndex + 1} automaticamente em ${secondsLeft}s...  (Use ↑/↓ para pausar)"
            }
        } else {
            if (en) {
                "Timer paused. Press OK / ENTER or tap an option to boot."
            } else {
                "Contador pausado. Pressione OK / ENTER ou toque na opção para iniciar."
            }
        }
    }

    private fun buildBiosUi() {
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()

        val extDisplay = getExternalDisplay()
        val outputLabel = if (extDisplay != null) {
            "HDMI / EXTERNAL (${extDisplay.name})"
        } else {
            "INTERNAL DISPLAY"
        }

        fun boxBg(fill: Int, stroke: Int, strokeW: Int = 2) = GradientDrawable().apply {
            setColor(fill)
            setStroke(dp(strokeW), stroke)
            cornerRadius = dp(6).toFloat()
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF05070B.toInt())
            setPadding(dp(28), dp(24), dp(28), dp(24))
        }

        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = boxBg(0xFF080C14.toInt(), 0xFF283852.toInt(), 2)
            setPadding(dp(28), dp(24), dp(28), dp(22))
        }

        // Cabeçalho estilo BIOS
        val topHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topHeader.addView(TextView(this).apply {
            text = "MINHATV DUAL-BOOT MANAGER  v1.0"
            typeface = Typeface.MONOSPACE
            textSize = 14f
            setTextColor(0xFF38BDF8.toInt())
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))

        topHeader.addView(TextView(this).apply {
            text = "OUTPUT: $outputLabel"
            typeface = Typeface.MONOSPACE
            textSize = 11.5f
            setTextColor(0xFF94A3B8.toInt())
        })
        frame.addView(topHeader)

        // Linha divisória
        frame.addView(View(this).apply {
            setBackgroundColor(0xFF1E293B.toInt())
        }, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(12)
            bottomMargin = dp(18)
        })

        // Pergunta principal
        frame.addView(TextView(this).apply {
            text = if (en) "Hay,selec sistem." else "Olá, selecione o sistema quê ira utilizar."
            typeface = Typeface.MONOSPACE
            textSize = 21f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })

        frame.addView(TextView(this).apply {
            text = if (en) {
                "Select an environment below to boot:"
            } else {
                "Selecione o sistema abaixo para iniciar:"
            }
            typeface = Typeface.MONOSPACE
            textSize = 13f
            setTextColor(0xFF94A3B8.toInt())
        }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4)
            bottomMargin = dp(18)
        })

        // Opção 1: MinhaTV
        optionTvTitle = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }
        val optionTvSub = TextView(this).apply {
            text = if (en) {
                "   Full-screen Smart TV interface, Streaming, Games & Remote"
            } else {
                "   Interface Smart TV em tela cheia, Streaming, Jogos e Controle"
            }
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(0xFF94A3B8.toInt())
        }
        optionTvBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            isFocusable = true
            isClickable = true
            addView(optionTvTitle)
            addView(optionTvSub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            setOnClickListener {
                selectedIndex = 0
                bootSelection(0)
            }
        }
        frame.addView(optionTvBox, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(12)
        })

        // Opção 2: Samsung DeX
        optionDexTitle = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }
        val optionDexSub = TextView(this).apply {
            text = if (en) {
                "   Standard desktop workspace with multi-window & taskbar"
            } else {
                "   Área de trabalho padrão com janelas e barra de tarefas"
            }
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(0xFF94A3B8.toInt())
        }
        optionDexBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            isFocusable = true
            isClickable = true
            addView(optionDexTitle)
            addView(optionDexSub, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
            setOnClickListener {
                selectedIndex = 1
                bootSelection(1)
            }
        }
        frame.addView(optionDexBox, LinearLayout.LayoutParams(-1, -2))

        // Espaço flexível até o rodapé
        frame.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

        // Rodapé com contador e botão de definir padrão
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        statusLine = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12.5f
            setTextColor(0xFF38BDF8.toInt())
        }
        footer.addView(statusLine, LinearLayout.LayoutParams(0, -2, 1f))

        defaultBtn = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            isFocusable = true
            isClickable = true
            background = boxBg(0xFF131C2E.toInt(), 0xFF38BDF8.toInt(), 1)
            setOnClickListener {
                cancelTimer()
                defaultIndex = selectedIndex
                prefs.edit().putInt("default_boot", defaultIndex).apply()
                refreshSelectionVisuals()
            }
        }
        footer.addView(defaultBtn)

        frame.addView(footer)
        root.addView(frame, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun refreshSelectionVisuals() {
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()

        fun cardStyle(selected: Boolean) = GradientDrawable().apply {
            setColor(if (selected) 0xFF132238.toInt() else 0xFF0B101B.toInt())
            setStroke(dp(if (selected) 2 else 1), if (selected) 0xFF38BDF8.toInt() else 0xFF1E293B.toInt())
            cornerRadius = dp(8).toFloat()
        }

        val tvDefTag = if (defaultIndex == 0) (if (en) "  [DEFAULT]" else "  [PADRÃO]") else ""
        val dexDefTag = if (defaultIndex == 1) (if (en) "  [DEFAULT]" else "  [PADRÃO]") else ""

        optionTvTitle.text = (if (selectedIndex == 0) "▶ [ 1 ]  " else "   [ 1 ]  ") +
            (if (en) "MinhaTV  (Smart TV Mode)" else "MinhaTV  (Modo Smart TV)") + tvDefTag
        optionTvTitle.setTextColor(if (selectedIndex == 0) Color.WHITE else 0xFFCBD5E1.toInt())
        optionTvBox.background = cardStyle(selectedIndex == 0)

        optionDexTitle.text = (if (selectedIndex == 1) "▶ [ 2 ]  " else "   [ 2 ]  ") +
            (if (en) "Samsung DeX  (Desktop Mode)" else "Samsung DeX  (Modo Desktop)") + dexDefTag
        optionDexTitle.setTextColor(if (selectedIndex == 1) Color.WHITE else 0xFFCBD5E1.toInt())
        optionDexBox.background = cardStyle(selectedIndex == 1)

        defaultBtn.text = if (en) {
            "Set #${selectedIndex + 1} as Default"
        } else {
            "Definir #${selectedIndex + 1} como Padrão"
        }
    }

    private fun bootSelection(index: Int) {
        timerRunning = false
        handler.removeCallbacks(tickRunnable)

        if (index == 0) {
            val launchTv = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val extDisplay = getExternalDisplay()
            if (extDisplay != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val opts = ActivityOptions.makeBasic().setLaunchDisplayId(extDisplay.displayId)
                startActivity(launchTv, opts.toBundle())
            } else {
                startActivity(launchTv)
            }
            finish()
        } else {
            // Fecha o gerenciador de boot para revelar o Samsung DeX por baixo
            finish()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                cancelTimer()
                selectedIndex = if (selectedIndex == 0) 1 else 0
                refreshSelectionVisuals()
                return true
            }
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> {
                selectedIndex = 0
                bootSelection(0)
                return true
            }
            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> {
                selectedIndex = 1
                bootSelection(1)
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                bootSelection(selectedIndex)
                return true
            }
            KeyEvent.KEYCODE_BACK -> {
                cancelTimer()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
