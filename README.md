GOOGLONION BROWSER - BUILD

This version is a simple Android browser for the existing dashboard.
It starts the embedded Tor service, waits for its SOCKS port, applies a
SOCKS5 proxy to Android WebView, and then opens the dashboard URL.
It does not poll PHP, monitor orders, request an API token, or send alerts.

Build on Linux:
  chmod +x gradlew
  ./gradlew assembleDebug

APK:
  app/build/outputs/apk/debug/app-debug.apk

Important:
- Keep internet permission enabled.
- Tor traffic is routed through the embedded Tor SOCKS5 proxy.
- The app intentionally does not fall back to a direct connection if the
  Tor proxy cannot be configured.
- The Android System WebView must support androidx.webkit PROXY_OVERRIDE.
