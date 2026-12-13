package com.example.dumbphone.service

/**
 * Pure, JVM-testable allowlist and hard-block policy evaluated during active Dumb Phone Mode.
 */
object LockGuardPolicy {

    /**
     * Packages that must NEVER be accessible during Dumb Phone Mode, even if misconfigured,
     * to prevent switching default launchers, force-stopping the service, or revoking permissions.
     */
    private val HARD_BLOCKED_PACKAGES = setOf(
        "com.android.settings",
        "com.android.vending",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
    )

    /**
     * System telephony, emergency, and transient UI surfaces required for safety & lockscreen operation.
     */
    private val SYSTEM_ALLOWED_PACKAGES = setOf(
        "com.android.server.telecom",
        "com.android.phone",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.google.android.dialer",
        "com.android.emergency",
        "com.android.systemui",
        "com.google.android.gms",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.samsung.android.biometrics.app.setting",
        "android",
        "com.android.intentresolver",
    )

    fun isHardBlocked(packageName: String?): Boolean =
        !packageName.isNullOrBlank() && packageName in HARD_BLOCKED_PACKAGES

    fun isPackageAllowed(
        packageName: String?,
        ownPackage: String,
        essentialPackages: Set<String>,
        defaultDialerPackage: String?,
        activeImePackage: String? = null,
        tempAllowedPackage: String? = null,
    ): Boolean {
        if (packageName.isNullOrBlank()) return true
        if (packageName in HARD_BLOCKED_PACKAGES) return false
        if (packageName == ownPackage) return true
        if (packageName in essentialPackages) return true
        if (!tempAllowedPackage.isNullOrBlank() && packageName == tempAllowedPackage) return true
        if (!defaultDialerPackage.isNullOrBlank() && packageName == defaultDialerPackage) return true
        if (packageName in SYSTEM_ALLOWED_PACKAGES) return true
        if (!activeImePackage.isNullOrBlank() && packageName == activeImePackage) return true
        return false
    }
}
