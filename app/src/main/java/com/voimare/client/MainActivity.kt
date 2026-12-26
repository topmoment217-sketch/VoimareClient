package com.voimare.client

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Choreographer
import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity(),
    SurfaceHolder.Callback,
    Choreographer.FrameCallback {

    private lateinit var surfaceView: SurfaceView
    private lateinit var sessionStatusText: TextView

    private var currentSurface: Surface? = null
    private var rendererStarted = false
    private var clientSessionOpen = false

    private external fun nativeSurfaceCreated(surface: Surface): Int
    private external fun nativeRenderFrame(): Int
    private external fun nativeSurfaceDestroyed()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(12, 12, 18)
        window.navigationBarColor = Color.rgb(12, 12, 18)

        val nativeStatus = VmIntegrationManager.initialize()

        val storageStatus = try {
            VmClientStorage.initialize(this)
            "VM Client private storage is ready."
        } catch (error: Exception) {
            "Storage error: ${error.message}"
        }

        showHomeScreen(nativeStatus, storageStatus)
    }

    private fun showHomeScreen(
        nativeStatus: String,
        storageStatus: String
    ) {
        clientSessionOpen = false

        window.clearFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_VISIBLE

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(30), dp(24), dp(24))
            setBackgroundColor(Color.rgb(12, 12, 18))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }

        val title = TextView(this).apply {
            text = "VM CLIENT"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "STANDALONE BEDROCK CLIENT"
            textSize = 12f
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(150, 150, 170))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = roundedBackground(
                Color.rgb(25, 25, 35),
                dp(16)
            )
        }

        val heading = TextView(this).apply {
            text = "YOUR VM CLIENT SESSION"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 160, 180))
        }

        val description = TextView(this).apply {
            text =
                "VM Client runs its own in-app session. " +
                "It does not launch the Minecraft app installed " +
                "on your phone. VM Client has its own private " +
                "storage for worlds, resource packs and settings."
            textSize = 14f
            setTextColor(Color.WHITE)
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(14), 0, dp(18))
        }

        val status = TextView(this).apply {
            text = "$nativeStatus\n\n$storageStatus"
            textSize = 12f
            setTextColor(Color.rgb(175, 205, 180))
            setPadding(0, 0, 0, dp(18))
        }

        val launchButton = Button(this).apply {
            text = "LAUNCH VM CLIENT"
            textSize = 14f
            isAllCaps = false
            setOnClickListener {
                openClientSession()
            }
        }

        card.addView(heading)
        card.addView(description)
        card.addView(status)

        card.addView(
            launchButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        root.addView(
            title,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            subtitle,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(30)
            }
        )

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(scroll)
    }

    private fun openClientSession() {
        clientSessionOpen = true

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        enterImmersiveMode()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        surfaceView = SurfaceView(this).apply {
            holder.addCallback(this@MainActivity)
        }

        sessionStatusText =
            createSessionLabel("VM CLIENT SESSION")

        val exitButton = createSessionLabel("EXIT").apply {
            setOnClickListener {
                closeClientSession()
            }
        }

        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(
            sessionStatusText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                leftMargin = dp(12)
                topMargin = dp(12)
            }
        )

        root.addView(
            exitButton,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                rightMargin = dp(12)
                topMargin = dp(12)
            }
        )

        setContentView(root)
    }

    private fun createSessionLabel(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedBackground(
                Color.argb(185, 18, 18, 26),
                dp(8)
            )
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        currentSurface = holder.surface
    }

    override fun surfaceChanged(
        holder: SurfaceHolder,
        format: Int,
        width: Int,
        height: Int
    ) {
        currentSurface = holder.surface

        if (rendererStarted) {
            stopRenderer()
        }

        startRenderer()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        currentSurface = null
        stopRenderer()
    }

    private fun startRenderer() {
        if (!clientSessionOpen || rendererStarted) return

        val surface = currentSurface ?: return
        if (!surface.isValid) return

        val result = try {
            nativeSurfaceCreated(surface)
        } catch (error: Throwable) {
            -11
        }

        if (result == 1) {
            rendererStarted = true
            sessionStatusText.text = "VM CLIENT SESSION"

            Choreographer.getInstance()
                .postFrameCallback(this)
        } else {
            sessionStatusText.text =
                "Renderer could not start ($result)"
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!rendererStarted) return

        val result = try {
            nativeRenderFrame()
        } catch (error: Throwable) {
            -12
        }

        if (result == 1) {
            Choreographer.getInstance()
                .postFrameCallback(this)
        } else {
            stopRenderer()

            if (::sessionStatusText.isInitialized) {
                sessionStatusText.text =
                    "Renderer stopped ($result)"
            }
        }
    }

    private fun stopRenderer() {
        if (!rendererStarted) return

        rendererStarted = false

        Choreographer.getInstance()
            .removeFrameCallback(this)

        try {
            nativeSurfaceDestroyed()
        } catch (_: Throwable) {
        }
    }

    private fun closeClientSession() {
        stopRenderer()

        if (::surfaceView.isInitialized) {
            surfaceView.holder.removeCallback(this)
        }

        currentSurface = null
        clientSessionOpen = false

        showHomeScreen(
            VmIntegrationManager.getStatus(),
            "VM Client private storage is ready."
        )
    }

    override fun onResume() {
        super.onResume()

        if (clientSessionOpen) {
            enterImmersiveMode()

            if (currentSurface?.isValid == true) {
                startRenderer()
            }
        }
    }

    override fun onPause() {
        stopRenderer()
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (clientSessionOpen) {
            closeClientSession()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        stopRenderer()
        super.onDestroy()
    }

    private fun enterImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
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
}
