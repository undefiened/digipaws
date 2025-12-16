package nethical.digipaws.services

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import nethical.digipaws.Constants
import nethical.digipaws.utils.GrayscaleControl
import java.util.Locale

class GeneralFeaturesService : BaseBlockingService() {

    companion object {
        const val INTENT_ACTION_REFRESH_ANTI_UNINSTALL = "nethical.digipaws.refresh.anti_uninstall"
        const val INTENT_ACTION_REFRESH_GRAYSCALE = "nethical.digipaws.refresh.grayscale"
    }


    private var lastPackageName: String? = null // Store the last active app's package name

    private var selectedGrayScaleApps: HashSet<String> = hashSetOf()
    private var grayScaleMode = Constants.GRAYSCALE_MODE_ONLY_SELECTED

    private var isAntiUninstallOn = true
    private val grayscaleControl = GrayscaleControl()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        super.onAccessibilityEvent(event)

        val packageName = event?.packageName?.toString()

        if (isAppGloballyWhitelisted(packageName)) {
            // For whitelisted apps, disable grayscale if it's active
            grayscaleControl.disableGrayscale()
            return
        }

        if (isAntiUninstallOn) {
            if (packageName == "com.android.settings") {
                traverseNodesForKeywords(rootInActiveWindow)
            }
        }

        try {
            if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val currentPackageName = packageName
                // Check if the app has changed
                if (currentPackageName != null && currentPackageName != lastPackageName) {
                    lastPackageName = currentPackageName // Update the last package name

                    when (grayScaleMode) {
                        Constants.GRAYSCALE_MODE_ONLY_SELECTED -> {
                            if (selectedGrayScaleApps.contains(event.packageName)) {
                                grayscaleControl.enableGrayscale()
                            } else {
                                grayscaleControl.disableGrayscale()
                            }
                        }

                        Constants.GRAYSCALE_MODE_ALL_EXCEPT_SELECTED -> {
                            if (selectedGrayScaleApps.contains(event.packageName)) {
                                grayscaleControl.disableGrayscale()
                            } else {
                                grayscaleControl.enableGrayscale()

                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }


    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onServiceConnected() {
        super.onServiceConnected()

        val filter = IntentFilter().apply {
            addAction(INTENT_ACTION_REFRESH_ANTI_UNINSTALL)
            addAction(INTENT_ACTION_REFRESH_GRAYSCALE)
            addAction(INTENT_ACTION_REFRESH_GLOBAL_WHITELIST)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(refreshReceiver, filter)
        }
        setupAntiUninstall()
        setupGrayscale()
        loadGlobalWhitelist()
        updatePackageFilter()
    }

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {

            if (intent != null) {
                when (intent.action) {
                    INTENT_ACTION_REFRESH_ANTI_UNINSTALL -> setupAntiUninstall()
                    INTENT_ACTION_REFRESH_GRAYSCALE -> {
                        setupGrayscale()
                        updatePackageFilter()
                    }
                    INTENT_ACTION_REFRESH_GLOBAL_WHITELIST -> {
                        loadGlobalWhitelist()
                        updatePackageFilter()
                    }
                }
            }
        }
    }


    fun setupAntiUninstall() {
        val info = getSharedPreferences("anti_uninstall", Context.MODE_PRIVATE)
        isAntiUninstallOn = info.getBoolean("is_anti_uninstall_on", false)

    }

    fun setupGrayscale() {
        selectedGrayScaleApps = savedPreferencesLoader.loadGrayScaleApps().toHashSet()
        val sp = getSharedPreferences("grayscale", MODE_PRIVATE)
        grayScaleMode = sp.getInt("mode",Constants.GRAYSCALE_MODE_ONLY_SELECTED)
    }


    private fun traverseNodesForKeywords(
        node: AccessibilityNodeInfo?
    ) {
        if (node == null) {
            return
        }
        if (node.className != null && node.className == "android.widget.TextView") {
            val nodeText = node.text
            if (nodeText != null) {
                val editTextContent = nodeText.toString().lowercase(Locale.getDefault())
                if (editTextContent.lowercase(Locale.getDefault()).contains("digipaws")) {
                    pressHome()
                }
            }
        }

        for (i in 0 until node.childCount) {
            val childNode = node.getChild(i)
            traverseNodesForKeywords(childNode)
        }
    }

    override fun getPackagesToMonitor(): Set<String>? {
        // For grayscale "all except selected" mode, we need to monitor all apps
        if (grayScaleMode == Constants.GRAYSCALE_MODE_ALL_EXCEPT_SELECTED) {
            return null // Monitor all apps
        }

        val appsToMonitor = mutableSetOf<String>()

        // Always monitor settings app for anti-uninstall
        if (isAntiUninstallOn) {
            appsToMonitor.add("com.android.settings")
        }

        // Add grayscale apps (only in "only selected" mode)
        if (grayScaleMode == Constants.GRAYSCALE_MODE_ONLY_SELECTED) {
            appsToMonitor.addAll(selectedGrayScaleApps)
        }

        // If no apps to monitor, return null to monitor all
        return if (appsToMonitor.isEmpty()) null else appsToMonitor
    }
}