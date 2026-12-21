package com.noinstause.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

/** Retângulos opacos por cima do Instagram. Clicáveis, então engolem os toques. */
class OverlayManager(private val service: AccessibilityService) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private val views = mutableMapOf<String, View>()
    private val kinds = mutableMapOf<String, BlockKind>()
    private var buttonColors = emptyMap<String, Int>()
    private var pillColor: Int? = null

    /** Cores amostradas do Instagram: fundo de cada botão coberto (por key) e da pílula das abas. */
    fun setColors(buttons: Map<String, Int>, pill: Int?) {
        buttonColors = buttons.toMap()
        pillColor = pill
        for ((key, view) in views) {
            when {
                view is PillPieceView -> view.apply { pillColor = pill }.invalidate()
                kinds[key] == BlockKind.BUTTON -> buttonColors[key]?.let(view::setBackgroundColor)
            }
        }
    }

    fun render(blocks: List<Block>) {
        val keys = blocks.mapTo(HashSet()) { it.key }
        views.keys.filterNot { it in keys }.forEach {
            windowManager.removeView(views.remove(it))
            kinds.remove(it)
        }
        for (block in blocks) {
            val existing = views[block.key]
            if (existing == null) {
                val view = blockView(block)
                windowManager.addView(view, params(block.box))
                views[block.key] = view
                kinds[block.key] = block.kind
            } else {
                if (existing is PillPieceView) existing.apply { origin = block.box; pill = block.pill }.invalidate()
                windowManager.updateViewLayout(existing, params(block.box))
            }
        }
    }

    private fun blockView(block: Block): View {
        val night = (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val contentColor = if (night) Color.BLACK else Color.WHITE
        if (block.pill != null) {
            return PillPieceView(service).apply {
                background = contentColor
                pillColor = this@OverlayManager.pillColor
                origin = block.box
                pill = block.pill
                isClickable = true
            }
        }
        val label = block.label
        return FrameLayout(service).apply {
            setBackgroundColor(if (block.kind == BlockKind.BUTTON) buttonColors[block.key] ?: contentColor else contentColor)
            isClickable = true
            if (label != null) {
                addView(
                    TextView(service).apply {
                        text = label
                        setTextColor(Color.GRAY)
                        textSize = 14f
                    },
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER,
                    ),
                )
            }
        }
    }

    // Coordenadas absolutas de tela, iguais às de getBoundsInScreen
    private fun params(box: Box) = WindowManager.LayoutParams(
        box.width,
        box.height,
        box.left,
        box.top,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}

/** Pedaço de overlay em volta da barra de abas: fundo + a parte da pílula que cai nele. */
private class PillPieceView(context: Context) : View(context) {
    var background = Color.BLACK
    var pillColor: Int? = null
    var origin = Box(0, 0, 0, 0)
    var pill: Box? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(background)
        val p = pill ?: return
        paint.color = pillColor ?: return
        val radius = p.height / 2f
        canvas.drawRoundRect(
            (p.left - origin.left).toFloat(),
            (p.top - origin.top).toFloat(),
            (p.right - origin.left).toFloat(),
            (p.bottom - origin.top).toFloat(),
            radius,
            radius,
            paint,
        )
    }
}
