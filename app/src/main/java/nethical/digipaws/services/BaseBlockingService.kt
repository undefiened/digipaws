package nethical.digipaws.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import nethical.digipaws.utils.SavedPreferencesLoader

open class BaseBlockingService : AccessibilityService() {
    val savedPreferencesLoader: SavedPreferencesLoader by lazy {
        SavedPreferencesLoader(this)
    }

    var lastBackPressTimeStamp: Long =
        SystemClock.uptimeMillis() // prevents repetitive global actions

    var globalWhitelistApps: HashSet<String> = hashSetOf()

    companion object {
        const val INTENT_ACTION_REFRESH_GLOBAL_WHITELIST = "nethical.digipaws.refresh.global_whitelist"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
    }

    fun loadGlobalWhitelist() {
        globalWhitelistApps = savedPreferencesLoader.loadGlobalWhitelistApps().toHashSet()
    }

    fun isAppGloballyWhitelisted(packageName: String?): Boolean {
        return packageName != null && globalWhitelistApps.contains(packageName)
    }

    /**
     * Updates the service's package filter to only monitor specified packages.
     * This tells Android to only send accessibility events from the specified apps,
     * which allows security-sensitive apps like BankID to work since they're not monitored.
     *
     * @param packagesToMonitor Set of package names that this service should monitor.
     *                          If empty or null, the service will monitor all packages (default behavior).
     */
    protected fun applyPackageFilter(packagesToMonitor: Set<String>?) {
        try {
            val info = serviceInfo
            if (info != null) {
                if (packagesToMonitor.isNullOrEmpty()) {
                    // No filter - monitor all packages (default behavior)
                    info.packageNames = null
                    Log.d("BaseBlockingService", "Removed package filter - monitoring all apps")
                } else {
                    // Set explicit package filter
                    info.packageNames = packagesToMonitor.toTypedArray()
                    Log.d("BaseBlockingService", "Applied package filter - monitoring ${packagesToMonitor.size} apps: ${packagesToMonitor.joinToString(", ")}")
                }
                serviceInfo = info
            }
        } catch (e: Exception) {
            Log.e("BaseBlockingService", "Failed to apply package filter: ${e.message}")
        }
    }

    /**
     * Subclasses should override this to provide the list of packages they want to monitor.
     * Return null or empty set to monitor all packages.
     */
    protected open fun getPackagesToMonitor(): Set<String>? {
        return null // Default: monitor all packages
    }

    /**
     * Call this to apply the package filter based on the current configuration.
     */
    protected fun updatePackageFilter() {
        applyPackageFilter(getPackagesToMonitor())
    }

    private fun isDelayOver(): Boolean {
        return isDelayOver(1000)
    }

    fun isDelayOver(delay: Int): Boolean {
        val currentTime = SystemClock.uptimeMillis().toFloat()
        return currentTime - lastBackPressTimeStamp > delay
    }

    fun isDelayOver(lastTimestamp: Long, delay: Int): Boolean {
        val currentTime = SystemClock.uptimeMillis().toFloat()
        return currentTime - lastTimestamp > delay
    }

    fun pressHome() {
        if (isDelayOver()) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            lastBackPressTimeStamp = SystemClock.uptimeMillis()
        }
    }

    fun pressBack() {
        if (isDelayOver()) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            lastBackPressTimeStamp = SystemClock.uptimeMillis()
        }
    }
}