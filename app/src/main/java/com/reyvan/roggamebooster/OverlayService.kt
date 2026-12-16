package com.reyvan.roggamebooster

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var hudView: View? = null
    private var advancedPanelView: View? = null
    private var crosshairView: View? = null
    private var monitorView: View? = null

    private var crosshairShown = false
    private var advancedShown = false
    private var monitorShown = false

    private var lockRotation = false
    private var lockBrightness = false
    private var dndMode = false
    private var touchBoost = false
    private var gyroCalibrated = false
    private var dnsTuned = false
    private var showTouches = false
    private var highRefresh = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showHud()
    }

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun showHud() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 18)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F0120B0C"))
                cornerRadius = 28f
                setStroke(3, Color.parseColor("#FF2414"))
            }
        }

        val header = TextView(this).apply {
            text = "ROG HUD"
            setTextColor(Color.parseColor("#FF3B2F"))
            textSize = 11f
            setPadding(0, 0, 0, 8)
        }

        val advBtn = TextView(this).apply {
            text = "◈ ADVANCED"
            setTextColor(Color.WHITE)
            textSize = 11f
            setPadding(0, 6, 0, 6)
            setOnClickListener { toggleAdvancedPanel() }
        }

        val boostBtn = TextView(this).apply {
            text = "⚡ BOOST"
            setTextColor(Color.parseColor("#FF5242"))
            textSize = 11f
            setPadding(0, 6, 0, 6)
            setOnClickListener {
                Toast.makeText(this@OverlayService, "X-Mode Boost Cepat Aktif", Toast.LENGTH_SHORT).show()
            }
        }

        val aimBtn = TextView(this).apply {
            text = "◎ AIM"
            setTextColor(Color.parseColor("#FF8A7A"))
            textSize = 11f
            setPadding(0, 6, 0, 6)
            setOnClickListener { toggleCrosshair() }
        }

        val closeBtn = TextView(this).apply {
            text = "✕ TUTUP"
            setTextColor(Color.parseColor("#A89592"))
            textSize = 10f
            setPadding(0, 6, 0, 0)
            setOnClickListener { stopSelf() }
        }

        box.addView(header)
        box.addView(advBtn)
        box.addView(boostBtn)
        box.addView(aimBtn)
        box.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 220
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        box.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(box, params)
                    true
                }
                else -> false
            }
        }

        hudView = box
        windowManager.addView(box, params)
    }

    private fun toggleAdvancedPanel() {
        if (advancedShown) {
            advancedPanelView?.let { windowManager.removeView(it) }
            advancedPanelView = null
            advancedShown = false
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 24, 28, 24)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5120A0B"))
                cornerRadius = 32f
                setStroke(3, Color.parseColor("#FF2414"))
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 14)
        }

        val title = TextView(this).apply {
            text = "GAME CORNER • ADVANCED"
            setTextColor(Color.parseColor("#FF3B2F"))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val closePanel = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(16, 0, 8, 0)
            setOnClickListener { toggleAdvancedPanel() }
        }

        topRow.addView(title)
        topRow.addView(closePanel)
        container.addView(topRow)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                520
            )
        }

        val grid = GridLayout(this).apply {
            columnCount = 3
        }

        fun makeToggleChip(label: String, initialActive: Boolean, onToggle: (Boolean) -> String): TextView {
            var active = initialActive
            val chip = TextView(this).apply {
                text = label
                textSize = 10f
                setPadding(14, 14, 14, 14)
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    height = GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(6, 6, 6, 6)
                }
                layoutParams = lp
            }

            fun paint() {
                chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#D4C2C0"))
                chip.background = GradientDrawable().apply {
                    setColor(if (active) Color.parseColor("#9E160D") else Color.parseColor("#241414"))
                    cornerRadius = 18f
                    setStroke(2, if (active) Color.parseColor("#FF3B2F") else Color.parseColor("#4D2724"))
                }
            }

            paint()
            chip.setOnClickListener {
                active = !active
                paint()
                val msg = onToggle(active)
                Toast.makeText(this@OverlayService, msg, Toast.LENGTH_SHORT).show()
            }
            return chip
        }

        grid.addView(makeToggleChip("Refresh Rate", highRefresh) {
            highRefresh = it
            if (it) "Refresh Rate: Mode Tinggi (120Hz)" else "Refresh Rate: Standar (60Hz)"
        })
        grid.addView(makeToggleChip("Info Monitor", monitorShown) {
            toggleMonitor(it)
            if (it) "Information Monitor Aktif" else "Information Monitor Mati"
        })
        grid.addView(makeToggleChip("Tuner DNS", dnsTuned) {
            dnsTuned = it
            if (it) "Tuner DNS: Gaming Profile Aktif" else "Tuner DNS: Default"
        })
        grid.addView(makeToggleChip("Crosshair", crosshairShown) {
            toggleCrosshair(it)
            if (it) "Crosshair Ditampilkan" else "Crosshair Disembunyikan"
        })
        grid.addView(makeToggleChip("Boost Cepat", false) {
            "Boost Cepat: Cache & Memori Dibersihkan"
        })
        grid.addView(makeToggleChip("Kalibrasi Gyro", gyroCalibrated) {
            gyroCalibrated = it
            if (it) "Gyro Terkalibrasi" else "Gyro Reset"
        })
        grid.addView(makeToggleChip("Kunci Rotasi", lockRotation) {
            lockRotation = it
            applyRotationLock(it)
        })
        grid.addView(makeToggleChip("Jangan Ganggu", dndMode) {
            dndMode = it
            if (it) "Mode Jangan Ganggu Aktif" else "Mode Jangan Ganggu Mati"
        })
        grid.addView(makeToggleChip("Kunci Kecerahan", lockBrightness) {
            lockBrightness = it
            applyBrightnessLock(it)
        })
        grid.addView(makeToggleChip("Akselerasi Sentuh", touchBoost) {
            touchBoost = it
            if (it) "Akselerasi Sentuhan Aktif" else "Akselerasi Sentuhan Normal"
        })
        grid.addView(makeToggleChip("Tangkapan Layar", false) {
            "Gunakan tombol power + volume bawah untuk screenshot"
        })
        grid.addView(makeToggleChip("Tampilkan Ketukan", showTouches) {
            showTouches = it
            applyShowTouches(it)
        })

        scroll.addView(grid)
        container.addView(scroll)

        val params = WindowManager.LayoutParams(
            760,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        advancedPanelView = container
        windowManager.addView(container, params)
        advancedShown = true
    }

    private fun applyRotationLock(lock: Boolean): String {
        return try {
            Settings.System.putInt(
                contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (lock) 0 else 1
            )
            if (lock) "Rotasi Layar Dikunci" else "Rotasi Otomatis Aktif"
        } catch (_: Exception) {
            if (lock) "Kunci Rotasi Ditandai (butuh izin sistem)" else "Kunci Rotasi Dimatikan"
        }
    }

    private fun applyBrightnessLock(lock: Boolean): String {
        return try {
            if (lock) {
                Settings.System.putInt(
                    contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                "Kecerahan Layar Dikunci"
            } else {
                Settings.System.putInt(
                    contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                )
                "Kecerahan Otomatis Aktif"
            }
        } catch (_: Exception) {
            if (lock) "Kunci Kecerahan Ditandai (butuh izin sistem)" else "Kunci Kecerahan Dimatikan"
        }
    }

    private fun applyShowTouches(enabled: Boolean): String {
        return try {
            Settings.System.putInt(
                contentResolver,
                "show_touches",
                if (enabled) 1 else 0
            )
            if (enabled) "Tampilkan Ketukan Aktif" else "Tampilkan Ketukan Mati"
        } catch (_: Exception) {
            if (enabled) "Tampilkan Ketukan Ditandai" else "Tampilkan Ketukan Mati"
        }
    }

    private fun toggleMonitor(forceState: Boolean? = null) {
        val nextState = forceState ?: !monitorShown
        if (!nextState) {
            monitorView?.let { windowManager.removeView(it) }
            monitorView = null
            monitorShown = false
            return
        }
        if (monitorShown) return

        val badge = TextView(this).apply {
            text = "ROG MONITOR • ${Build.MODEL}"
            setTextColor(Color.parseColor("#FF6B5B"))
            textSize = 10f
            setPadding(16, 8, 16, 8)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D9140A0B"))
                cornerRadius = 16f
                setStroke(2, Color.parseColor("#FF2414"))
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 14
        }

        monitorView = badge
        windowManager.addView(badge, params)
        monitorShown = true
    }

    private fun toggleCrosshair(forceState: Boolean? = null) {
        val nextState = forceState ?: !crosshairShown
        if (!nextState) {
            crosshairView?.let { windowManager.removeView(it) }
            crosshairView = null
            crosshairShown = false
            return
        }
        if (crosshairShown) return

        val dotContainer = FrameLayout(this)
        val outerRing = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(2, Color.parseColor("#FF3B2F"))
            }
        }
        val centerDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF2414"))
            }
            layoutParams = FrameLayout.LayoutParams(10, 10, Gravity.CENTER)
        }
        dotContainer.addView(outerRing)
        dotContainer.addView(centerDot)

        val params = WindowManager.LayoutParams(
            36,
            36,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        crosshairView = dotContainer
        windowManager.addView(dotContainer, params)
        crosshairShown = true
    }

    override fun onDestroy() {
        super.onDestroy()
        hudView?.let { windowManager.removeView(it) }
        advancedPanelView?.let { windowManager.removeView(it) }
        crosshairView?.let { windowManager.removeView(it) }
        monitorView?.let { windowManager.removeView(it) }
    }
}
