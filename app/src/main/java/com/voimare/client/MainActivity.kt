package com.voimare.client

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"

        private const val PREFS_NAME = "vm_client_settings"
        private const val PREF_OVERLAY_MODE = "overlay_mode"

        private const val MODE_ALWAYS = "always"
        private const val MODE_PAUSE = "pause"
        private const val MODE_DISABLED = "disabled"
    }

    private lateinit var statusText: TextView
    private lateinit var overlayStatusText: TextView
    private lateinit var selectedModeText: TextView
    private lateinit var integrationStatusText: TextView
    private lateinit var launchButton: Button

    private var pendingOverlayStart = false

    private val preferences by lazy {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(12, 12, 18)
        window.navigationBarColor = Color.rgb(12, 12, 18)

        buildLauncherScreen()

        // Initialize the Kotlin-to-Rust bridge.
        integrationStatusText.text =
            VmIntegrationManager.initialize()

        refreshMinecraftStatus()
        refreshOverlayStatus()
    }

    private fun buildLauncherScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
            setBackgroundColor(Color.rgb(12, 12, 18))
        }

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }

        val title = TextView(this).apply {
            text = "VM CLIENT"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "BEDROCK EDITION"
            textSize = 13f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(150, 150, 170))
            gravity = Gravity.CENTER
        }

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(65, 65, 85))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = roundedBackground(
                Color.rgb(25, 25, 35),
                dp(16)
            )
        }

        val statusHeading = createHeading("MINECRAFT INSTALLATION")

        statusText = TextView(this).apply {
            text = "Checking installation..."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(12), 0, dp(12))
        }

        launchButton = Button(this).apply {
            text = "LAUNCH MINECRAFT"
            textSize = 14f
            isAllCaps = false
            isEnabled = false
            setOnClickListener { launchMinecraft() }
        }

        val integrationHeading =
            createHeading("NATIVE INTEGRATION").apply {
                setPadding(0, dp(24), 0, dp(8))
            }

        integrationStatusText = TextView(this).apply {
            text = "Initializing native core..."
            textSize = 13f
            setTextColor(Color.rgb(190, 210, 190))
            setPadding(0, dp(4), 0, dp(8))
        }

        val overlayHeading =
            createHeading("FLOATING INTERFACE").apply {
                setPadding(0, dp(26), 0, 0)
            }

        overlayStatusText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(8))
        }

        val modeHeading =
            createHeading("DISPLAY MODE").apply {
                setPadding(0, dp(16), 0, dp(8))
            }

        selectedModeText = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(190, 190, 210))
            setPadding(0, dp(4), 0, dp(12))
        }

        val alwaysButton = Button(this).apply {
            text = "Always visible"
            isAllCaps = false
            setOnClickListener { selectOverlayMode(MODE_ALWAYS) }
        }

        val pauseButton = Button(this).apply {
            text = "Pause menu only"
            isAllCaps = false
            setOnClickListener { selectOverlayMode(MODE_PAUSE) }
        }

        val disabledButton = Button(this).apply {
            text = "Disabled"
            isAllCaps = false
            setOnClickListener { selectOverlayMode(MODE_DISABLED) }
        }

        val refreshButton = Button(this).apply {
            text = "Refresh Installation"
            isAllCaps = false
            setOnClickListener {
                refreshMinecraftStatus()
                refreshOverlayStatus()
                integrationStatusText.text =
                    VmIntegrationManager.initialize()
            }
        }

        val footer = TextView(this).apply {
            text = "VM Client • Bedrock Interface"
            textSize = 12f
            setTextColor(Color.rgb(110, 110, 130))
            gravity = Gravity.CENTER
        }

        card.addView(statusHeading)
        card.addView(statusText)
        card.addView(launchButton, fullWidthParams(54))

        card.addView(integrationHeading)
        card.addView(integrationStatusText)

        card.addView(overlayHeading)
        card.addView(overlayStatusText)
        card.addView(modeHeading)
        card.addView(selectedModeText)

        card.addView(alwaysButton, fullWidthParams(50))
        card.addView(pauseButton, fullWidthParams(50))
        card.addView(disabledButton, fullWidthParams(50))

        card.addView(
            refreshButton,
            fullWidthParams(48).apply {
                topMargin = dp(14)
            }
        )

        root.addView(title, fullWidthWrapParams())

        root.addView(
            subtitle,
            fullWidthWrapParams().apply {
                topMargin = dp(6)
            }
        )

        root.addView(
            divider,
            fullWidthParams(1).apply {
                topMargin = dp(32)
                bottomMargin = dp(28)
            }
        )

        root.addView(card, fullWidthWrapParams())

        root.addView(
            footer,
            fullWidthWrapParams().apply {
                topMargin = dp(24)
            }
        )

        setContentView(scrollView)
        updateSelectedModeText()
    }

    private fun createHeading(textValue: String): TextView {
        return TextView(this).apply {
            text = textValue
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 160, 180))
        }
    }

    private fun fullWidthParams(height: Int):
        LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(height)
        )
    }

    private fun fullWidthWrapParams():
        LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun refreshMinecraftStatus() {
        val packageInfo = getMinecraftPackageInfo()

        if (packageInfo == null) {
            statusText.text =
                "Minecraft package not detected.\n\n" +
                "Expected package:\n$MINECRAFT_PACKAGE"

            launchButton.isEnabled = false
            return
        }

        val versionName = packageInfo.versionName ?: "Unknown"

        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        val appLabel = try {
            packageManager.getApplicationLabel(
                packageInfo.applicationInfo!!
            ).toString()
        } catch (_: Exception) {
            "Unknown"
        }

        statusText.text =
            "Package detected.\n\n" +
            "App: $appLabel\n" +
            "Package: $MINECRAFT_PACKAGE\n" +
            "Version: $versionName\n" +
            "Version code: $versionCode\n" +
            "Installer: ${getInstallerSource()}\n\n" +
            "Package detection does not verify official ownership."

        launchButton.isEnabled = true
    }

    private fun getMinecraftPackageInfo(): PackageInfo? {
        return try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(MINECRAFT_PACKAGE, 0)
        } catch (_: Exception) {
            null
        }
    }

    private fun getInstallerSource(): String {
        return try {
            val installer = if (Build.VERSION.SDK_INT >= 30) {
                packageManager
                    .getInstallSourceInfo(MINECRAFT_PACKAGE)
                    .installingPackageName
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(
                    MINECRAFT_PACKAGE
                )
            }

            when (installer) {
                "com.android.vending" -> "Google Play Store"
                null -> "Unknown / unavailable"
                else -> installer
            }
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun selectOverlayMode(mode: String) {
        preferences.edit()
            .putString(PREF_OVERLAY_MODE, mode)
            .apply()

        pendingOverlayStart = false

        when (mode) {
            MODE_ALWAYS -> {
                if (!Settings.canDrawOverlays(this)) {
                    pendingOverlayStart = true

                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )

                    startActivity(intent)
                } else {
                    startFloatingService()
                }
            }

            MODE_PAUSE -> {
                stopFloatingService()

                Toast.makeText(
                    this,
                    "Pause-only mode saved. Game integration is required to activate it.",
                    Toast.LENGTH_LONG
                ).show()
            }

            MODE_DISABLED -> stopFloatingService()
        }

        updateSelectedModeText()
        refreshOverlayStatus()
    }

    private fun updateSelectedModeText() {
        val mode = preferences.getString(
            PREF_OVERLAY_MODE,
            MODE_ALWAYS
        ) ?: MODE_ALWAYS

        selectedModeText.text = when (mode) {
            MODE_ALWAYS -> "Selected: Always visible"

            MODE_PAUSE ->
                "Selected: Pause menu only\n" +
                "Waiting for Minecraft game integration."

            MODE_DISABLED -> "Selected: Disabled"

            else -> "Selected: Always visible"
        }
    }

    private fun startFloatingService() {
        if (!Settings.canDrawOverlays(this)) {
            overlayStatusText.text =
                "Overlay permission is not enabled."
            return
        }

        val intent = Intent(
            this,
            FloatingOverlayService::class.java
        ).apply {
            action = FloatingOverlayService.ACTION_START
        }

        try {
            startForegroundService(intent)
            overlayStatusText.text =
                "Floating interface is starting."
        } catch (e: Exception) {
            overlayStatusText.text =
                "Could not start overlay: ${e.message}"
        }
    }

    private fun stopFloatingService() {
        stopService(
            Intent(this, FloatingOverlayService::class.java)
        )

        overlayStatusText.text =
            "Floating interface stopped."
    }

    private fun refreshOverlayStatus() {
        val permissionGranted = Settings.canDrawOverlays(this)

        val mode = preferences.getString(
            PREF_OVERLAY_MODE,
            MODE_ALWAYS
        ) ?: MODE_ALWAYS

        overlayStatusText.text =
            "Overlay permission: " +
            if (permissionGranted) "Granted" else "Not granted"

        if (!permissionGranted && mode == MODE_ALWAYS) {
            overlayStatusText.append(
                "\nEnable permission to display the button."
            )
        }
    }

    private fun launchMinecraft() {
        val intent =
            packageManager.getLaunchIntentForPackage(
                MINECRAFT_PACKAGE
            )

        if (intent == null) {
            statusText.text =
                "Minecraft is unavailable. Refresh to check again."
            launchButton.isEnabled = false
            return
        }

        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Could not launch Minecraft: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onResume() {
        super.onResume()

        if (::statusText.isInitialized) {
            refreshMinecraftStatus()
            refreshOverlayStatus()
            updateSelectedModeText()

            if (pendingOverlayStart &&
                Settings.canDrawOverlays(this)
            ) {
                pendingOverlayStart = false

                val mode = preferences.getString(
                    PREF_OVERLAY_MODE,
                    MODE_ALWAYS
                )

                if (mode == MODE_ALWAYS) {
                    startFloatingService()
                }
            }
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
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
