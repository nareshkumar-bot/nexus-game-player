package com.nexus.gameplayer

import com.nexus.gameplayer.data.ConnectedInputInfo
import com.nexus.gameplayer.data.SensitivityConfig
import org.junit.Assert.*
import org.junit.Test

class NexusEngineUnitTest {
    @Test
    fun sensitivityDefaultsAreValid() {
        val cfg = SensitivityConfig()
        assertEquals(100, cfg.sensX)
        assertEquals(100, cfg.sensY)
        assertEquals(50, cfg.pointerSpeed)
        assertFalse(cfg.accelerationEnabled)
        assertTrue(cfg.smoothMovement)
    }

    @Test
    fun deviceMonitorFlagsWork() {
        val empty = ConnectedInputInfo()
        assertFalse(empty.hasMouse)
        assertFalse(empty.hasKeyboard)

        val wired = ConnectedInputInfo(mouseName = "Logitech G102", keyboardName = "Redragon K552", connectionType = "USB / OTG")
        assertTrue(wired.hasMouse)
        assertTrue(wired.hasKeyboard)
        assertEquals("USB / OTG", wired.connectionType)
    }
}
