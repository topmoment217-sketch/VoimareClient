package com.voimare.client

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val text = TextView(this).apply {
            text = "VoimareClient\n\nRenderer prototype coming soon!"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(15, 15, 20))
            gravity = android.view.Gravity.CENTER
        }

        setContentView(text)
    }
}
