package com.kurkinr.tankbattleretro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * First playable UI shell: main menu, mode selection and level selection.
 * Gameplay systems will be connected in the next implementation pass.
 */
class TankGameView(context: Context) : View(context) {
    private enum class Screen { MENU, MODE, LEVELS, GAME }
    private enum class GameMode { SOLO, COOP }

    private var screen = Screen.MENU
    private var mode = GameMode.SOLO
    private var selectedLevel = 1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val buttonRects = mutableListOf<Pair<RectF, () -> Unit>>()
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    private val designWidth = 960f
    private val designHeight = 540f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        scale = min(width / designWidth, height / designHeight)
        offsetX = (width - designWidth * scale) / 2f
        offsetY = (height - designHeight * scale) / 2f

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)
        buttonRects.clear()
        drawBackground(canvas)

        when (screen) {
            Screen.MENU -> drawMenu(canvas)
            Screen.MODE -> drawModeSelection(canvas)
            Screen.LEVELS -> drawLevelSelection(canvas)
            Screen.GAME -> drawGamePlaceholder(canvas)
        }
        canvas.restore()
    }

    private fun drawBackground(canvas: Canvas) {
        canvas.drawColor(Color.rgb(12, 18, 15))
        paint.color = Color.rgb(25, 39, 30)
        for (x in 0..designWidth.toInt() step 48) {
            canvas.drawLine(x.toFloat(), 0f, x.toFloat(), designHeight, paint)
        }
        for (y in 0..designHeight.toInt() step 48) {
            canvas.drawLine(0f, y.toFloat(), designWidth, y.toFloat(), paint)
        }
        paint.color = Color.rgb(110, 145, 92)
        paint.textSize = 16f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("TANK BATTLE RETRO", designWidth / 2f, 42f, paint)
    }

    private fun drawMenu(canvas: Canvas) {
        drawTitle(canvas, "TANK BATTLE", "RETRO")
        addButton(canvas, "PLAY", 350f, 235f, 260f, 58f) { screen = Screen.MODE }
        addButton(canvas, "LEVELS", 350f, 310f, 260f, 52f) { screen = Screen.LEVELS }
        addButton(canvas, "CONTROLS", 350f, 378f, 260f, 48f) { screen = Screen.MODE }
        drawTank(canvas, 205f, 300f, Color.rgb(92, 170, 72))
        drawTank(canvas, 755f, 300f, Color.rgb(180, 145, 70))
    }

    private fun drawModeSelection(canvas: Canvas) {
        drawTitle(canvas, "SELECT MODE", "")
        addButton(canvas, "SINGLE PLAYER", 300f, 220f, 360f, 62f) {
            mode = GameMode.SOLO
            screen = Screen.LEVELS
        }
        addButton(canvas, "LOCAL CO-OP", 300f, 300f, 360f, 62f) {
            mode = GameMode.COOP
            screen = Screen.LEVELS
        }
        addButton(canvas, "BACK", 30f, 465f, 150f, 44f) { screen = Screen.MENU }
    }

    private fun drawLevelSelection(canvas: Canvas) {
        drawTitle(canvas, "SELECT LEVEL", "MODE: " + if (mode == GameMode.SOLO) "SINGLE PLAYER" else "LOCAL CO-OP")
        for (level in 1..6) {
            val col = (level - 1) % 3
            val row = (level - 1) / 3
            val x = 245f + col * 165f
            val y = 190f + row * 90f
            addButton(canvas, "LEVEL $level", x, y, 145f, 62f) {
                selectedLevel = level
                screen = Screen.GAME
            }
        }
        addButton(canvas, "BACK", 30f, 465f, 150f, 44f) { screen = Screen.MODE }
    }

    private fun drawGamePlaceholder(canvas: Canvas) {
        drawTitle(canvas, "LEVEL $selectedLevel", if (mode == GameMode.SOLO) "SINGLE PLAYER" else "LOCAL CO-OP")
        paint.color = Color.rgb(45, 58, 43)
        canvas.drawRect(210f, 120f, 750f, 455f, paint)
        paint.color = Color.rgb(190, 190, 160)
        paint.textSize = 22f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("GAMEPLAY SYSTEMS — NEXT IMPLEMENTATION STEP", 480f, 285f, paint)
        drawTank(canvas, 480f, 355f, Color.rgb(92, 170, 72))
        addButton(canvas, "MAIN MENU", 30f, 465f, 180f, 44f) { screen = Screen.MENU }
    }

    private fun drawTitle(canvas: Canvas, line1: String, line2: String) {
        paint.color = Color.rgb(220, 205, 135)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 42f
        paint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        canvas.drawText(line1, designWidth / 2f, 130f, paint)
        if (line2.isNotBlank()) {
            paint.textSize = 18f
            paint.color = Color.rgb(155, 180, 130)
            canvas.drawText(line2, designWidth / 2f, 160f, paint)
        }
    }

    private fun addButton(
        canvas: Canvas,
        label: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        action: () -> Unit
    ) {
        val rect = RectF(x, y, x + w, y + h)
        paint.color = Color.rgb(49, 72, 47)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.rgb(150, 180, 110)
        canvas.drawRoundRect(rect, 8f, 8f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(235, 225, 180)
        paint.textSize = 22f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        canvas.drawText(label, rect.centerX(), rect.centerY() + 8f, paint)
        buttonRects += rect to action
    }

    private fun drawTank(canvas: Canvas, cx: Float, cy: Float, color: Int) {
        paint.color = Color.rgb(65, 72, 58)
        canvas.drawRoundRect(cx - 44f, cy - 28f, cx + 44f, cy + 28f, 8f, 8f, paint)
        paint.color = color
        canvas.drawRoundRect(cx - 29f, cy - 23f, cx + 29f, cy + 23f, 8f, 8f, paint)
        canvas.drawCircle(cx, cy, 13f, paint)
        paint.strokeWidth = 8f
        canvas.drawLine(cx, cy - 8f, cx, cy - 39f, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val x = (event.x - offsetX) / scale
        val y = (event.y - offsetY) / scale
        buttonRects.firstOrNull { it.first.contains(x, y) }?.second?.invoke()
        invalidate()
        return true
    }
}
