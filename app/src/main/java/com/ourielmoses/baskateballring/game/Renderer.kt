package com.ourielmoses.baskateballring.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

class Renderer {
    private val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#87CEEB") }
    private val groundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2E7D32") }
    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E65100") }
    private val ballLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E2723")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C62828")
        style = Paint.Style.STROKE
        strokeWidth = Physics.HOOP_RIM_THICKNESS
        strokeCap = Paint.Cap.ROUND
    }
    private val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 84f
        setShadowLayer(6f, 0f, 3f, Color.argb(180, 0, 0, 0))
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 255, 255, 255)
        textSize = 66f
        textAlign = Paint.Align.CENTER
        setShadowLayer(6f, 0f, 3f, Color.argb(180, 0, 0, 0))
    }

    private val hoopOvalBounds = RectF()

    fun draw(canvas: Canvas, world: GameWorld) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, skyPaint)
        val groundTop = h - Physics.PLAY_MARGIN_BOTTOM
        canvas.drawRect(0f, groundTop, w, h, groundPaint)

        val ballSx = world.ballScreenX()
        val margin = 180f
        for (hoop in world.hoops) {
            val hoopSx = world.worldToScreenX(hoop.worldX)
            if (hoopSx < -margin || hoopSx > w + margin) continue
            drawHoop(canvas, hoopSx, hoop.openingCenterY)
        }

        canvas.drawCircle(ballSx, world.ballY, Physics.BALL_RADIUS, ballPaint)
        canvas.drawCircle(ballSx, world.ballY, Physics.BALL_RADIUS, ballLinePaint)

        canvas.drawText("Score: ${world.score}", 48f, 108f, hudPaint)

        if (world.gameOver) {
            canvas.drawText("Missed the hoop!", w / 2f, h / 2f - 60f, hintPaint)
            canvas.drawText("Tap to retry", w / 2f, h / 2f + 36f, hintPaint)
        } else if (world.score == 0) {
            hintPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Tap to jump", w / 2f, h - 72f, hintPaint)
            hintPaint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawHoop(canvas: Canvas, cx: Float, openingCenterY: Float) {
        val r = Physics.HOOP_RADIUS
        val ry = r * Physics.HOOP_RIM_Y_SCALE

        canvas.save()
        canvas.translate(cx, openingCenterY)
        canvas.skew(Physics.HOOP_VIEW_SKEW_X, 0f)

        hoopOvalBounds.set(-r, -ry, r, ry)
        canvas.drawOval(hoopOvalBounds, rimPaint)

        canvas.restore()
    }
}