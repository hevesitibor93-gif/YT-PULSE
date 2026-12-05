package com.ytpulse.app
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.ytpulse.engine.PulseProcessor

class MainActivity : Activity() {
    private val pulse = PulseProcessor()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(12, 16, 24))
        }
        val title = TextView(this).apply {
            text = "YT PULSE"; textSize = 32f
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "PRECISION UNIFIED LOUDNESS & SOUND ENGINE"
            textSize = 12f; setTextColor(Color.rgb(0, 210, 190))
            gravity = Gravity.CENTER; setPadding(0, 12, 0, 32)
        }
        val status = TextView(this).apply {
            text = "PULSE Engine: ${if (pulse.isReady()) "READY" else "OFFLINE"}\n\nAudio integration: next stage"
            textSize = 16f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
        }
        root.addView(title); root.addView(subtitle); root.addView(status)
        setContentView(root)
    }
}
