package com.voimare.client

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.TextView
import android.view.Gravity

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("voimare_renderer")
        }

        @JvmStatic
        external fun nativeTest(): Int
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val result = nativeTest()

        val text = TextView(this).apply {
            text = "VoimareClient\n\nRust renderer connected!\n\nNative result: $result"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(15, 15, 20))
            gravity = Gravity.CENTER
        }

        setContentView(text)
    }
}
