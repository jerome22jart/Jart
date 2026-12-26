package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.ui.BlockedActivity

/**
 * On-device Accessibility Service for Samsung / Android 16:
 * 1. Blocks adult websites and explicit searches in common browsers (during Test Mode & Active Mode).
 * 2. After permanent activation ONLY, immediately leaves Settings screens that would disable or
 *    uninstall SteadyGuard.
 * 3. Monitors Private DNS changes locally and warns if it changes away from family.cloudflare-dns.com.
 *
 * Explicit privacy & safety guarantees:
 * - Zero INTERNET permission: nothing leaves this phone.
 * - Never logs, saves, or tracks browsing history.
 * - Never reads password fields.
 * - Never blocks calls, emergency calls, system updates, Private DNS settings, or factory reset.
 */
class SteadyGuardAccessibilityService : AccessibilityService() {

    private lateinit var store: ProtectionStore
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastBlockActionMs = 0L
    private var lastSettingsLeaveMs = 0L
    private var dnsObserver: ContentObserver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = ProtectionStore(this)
        registerDnsMonitors()
        PrivateDnsMonitor.checkAndWarnIfChanged(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::store.isInitialized) {
            store = ProtectionStore(this)
        }

        val pkg = event.packageName?.toString() ?: return
        val root = rootInActiveWindow ?: return

        // 1. After permanent activation ONLY: leave Settings/Installer screens disabling SteadyGuard.
        if (store.isPermanentlyActivated && pkg in SettingsGuardLogic.MONITORED_PACKAGES) {
            val now = System.currentTimeMillis()
            if (now - lastSettingsLeaveMs > SETTINGS_ACTION_COOLDOWN_MS) {
                val visibleTexts = ArrayList<String>(64)
                collectVisibleTexts(root, visibleTexts, maxNodes = 90)
                if (SettingsGuardLogic.shouldLeaveScreen(true, pkg, visibleTexts)) {
                    lastSettingsLeaveMs = now
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    return
                }
            }
        }

        // 2. Block adult websites in common browsers during Test Mode or Permanent Mode.
        if (store.isBlockingEnabledNow && AdultContentBlocker.isBrowserPackage(pkg)) {
            val now = System.currentTimeMillis()
            if (now - lastBlockActionMs < BLOCK_COOLDOWN_MS) return

            val candidateUrl = findAddressBarText(root, pkg)
            if (AdultContentBlocker.shouldBlockAddressBarText(candidateUrl)) {
                lastBlockActionMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                val blockIntent = Intent(this, BlockedActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(blockIntent)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        unregisterDnsMonitors()
        super.onDestroy()
    }

    private fun findAddressBarText(root: AccessibilityNodeInfo, pkg: String): String? {
        // First try known browser URL bar resource IDs (fast & accurate).
        val ids = AdultContentBlocker.KNOWN_URL_BAR_IDS[pkg].orEmpty()
        for (id in ids) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (_: Exception) {
                null
            }
            val first = nodes?.firstOrNull()
            val text = first?.text?.toString()
            if (!text.isNullOrBlank() && first.isPassword.not()) {
                return text
            }
        }

        // Fallback: inspect focused or top-area non-password text fields that look like URLs.
        return scanForUrlNode(root, depth = 0)
    }

    private fun scanForUrlNode(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 8) return null
        if (node.isPassword) return null

        val cls = node.className?.toString().orEmpty()
        val viewId = node.viewIdResourceName?.toString()?.lowercase().orEmpty()
        val looksLikeUrlField = viewId.contains("url") ||
            viewId.contains("location_bar") ||
            viewId.contains("omnibox") ||
            cls.contains("EditText")

        if (looksLikeUrlField) {
            val text = node.text?.toString()
            if (!text.isNullOrBlank() && (text.contains('.') || text.contains('?'))) {
                return text
            }
        }

        val count = node.childCount
        for (i in 0 until count) {
            val hit = scanForUrlNode(node.getChild(i), depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun collectVisibleTexts(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        maxNodes: Int,
        depth: Int = 0,
    ) {
        if (node == null || out.size >= maxNodes || depth > 12) return
        if (node.isPassword) return

        val text = node.text?.toString()
        if (!text.isNullOrBlank()) out.add(text)
        val desc = node.contentDescription?.toString()
        if (!desc.isNullOrBlank()) out.add(desc)

        val count = node.childCount
        for (i in 0 until count) {
            if (out.size >= maxNodes) break
            collectVisibleTexts(node.getChild(i), out, maxNodes, depth + 1)
        }
    }

    private fun registerDnsMonitors() {
        val observer = object : ContentObserver(mainHandler) {
            override fun onChange(selfChange: Boolean) {
                PrivateDnsMonitor.checkAndWarnIfChanged(this@SteadyGuardAccessibilityService)
            }
        }
        dnsObserver = observer
        try {
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor("private_dns_mode"),
                false,
                observer,
            )
            contentResolver.registerContentObserver(
                Settings.Global.getUriFor("private_dns_specifier"),
                false,
                observer,
            )
        } catch (_: Exception) {
        }

        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                PrivateDnsMonitor.checkAndWarnIfChanged(this@SteadyGuardAccessibilityService)
            }
        }
        networkCallback = cb
        try {
            cm.registerDefaultNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }

    private fun unregisterDnsMonitors() {
        dnsObserver?.let {
            try { contentResolver.unregisterContentObserver(it) } catch (_: Exception) {}
        }
        networkCallback?.let { cb ->
            val cm = getSystemService(ConnectivityManager::class.java)
            try { cm?.unregisterNetworkCallback(cb) } catch (_: Exception) {}
        }
        dnsObserver = null
        networkCallback = null
    }

    companion object {
        private const val BLOCK_COOLDOWN_MS = 1_200L
        private const val SETTINGS_ACTION_COOLDOWN_MS = 800L
    }
}
