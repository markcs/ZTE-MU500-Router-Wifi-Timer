# Router Wi-Fi Timer

**Router Wi-Fi Timer** is a native Android application built with Kotlin and Jetpack Compose for scheduling automatic Wi-Fi shutdowns on local ZTE MU500-series mobile routers (default `http://192.168.0.1`, tested with MU5120).

## Features

- **Flexible Scheduling:** Schedule Wi-Fi off for an exact 24-hour time (with automatic next-day rollover) or a countdown timer with quick presets (`15m`, `30m`, `45m`, `60m`).
- **Keep-Off Guard:** Optionally monitor the router after the timer expires—either for a set duration or until a chosen clock time—and automatically turn Wi-Fi off again if it is re-enabled.
- **Doze-Safe Background Execution:** Uses `AlarmManager.setExactAndAllowWhileIdle`, a short-lived `ForegroundService` with a bounded `WakeLock`, and `RECEIVE_BOOT_COMPLETED` restoration so timers survive sleep mode and device reboots.
- **Fresh Trigger-Time Router Authentication:** Authenticates directly over the active Wi-Fi interface (`ConnectivityManager` network binding) at trigger time using the ZTE SHA-256 `LD`/`RD`/`AD` protocol and `switchWiFiModule`.
- **Secure Credential Storage:** Never stores the router admin password in plaintext—only its SHA-256 hash is encrypted with Android Keystore (`AES/GCM/NoPadding`) and saved locally via Jetpack DataStore.
- **Quick Controls & Diagnostics:** Includes a live countdown card, one-tap login test, manual "Turn Wi-Fi Off Now" action with confirmation, local notifications, and permission readiness prompts (Exact Alarms, Notifications, and Android Local Network access).

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Networking:** OkHttp bound to the active Wi-Fi network interface
- **Persistence & Security:** Jetpack DataStore Preferences + Android Keystore (`AES/GCM/NoPadding`)
- **Background Scheduling:** `AlarmManager` exact alarms, `BroadcastReceiver`, `shortService` `ForegroundService`
