package com.happypuppy.slushiedash.ui

/**
 * Pure-Kotlin build metadata and reduced-motion query contract.
 */
data class AppBuildInfo(
    val versionName: String = "1.0.0",
    val versionCode: Long = 1L,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: (() -> Boolean)? = null,
) {
    fun currentSystemReducedMotion(): Boolean =
        systemReducedMotionProvider?.invoke() ?: systemReducedMotion
}
