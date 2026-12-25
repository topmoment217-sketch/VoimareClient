package com.voimare.client

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class FloatingOverlayService : Service() {

    companion object {
        const val ACTION_START =
            "com.voimare.client.action.START_OVERLAY"

        const val ACTION_STOP =
            "com.voimare.client.action.STOP_OVERLAY"

        private const val CHANNEL_ID = "vm_overlay_channel"
        private const val NOTIFICATION_ID = 217
    }

    private lateinit var windowManager: WindowManager

    private var floatingButton: TextView? = null
    private var modulePanel: LinearLayout? = null

    private var panelVisible = false

    private lateinit var buttonParams: WindowManager.LayoutParams
    private var panelParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForegroundServiceNotification()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (floatingButton == null) {
            createFloatingButton()
        }

        return START_STICKY
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "VM Client Floating Interface",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Keeps the VM Client floating interface running."
            }

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundServiceNotification() {

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("VM Client is active")
            .setContentText("Floating interface is running.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(
                NOTIFICATION_ID,
                notification
            )
        }
    }

    private fun createFloatingButton() {

        val button = TextView(this).apply {
            text = "VM"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBackground(
                Color.rgb(190, 35, 55),
                100
            )
            elevation = dp(8).toFloat()
        }

        buttonParams = WindowManager.LayoutParams(
            dp(54),
            dp(54),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(220)
        }

        button.setOnClickListener {
            togglePanel()
        }

        button.setOnTouchListener(
            object : View.OnTouchListener {

                private var startX = 0
                private var startY = 0
                private var touchX = 0f
                private var touchY = 0f
                private var moved = false

                override fun onTouch(
                    view: View,
                    event: MotionEvent
                ): Boolean {

                    when (event.action) {

                        MotionEvent.ACTION_DOWN -> {
                            startX = buttonParams.x
                            startY = buttonParams.y
                            touchX = event.rawX
                            touchY = event.rawY
                            moved = false
                            return false
                        }

                        MotionEvent.ACTION_MOVE -> {

                            val dx =
                                (event.rawX - touchX).toInt()

                            val dy =
                                (event.rawY - touchY).toInt()

                            if (kotlin.math.abs(dx) > dp(5) ||
                                kotlin.math.abs(dy) > dp(5)
                            ) {
                                moved = true
                            }

                            if (moved) {
                                buttonParams.x = startX + dx
                                buttonParams.y = startY + dy

                                try {
                                    windowManager.updateViewLayout(
                                        button,
                                        buttonParams
                                    )
                                } catch (_: Exception) {
                                }

                                return true
                            }
                        }

                        MotionEvent.ACTION_UP -> {
                            if (moved) {
                                return true
                            }
                        }
                    }

                    return false
                }
            }
        )

        floatingButton = button

        try {
            windowManager.addView(
                button,
                buttonParams
            )
        } catch (_: Exception) {
            floatingButton = null
            stopSelf()
        }
    }

    private fun togglePanel() {

        if (panelVisible) {
            removePanel()
        } else {
            showPanel()
        }
    }

    private fun showPanel() {

        if (modulePanel != null) return

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = roundedBackground(
                Color.rgb(23, 23, 32),
                dp(16)
            )
            elevation = dp(10).toFloat()
        }

        val title = TextView(this).apply {
            text = "VM CLIENT"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "IN-GAME INTERFACE"
            textSize = 10f
            setTextColor(Color.rgb(160, 160, 180))
            setPadding(0, dp(4), 0, dp(12))
        }

        val status = TextView(this).apply {
            text = "Overlay active"
            textSize = 13f
            setTextColor(Color.rgb(100, 220, 150))
            setPadding(0, 0, 0, dp(8))
        }

        val info = TextView(this).apply {
            text =
                "Game integration is under development."
            textSize = 12f
            setTextColor(Color.LTGRAY)
        }

        val close = TextView(this).apply {
            text = "CLOSE"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedBackground(
                Color.rgb(155, 35, 50),
                dp(8)
            )
            setPadding(dp(12), dp(10), dp(12), dp(10))

            setOnClickListener {
                removePanel()
            }
        }

        panel.addView(title)
        panel.addView(subtitle)
        panel.addView(status)
        panel.addView(info)

        panel.addView(
            close,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        )

        val params = WindowManager.LayoutParams(
            dp(240),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = buttonParams.x
            y = buttonParams.y + dp(62)
        }

        try {
            windowManager.addView(panel, params)
            modulePanel = panel
            panelParams = params
            panelVisible = true
        } catch (_: Exception) {
            modulePanel = null
            panelParams = null
            panelVisible = false
        }
    }

    private fun removePanel() {

        modulePanel?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        modulePanel = null
        panelParams = null
        panelVisible = false
    }

    private fun roundedBackground(
        color: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    override fun onDestroy() {
        removePanel()

        floatingButton?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }

        floatingButton = null

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
