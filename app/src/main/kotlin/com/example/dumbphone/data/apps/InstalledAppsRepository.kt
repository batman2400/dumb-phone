package com.example.dumbphone.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Plain-text representation of an installed launchable application.
 * Intentionally holds zero icon references to preserve AMOLED minimalism and zero bitmap overhead.
 */
data class AppInfo(
    val packageName: String,
    val label: String,
)

/**
 * Queries installed launchable applications and handles safe launching.
 */
class InstalledAppsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val _appsFlow = MutableStateFlow<List<AppInfo>>(emptyList())
    val appsFlow: StateFlow<List<AppInfo>> = _appsFlow.asStateFlow()

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshApps()
        }
    }

    init {
        refreshApps()
        registerPackageReceiver()
    }

    fun refreshApps() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val ownPkg = context.packageName
        val uniqueByPackage = linkedMapOf<String, AppInfo>()

        for (resolveInfo in resolved) {
            val activityInfo = resolveInfo.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == ownPkg) continue
            if (uniqueByPackage.containsKey(pkg)) continue
            val label = resolveInfo.loadLabel(packageManager)?.toString()?.trim().orEmpty()
            if (label.isNotEmpty()) {
                uniqueByPackage[pkg] = AppInfo(packageName = pkg, label = label)
            }
        }

        _appsFlow.value = uniqueByPackage.values.sortedWith(
            compareBy<AppInfo> { it.label.lowercase() }.thenBy { it.packageName },
        )
    }

    /**
     * Resolves sensible default Essential Apps (Phone, Messages, Camera, Maps) present on the device.
     */
    fun detectDefaultEssentials(apps: List<AppInfo> = _appsFlow.value): List<String> {
        val availablePackages = apps.map { it.packageName }.toSet()
        val defaults = linkedSetOf<String>()

        getDefaultDialerPackage()?.takeIf { it in availablePackages }?.let(defaults::add)
        getDefaultSmsPackage()?.takeIf { it in availablePackages }?.let(defaults::add)

        resolveDefaultHandlerPackage(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
            ?.takeIf { it in availablePackages }
            ?.let(defaults::add)

        val mapsCandidate = apps.firstOrNull { app ->
            app.packageName.contains("maps", ignoreCase = true) ||
                app.label.equals("Maps", ignoreCase = true)
        }?.packageName
        mapsCandidate?.let(defaults::add)

        if (defaults.isEmpty()) {
            apps.firstOrNull { it.label.contains("phone", ignoreCase = true) }?.packageName?.let(defaults::add)
            apps.firstOrNull { it.label.contains("messages", ignoreCase = true) }?.packageName?.let(defaults::add)
        }
        return defaults.take(4)
    }

    fun getDefaultDialerPackage(): String? = try {
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    } catch (_: Exception) {
        null
    }

    fun getDefaultSmsPackage(): String? = try {
        Telephony.Sms.getDefaultSmsPackage(context)
    } catch (_: Exception) {
        null
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchEmergencyDialer(): Boolean {
        val defaultDialer = getDefaultDialerPackage()
        if (defaultDialer != null && launchApp(defaultDialer)) return true

        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(dialIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveDefaultHandlerPackage(intent: Intent): String? {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return info?.activityInfo?.packageName
    }

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(packageChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(packageChangeReceiver, filter)
        }
    }
}
