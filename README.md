# SteadyGuard — Samsung Android 16 Accessibility & Private DNS Blocker

SteadyGuard helps a non-technical adult block adult websites on their own phone — **with NO Developer Mode, NO ADB, NO Device Owner, NO computer, and NO account removal.**

- **Target:** Samsung phones running Android 16 (also works on other Android phones).
- **Accessibility Service:** Blocks adult websites and explicit searches across Chrome, Samsung Internet, Firefox, Edge, Brave, Opera, DuckDuckGo, Vivaldi, and other common browsers.
- **Private DNS guide & warning:** Guides you to set `family.cloudflare-dns.com` and warns you right away if Private DNS changes.
- **Test Mode first:** Switch Test Mode on/off freely before activating.
- **Permanent after confirmation:** No timer, no end date, no off button. After activation, leaves Settings screens that would disable or uninstall SteadyGuard.
- **Never blocks:** Calls, emergency calls, software updates, Private DNS settings, or factory reset.
- **Honest disclosure:** Because this does not use Device Owner or ADB, it **can be bypassed** (for example via Safe Mode, another app/browser, fast uninstalling, or factory reset). It adds calm everyday friction.
- **Data stays on the phone:** Intentionally has **no `INTERNET` permission**, no accounts, no tracking, no backend, and stores no browsing history.

---

## Publish on GitHub (free)

1. Push/sync this project to your GitHub repository.
2. Under **Actions**, **Build Signed APK (Temporary Key)** builds `SteadyGuard.apk` using an ephemeral signing key that is immediately shredded and never saved, and publishes it to the `latest` Release.
3. Under **Settings → Pages → Source**, select **GitHub Actions** to publish the `/docs` website. Every **Download app** button on the site links straight to your `SteadyGuard.apk` release.

## Setup on Samsung (Android 16)

1. Download and install `SteadyGuard.apk`.
2. Tap **Open App Info (Allow restricted settings)** → tap the **3 dots (⋮)** in the top-right corner → **Allow restricted settings** → confirm your PIN/fingerprint.
3. Tap **Open Accessibility settings** → **Installed apps** → **SteadyGuard Blocker** → switch **ON**.
4. Copy `family.cloudflare-dns.com`, tap **Open Private DNS settings**, go to **Connections → More connection settings → Private DNS → Private DNS provider hostname**, paste, and **Save**.
5. Turn **Test Mode ON** and try `test-adult-block.invalid` in Chrome or Samsung Internet (or tap **Preview block screen**).
6. Read the clear final warnings, tick both confirmation boxes, and tap **Activate permanently**.
