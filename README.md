# SMART TAILOR

Native Android application project for offline tailoring-shop management.

## Stack
- Kotlin, Jetpack Compose, Material 3
- Room database
- Android Gradle Plugin 8.7.3
- Minimum Android 8.0 (API 26)

## Build APK
Open this repository in Android Studio (JDK 17), sync Gradle, then run:
`gradle :app:assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

A GitHub Actions workflow builds a debug APK on every push to main. Download it from the workflow run's Artifacts section.

## Current implementation status
This is the first working foundation, not the complete SMART TAILOR specification. Implemented: native app shell, offline Room persistence for customer records, add/search/delete customers, customer count dashboard, and initial English/Urdu labels.

Not yet implemented: full Urdu translation/RTL and saved language preference; measurements; orders and order items; payments/refunds; PDF receipts; delivery calendar and notifications; inventory; expenses; reports; backup/restore; PIN/biometric security; release signing; and emulator QA. Do not rely on this initial version as the complete business-management system.
