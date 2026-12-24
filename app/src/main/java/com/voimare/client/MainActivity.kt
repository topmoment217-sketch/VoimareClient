package com.voimare.client

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.TextView

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("voimare_renderer")
        }

        @JvmStatic
        external fun nativeTest(): Int

        @JvmStatic
        external fun nativeGpuCheck(): Int
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val nativeResult = nativeTest()
        val gpuResult = nativeGpuCheck()

        val gpuStatus = if (gpuResult == 1) {
            "GPU adapter found!"
        } else {
            "No GPU adapter found."
        }

        val text = TextView(this).apply {
            text = """
                VoimareClient

                Rust renderer connected!

                Native result: $nativeResult

                GPU Status:
                $gpuStatus
            """.trimIndent()

            textSize = 20f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(15, 15, 20))
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }

        setContentView(text)
    }
}
