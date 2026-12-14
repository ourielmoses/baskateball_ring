package com.ourielmoses.baskateballring.game

import kotlin.random.Random

class GameWorld {
    var ballWorldX = 0f
        private set
    var ballY = 0f
        private set
    var ballVy = 0f
        private set

    var score = 0
        private set
    var gameOver = false
        private set

    val hoops = mutableListOf<Hoop>()

    private var viewWidth = 0f
    private var viewHeight = 0f
    private var nextHoopWorldX = 0f
    private var prevBallWorldX = 0f
    private var prevBallY = 0f

    fun bind(viewWidth: Float, viewHeight: Float) {
        this.viewWidth = viewWidth
        this.viewHeight = viewHeight
        if (viewHeight > 0f && hoops.isEmpty()) {
            restart()
        }
    }

    fun restart() {
        ballWorldX = 0f
        ballVy = 0f
        score = 0
        gameOver = false
        hoops.clear()
        nextHoopWorldX = viewWidth * 0.9f
        repeat(Physics.HOOPS_VISIBLE_AHEAD) { spawnHoop() }
        ballY = hoops.firstOrNull()?.openingCenterY ?: viewHeight * 0.45f
        prevBallWorldX = ballWorldX
        prevBallY = ballY
    }

    fun jump() {
        if (gameOver) {
            restart()
            return
        }
        ballVy = Physics.JUMP_VY
    }

    fun update(dt: Float) {
        if (gameOver || viewHeight <= 0f) return

        prevBallWorldX = ballWorldX
        prevBallY = ballY

        val minY = Physics.PLAY_MARGIN_TOP + Physics.BALL_RADIUS
        val maxY = viewHeight - Physics.PLAY_MARGIN_BOTTOM - Physics.BALL_RADIUS

        val subSteps = 4
        val subDt = dt / subSteps
        repeat(subSteps) {
            ballVy = (ballVy + Physics.GRAVITY * subDt).coerceIn(Physics.MAX_RISE_VY, Physics.MAX_FALL_VY)
            ballY += ballVy * subDt
            if (ballY < minY) {
                ballY = minY
                ballVy = 0f
            } else if (ballY > maxY) {
                ballY = maxY
                ballVy = 0f
            }

            val fromX = ballWorldX
            val targetX = fromX + Physics.VX * subDt
            ballWorldX = HoopPhysics.capForwardCenterX(hoops, fromX, targetX, ballY)
        }

        resolvePlaneCrossings()
        checkMissedAfterFullPass()

        recycleHoops()
        while (hoops.size < Physics.HOOPS_VISIBLE_AHEAD) {
            spawnHoop()
        }
    }

    private fun resolvePlaneCrossings() {
        val cleared = mutableListOf<Hoop>()
        for (hoop in hoops.sortedBy { it.worldX }) {
            val planeX = hoop.worldX
            if (!HoopPhysics.centerCrossedPlane(prevBallWorldX, ballWorldX, planeX)) continue

            val centerYOnPlane = HoopPhysics.centerYAtPlane(
                prevBallWorldX,
                prevBallY,
                ballWorldX,
                ballY,
                planeX,
            )
            if (HoopPhysics.ballClearsOpeningAtPlane(hoop, centerYOnPlane)) {
                score++
                cleared += hoop
            }
        }
        hoops.removeAll(cleared.toSet())
    }

    private fun checkMissedAfterFullPass() {
        if (gameOver) return
        for (hoop in hoops.sortedBy { it.worldX }) {
            if (HoopPhysics.entireBallPastPlane(ballWorldX, hoop.worldX)) {
                gameOver = true
                return
            }
        }
    }

    private fun recycleHoops() {
        val cullX = ballWorldX - viewWidth
        hoops.removeAll { it.worldX < cullX }
        val farthest = hoops.maxOfOrNull { it.worldX } ?: ballWorldX
        nextHoopWorldX = farthest
        if (nextHoopWorldX < ballWorldX + viewWidth) {
            nextHoopWorldX = ballWorldX + viewWidth * 0.5f
        }
    }

    private fun spawnHoop() {
        val spacing = Random.nextFloat() * (Physics.HOOP_SPACING_MAX - Physics.HOOP_SPACING_MIN) +
            Physics.HOOP_SPACING_MIN
        nextHoopWorldX += spacing

        val minCenter = Physics.PLAY_MARGIN_TOP + Physics.HOOP_OPENING_HEIGHT / 2f + 30f
        val maxCenter = viewHeight - Physics.PLAY_MARGIN_BOTTOM - Physics.HOOP_OPENING_HEIGHT / 2f - 30f

        val prev = hoops.maxByOrNull { it.worldX }
        val openingY = if (prev == null) {
            if (maxCenter > minCenter) {
                Random.nextFloat() * (maxCenter - minCenter) + minCenter
            } else {
                viewHeight * 0.45f
            }
        } else {
            val playMin = Physics.PLAY_MARGIN_TOP + Physics.BALL_RADIUS
            val playMax = viewHeight - Physics.PLAY_MARGIN_BOTTOM - Physics.BALL_RADIUS
            val travelTime = spacing / Physics.VX
            val envelope = Physics.verticalTravelEnvelope(
                startY = prev.openingCenterY,
                startVy = 0f,
                travelTimeSec = travelTime,
                playMinY = playMin,
                playMaxY = playMax,
            )
            val openingHalf = HoopPhysics.openingHalfHeight()
            var low = (envelope.start + openingHalf).coerceIn(minCenter, maxCenter)
            var high = (envelope.endInclusive - openingHalf).coerceIn(minCenter, maxCenter)
            if (low > high) {
                val mid = prev.openingCenterY.coerceIn(minCenter, maxCenter)
                low = mid
                high = mid
            }
            if (high > low) {
                Random.nextFloat() * (high - low) + low
            } else {
                low
            }
        }

        hoops.add(Hoop(worldX = nextHoopWorldX, openingCenterY = openingY))
        hoops.sortBy { it.worldX }
    }

    fun ballScreenX(): Float = viewWidth * Physics.BALL_SCREEN_X_FRACTION

    fun worldToScreenX(worldX: Float): Float = ballScreenX() + (worldX - ballWorldX)
}