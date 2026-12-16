package com.reyvan.roggamebooster

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var hudView: View? = null
    private var crosshairView: View? = null
    private var crosshairShown = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showHud()
    }

    private fun showHud() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 16, 22, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE120D0D"))
                cornerRadius = 26f
                setStroke(3, Color.parseColor("#FF2414"))
            }
        }

        val header = TextView(this).apply {
            text = "ROG HUD"
            setTextColor(Color.parseColor("#FF3B2F"))
            textSize = 11f
            setPadding(0, 0, 0, 8)
        }

        val boostBtn = TextView(this).apply {
            text = "⚡ BOOST"
            setTextColor(Color.WHITE)
            textSize = 11f
            setPadding(0, 6, 0, 6)
            setOnClickListener {
                Toast.makeText(this@OverlayService, "X-Mode Booster Aktif", Toast.LENGTH_SHORT).show()
            }
        }

        val aimBtn = TextView(this).apply {
            text = "◎ AIM"
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 11f
            setPadding(0, 6, 0, 6)
            setOnClickListener {
                toggleCrosshair()
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕ TUTUP"
            setTextColor(Color.parseColor("#9E8F8E"))
            textSize = 10f
            setPadding(0, 6, 0, 0)
            setOnClickListener {
                stopSelf()
            }
        }

        box.addView(header)
        box.addView(boostBtn)
        box.addView(aimBtn)
        box.addView(closeBtn)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 240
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

    private fun toggleCrosshair() {
        if (crosshairShown) {
            crosshairView?.let { windowManager.removeView(it) }
            crosshairView = null
            crosshairShown = false
            return
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF2414"))
                setStroke(2, Color.parseColor("#00E5FF"))
            }
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            22,
            22,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        crosshairView = dot
        windowManager.addView(dot, params)
        crosshairShown = true
    }

    override fun onDestroy() {
        super.onDestroy()
        hudView?.let { windowManager.removeView(it) }
        crosshairView?.let { windowManager.removeView(it) }
    }
}
