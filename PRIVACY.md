# Steady privacy notice

Steady needs Android Accessibility to identify which app is in front and show a timed overlay over selected apps. Android grants the service the technical ability to inspect window content. Steady listens for window-state changes and checks package identifiers on events and window roots, not screen text. It does not record typed input, take screenshots or keep a history of which apps you opened.

The app picker queries launchable apps and home screens. Steady stores selected package names, session settings, weekday limits, a local date, opening count and streak state in private app preferences. Active session deadlines live in memory only. Android app backup is disabled in the manifest.

Steady has no Internet permission, trackers, ad SDKs or account system. It does not send this information to the developer. It does not poll usage statistics or use motion sensors. Download sites and optional third-party update clients have their own privacy policies.

Turn off Steady in Android Accessibility to stop monitoring. Clearing app storage or uninstalling the app deletes saved settings and progress. To ask a question, use [GitHub Issues](https://github.com/Xynelio/Steady/issues); issues are public, so please omit personal information and unredacted logs.
