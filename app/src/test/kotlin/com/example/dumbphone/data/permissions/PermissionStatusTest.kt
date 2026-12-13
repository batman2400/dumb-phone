package com.example.dumbphone.data.permissions

import com.example.dumbphone.data.preferences.LauncherMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStatusTest {

    @Test
    fun `always-on mode requires default home, usage access, and overlay`() {
        val missingHome = PermissionStatus(
            isDefaultHome = false,
            hasUsageAccess = true,
            hasOverlayPermission = true,
        )
        assertFalse(missingHome.isReadyForLock(LauncherMode.ALWAYS_ON))

        val allGranted = missingHome.copy(isDefaultHome = true)
        assertTrue(allGranted.isReadyForLock(LauncherMode.ALWAYS_ON))
    }

    @Test
    fun `focus-only mode only requires usage access and overlay`() {
        val withoutHome = PermissionStatus(
            isDefaultHome = false,
            hasUsageAccess = true,
            hasOverlayPermission = true,
        )
        assertTrue(withoutHome.isReadyForLock(LauncherMode.FOCUS_ONLY))

        val missingUsage = withoutHome.copy(hasUsageAccess = false)
        assertFalse(missingUsage.isReadyForLock(LauncherMode.FOCUS_ONLY))

        val missingOverlay = withoutHome.copy(hasOverlayPermission = false)
        assertFalse(missingOverlay.isReadyForLock(LauncherMode.FOCUS_ONLY))
    }
}
