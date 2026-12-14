package com.ourielmoses.baskateballring.game

import kotlin.math.abs

/** Ring plane at [Hoop.worldX]: open center, solid red oval rim. */
object HoopPhysics {

    fun centerCrossedPlane(prevCenterX: Float, centerX: Float, planeX: Float): Boolean =
        prevCenterX < planeX && centerX >= planeX

    fun centerYAtPlane(
        prevCenterX: Float,
        prevCenterY: Float,
        centerX: Float,
        centerY: Float,
        planeX: Float,
    ): Float {
        val dx = centerX - prevCenterX
        if (abs(dx) < 1e-5f) return centerY
        val t = (planeX - prevCenterX) / dx
        return prevCenterY + t * (centerY - prevCenterY)
    }

    fun openingHalfHeight(): Float = Physics.HOOP_OPENING_HEIGHT / 2f

    fun rimVerticalHalfExtent(): Float =
        Physics.HOOP_RADIUS * Physics.HOOP_RIM_Y_SCALE + Physics.HOOP_RIM_THICKNESS

    /** Whole ball can pass the plane inside the opening (matches gameplay hole). */
    fun ballClearsOpeningAtPlane(hoop: Hoop, centerYAtPlane: Float): Boolean {
        val dy = abs(centerYAtPlane - hoop.openingCenterY)
        return dy + Physics.BALL_RADIUS <= openingHalfHeight()
    }

    /** Solid red rim at the plane — opening is empty. */
    fun hitsSolidFrame(hoop: Hoop, ballCenterX: Float, ballCenterY: Float): Boolean {
        val planeX = hoop.worldX
        val r = Physics.BALL_RADIUS
        if (ballCenterX + r <= planeX) return false

        val dy = abs(ballCenterY - hoop.openingCenterY)
        val openingHalf = openingHalfHeight()
        val rimReach = rimVerticalHalfExtent()

        if (dy + r <= openingHalf) return false
        if (dy - r > rimReach) return false
        return true
    }

    fun capForwardCenterX(
        hoops: List<Hoop>,
        fromCenterX: Float,
        toCenterX: Float,
        ballCenterY: Float,
    ): Float {
        if (toCenterX <= fromCenterX) return fromCenterX

        var allowed = toCenterX
        val r = Physics.BALL_RADIUS

        for (hoop in hoops) {
            if (hoop.worldX < fromCenterX - r * 3f) continue
            if (hoop.worldX > allowed + Physics.HOOP_RADIUS * 2f) continue

            val rimLimit = hoop.worldX - r
            if (allowed > rimLimit && hitsSolidFrame(hoop, allowed, ballCenterY)) {
                allowed = minOf(allowed, rimLimit)
            }
        }

        return allowed.coerceIn(fromCenterX, toCenterX)
    }

    fun entireBallPastPlane(ballCenterX: Float, planeX: Float): Boolean =
        ballCenterX - Physics.BALL_RADIUS > planeX
}