package com.motarjem.app

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
class FloatingTranslationWindow(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val params = WindowManager.LayoutParams(
        prefs.getInt("width", 320), prefs.getInt("height", 150),
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 140 }
    private val container = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 8, 12, 8) }
    private val title = TextView(context).apply { text = "مترجم   ⋮⋮"; setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER; setPadding(4, 4, 4, 8) }
    private val content = TextView(context).apply { setTextColor(Color.WHITE); textSize = prefs.getInt("font", 20).toFloat(); gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT; textDirection = View.TEXT_DIRECTION_FIRST_STRONG_RTL; setPadding(4, 6, 4, 6) }
    private val controls = LinearLayout(context).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
    private var visible = false
    private var collapsed = false
    private var heightPx = params.height
    private val blocks = mutableListOf<String>()

    init {
        container.background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = 18f; setStroke(1, 0x66888888) }
        title.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { dragX = event.rawX; dragY = event.rawY; startX = params.x; startY = params.y; true }
                MotionEvent.ACTION_MOVE -> { params.x = startX + (event.rawX - dragX).roundToInt(); params.y = startY + (event.rawY - dragY).roundToInt(); update(); true }
                else -> true
            }
        }
        addControl("−") { resize(-35) }; addControl("+") { resize(35) }; addControl("إخفاء") { toggleCollapsed() }
        container.addView(title)
        container.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        container.addView(controls)
        applyPreferences()
    }

    private var dragX = 0f; private var dragY = 0f; private var startX = 0; private var startY = 0
    private fun addControl(label: String, action: () -> Unit) {
        controls.addView(Button(context).apply { text = label; textSize = 11f; minWidth = 48; minHeight = 34; setPadding(3, 0, 3, 0); setOnClickListener { action() } })
    }
    private fun update() { try { wm.updateViewLayout(container, params) } catch (_: Exception) {} }
    private fun resize(delta: Int) { heightPx = (heightPx + delta).coerceIn(90, 600); params.height = heightPx; prefs.edit().putInt("height", heightPx).apply(); update() }
    private fun toggleCollapsed() { collapsed = !collapsed; content.visibility = if (collapsed) View.GONE else View.VISIBLE; controls.getChildAt(2)?.let { (it as? Button)?.text = if (collapsed) "إظهار" else "إخفاء" }; params.height = if (collapsed) 44 else heightPx; update() }
    fun show() { if (visible) return; try { params.height = prefs.getInt("height", 150); heightPx = params.height; wm.addView(container, params); visible = true } catch (_: Exception) {} }
    fun hide() { if (!visible) return; try { wm.removeView(container) } catch (_: Exception) {}; visible = false }
    fun applyPreferences() {
        val alpha = prefs.getInt("alpha", 82).coerceIn(0, 100) / 100f
        container.background.alpha = (alpha * 255).roundToInt()
        content.textSize = prefs.getInt("font", 20).toFloat()
        params.width = prefs.getInt("width", 320).coerceIn(220, 600)
        update()
    }
    fun render(source: String, translated: String, finalized: Boolean) {
        applyPreferences()
        val mode = prefs.getInt("mode", 0)
        val display = when (mode) {
            1 -> source
            2 -> listOf(source, translated).filter { it.isNotBlank() }.joinToString("\n")
            else -> translated
        }
        if (display.isBlank()) return
        val maxBlocks = prefs.getInt("lines", 2).coerceIn(1, 6)
        if (finalized || blocks.isEmpty()) blocks.add(display) else blocks[blocks.lastIndex] = display
        content.text = blocks.takeLast(maxBlocks).joinToString("\n")
        if (!visible) show()
    }

    companion object { const val PREFS = "motarjem_window_settings" }
}
