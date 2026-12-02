package com.nexus.gameplayer.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*
import kotlin.math.abs

class FloatingOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var edgeTab: View? = null
    private var editorOverlay: FrameLayout? = null
    private var isEditorOpen = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundNotif()
        if (edgeTab == null) showEdgeTab()
        return START_STICKY
    }

    private fun startForegroundNotif() {
        val chId = "nexus_overlay"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(chId, "Nexus Overlay", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, chId)
            .setContentTitle("Nexus Game Player Active")
            .setContentText("Tap left edge tab for Keymapping")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
        startForeground(1, notif)
    }

    private fun showEdgeTab() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val tab = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1B2432"))
                setStroke(4, Color.parseColor("#00D2FF"))
                cornerRadii = floatArrayOf(0f, 0f, 28f, 28f, 28f, 28f, 0f, 0f)
            }
        }
        val params = WindowManager.LayoutParams(
            26, 130,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 350
        }

        var initY = 0
        var touchY = 0f
        tab.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { initY = params.y; touchY = e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    params.y = initY + (e.rawY - touchY).toInt()
                    wm.updateViewLayout(tab, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawY - touchY) < 15) toggleKeymapEditor()
                    true
                }
                else -> false
            }
        }
        edgeTab = tab
        wm.addView(tab, params)
    }

    private fun toggleKeymapEditor() {
        if (isEditorOpen) {
            editorOverlay?.let { wm.removeView(it) }
            editorOverlay = null
            isEditorOpen = false
            return
        }
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#66000000")) }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#E6202631"))
            setPadding(24, 16, 24, 16)
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "NEXUS KEYMAP"
            setTextColor(Color.parseColor("#00D2FF"))
            textSize = 14f
        }
        val saveBtn = Button(this).apply {
            text = "SAVE"
            setOnClickListener {
                Toast.makeText(this@FloatingOverlayService, "Keymap Saved!", Toast.LENGTH_SHORT).show()
                toggleKeymapEditor()
            }
        }
        val exitBtn = Button(this).apply {
            text = "EXIT"
            setOnClickListener { stopSelf() }
        }
        topBar.addView(title)
        topBar.addView(saveBtn)
        topBar.addView(exitBtn)
        root.addView(topBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL))

        listOf(Triple("WASD", 180f, 550f), Triple("FIRE", 700f, 520f), Triple("SPACE", 720f, 360f), Triple("R", 560f, 360f)).forEach { (label, startX, startY) ->
            root.addView(createKeyNode(label, startX, startY))
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        editorOverlay = root
        isEditorOpen = true
        wm.addView(root, params)
    }

    private fun createKeyNode(label: String, startX: Float, startY: Float): TextView {
        val size = if (label == "WASD") 170 else 110
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = if (label == "WASD") 13f else 12f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#991A2230"))
                setStroke(4, Color.parseColor("#00D2FF"))
            }
            layoutParams = FrameLayout.LayoutParams(size, size)
            x = startX
            y = startY
            var dx = 0f; var dy = 0f
            setOnTouchListener { v, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { dx = v.x - e.rawX; dy = v.y - e.rawY; true }
                    MotionEvent.ACTION_MOVE -> { v.x = e.rawX + dx; v.y = e.rawY + dy; true }
                    else -> false
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        edgeTab?.let { wm.removeView(it) }
        editorOverlay?.let { wm.removeView(it) }
    }
}
