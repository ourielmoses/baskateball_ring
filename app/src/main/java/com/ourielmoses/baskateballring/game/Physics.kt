package com.ourielmoses.baskateballring.game

object Physics {
    const val TARGET_FPS = 60
    const val FIXED_DT = 1f / TARGET_FPS

    private const val SCALE = 1.5f

    /** World scroll speed in px/s (ball advances right). */
    val VX = 205f * SCALE

    val GRAVITY = 1500f * SCALE
    val JUMP_VY = -520f * SCALE
    val MAX_FALL_VY = 900f * SCALE
    val MAX_RISE_VY = -620f * SCALE

    val BALL_RADIUS = 26f * SCALE * 1.35f

    /** Fixed horizontal position of the ball on screen (fraction of width). */
    const val BALL_SCREEN_X_FRACTION = 0.25f

    /** ~2.5× spacing between hoops (vs. original 320–460 base). */
    val HOOP_SPACING_MIN = 800f * SCALE
    val HOOP_SPACING_MAX = 1150f * SCALE

    /** Vertical opening inside the rim that the ball must pass through. */
    val HOOP_OPENING_HEIGHT = 200f * SCALE * 1.25f
    val HOOP_RIM_THICKNESS = 14f * SCALE * 1.15f * 2.1f
    val HOOP_RADIUS = 58f * SCALE * 1.32f

    /** Side-view rim: foreshortened ellipse (opening faces the player). */
    const val HOOP_RIM_Y_SCALE = 0.52f
    const val HOOP_VIEW_SKEW_X = -0.14f

    val HOOP_BACKBOARD_WIDTH = 18f * SCALE * 1.25f
    val HOOP_BACKBOARD_HEIGHT = 110f * SCALE * 1.25f

    val PLAY_MARGIN_TOP = 80f * SCALE
    val PLAY_MARGIN_BOTTOM = 80f * SCALE

    const val HOOPS_VISIBLE_AHEAD = 8

    fun verticalTravelEnvelope(
        startY: Float,
        startVy: Float,
        travelTimeSec: Float,
        playMinY: Float,
        playMaxY: Float,
    ): ClosedFloatingPointRange<Float> {
        if (travelTimeSec <= 0f) return startY..startY

        val low = simulateTravel(startY, startVy, travelTimeSec, playMinY, playMaxY, jumpAggressively = false)
        val high = simulateTravel(startY, startVy, travelTimeSec, playMinY, playMaxY, jumpAggressively = true)
        return minOf(low, high)..maxOf(low, high)
    }

    private fun simulateTravel(
        startY: Float,
        startVy: Float,
        duration: Float,
        playMinY: Float,
        playMaxY: Float,
        jumpAggressively: Boolean,
    ): Float {
        var y = startY
        var vy = startVy
        var elapsed = 0f
        while (elapsed < duration) {
            val dt = minOf(FIXED_DT, duration - elapsed)
            if (jumpAggressively && vy >= 0f) {
                vy = JUMP_VY
            }
            vy = (vy + GRAVITY * dt).coerceIn(MAX_RISE_VY, MAX_FALL_VY)
            y += vy * dt
            if (y < playMinY) {
                y = playMinY
                vy = 0f
            } else if (y > playMaxY) {
                y = playMaxY
                vy = 0f
            }
            elapsed += dt
        }
        return y
    }
}