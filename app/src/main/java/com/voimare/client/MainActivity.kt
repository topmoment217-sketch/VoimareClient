package com.voimare.client

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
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

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(15, 15, 20))
        }

        val surfaceView = SurfaceView(this)

        val status = TextView(this).apply {
            text = """
                VoimareClient

                Rust renderer connected!

                Native result: $nativeResult

                GPU Status: ${if (gpuResult == 1) "GPU adapter found!" else "No GPU adapter found."}

                Rendering surface: Initializing...
            """.trimIndent()

            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
        }

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {

            override fun surfaceCreated(holder: SurfaceHolder) {
                status.text = """
                    VoimareClient

                    Rust renderer connected!

                    Native result: $nativeResult

                    GPU Status: ${if (gpuResult == 1) "GPU adapter found!" else "No GPU adapter found."}

                    Rendering surface: READY!
                """.trimIndent()
            }

            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int
            ) {
                status.text = """
                    VoimareClient

                    GPU adapter found!

                    Rendering surface: READY!

                    Resolution: ${width} x ${height}
                """.trimIndent()
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                status.text = "Rendering surface destroyed."
            }
        })

        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(
            status,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }
}
