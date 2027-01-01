package com.hjcx.sml

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val navy = Color.rgb(16, 24, 32)
    private val blue = Color.rgb(22, 119, 210)
    private val ink = Color.rgb(28, 39, 50)
    private val muted = Color.rgb(105, 119, 132)
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun base(title: String, subtitle: String): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(247, 249, 252))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(22))
            setBackgroundColor(navy)
        }
        header.addView(label("SML", 30, Color.WHITE, true))
        header.addView(label("by HJCX Technologies", 13, Color.rgb(180, 205, 228), false))
        header.addView(label(title, 22, Color.WHITE, true).apply { setPadding(0, dp(22), 0, 0) })
        header.addView(label(subtitle, 13, Color.rgb(196, 210, 224), false).apply { setPadding(0, dp(5), 0, 0) })
        root.addView(header)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun showHome() {
        val root = base("Share files simply.", "Offline-first file sharing between Android devices.")
        content.addView(card("Send files", "Choose files and send them to a nearby device."))
        content.addView(actionButton("SEND FILES") {
            Toast.makeText(this, "File transfer is not enabled in this build yet.", Toast.LENGTH_LONG).show()
        })
        content.addView(space(12))
        content.addView(card("Receive files", "Make this phone discoverable and approve incoming connections."))
        content.addView(actionButton("RECEIVE FILES") {
            Toast.makeText(this, "Device discovery is coming in the next implementation stage.", Toast.LENGTH_LONG).show()
        })
        content.addView(space(18))
        content.addView(sectionTitle("Your transfers"))
        content.addView(card("No transfers yet", "Completed and failed transfers will appear here."))
        content.addView(space(18))
        content.addView(actionButton("ABOUT SML") { showAbout() })
        setContentView(root)
    }

    private fun showAbout() {
        val root = base("About SML", "Application information")
        content.addView(card("SML", "A lightweight, ad-free Android file-sharing application focused on private local transfers."))
        content.addView(info("Version", "0.1.0 (development)"))
        content.addView(info("Platform", "Android 8.0 and above"))
        content.addView(info("Developer", "HJCX Technologies"))
        content.addView(info("Connectivity", "Nearby Connections planned; Wi-Fi Direct fallback planned"))
        content.addView(info("Privacy", "No account, no advertising SDK, and no analytics SDK included in this starter."))
        content.addView(info("License", "To be selected before public release"))
        content.addView(space(24))
        content.addView(label("Powered by HJCX Technologies", 14, ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(18))
        })
        content.addView(actionButton("BACK") { showHome() })
        setContentView(root)
    }

    private fun card(title: String, body: String): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            setBackgroundColor(Color.WHITE)
        }
        box.addView(label(title, 17, ink, true))
        box.addView(label(body, 13, muted, false).apply { setPadding(0, dp(7), 0, 0) })
        val params = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        box.layoutParams = params
        return box
    }

    private fun info(title: String, value: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(12), dp(15), dp(12))
            setBackgroundColor(Color.WHITE)
        }
        row.addView(label(title.uppercase(), 11, muted, true))
        row.addView(label(value, 14, ink, false).apply { setPadding(0, dp(4), 0, 0) })
        row.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) }
        return row
    }

    private fun sectionTitle(text: String) = label(text, 16, ink, true).apply {
        setPadding(0, 0, 0, dp(10))
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionButton(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        setBackgroundColor(blue)
        isAllCaps = false
        textSize = 14f
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) }
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
