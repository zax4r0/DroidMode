package dev.zax4r0.droidmode.utils

import eu.darken.porter.sdk.PorterBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PorterHelperTest {

    @Test
    fun `activeBackendLabel defaults to Porter and distinguishes Shizuku fallback`() {
        assertEquals("Porter", ShizukuHelper.activeBackendLabel(PorterBackend.PORTER))
        assertEquals("Porter", ShizukuHelper.activeBackendLabel(null))
        assertEquals("Shizuku", ShizukuHelper.activeBackendLabel(PorterBackend.SHIZUKU))
    }

    @Test
    fun `disconnected Porter state safely returns false and null without throwing`() {
        assertFalse(ShizukuHelper.isPorterRunning())
        assertFalse(ShizukuHelper.hasPorterPermission())
        assertEquals(-1, ShizukuHelper.getUid())
        assertNull(ShizukuHelper.currentConnection())
        assertNull(ShizukuHelper.wrapSystemService("package"))
        assertFalse(ShizukuHelper.runCommand("true"))
        assertNull(ShizukuHelper.runCommandWithOutput("true"))
    }
}
