package com.example.blocker

import java.net.URLDecoder
import java.util.Locale

/**
 * Pure-Kotlin, on-device adult site and explicit search query matcher.
 * Never stores, logs, or sends visited URLs anywhere.
 */
object AdultContentBlocker {

    val BROWSER_PACKAGES: Set<String> = setOf(
        // Chrome family
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        // Samsung Internet (primary target on Samsung Android 16)
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        // Firefox family
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.focus",
        // Edge, Brave, Opera, DuckDuckGo, Vivaldi
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        // Other common Android browsers
        "com.kiwibrowser.browser",
        "mark.via.gp",
        "org.cromite.cromite",
        "com.mi.globalbrowser",
    )

    // Known address bar resource IDs across common Android browsers.
    val KNOWN_URL_BAR_IDS: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
        "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
        "com.chrome.dev" to listOf("com.chrome.dev:id/url_bar"),
        "com.chrome.canary" to listOf("com.chrome.canary:id/url_bar"),
        "com.sec.android.app.sbrowser" to listOf(
            "com.sec.android.app.sbrowser:id/location_bar_edit_text",
            "com.sec.android.app.sbrowser:id/url_bar_text",
        ),
        "com.sec.android.app.sbrowser.beta" to listOf(
            "com.sec.android.app.sbrowser.beta:id/location_bar_edit_text",
        ),
        "org.mozilla.firefox" to listOf(
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "org.mozilla.firefox:id/url_bar_title",
        ),
        "org.mozilla.firefox_beta" to listOf(
            "org.mozilla.firefox_beta:id/mozac_browser_toolbar_url_view",
        ),
        "org.mozilla.focus" to listOf(
            "org.mozilla.focus:id/mozac_browser_toolbar_url_view",
        ),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
        "com.opera.mini.native" to listOf("com.opera.mini.native:id/url_field"),
        "com.opera.gx" to listOf("com.opera.gx:id/url_field"),
        "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"),
        "com.vivaldi.browser" to listOf("com.vivaldi.browser:id/url_bar"),
        "com.kiwibrowser.browser" to listOf("com.kiwibrowser.browser:id/url_bar"),
        "mark.via.gp" to listOf("mark.via.gp:id/url_bar"),
        "org.cromite.cromite" to listOf("org.cromite.cromite:id/url_bar"),
    )

    // Safe synthetic test host so users can verify blocking cleanly without visiting adult content.
    const val SAFE_TEST_DOMAIN = "test-adult-block.invalid"

    private val BLOCKED_DOMAINS: Set<String> = setOf(
        SAFE_TEST_DOMAIN,
        "pornhub.com",
        "xvideos.com",
        "xnxx.com",
        "xhamster.com",
        "redtube.com",
        "youporn.com",
        "tube8.com",
        "spankbang.com",
        "eporner.com",
        "txxx.com",
        "youjizz.com",
        "beeg.com",
        "hqporner.com",
        "tnaflix.com",
        "drtuber.com",
        "nuvid.com",
        "sunporno.com",
        "porntrex.com",
        "daftsex.com",
        "sxyprn.com",
        "motherless.com",
        "brazzers.com",
        "realitykings.com",
        "bangbros.com",
        "naughtyamerica.com",
        "chaturbate.com",
        "stripchat.com",
        "bongacams.com",
        "cam4.com",
        "camsoda.com",
        "livejasmin.com",
        "onlyfans.com",
        "manyvids.com",
        "fansly.com",
        "e621.net",
        "rule34.xxx",
        "rule34.paheal.net",
        "nhentai.net",
        "hentaihaven.xxx",
        "hanime.tv",
        "erome.com",
        "fapello.com",
        "coomer.su",
        "coomer.party",
        "simpcity.su",
        "thothub.to",
        "leakgallery.com",
        "xhamsterlive.com",
        "pornone.com",
        "ixxx.com",
        "fuq.com",
        "xbabe.com",
        "pornzog.com",
        "vporn.com",
        "keezmovies.com",
        "extremetube.com",
        "spankwire.com",
        "hclips.com",
        "hotmovs.com",
        "upornia.com",
        "vjav.com",
        "javhd.com",
        "missav.com",
        "jable.tv",
        "avgle.com",
        "xasiat.com",
        "myfreecams.com",
        "flirt4free.com",
        "imlive.com",
        "jerkmate.com",
        "adultfriendfinder.com",
        "ashleymadison.com",
        "literotica.com",
        "gelbooru.com",
        "danbooru.donmai.us",
        "sankakucomplex.com",
        "luscious.net",
        "fakku.net",
        "tsumino.com",
        "hitomi.la",
        "e-hentai.org",
        "exhentai.org",
        "camwhores.tv",
        "recu.me",
        "bunkr.si",
        "bunkr.sk",
        "bunkr.cr",
        "cyberdrop.me",
        "xxxvideos.com",
        "gotporn.com",
        "hdporn.com",
        "porn.com",
        "sex.com",
        "xnxx.tv",
        "xvideos.es",
        "xhamster.desi",
        "xhamster2.com",
        "pornhub.org",
    )

    // Strict domain-label tokens matched only on domain hostnames (e.g. "xxx", "porn", "hentai").
    private val BLOCKED_HOST_TOKENS: List<Regex> = listOf(
        Regex("""(^|[.-])(porn|porno|pornhub|xvideos|xnxx|xhamster|hentai|nsfw|chaturbate|stripchat|redtube|youporn|spankbang|onlyfans|brazzers|camgirl|camgirls|livecam|livecams|sexvideo|sexvideos|fap|nudevista|rule34|erome|javhd|blowjob|creampie|gangbang|milfporn|lesbianporn|gayporn|adultvideo)([.-]|$)"""),
        Regex("""\.xxx$"""),
        Regex("""\.porn$"""),
        Regex("""\.adult$"""),
        Regex("""\.sex$"""),
    )

    // Explicit search phrases checked strictly inside decoded search-engine query parameters.
    private val EXPLICIT_QUERY_REGEX: Regex = Regex(
        """\b(porn|porno|pornography|pornhub|xvideos|xnxx|xhamster|redtube|youporn|spankbang|hentai|rule34|nsfw|nudes|naked\s+women|naked\s+girls|naked\s+men|sex\s+video|sex\s+videos|free\s+sex|xxx|blowjob|handjob|creampie|gangbang|camgirl|onlyfans\s+leak|erotica\s+video|hardcore\s+sex|boobs\s+video|pussy\s+video|dick\s+pics?)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val SEARCH_PARAM_REGEX = Regex("""[?&](q|query|p|search_query|wd|text)=([^&#]+)""")

    fun isBrowserPackage(packageName: String?): Boolean =
        packageName != null && packageName in BROWSER_PACKAGES

    /**
     * Returns true if the address bar text points to a known adult site or explicit search query.
     * Carefully returns false for benign text, normal news, health info, settings, or SteadyGuard.
     */
    fun shouldBlockAddressBarText(rawText: String?): Boolean {
        if (rawText.isNullOrBlank()) return false
        val trimmed = rawText.trim().lowercase(Locale.US)

        // Never block local/safe app strings.
        if (trimmed.contains("steadyguard") || trimmed.contains("family.cloudflare-dns.com")) {
            return false
        }

        // 1. Direct host check (handles both full URLs and typed domains like "pornhub.com").
        val host = extractHost(trimmed)
        if (host != null) {
            if (isBlockedHost(host)) return true
        }

        // 2. Check search engine query parameters if URL contains ?q= / ?p= / etc.
        val queryMatches = SEARCH_PARAM_REGEX.findAll(trimmed)
        for (match in queryMatches) {
            val decoded = safeUrlDecode(match.groupValues[2])
            if (EXPLICIT_QUERY_REGEX.containsMatchIn(decoded)) {
                return true
            }
        }

        // 3. Also check if the user is actively typing a raw explicit phrase without spaces/dots in a search box
        if (!trimmed.contains('/') && trimmed.contains(' ') && EXPLICIT_QUERY_REGEX.containsMatchIn(trimmed)) {
            return true
        }

        return false
    }

    fun isBlockedHost(rawHost: String): Boolean {
        val host = rawHost
            .trim()
            .lowercase(Locale.US)
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("mobile.")
            .trimEnd('.')

        if (host.isBlank() || !host.contains('.')) return false

        // Exact domain or subdomain match (e.g. "es.pornhub.com" matches "pornhub.com").
        var candidate = host
        while (candidate.contains('.')) {
            if (candidate in BLOCKED_DOMAINS) return true
            val nextDot = candidate.indexOf('.')
            if (nextDot < 0 || nextDot == candidate.lastIndex) break
            candidate = candidate.substring(nextDot + 1)
        }

        // Token-based check on full hostname + adult TLDs (.xxx, .porn, .adult, .sex).
        return BLOCKED_HOST_TOKENS.any { it.containsMatchIn(host) }
    }

    internal fun extractHost(input: String): String? {
        var value = input.trim().lowercase(Locale.US)
        if (value.isBlank() || value.startsWith("about:") || value.startsWith("chrome://") || value.startsWith("edge://")) {
            return null
        }
        val schemeIdx = value.indexOf("://")
        if (schemeIdx >= 0) {
            value = value.substring(schemeIdx + 3)
        }
        val endIdx = value.indexOfAny(charArrayOf('/', '?', '#', ':'))
        val candidate = if (endIdx >= 0) value.substring(0, endIdx) else value
        // Must resemble a domain (contains a dot, no spaces).
        if (candidate.contains(' ') || !candidate.contains('.')) return null
        return candidate.trimEnd('.')
    }

    private fun safeUrlDecode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        value.replace('+', ' ')
    }
}
