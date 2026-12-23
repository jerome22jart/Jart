# SteadyGuard — Self-Commitment Phone Lock & Website

SteadyGuard is an offline Android app (Android 11+) and static guide website designed so a non-technical adult can block adult websites on their **own** phone using `family.cloudflare-dns.com`.

- **No accounts, no backend, no tracking, no remote control, no passwords, no off button, no update feature, and no hidden bypass.**
- Built-in local ADB Wireless Debugging client activates Device Owner directly on the phone — no computer, cable, or second app needed.
- Never blocks phone calls, emergency calls, Android system updates, adding your accounts back, or factory reset.

---

## Beginner steps to publish (free on GitHub)

### 1. Upload this project to a new GitHub repository
1. Create a free account at [github.com](https://github.com) if you don't have one.
2. Click **New repository**, name it `steadyguard`, keep it **Public** (needed for free GitHub Pages), and click **Create repository**.
3. Upload all files and folders from this project (including `.github/`, `app/`, `docs/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`).

### 2. Turn on the free website (GitHub Pages)
1. Open your repository on GitHub → **Settings** → **Pages**.
2. Under **Build and deployment → Source**, choose **GitHub Actions**.
3. Open the **Actions** tab and run **Deploy Website to GitHub Pages** (or wait for it to finish after uploading).
4. GitHub will show your free website address (`https://YOUR-USERNAME.github.io/steadyguard/`).

### 3. Build your APK with a temporary signing key (never saved)
1. Open the **Actions** tab in your repository.
2. Click **Build Signed APK (Temporary Key)** → wait for the green checkmark.
   - GitHub creates a brand-new random signing key inside a temporary runner folder, signs the APK, and immediately shreds the key. **The key is never saved, uploaded, or stored in Secrets.**
3. Scroll down to **Artifacts** and download **SteadyGuard-APK**.
4. To give the website's **Download app** button a permanent direct link, create a tag starting with `v` (for example `v1.0.0`) under **Releases → Draft a new release**.

> Note: Because each build uses a brand-new temporary signing key, Android will refuse to "update" an already-installed copy — which is intentional so you cannot silently replace an active lock with a modified build.

---

## Beginner steps to test safely (do this BEFORE a 30/90-day lock)

1. Unzip `SteadyGuard-APK` on your Android 11+ phone and install `SteadyGuard.apk` (allow installing from your browser/Files app once).
2. Open **SteadyGuard** and follow one screen at a time:
   - Check phone (Android 11+)
   - Connect to Wi-Fi
   - Back up data, then remove Google/email accounts and any extra users or Work Profiles (read the warning first!)
   - Turn on Developer options
   - Turn on Wireless debugging
   - Tap **Pair device with pairing code**, leave the popup open, pull down your notification shade, and type the 6 digits into SteadyGuard's notification
3. Choose **10 minutes (test)** first!
4. Read the final confirmation and activate.
5. Verify these during the 10-minute test:
   - **Add your accounts back** using the reminder button.
   - Open Chrome and check that adult test domains are blocked by `family.cloudflare-dns.com`.
   - Confirm Private DNS, VPN, Wireless/USB debugging, date/time, and Uninstall are locked.
   - Restart the phone once and confirm the lock is still active and didn't reset.
   - Wait for the timer to reach `00:00` and confirm all restrictions + Device Owner status are removed automatically!

---

## Important reminder after testing

Once you have verified the 10-minute test works on your phone:

1. **Delete all copies of the source code** from your computer, phone Downloads, cloud drives, and GitHub repository (if you want no temptation to alter or rebuild it).
2. **Delete any temporary signing key or exported APK backups** you might have kept (the GitHub Actions workflow already destroys its ephemeral key automatically).
3. Treat your chosen **30-day** or **90-day** commitment as final. Please do **not** ask anyone (or an AI assistant) to weaken, shorten, or bypass an active lock.

> Factory reset is never blocked by Android Device Owner and remains available only if you truly need to wipe the phone to restore full control.
