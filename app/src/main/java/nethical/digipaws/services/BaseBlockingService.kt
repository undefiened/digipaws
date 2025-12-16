package nethical.digipaws.services

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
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