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
        private const val MINECRAFT_PACKAGE =
            "com.mojang.minecraftpe"
    }

    private lateinit var statusText: TextView
    private lateinit var overlayStatusText: TextView
    private lateinit var launchButton: Button

    private var pendingOverlayStart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(12, 12, 18)
        window.navigationBarColor = Color.rgb(12, 12, 18)

        buildLauncherScreen()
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
            addView(
                root,
                ScrollView.LayoutParams(
                    ScrollView.LayoutParams.MATCH_PARENT,
                    ScrollView.LayoutParams.WRAP_CONTENT
                )
            )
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

        val statusHeading = TextView(this).apply {
            text = "MINECRAFT INSTALLATION"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 160, 180))
        }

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

            setOnClickListener {
                launchMinecraft()
            }
        }

        val overlayHeading = TextView(this).apply {
            text = "FLOATING INTERFACE"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 160, 180))
            setPadding(0, dp(24), 0, 0)
        }

        overlayStatusText = TextView(this).apply {
            text = "Checking overlay permission..."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(12))
        }

        val enableOverlayButton = Button(this).apply {
            text = "Enable Floating Interface"
            isAllCaps = false

            setOnClickListener {
                enableFloatingInterface()
            }
        }

        val disableOverlayButton = Button(this).apply {
            text = "Disable Floating Interface"
            isAllCaps = false

            setOnClickListener {
                pendingOverlayStart = false

                stopService(
                    Intent(
                        this@MainActivity,
                        FloatingOverlayService::class.java
                    )
                )

                overlayStatusText.text =
                    "Floating interface stopped."
            }
        }

        val refreshButton = Button(this).apply {
            text = "Refresh Installation"
            isAllCaps = false

            setOnClickListener {
                refreshMinecraftStatus()
                refreshOverlayStatus()
            }
        }

        val footer = TextView(this).apply {
            text = "VM Client • Installation Detector"
            textSize = 12f
            setTextColor(Color.rgb(110, 110, 130))
            gravity = Gravity.CENTER
        }

        card.addView(statusHeading)
        card.addView(statusText)

        card.addView(
            launchButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        card.addView(overlayHeading)
        card.addView(overlayStatusText)

        card.addView(
            enableOverlayButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            )
        )

        card.addView(
            disableOverlayButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                topMargin = dp(6)
            }
        )

        card.addView(
            refreshButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply {
                topMargin = dp(14)
            }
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
            }
        )

        root.addView(
            divider,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply {
                topMargin = dp(32)
                bottomMargin = dp(28)
            }
        )

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            footer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(24)
            }
        )

        setContentView(scrollView)
    }

    private fun refreshMinecraftStatus() {
        val packageInfo = getMinecraftPackageInfo()

        if (packageInfo == null) {
            statusText.text =
                "Minecraft package not detected.\n\n" +
                "Expected package:\n$MINECRAFT_PACKAGE\n\n" +
                "Install Minecraft and refresh."

            launchButton.isEnabled = false
            return
        }

        val versionName =
            packageInfo.versionName ?: "Unknown"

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

        val installer = getInstallerSource()

        statusText.text =
            "Package detected.\n\n" +
            "App: $appLabel\n" +
            "Package: $MINECRAFT_PACKAGE\n" +
            "Version: $versionName\n" +
            "Version code: $versionCode\n" +
            "Installer: $installer\n\n" +
            "Note: Package detection does not verify " +
            "whether this is an official installation."

        launchButton.isEnabled = true
    }

    private fun getMinecraftPackageInfo(): PackageInfo? {
        return try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(
                MINECRAFT_PACKAGE,
                0
            )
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
                "com.android.vending" ->
                    "Google Play Store"

                null ->
                    "Unknown / unavailable"

                else ->
                    installer
            }
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun enableFloatingInterface() {
        if (!Settings.canDrawOverlays(this)) {
            pendingOverlayStart = true

            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )

            try {
                startActivity(intent)
            } catch (_: Exception) {
                pendingOverlayStart = false

                Toast.makeText(
                    this,
                    "Could not open overlay settings.",
                    Toast.LENGTH_LONG
                ).show()
            }

            return
        }

        startFloatingService()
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
                "Starting floating interface..."

            pendingOverlayStart = false

        } catch (e: Exception) {
            overlayStatusText.text =
                "Could not start overlay: ${e.message}"

            Toast.makeText(
                this,
                "Overlay could not start.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun refreshOverlayStatus() {
        overlayStatusText.text =
            if (Settings.canDrawOverlays(this)) {
                "Overlay permission granted."
            } else {
                "Overlay permission not granted."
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

            Toast.makeText(
                this,
                "Minecraft was not found.",
                Toast.LENGTH_SHORT
            ).show()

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

            if (pendingOverlayStart &&
                Settings.canDrawOverlays(this)
            ) {
                startFloatingService()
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
