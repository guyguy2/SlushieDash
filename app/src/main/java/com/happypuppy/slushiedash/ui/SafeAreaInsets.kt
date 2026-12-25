package com.happypuppy.slushiedash.ui

/**
 * Pure-Kotlin display cutout & edge-gesture safe-area inset representation and conversion.
 * Zero android.* or com.badlogic.gdx.* imports for deterministic JVM testing.
 */
data class PixelInsets(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    companion object {
        val ZERO = PixelInsets()
    }
}

data class WorldSafeInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
) {
    companion object {
        val ZERO = WorldSafeInsets()

        fun fromPixels(
            insets: PixelInsets,
            screenWidthPx: Int,
            screenHeightPx: Int,
            worldWidth: Float,
            worldHeight: Float,
        ): WorldSafeInsets {
            if (screenWidthPx <= 0 || screenHeightPx <= 0 || worldWidth <= 0f || worldHeight <= 0f) {
                return ZERO
            }
            val scaleX = worldWidth / screenWidthPx.toFloat()
            val scaleY = worldHeight / screenHeightPx.toFloat()
            return WorldSafeInsets(
                left = insets.left.coerceAtLeast(0) * scaleX,
                top = insets.top.coerceAtLeast(0) * scaleY,
                right = insets.right.coerceAtLeast(0) * scaleX,
                bottom = insets.bottom.coerceAtLeast(0) * scaleY,
            )
        }
    }
}
