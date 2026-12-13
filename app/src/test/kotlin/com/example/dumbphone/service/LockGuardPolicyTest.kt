package com.example.dumbphone.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockGuardPolicyTest {

    private val ownPkg = "com.example.dumbphone"
    private val essentials = setOf("com.google.android.apps.messaging", "com.google.android.apps.maps")
    private val defaultDialer = "com.google.android.dialer"
    private val ime = "com.google.android.inputmethod.latin"

    @Test
    fun `allows own app, essentials, dialer, systemui, telecom, and active IME`() {
        assertTrue(LockGuardPolicy.isPackageAllowed(ownPkg, ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.google.android.apps.messaging", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.google.android.apps.maps", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed(defaultDialer, ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.android.server.telecom", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.android.emergency", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.android.systemui", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed(ime, ownPkg, essentials, defaultDialer, ime))
    }

    @Test
    fun `blocks non-essential apps and settings`() {
        assertFalse(LockGuardPolicy.isPackageAllowed("com.android.settings", ownPkg, essentials, defaultDialer, ime))
        assertFalse(LockGuardPolicy.isPackageAllowed("com.android.vending", ownPkg, essentials, defaultDialer, ime))
        assertFalse(LockGuardPolicy.isPackageAllowed("com.google.android.packageinstaller", ownPkg, essentials, defaultDialer, ime))
        assertFalse(LockGuardPolicy.isPackageAllowed("com.android.chrome", ownPkg, essentials, defaultDialer, ime))
        assertFalse(LockGuardPolicy.isPackageAllowed("com.instagram.android", ownPkg, essentials, defaultDialer, ime))
    }

    @Test
    fun `hard-blocks settings and play store even if included in essentials`() {
        val tamperedEssentials = setOf("com.android.settings", "com.android.vending")
        assertFalse(LockGuardPolicy.isPackageAllowed("com.android.settings", ownPkg, tamperedEssentials, defaultDialer, ime))
        assertFalse(LockGuardPolicy.isPackageAllowed("com.android.vending", ownPkg, tamperedEssentials, defaultDialer, ime))
    }

    @Test
    fun `temporary pass allows selected non-essential app while still hard-blocking settings`() {
        assertTrue(LockGuardPolicy.isHardBlocked("com.android.settings"))
        assertTrue(LockGuardPolicy.isHardBlocked("com.android.vending"))
        assertFalse(LockGuardPolicy.isHardBlocked("com.android.chrome"))

        assertTrue(
            LockGuardPolicy.isPackageAllowed(
                packageName = "com.android.chrome",
                ownPackage = ownPkg,
                essentialPackages = essentials,
                defaultDialerPackage = defaultDialer,
                activeImePackage = ime,
                tempAllowedPackage = "com.android.chrome",
            ),
        )
        assertFalse(
            LockGuardPolicy.isPackageAllowed(
                packageName = "com.android.settings",
                ownPackage = ownPkg,
                essentialPackages = essentials,
                defaultDialerPackage = defaultDialer,
                activeImePackage = ime,
                tempAllowedPackage = "com.android.settings",
            ),
        )
    }

    @Test
    fun `allows Play Services, permission controller, and Samsung biometrics during lock`() {
        assertTrue(LockGuardPolicy.isPackageAllowed("com.google.android.gms", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.google.android.permissioncontroller", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.android.permissioncontroller", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.samsung.android.biometrics.app.setting", ownPkg, essentials, defaultDialer, ime))
        assertTrue(LockGuardPolicy.isPackageAllowed("com.samsung.android.dialer", ownPkg, essentials, defaultDialer, ime))
    }
}
