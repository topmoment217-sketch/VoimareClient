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

        @JvmStatic
        external fun nativeSurfaceCreated(surface: android.view.Surface): Int

        @JvmStatic
        external fun nativeSurfaceDestroyed()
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
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            text = "VoimareClient\nInitializing..."
        }

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {

            override fun surfaceCreated(holder: SurfaceHolder) {
                val result = nativeSurfaceCreated(holder.surface)

                status.text = """
                    VoimareClient

                    Rust connected!

                    Native result: $nativeResult

                    GPU: ${if (gpuResult == 1) "Detected" else "Not detected"}

                    Native surface: ${if (result == 1) "Connected" else "Failed"}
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

                    GPU: ${if (gpuResult == 1) "Detected" else "Not detected"}

                    Native surface: Connected

                    Resolution: ${width} x ${height}
                """.trimIndent()
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                nativeSurfaceDestroyed()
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
