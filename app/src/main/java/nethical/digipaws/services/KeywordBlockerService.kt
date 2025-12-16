package nethical.digipaws.services

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import nethical.digipaws.blockers.KeywordBlocker
import nethical.digipaws.data.blockers.KeywordPacks

class KeywordBlockerService : BaseBlockingService() {

    private var refreshCooldown = 1000
    private var lastEventTimeStamp = 0L
    companion object {
        const val INTENT_ACTION_REFRESH_BLOCKED_KEYWORD_LIST =
            "nethical.digipaws.refresh.keywordblocker.blockedwords"

        const val INTENT_ACTION_REFRESH_CONFIG =
            "nethical.digipaws.refresh.keywordblocker.config"
    }

    private val keywordBlocker = KeywordBlocker(this)

    private var KbIgnoredApps: HashSet<String> = hashSetOf()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {

        if (!isDelayOver(
                lastEventTimeStamp,
                refreshCooldown
            ) || event == null || event.packageName == "nethical.digipaws" || KbIgnoredApps.contains(
                event.packageName
            ) || isAppGloballyWhitelisted(event.packageName?.toString())
        ) {
            return
        }
        val rootnode: AccessibilityNodeInfo? = rootInActiveWindow
        Log.d("KeywordBlocker", "Searching Keywords")
        handleKeywordBlockerResult(keywordBlocker.checkIfUserGettingFreaky(rootnode, event))

        lastEventTimeStamp = SystemClock.uptimeMillis()

    }

    override fun onInterrupt() {
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onServiceConnected() {
        super.onServiceConnected()
        setupBlockedWords()
        setupConfig()
        loadGlobalWhitelist()
        updatePackageFilter()

        val filter = IntentFilter().apply {
            addAction(INTENT_ACTION_REFRESH_BLOCKED_KEYWORD_LIST)
            addAction(INTENT_ACTION_REFRESH_CONFIG)
            addAction(INTENT_ACTION_REFRESH_GLOBAL_WHITELIST)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(refreshReceiver, filter)
        }
    }


    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                INTENT_ACTION_REFRESH_BLOCKED_KEYWORD_LIST -> setupBlockedWords()
                INTENT_ACTION_REFRESH_CONFIG -> {
                    setupConfig()
                    updatePackageFilter()
                }
                INTENT_ACTION_REFRESH_GLOBAL_WHITELIST -> {
                    loadGlobalWhitelist()
                    updatePackageFilter()
                }
            }
        }
    }

    private fun handleKeywordBlockerResult(result: KeywordBlocker.KeywordBlockerResult) {
        if (result.resultDetectWord == null) return
        Toast.makeText(
            this,
            "Blocked keyword ${result.resultDetectWord} was found.",
            Toast.LENGTH_LONG
        ).show()
        if (result.isHomePressRequested) {
            pressHome()
        }
    }


    private fun setupBlockedWords() {
        val keywords = savedPreferencesLoader.loadBlockedKeywords().toMutableSet()
        val sp = getSharedPreferences("keyword_blocker_packs", Context.MODE_PRIVATE)
        val isAdultBlockerOn = sp.getBoolean("adult_blocker", false)
        if (isAdultBlockerOn) {
            keywords.addAll(KeywordPacks.adultKeywords)
        }
        keywordBlocker.blockedKeyword = keywords.toHashSet()
    }

    private fun setupConfig() {
        val sp = getSharedPreferences("keyword_blocker_configs", Context.MODE_PRIVATE)

        keywordBlocker.isSearchAllTextFields = sp.getBoolean("search_all_text_fields", false)
        keywordBlocker.redirectUrl =
            sp.getString("redirect_url", "https://www.youtube.com/watch?v=x31tDT-4fQw&t=1s")
                .toString()

        if (keywordBlocker.isSearchAllTextFields) {
            refreshCooldown = 5000
        }

        KbIgnoredApps = savedPreferencesLoader.getKeywordBlockerIgnoredApps().toHashSet()

    }



    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(refreshReceiver)
    }

    override fun getPackagesToMonitor(): Set<String> {
        val browsers = setOf(
            "com.android.chrome",
            "app.vanadium.browser",
            "com.brave.browser",
            "org.mozilla.firefox",
            "com.opera.browser"
        )

        // If "search all text fields" is enabled, we might want to monitor more apps
        // For now, just return browsers excluding ignored apps
        return browsers.filter { !KbIgnoredApps.contains(it) }.toSet()
    }
}