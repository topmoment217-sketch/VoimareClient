package com.voimare.client

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val MINECRAFT_PACKAGE =
            "com.mojang.minecraftpe"
    }

    private lateinit var statusText: TextView
    private lateinit var launchButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(12, 12, 18)
        window.navigationBarColor = Color.rgb(12, 12, 18)

        buildLauncherScreen()
        refreshMinecraftStatus()
    }

    private fun buildLauncherScreen() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
            setBackgroundColor(Color.rgb(12, 12, 18))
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
            text = "MINECRAFT STATUS"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 160, 180))
        }

        statusText = TextView(this).apply {
            text = "Checking installation..."
            textSize = 16f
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

        val refreshButton = Button(this).apply {
            text = "Refresh status"
            isAllCaps = false

            setOnClickListener {
                refreshMinecraftStatus()
            }
        }

        val footer = TextView(this).apply {
            text = "VM Client • Launcher foundation"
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
        card.addView(
            refreshButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply {
                topMargin = dp(8)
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
                topMargin = dp(32)
            }
        )

        setContentView(root)
    }

    private fun refreshMinecraftStatus() {

        val launchIntent =
            packageManager.getLaunchIntentForPackage(
                MINECRAFT_PACKAGE
            )

        if (launchIntent != null) {
            statusText.text =
                "Minecraft Bedrock detected.\nReady to launch."

            launchButton.isEnabled = true
        } else {
            statusText.text =
                "Minecraft Bedrock was not detected.\n" +
                "Install the official Minecraft app, then refresh."

            launchButton.isEnabled = false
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
        }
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
