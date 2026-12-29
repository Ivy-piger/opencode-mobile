package com.ivypiger.dshmobile

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/**
 * A deliberately simple QR scanner screen.
 *
 * The stock JourneyApps screen draws an animated red laser through the camera
 * preview and allows the preview to rotate. On phones that looks like a glitch
 * rather than an instruction. Here the camera stays in portrait, the laser is
 * hidden, and large plain-language instructions surround the scanner frame.
 */
class ScannerActivity : CaptureActivity() {
    override fun initializeContent(): DecoratedBarcodeView {
        val scanner = DecoratedBarcodeView(this)
        scanner.viewFinder.setLaserVisibility(false)
        scanner.viewFinder.setMaskColor(0x80000000.toInt())

        val density = resources.displayMetrics.density
        fun Int.dp(): Int = (this * density).toInt()

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(
            scanner,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        val title = TextView(this).apply {
            text = getString(R.string.scan_screen_title)
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val instructions = TextView(this).apply {
            text = getString(R.string.scan_screen_instructions)
            textSize = 15f
            setTextColor(0xFFE5E7EB.toInt())
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(20.dp(), 20.dp(), 20.dp(), 18.dp())
            background = roundedPanel(0xB3000000.toInt(), 18.dp())
        }
        top.addView(title)
        top.addView(
            instructions,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 8.dp() },
        )
        root.addView(
            top,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = Gravity.TOP
                setMargins(16.dp(), 32.dp(), 16.dp(), 0)
            },
        )

        val tip = TextView(this).apply {
            text = getString(R.string.scan_screen_tip)
            textSize = 14f
            setTextColor(0xFFE5E7EB.toInt())
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
        }
        val manualButton = Button(this).apply {
            text = getString(R.string.scan_use_manual)
            isAllCaps = false
            setOnClickListener { finish() }
        }
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(20.dp(), 16.dp(), 20.dp(), 20.dp())
            background = roundedPanel(0xCC000000.toInt(), 18.dp())
        }
        bottom.addView(tip)
        bottom.addView(
            manualButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 10.dp() },
        )
        root.addView(
            bottom,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                gravity = Gravity.BOTTOM
                setMargins(16.dp(), 0, 16.dp(), 24.dp())
            },
        )

        setContentView(root)
        return scanner
    }

    private fun roundedPanel(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
}
