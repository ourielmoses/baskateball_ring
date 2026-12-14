package com.ourielmoses.baskateballring.game

import android.graphics.Canvas
import android.view.SurfaceHolder

class GameLoop(
    private val holderProvider: () -> SurfaceHolder?,
    private val world: GameWorld,
    private val renderer: Renderer,
) : Runnable {

    @Volatile
    private var running = false

    fun start() {
        if (running) return
        running = true
        Thread(this, "BaskateballGameLoop").start()
    }

    fun stop() {
        running = false
    }

    override fun run() {
        var lastNs = System.nanoTime()
        var accumulator = 0f
        val stepNs = (Physics.FIXED_DT * 1_000_000_000L).toLong()

        while (running) {
            val nowNs = System.nanoTime()
            var frameNs = nowNs - lastNs
            lastNs = nowNs
            if (frameNs > stepNs * 4) frameNs = stepNs * 4

            accumulator += frameNs / 1_000_000_000f
            while (accumulator >= Physics.FIXED_DT) {
                world.update(Physics.FIXED_DT)
                accumulator -= Physics.FIXED_DT
            }

            val holder = holderProvider() ?: continue
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    renderer.draw(canvas, world)
                }
            } finally {
                canvas?.let { holder.unlockCanvasAndPost(it) }
            }

            val frameEnd = System.nanoTime()
            val sleepMs = ((stepNs - (frameEnd - nowNs)) / 1_000_000L).coerceAtLeast(1L)
            try {
                Thread.sleep(sleepMs)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
        }
    }
}