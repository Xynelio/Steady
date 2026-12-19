<img src="fastlane/metadata/android/en-US/images/icon.png" width="84" alt="Steady icon">

# Steady

A moment before you open. Steady adds a short pause before selected Android apps, then lets you decide whether to continue. No account, ads, analytics or Internet permission.

**[Download the Android APK](https://github.com/Xynelio/Steady/releases/latest)** · [Privacy](PRIVACY.md) · [Report an issue](https://github.com/Xynelio/Steady/issues)

<img src="preview.png" width="680" alt="Illustration of the pause timer and weekly settings using example data">

*Illustration with example settings.*

## Get started

1. On Android 11 or later, download the `.apk` under **Assets** from the release link above. Open it to install. If prompted, allow installs from that source only if you trust it. You can turn that permission back off afterward.
2. Launch Steady and choose **Add apps**. Selections save immediately. Tap a session value or a day to edit it. Monday and Saturday have shortcuts to copy the limit to weekdays or the weekend.
3. Read [what the accessibility service can access](PRIVACY.md). Tap **Enable** and turn on Steady in Android Accessibility. Disable the service at any time to stop the pauses.
4. Open a selected app. Tap **close** to return home for free, or wait for the ring to fill and tap **Open**. Leaving the countdown running never spends an open.

### First setup: “Controlled by Restricted Setting”

Android 13 and later may restrict Accessibility for APKs installed from a browser or file manager. If you see this message, only proceed if you trust the APK and its source. [Android explains the risks here](https://support.google.com/android/answer/12623953).

1. Return to Steady and tap **Open App info**, or go to **Settings → Apps → Steady**.
2. Tap **⋮ → Allow restricted settings** and authenticate if prompted.
3. Return to Steady, tap **Enable** again and turn on Steady in Accessibility.

The setup hint disappears once Accessibility has been enabled for the first time.

### Keeping blocking active

Open Steady from the launcher. Its dashboard is hidden from Recents because some phones stop the accessibility service when you dismiss its card. The dot means Steady’s service is connected. If **Reconnect** persists, tap it and switch Steady off and back on in Accessibility.

Android normally reconnects the service after you restart and unlock the phone. Check the dot after unlocking and try a selected app.

### MIUI and HyperOS: keep Steady running after Clear all

When Xiaomi Security is installed as a system app, Steady shows these tips during first setup and again if Accessibility is enabled but disconnected. The phone brand alone doesn’t trigger them.

1. Allow **Background autostart** for Steady.
2. Set Steady’s **Battery saver** to **No restrictions**.
3. Tap **Open Security** or launch Xiaomi’s Security app. Go to **⚙ Settings → Boost speed → Lock apps** and turn on **Steady**. This protects background apps from cleanup; it’s not the password-based App lock. Menu names vary.

If blocking has already stopped, tap **Reconnect** and switch Steady off and back on. Test by clearing recent apps and opening a selected app without an active session.

## How counting works

- Defaults: a 10-second pause, 5-minute sessions and 10 opens per day. All selected apps share today's budget. Each app has its own session; returning before expiry is free.
- Sessions use elapsed time, not screen time. Rebooting or restarting Steady ends sessions but preserves saved settings and counts.
- By default, the first confirmed extra open breaks your streak, not your access.
- Turn on **Daily limits → Block at daily limit** to prevent new sessions across all selected apps once the shared limit is reached. Active sessions can finish. At the limit, the pause screen offers only **close**. You can still change this setting in Steady.
- The count resets at local midnight. Completed days with zero opens count toward the streak. Changing today's limit cannot undo a broken streak.
- This is a voluntary pause, not parental control. An app may be visible briefly or play audio under the overlay. Multi-window behavior and background service reliability can vary by device. The streak doesn't detect clock changes or days with the service disabled.

## Updates and verification

Use the same release source for updates. [Obtainium](https://obtainium.imranr.dev/) can monitor `https://github.com/Xynelio/Steady`. The release package is `io.github.xynelio.steady`. The private development prototype is a different app; its settings won't transfer. Don't enable both services together.

Download the APK and `SHA256SUMS` into the same folder and run `sha256sum -c SHA256SUMS`. The release signing certificate SHA-256, checkable with `apksigner verify --print-certs`, is:

```
f7a466300645af89302bb862ce76d53fb8599827f9fa7f7e2994c73f37fed9cc
```

## Build from source

Linux x86-64, Bash, JDK 17+ (including `java`), curl, zip, unzip and GNU coreutils. Review the [Android SDK terms](https://developer.android.com/studio/terms) before downloading the tools.

```sh
./tools.sh  # download and verify pinned SDK, Kotlin and D8 archives
./build.sh  # run JVM tests and build offline
```

Tool directory: `$STEADY_TOOLS` or `~/.cache/steady`. The unsigned, aligned result is `build/public/Steady-unsigned.apk`. For a personal test install, use a separate key (not compatible with release updates):

```sh
b="${STEADY_TOOLS:-$HOME/.cache/steady}/android-15"
# First time only; keep this key private.
keytool -genkeypair -keystore "$HOME/steady-test.p12" -alias test -keyalg RSA -keysize 3072 -validity 10000 -dname CN=Test
"$b/apksigner" sign --ks "$HOME/steady-test.p12" --out build/test.apk build/public/Steady-unsigned.apk
"$b/apksigner" verify --verbose build/test.apk
```

## License

Steady is licensed under [GPL-3.0-only](LICENSE). The Kotlin standard library is Apache-2.0 licensed; see [notices](assets/kotlin/). [Pause](https://github.com/dtsykunov/pause-app) inspired the use of window-state events and overlays. Steady is an independent implementation developed with AI assistance.
