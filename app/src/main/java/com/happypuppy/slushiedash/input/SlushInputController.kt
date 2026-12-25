package com.happypuppy.slushiedash.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.slushiedash.sim.SlushEngine
import com.happypuppy.slushiedash.sim.SlushWorld

/**
 * 5-pointer isolated multi-touch & keyboard input controller with zero per-frame allocations.
 */
class SlushInputController {
    private val pointerToStation = IntArray(MAX_POINTERS) { -1 }
    private val keyHeld = BooleanArray(SlushWorld.STATION_COUNT)
    private val scratchVec = Vector2()

    fun onTouchDown(
        viewport: Viewport,
        screenX: Int,
        screenY: Int,
        pointer: Int,
        engine: SlushEngine,
    ): Boolean {
        if (pointer !in 0 until MAX_POINTERS) return false
        val station = hitStation(viewport, screenX, screenY)
        pointerToStation[pointer] = station
        if (station >= 0) {
            syncStationHeld(station, engine)
            return true
        }
        return false
    }

    fun onTouchDragged(
        viewport: Viewport,
        screenX: Int,
        screenY: Int,
        pointer: Int,
        engine: SlushEngine,
    ): Boolean {
        if (pointer !in 0 until MAX_POINTERS) return false
        val prev = pointerToStation[pointer]
        val next = hitStation(viewport, screenX, screenY)
        if (prev != next) {
            pointerToStation[pointer] = next
            if (prev >= 0) syncStationHeld(prev, engine)
            if (next >= 0) syncStationHeld(next, engine)
        }
        return next >= 0 || prev >= 0
    }

    fun onTouchUp(pointer: Int, engine: SlushEngine) {
        if (pointer !in 0 until MAX_POINTERS) return
        val prev = pointerToStation[pointer]
        pointerToStation[pointer] = -1
        if (prev >= 0) {
            syncStationHeld(prev, engine)
        }
    }

    fun onTouchCancelled(pointer: Int, engine: SlushEngine) {
        onTouchUp(pointer, engine)
    }

    fun onKeyDown(keycode: Int, engine: SlushEngine): Boolean {
        val station = keyToStation(keycode)
        if (station < 0) return false
        if (!keyHeld[station]) {
            keyHeld[station] = true
            syncStationHeld(station, engine)
        }
        return true
    }

    fun onKeyUp(keycode: Int, engine: SlushEngine): Boolean {
        val station = keyToStation(keycode)
        if (station < 0) return false
        if (keyHeld[station]) {
            keyHeld[station] = false
            syncStationHeld(station, engine)
        }
        return true
    }

    fun clearAll(engine: SlushEngine) {
        for (i in 0 until MAX_POINTERS) pointerToStation[i] = -1
        for (i in 0 until SlushWorld.STATION_COUNT) keyHeld[i] = false
        engine.releaseAllStations()
    }

    private fun hitStation(viewport: Viewport, screenX: Int, screenY: Int): Int {
        scratchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y
        if (wy < SlushWorld.INPUT_MIN_Y || wy > SlushWorld.INPUT_MAX_Y) return -1
        for (i in 0 until SlushWorld.STATION_COUNT) {
            val left = SlushWorld.stationLeft(i) - 4f
            val right = SlushWorld.stationRight(i) + 4f
            if (wx >= left && wx <= right) return i
        }
        return -1
    }

    private fun syncStationHeld(station: Int, engine: SlushEngine) {
        var held = keyHeld[station]
        if (!held) {
            for (p in 0 until MAX_POINTERS) {
                if (pointerToStation[p] == station) {
                    held = true
                    break
                }
            }
        }
        engine.setStationHeld(station, held)
    }

    private fun keyToStation(keycode: Int): Int = when (keycode) {
        Input.Keys.NUM_1, Input.Keys.A -> 0
        Input.Keys.NUM_2, Input.Keys.S -> 1
        Input.Keys.NUM_3, Input.Keys.D -> 2
        Input.Keys.NUM_4, Input.Keys.F -> 3
        Input.Keys.NUM_5, Input.Keys.G -> 4
        else -> -1
    }

    companion object {
        private const val MAX_POINTERS = 10
    }
}
