package com.happypuppy.slushiedash.ui

import com.happypuppy.slushiedash.sim.SlushWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private fun resolveFile(relPath: String): File {
        val candidates = listOf(File(relPath), File("app/$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    private fun rectGap(a: HitRect, b: HitRect): Float {
        val dx = maxOf(0f, b.x - a.right, a.x - b.right)
        val dy = maxOf(0f, b.y - a.top, a.y - b.top)
        return maxOf(dx, dy)
    }

    @Test
    fun registryIsPureKotlinWithNoAndroidOrGdxImports() {
        val src = resolveFile("src/main/java/com/happypuppy/slushiedash/ui/SlushUiControls.kt").readText()
        assertFalse("SlushUiControls.kt must not import android.*", src.contains("import android."))
        assertFalse("SlushUiControls.kt must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
    }

    @Test
    fun allControlsHaveUniqueIdsContentDescriptionsAndTouchTargetFloor() {
        val controls = SlushUiControls.controlsForDefaultWorld()
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        assertTrue("Registry must cover all screens", controls.size >= 22)

        for (spec in controls) {
            val r = spec.bounds
            assertTrue("${spec.id} contentDescription must be non-blank", spec.contentDescription.isNotBlank())
            assertTrue("${spec.id} width ${r.w} >= ${SlushUiControls.MIN_TOUCH_TARGET}", r.w >= SlushUiControls.MIN_TOUCH_TARGET)
            assertTrue("${spec.id} height ${r.h} >= ${SlushUiControls.MIN_TOUCH_TARGET}", r.h >= SlushUiControls.MIN_TOUCH_TARGET)
            assertTrue("${spec.id} inside 960x540 world", r.x >= 0f && r.right <= SlushWorld.WORLD_W && r.y >= 0f && r.top <= SlushWorld.WORLD_H)
        }
    }

    @Test
    fun toggleButtonsDeclareVisualToggleStateAndSiblingControlsMaintain8UnitGap() {
        val controls = SlushUiControls.controlsForDefaultWorld()
        val toggleIds = controls.filter { it.hasToggleVisualState }.map { it.id }.toSet()
        assertEquals(
            setOf(
                "settings_music",
                "settings_sound",
                "settings_haptics",
                "settings_colorblind",
                "settings_reduced_motion",
                "settings_swirl_rush",
            ),
            toggleIds,
        )

        val byScreen = controls.groupBy { it.screen }
        for ((screen, items) in byScreen) {
            for (i in items.indices) {
                for (j in i + 1 until items.size) {
                    val a = items[i]
                    val b = items[j]
                    val gap = rectGap(a.bounds, b.bounds)
                    assertTrue(
                        "$screen: ${a.id} vs ${b.id} gap=$gap must be >= ${SlushUiControls.MIN_GAP}",
                        gap >= SlushUiControls.MIN_GAP - 0.01f,
                    )
                }
            }
        }
    }

    @Test
    fun hudPauseAndTitleHeaderUseVectorIconsInsteadOfText() {
        val hudSrc = resolveFile("src/main/java/com/happypuppy/slushiedash/ui/SlushHudAndModals.kt").readText()
        assertFalse("HUD must draw vector pause icon instead of PAUSE text", hudSrc.contains("\"PAUSE\""))
        assertTrue("HUD must call SlushUiIcons.drawPauseIcon", hudSrc.contains("SlushUiIcons.drawPauseIcon"))
        assertTrue("Title header must draw gear icon", hudSrc.contains("SlushUiIcons.drawSettingsGearIcon"))
        assertTrue("Title header must draw info icon", hudSrc.contains("SlushUiIcons.drawInfoIcon"))
    }
}
